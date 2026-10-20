/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.habitats

import com.cobblemon.mod.common.api.spawning.detail.PokemonSpawnDetail
import com.cobblemon.mod.common.api.spawning.position.SpawnablePosition
import com.cobblemon.mod.common.block.habitat.HabitatBlockEntity
import com.cobblemon.mod.common.util.DataKeys
import com.cobblemon.mod.common.util.codec.kotlinOptionalFieldOf
import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.resources.Identifier

/**
 * A pool of [HabitatSpawn]s. This is filled with [HabitatSpawn]s. The pool is responsible for converting
 * its spawns into [PokemonSpawnDetail]s.
 *
 * @author Hiroku
 * @since February 13th, 2026
 */
class HabitatPool {
    companion object {
        fun default() = HabitatPool().apply {
            id = Identifier.fromNamespaceAndPath("cobblemon", "custom__default_pool")
            name = "Custom"
        }

        val CODEC: Codec<HabitatPool> = RecordCodecBuilder.create { instance ->
            instance.group(
                Identifier.CODEC.fieldOf(DataKeys.HABITAT_POOL_ID).forGetter { it.id },
                Codec.STRING.kotlinOptionalFieldOf(DataKeys.HABITAT_POOL_NAME).forGetter { it.name.takeIf { _ -> it.id.path.startsWith("custom__") } },
                HabitatSpawn.CODEC.listOf().kotlinOptionalFieldOf(DataKeys.HABITAT_POOL_SPAWNS).forGetter { it.spawns.takeIf { _ -> it.id.path.startsWith("custom__") } }
            ).apply(instance) { id, name, spawns ->
                if (name != null) {
                    HabitatPool().apply {
                        this.id = id
                        this.name = name
                        this.spawns = spawns ?: emptyList()
                    }
                } else {
                    HabitatPools.habitatPoolsById[id] ?: default()
                }
            }
        }

        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, HabitatPool> = StreamCodec.composite(
            Identifier.STREAM_CODEC,
            HabitatPool::id,
            ByteBufCodecs.STRING_UTF8,
            HabitatPool::name,
            HabitatSpawn.STREAM_CODEC.apply(ByteBufCodecs.list()),
            HabitatPool::spawns,
        ) { id, name, spawns ->
            HabitatPool().apply {
                this.id = id
                this.name = name
                this.spawns = spawns
            }
        }
    }

    lateinit var id: Identifier
    var name: String = ""
    var spawns: List<HabitatSpawn> = listOf()

    /** Whether a pool is editable is just down to whether it's not from a datapack. */
    @Transient
    var editable: Boolean = false

    fun validate() {
        for (spawn in spawns) {
            if (SpawnablePosition.getByName(spawn.spawnablePositionType) == null) {
                throw IllegalArgumentException("$id mentions non-existent spawnable position type ${spawn.spawnablePositionType} on spawn for ${spawn.species}")
            }
        }
    }

    fun createSpawnDetails(habitatBlockEntity: HabitatBlockEntity): List<PokemonSpawnDetail> {
        return spawns.mapNotNull { it.createSpawnDetail(habitatBlockEntity) }
    }

    fun getPhaseCount(): Int {
        return spawns
            .flatMap { it.phases?.ranges?.flatten() ?: emptySet() }
            .toSet()
            .count()
            .coerceAtLeast(1)
    }
}