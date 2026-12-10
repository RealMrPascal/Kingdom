/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.spawning.influence.detector

import com.cobblemon.mod.common.CobblemonPoiTypes
import com.cobblemon.mod.common.api.spawning.influence.ConditionalSpawningZoneInfluence
import com.cobblemon.mod.common.api.spawning.influence.SpawningZoneInfluence
import com.cobblemon.mod.common.api.spawning.position.SpawnablePosition
import com.cobblemon.mod.common.api.spawning.spawner.Spawner
import com.cobblemon.mod.common.api.spawning.spawner.SpawningZoneInput
import com.cobblemon.mod.common.block.habitat.HabitatBlockEntity
import com.cobblemon.mod.common.util.math.pow
import com.cobblemon.mod.common.util.toBlockPos
import java.util.function.Predicate
import net.minecraft.core.BlockPos
import net.minecraft.core.Holder
import net.minecraft.core.SectionPos.blockToSectionCoord
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.ai.village.poi.PoiManager
import net.minecraft.world.entity.ai.village.poi.PoiType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.chunk.LevelChunk

object HabitatBlockDetector : SpawningInfluenceDetector {
    const val RANGE = 128

    private val HABITAT_POI_PREDICATE = Predicate<Holder<PoiType>> { it.`is`(CobblemonPoiTypes.HABITAT_BLOCK_KEY) }

    fun findLoadedHabitats(
        world: ServerLevel,
        center: BlockPos,
        searchRange: Int,
        spawner: Spawner
    ): List<HabitatBlockEntity> {
        val rangeSq = searchRange.toDouble() * searchRange.toDouble()
        val minChunkX = blockToSectionCoord(center.x - searchRange)
        val maxChunkX = blockToSectionCoord(center.x + searchRange)
        val minChunkZ = blockToSectionCoord(center.z - searchRange)
        val maxChunkZ = blockToSectionCoord(center.z + searchRange)
        val habitats = mutableListOf<HabitatBlockEntity>()

        for (chunkX in minChunkX..maxChunkX) {
            for (chunkZ in minChunkZ..maxChunkZ) {
                val chunk = world.chunkSource.getChunkNow(chunkX, chunkZ) ?: continue
                world.poiManager.getInChunk(HABITAT_POI_PREDICATE, chunk.pos, PoiManager.Occupancy.ANY).forEach { record ->
                    if (!world.isOutsideBuildHeight(record.pos) && record.pos.distSqr(center) <= rangeSq) {
                        val habitatBlockEntity = chunk.getBlockEntity(record.pos, LevelChunk.EntityCreationType.IMMEDIATE) as? HabitatBlockEntity
                        if (habitatBlockEntity != null && habitatBlockEntity.getInfluentialRange(spawner) > 0) {
                            habitats.add(habitatBlockEntity)
                        }
                    }
                }
            }
        }

        return habitats
    }

    override fun detectFromBlock(world: ServerLevel, pos: BlockPos, blockState: BlockState) = emptyList<SpawningZoneInfluence>()
    override fun detectFromInput(spawner: Spawner, input: SpawningZoneInput): List<SpawningZoneInfluence> {
        val searchRange = maxOf(RANGE, input.length * 2, input.height * 2)

        // just fyi, HabitatBlockEntity implements SpawningInfluence
        return findLoadedHabitats(input.world, input.getCenter().toBlockPos(), searchRange, spawner)
            .map {
                val range = it.getInfluentialRange(spawner)
                object : ConditionalSpawningZoneInfluence {
                    override val influence = it
                    override fun appliesTo(spawnablePosition: SpawnablePosition) = spawnablePosition.position.distSqr(it.blockPos) <= range pow 2
                }
            }
    }

}
