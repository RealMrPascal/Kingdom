/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.habitats.spawningstyle

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.habitats.HabitatSpawnActivatedEvent
import com.cobblemon.mod.common.api.habitats.ActivatedHabitatSpawningInfluence
import com.cobblemon.mod.common.api.spawning.SpawnCause
import com.cobblemon.mod.common.api.spawning.detail.SpawnPool
import com.cobblemon.mod.common.api.spawning.spawner.FixedAreaSpawner
import com.cobblemon.mod.common.block.habitat.HabitatBlockEntity
import com.cobblemon.mod.common.util.DataKeys
import com.cobblemon.mod.common.util.cobblemonResource
import com.cobblemon.mod.common.util.codec.CodecUtils
import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.BlockPos
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerLevel

/**
 * A habitat spawning style defined by being triggered by something. The activation trigger, [trigger], is either
 * a redstone pulse, every tick, or every random tick.
 *
 * The spawn details are generated from the pool every time there is some change to the habitat block's settings,
 * then those spawn details are used for spawning Pokémon when the habitat block is triggered.
 *
 * The [chance] property is applied after the trigger logic so that not every activation necessarily results in a spawn
 * attempt.
 *
 * @author Hiroku
 * @since February 14th, 2026
 */
class ActivatedHabitatSpawning(val habitatBlockEntity: HabitatBlockEntity) : HabitatSpawningStyle {
    companion object {
        val TYPE = cobblemonResource("activated")

        val TRIGGER_CODEC: Codec<Trigger> = CodecUtils.createByStringCodec(
            { runCatching { Trigger.valueOf(it.uppercase()) }.getOrNull() },
            Trigger::name
        ) { "Unknown trigger: $it" }

        fun mapCodec(blockEntity: HabitatBlockEntity): MapCodec<ActivatedHabitatSpawning> = RecordCodecBuilder.mapCodec { instance ->
            instance.group(
                Codec.FLOAT.optionalFieldOf(DataKeys.HABITAT_ACTIVATED_CHANCE, 1F).forGetter { it.chance },
                TRIGGER_CODEC.optionalFieldOf(DataKeys.HABITAT_ACTIVATED_TRIGGER, Trigger.REDSTONE).forGetter { it.trigger },
                Codec.INT.optionalFieldOf(DataKeys.HABITAT_ACTIVATED_CANCEL_RANGE, -1).forGetter { it.cancelledNaturalSpawningRange },
                Codec.INT.optionalFieldOf(DataKeys.HABITAT_ACTIVATED_SPAWN_RANGE, 16).forGetter { it.spawnRange },
                Codec.INT.optionalFieldOf(DataKeys.HABITAT_ACTIVATED_MAX_SPAWNS, -1).forGetter { it.maxSpawns },
                Codec.INT.optionalFieldOf(DataKeys.HABITAT_ACTIVATED_MAX_SPAWNS_PER_ACTIVATION, 1).forGetter { it.maxSpawnsPerActivation }
            ).apply(instance) { chance, trigger, cancelRange, spawnRange, maxSpawns, maxSpawnsPerActivation ->
                ActivatedHabitatSpawning(blockEntity).apply {
                    this.chance = chance
                    this.trigger = trigger
                    this.cancelledNaturalSpawningRange = cancelRange
                    this.spawnRange = spawnRange
                    this.maxSpawns = maxSpawns
                    this.maxSpawnsPerActivation = maxSpawnsPerActivation
                }
            }
        }
    }

    enum class Trigger {
        /** Requires a redstone pulse. */
        REDSTONE,
        /** Tries every tick. */
        TICK,
        /** Tries every random tick. */
        RANDOM_TICK
    }

    @Transient
    override val type = TYPE

    /** The chance that an activation by the [trigger] will result in a spawn attempt. The spawn attempt may still fail. */
    var chance = 1F
    /** The thing that will activate the habitat block into attempting to spawn something. */
    var trigger = Trigger.REDSTONE
    /** What range, in blocks, around the habitat block in which natural spawning will not occur. */
    var cancelledNaturalSpawningRange = -1
    /** The range, in blocks, around the habitat block in which spawning will be attempted. */
    var spawnRange = 16
    /** The maximum number of Pokémon that can exist from this block's spawning before it pauses. -1 for infinite. */
    var maxSpawns = -1
    /** The maximum number of Pokémon that can spawn in a single activation. This will still be capped by [maxSpawns]. */
    var maxSpawnsPerActivation = 1

    lateinit var spawner: FixedAreaSpawner

    fun generateSpawnDetails(world: ServerLevel, pos: BlockPos) {
        val entity = habitatBlockEntity ?: return
        spawner = FixedAreaSpawner(
            name = "habitat_spawner_$pos",
            world = world,
            position = pos,
            spawnPool = SpawnPool("habitat_block").also {
                it.details.addAll(entity.spawnDetails)
                it.precalculate()
            },
            buckets = Cobblemon.bestSpawner.config.activatedHabitatBuckets,
            maxPokemonPerChunk = 16F,
            verticalRadius = spawnRange,
            horizontalRadius = spawnRange
        )
        spawner.influences.add(ActivatedHabitatSpawningInfluence(this))
    }

    fun activate(world: ServerLevel, pos: BlockPos) {
        val entity = habitatBlockEntity ?: return
        // Check if the spawn attempt should even happen based on chance.
        if (chance < 1F && world.random.nextFloat() >= chance) {
            return
        } else if (entity.spawnDetails.isEmpty()) {
            // If there are no spawn details, then there's no point in trying to spawn anything.
            return
        }

        // Check if the max spawns has been reached.
        if (maxSpawns != -1) {
            val existingSpawns = entity.spawnedEntityIDs.size
            if (existingSpawns >= maxSpawns) {
                return
            }
        }

        val cause = SpawnCause(
            spawner = spawner,
            entity = world.getNearestPlayer(
                pos.x.toDouble(),
                pos.y.toDouble(),
                pos.z.toDouble(),
                64.0,
                true
            )
        )

        val remainingUntilMaxSpawns = if (maxSpawns == -1) Int.MAX_VALUE else maxSpawns - entity.spawnedEntityIDs.size
        val maxSpawnsForActivation = if (maxSpawnsPerActivation == -1) Int.MAX_VALUE else maxSpawnsPerActivation
        val maxSpawns = minOf(remainingUntilMaxSpawns, maxSpawnsForActivation)

        val event = HabitatSpawnActivatedEvent(
            habitatBlockEntity = entity,
            activatedHabitatSpawning = this,
            cause = cause,
            maxSpawns = maxSpawns
        )

        CobblemonEvents.HABITAT_SPAWN_ACTIVATED.postThen(event = event) {
            spawner.run(
                cause = event.cause,
                maxSpawns = event.maxSpawns
            )
        }
    }
}