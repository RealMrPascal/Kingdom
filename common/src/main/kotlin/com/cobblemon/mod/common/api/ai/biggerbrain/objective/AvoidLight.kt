/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.ai.biggerbrain.objective

import com.bedrockk.molang.Expression
import com.cobblemon.mod.common.api.ai.BehaviourConfigurationContext
import com.cobblemon.mod.common.api.ai.asSimplifiedExpression
import com.cobblemon.mod.common.api.ai.biggerbrain.BiggerBrain
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.DistractionType
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.comfortDistraction
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.EntityFixation
import com.cobblemon.mod.common.api.ai.config.objective.ObjectiveConfig
import com.cobblemon.mod.common.api.npc.configuration.MoLangConfigVariable
import com.cobblemon.mod.common.util.asExpression
import com.cobblemon.mod.common.util.getBlockPositions
import com.cobblemon.mod.common.util.resolveBoolean
import com.cobblemon.mod.common.util.resolveDouble
import com.cobblemon.mod.common.util.resolveInt
import com.cobblemon.mod.common.util.toVec3d
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.tags.FluidTags
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.level.Level
import net.minecraft.world.level.LightLayer
import net.minecraft.world.phys.AABB

class AvoidLight(
    val searchDistance: Expression = "32.0".asExpression(),
    val speedMultiplier: Expression = "0.7".asExpression(),
    val avoidSky: Expression = "false".asExpression(),
    val avoidBlock: Expression = "true".asExpression(),
    val highestTolerableLightLevel: Expression = "0.0".asExpression(),
    val highestTolerableWaterSkyLevel: Expression = "2.0".asExpression()
) : Objective {
    var fixation: EntityFixation? = null

    override fun getDescription(entity: LivingEntity) = "Avoiding light"

    private fun isTolerable(
        level: Level,
        pos: BlockPos,
        avoidSky: Boolean,
        avoidBlock: Boolean,
        tolerable: Int,
        tolerableWaterSky: Int
    ): Boolean {
        if (avoidSky) {
            val exposed = if (level.getFluidState(pos).`is`(FluidTags.WATER)) {
                level.getBrightness(LightLayer.SKY, pos) > tolerableWaterSky
            } else {
                level.canSeeSky(pos)
            }
            if (exposed) return false
        }
        if (avoidBlock && level.getBrightness(LightLayer.BLOCK, pos) > tolerable) return false
        return true
    }

    override fun perform(entity: LivingEntity, brain: BiggerBrain, activeObjectiveTags: MutableSet<String>): ObjectiveStatus {
        val level = entity.level()
        val pos = entity.blockPosition()
        val tolerable = molang.resolveInt(highestTolerableLightLevel)
        val tolerableWaterSky = molang.resolveInt(highestTolerableWaterSkyLevel)
        val avoidSky = molang.resolveBoolean(avoidSky)
        val avoidBlock = molang.resolveBoolean(avoidBlock)
        val searchDist = molang.resolveDouble(searchDistance)
        val inWater = entity.isInWater

        if (!avoidSky && !avoidBlock) return ObjectiveStatus.INACTIVE

        if (isTolerable(level, pos, avoidSky, avoidBlock, tolerable, tolerableWaterSky)) return ObjectiveStatus.INACTIVE

        fun lightAt(level: Level, pos: BlockPos, avoidSky: Boolean, avoidBlock: Boolean): Int {
            val sky = if (avoidSky) level.getBrightness(LightLayer.SKY, pos) else 0
            val block = if (avoidBlock) level.getBrightness(LightLayer.BLOCK, pos) else 0
            return maxOf(sky, block)
        }

        fun isValidSpot(level: Level, pos: BlockPos, inWater: Boolean): Boolean {
            val state = level.getBlockState(pos)
            return state.getCollisionShape(level, pos).isEmpty && if (inWater) {
                level.getFluidState(pos).`is`(FluidTags.WATER)
            } else {
                level.getFluidState(pos).isEmpty && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
            }
        }

        val entityPos = entity.position()
        val verticalRange = if (inWater) 16.0 else 8.0
        val possibleSpots = level
            .getBlockPositions(AABB.ofSize(entityPos, searchDist, verticalRange, searchDist))
            .asSequence()
            .filter { isTolerable(level, it, avoidSky, avoidBlock, tolerable, tolerableWaterSky) }
            .filter { isValidSpot(level, it, inWater) }
            .map { Triple(it, lightAt(level, it, avoidSky, avoidBlock), entityPos.distanceTo(it.toVec3d())) }
            .filter { it.third > 2.5 }
            .sortedWith(compareBy({ it.second }, { it.third }))
            .take(5)
            .map { it.first }
            .toList()

        brain.sendDebugMessage("Trying movement fixation on AvoidLight with candidate size ${possibleSpots.size}")
        for (spot in possibleSpots) {
            val (task, status) = brain.tryMovementFixation(
                blockPos = { spot },
                speedMultiplier = speedMultiplier,
                description = "Avoiding light",
                distraction = comfortDistraction,
                distractionTypes = setOf(DistractionType.DAMAGE, DistractionType.FORCE)
            )
            if (task == null) continue
            fixation = task
            return status
        }
        return ObjectiveStatus.INACTIVE
    }

    class Config: ObjectiveConfig {

        val searchDistance = createVariable("64.0")
        val speedMultiplier = createVariable("0.3")
        val avoidSky = createVariable("false")
        val avoidBlock = createVariable("true")
        val highestTolerableLightLevel = createVariable("0.0")
        val highestTolerableWaterSkyLevel = createVariable("2.0")

        override fun getVariables(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ): List<MoLangConfigVariable> = variables(
            searchDistance, speedMultiplier, avoidSky, avoidBlock,
            highestTolerableLightLevel, highestTolerableWaterSkyLevel
        )

        override fun create(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ): Objective {
            return AvoidLight(
                searchDistance.asSimplifiedExpression(entity),
                speedMultiplier.asSimplifiedExpression(entity),
                avoidSky.asSimplifiedExpression(entity),
                avoidBlock.asSimplifiedExpression(entity),
                highestTolerableLightLevel.asSimplifiedExpression(entity),
                highestTolerableWaterSkyLevel.asSimplifiedExpression(entity)
            )
        }

    }
}