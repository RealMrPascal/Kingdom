/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.habitats.spawningstyle

import com.cobblemon.mod.common.block.habitat.HabitatBlockEntity
import com.cobblemon.mod.common.util.DataKeys
import com.cobblemon.mod.common.util.cobblemonResource
import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.resources.Identifier

/**
 * A habitat spawning style defined by tapping into regular spawning methods. This works by adding to the spawn list
 * for spawning that's occurring nearby. When [replaceSpawns] is set to true, the original spawns will be
 * removed completely in favour of the spawns provided in this habitat's pool.
 *
 * The spawn details are generated from the pool every time there is some change to the habitat block's settings,
 * then those spawn details are used for spawning Pokémon when world spawning is occurring nearby.
 *
 * Whether or not this interactions with overworld or fishing spawns is determined by whether the habitat pool has
 * overworld or fishing spawns respectively.
 *
 * @author Hiroku
 * @since February 22nd, 2026
 */
class NaturalHabitatSpawning(val habitatBlockEntity: HabitatBlockEntity) : HabitatSpawningStyle {
    companion object {
        val TYPE = cobblemonResource("natural")

        fun mapCodec(blockEntity: HabitatBlockEntity): MapCodec<NaturalHabitatSpawning> = RecordCodecBuilder.mapCodec { instance ->
            instance.group(
                Codec.BOOL.optionalFieldOf(DataKeys.HABITAT_NATURAL_REPLACE_SPAWNS, false).forGetter { it.replaceSpawns },
                Codec.INT.optionalFieldOf(DataKeys.HABITAT_NATURAL_RANGE_OF_INFLUENCE, 16).forGetter { it.rangeOfInfluence }
            ).apply(instance) { replaceSpawns, rangeOfInfluence ->
                NaturalHabitatSpawning(blockEntity).apply {
                    this.replaceSpawns = replaceSpawns
                    this.rangeOfInfluence = rangeOfInfluence
                }
            }
        }
    }

    @Transient
    override val type: Identifier = TYPE

    var replaceSpawns = false
    var rangeOfInfluence = 16

    @Transient
    var affectsFishing = false
    @Transient
    var affectsOverworld = false

    fun generateSpawnDetails() {
        val habitatBlockEntity = habitatBlockEntity ?: return
        affectsFishing = habitatBlockEntity.spawnDetails.any { it.spawnablePositionType.name == "fishing" }
        affectsOverworld = habitatBlockEntity.spawnDetails.any { it.spawnablePositionType.name != "fishing" }
    }
}