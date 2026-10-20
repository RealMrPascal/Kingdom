/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.habitats

import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.api.spawning.IntRanges
import com.cobblemon.mod.common.api.spawning.TimeRange
import com.cobblemon.mod.common.api.spawning.condition.AppendageCondition
import com.cobblemon.mod.common.api.spawning.condition.SpawningCondition
import com.cobblemon.mod.common.api.spawning.detail.PokemonSpawnDetail
import com.cobblemon.mod.common.api.spawning.position.SpawnablePosition
import com.cobblemon.mod.common.block.habitat.HabitatBlockEntity
import com.cobblemon.mod.common.pokemon.Species
import com.cobblemon.mod.common.util.DataKeys
import com.cobblemon.mod.common.util.adapters.IntRangeAdapter
import com.cobblemon.mod.common.util.adapters.IntRangesAdapter
import com.cobblemon.mod.common.util.asIdentifierDefaultingNamespace
import com.cobblemon.mod.common.util.codec.kotlinOptionalFieldOf
import com.cobblemon.mod.common.util.math.intersection
import com.cobblemon.mod.common.util.math.intersects
import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs

/**
 * A kind of simplified spawn definition for the purposes of spawning from [HabitatBlockEntity] instances.
 *
 * These have only a small subset of the properties that a regular [PokemonSpawnDetail] would have to align with the
 * fact that these are configured from a simple GUI. There are limits to how many properties and conditions could be
 * exposed in a GUI before it becomes too difficult for the average user to understand what's going on.
 *
 * [HabitatSpawn]s are loaded from datapacks as pools of spawns but can also be modified from in-game, though those
 * made from in-game are stored separately to datapacks. Only non-datapacked habitat spawns can be modified.
 *
 * Upon edits to a habitat block, the spawn details are regenerated based off of these definitions.
 *
 * @author Hiroku
 * @since February 13th, 2026
 */
class HabitatSpawn {
    /** The species that will be spawned. */
    lateinit var species: Species
    /** The kind of position the Pokémon will spawn in. Things like "grounded", "seafloor", "fishing". */
    lateinit var spawnablePositionType: String
    /** The bucket to spawn from. */
    var bucket: String = "common"

    /** Selection weight. */
    var weight: Float = 1F
    /** The possible levels for this spawn. */
    var levelRange: IntRange = 1..Int.MAX_VALUE // I can't access the up-to-date config value here.
    /** Additional modifiers to apply to the Pokémon, such as alolan=true, ability=intimidate, etc. */
    var modifiers: PokemonProperties? = null
    /** Which phases of the habitat this spawn will run in. See [HabitatBlockEntity] for more information. */
    var phases: IntRanges? = null
    /** The Minecraft time ranges for this spawn. */
    var timeRange: TimeRange? = null
    /** The minimum light level that the Pokémon can spawn in. */
    var minLight: Int? = null
    /** The maximum light level that the Pokémon can spawn in. */
    var maxLight: Int? = null

    companion object {
        val CODEC = RecordCodecBuilder.create<HabitatSpawn> { instance ->
            instance.group(
                Species.BY_IDENTIFIER_CODEC.fieldOf(DataKeys.HABITAT_POOL_SPAWN_SPECIES).forGetter { it.species },
                Codec.STRING.fieldOf(DataKeys.HABITAT_POOL_SPAWN_POSITION_TYPE).forGetter { it.spawnablePositionType },
                Codec.FLOAT.fieldOf(DataKeys.HABITAT_POOL_SPAWN_WEIGHT).forGetter { it.weight },
                IntRangeAdapter.CODEC.fieldOf(DataKeys.HABITAT_POOL_SPAWN_LEVEL_RANGE).forGetter { it.levelRange },
                PokemonProperties.CODEC.kotlinOptionalFieldOf(DataKeys.HABITAT_POOL_SPAWN_MODIFIERS).forGetter { it.modifiers },
                IntRangesAdapter.basic.codec().kotlinOptionalFieldOf(DataKeys.HABITAT_POOL_SPAWN_PHASES).forGetter { it.phases },
                TimeRange.adapter.codec().kotlinOptionalFieldOf(DataKeys.HABITAT_POOL_SPAWN_TIMES).forGetter { it.timeRange },
                Codec.INT.kotlinOptionalFieldOf(DataKeys.HABITAT_POOL_SPAWN_MIN_LIGHT).forGetter { it.minLight },
                Codec.INT.kotlinOptionalFieldOf(DataKeys.HABITAT_POOL_SPAWN_MAX_LIGHT).forGetter { it.maxLight },
                Codec.STRING.fieldOf(DataKeys.HABITAT_POOL_SPAWN_BUCKET).forGetter { it.bucket }
            ).apply(instance) { species, positionType, weight, levelRange, modifiers, phases, timeRange, minLight, maxLight, bucket ->
                HabitatSpawn().apply {
                    this.species = species
                    this.spawnablePositionType = positionType
                    this.weight = weight
                    this.levelRange = levelRange
                    this.modifiers = modifiers
                    this.phases = phases
                    this.timeRange = timeRange
                    this.minLight = minLight
                    this.maxLight = maxLight
                    this.bucket = bucket
                }
            }
        }

        val STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC)
    }

    /** Creates the [PokemonSpawnDetail] that will be used in the spawner. This is done per habitat block. */
    fun createSpawnDetail(habitatBlockEntity: HabitatBlockEntity): PokemonSpawnDetail? {
        val spawnDetail = PokemonSpawnDetail()

        // If the habitat block specifies a level range, it restricts how and if this spawn exists
        if (!levelRange.intersects(habitatBlockEntity.levelRange)) {
            return null
        }

        val spawnablePositionType = SpawnablePosition.getByName(this.spawnablePositionType) ?: return null // How'd they get bad data into here

        val levelRange = levelRange.intersection(habitatBlockEntity.levelRange)

        val condition = createCondition(habitatBlockEntity)
        val properties = modifiers?.copy() ?: PokemonProperties()
        properties.species = species.resourceIdentifier.path

        spawnDetail.apply {
            this.id = "habitat_${species.resourceIdentifier}"
            this.pokemon = properties
            this.bucket = this@HabitatSpawn.bucket
            this.weight = this@HabitatSpawn.weight
            this.levelRange = levelRange
            this.conditions = mutableListOf(condition)
            this.spawnablePositionType = spawnablePositionType
        }

        return spawnDetail
    }

    fun createCondition(habitatBlockEntity: HabitatBlockEntity): SpawningCondition<*> {
        val clazz = SpawningCondition.getByName(SpawnablePosition.getByName(this.spawnablePositionType)!!.defaultCondition)!!
        val condition = clazz.getConstructor().newInstance()
        condition.timeRange = timeRange
        condition.minLight = minLight
        condition.maxLight = maxLight
        val phases = phases
        if (phases != null) {
            condition.appendages.add(PhaseAppendageCondition(habitatBlockEntity, phases))
        }
        return condition
    }

    class PhaseAppendageCondition(val habitatBlockEntity: HabitatBlockEntity, val phases: IntRanges) : AppendageCondition {
        override fun fits(spawnablePosition: SpawnablePosition) = habitatBlockEntity.currentPhase in phases
    }
}