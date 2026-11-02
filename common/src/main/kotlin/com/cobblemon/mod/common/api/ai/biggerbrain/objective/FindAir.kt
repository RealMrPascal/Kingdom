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
import com.cobblemon.mod.common.api.ai.ExpressionOrEntityVariable
import com.cobblemon.mod.common.api.ai.asSimplifiedExpression
import com.cobblemon.mod.common.api.ai.asVariables
import com.cobblemon.mod.common.api.ai.biggerbrain.BiggerBrain
import com.cobblemon.mod.common.api.ai.biggerbrain.LookingTracker
import com.cobblemon.mod.common.api.ai.biggerbrain.RegularMovementTracker
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.Distraction
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.DistractionType
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.EntityFixation
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.LookAndMoveFixation
import com.cobblemon.mod.common.api.ai.config.objective.ObjectiveConfig
import com.cobblemon.mod.common.api.ai.movement.MovementIntent
import com.cobblemon.mod.common.api.ai.movement.TraversalPolicy
import com.cobblemon.mod.common.api.molang.MoLangFunctions.asMostSpecificMoLangValue
import com.cobblemon.mod.common.api.npc.configuration.MoLangConfigVariable
import com.cobblemon.mod.common.util.asExpression
import com.cobblemon.mod.common.util.closestPosition
import com.cobblemon.mod.common.util.getIsSubmerged
import com.cobblemon.mod.common.util.mainThreadRuntime
import com.cobblemon.mod.common.util.resolveFloat
import com.cobblemon.mod.common.util.withQueryValue
import com.mojang.datafixers.util.Either
import net.minecraft.core.BlockPos
import net.minecraft.util.Mth
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.PathfinderMob
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.pathfinder.PathComputationType

class FindAir(
    val speedMultiplier: Expression,
) : Objective {
    var fixation: EntityFixation? = null
    var cooldownTicks = 20
    override fun getDescription(entity: LivingEntity) = "Find air when submerged"
    override fun perform(
        entity: LivingEntity,
        brain: BiggerBrain,
        activeObjectiveTags: MutableSet<String>
    ): ObjectiveStatus {
        if (entity !is PathfinderMob) {
            return ObjectiveStatus.INVALID
        } else if (brain.isFixation(fixation)) {
            return ObjectiveStatus.FIXATED
        }

        fixation = null

        if (!entity.getIsSubmerged() || entity.isInLava || cooldownTicks-- >= 0) {
            return ObjectiveStatus.INACTIVE
        }

        cooldownTicks = 20

        mainThreadRuntime.withQueryValue("entity", entity.asMostSpecificMoLangValue())
        val speedMultiplier = mainThreadRuntime.resolveFloat(speedMultiplier)

        if (!brain.canDistract(distraction)) {
            return ObjectiveStatus.BLOCKED
        }

        val iterable = BlockPos.betweenClosed(
            Mth.floor(entity.x - 4.0),
            entity.blockY - 1,
            Mth.floor(entity.z - 4.0),
            Mth.floor(entity.x + 4.0),
            Mth.floor(entity.y + 8.0),
            Mth.floor(entity.z + 4.0)
        )

        val blockPos = entity.closestPosition(iterable) { isAirPos(entity.level(), it) }
            ?: return ObjectiveStatus.INACTIVE

        val walkTarget = WalkTarget(blockPos, speedMultiplier, 0)

        val tracker = RegularMovementTracker.attempt(
            entity = entity,
            walkTarget = walkTarget,
            policy = TraversalPolicy.forIntent(
                entity = entity,
                intent = MovementIntent.URGENT,
            ),
        )

        if (tracker != null && brain.distract(distraction)) {
            brain.fixate(
                LookAndMoveFixation(
                    distractionTypes = setOf(DistractionType.FORCE),
                    description = "Finding air",
                    lookingTracker = LookingTracker.fromNavigationPathOrWalkTarget(entity, walkTarget),
                    movementTracker = tracker
                )
            )
        }

        return ObjectiveStatus.ACTIVE
    }

    private fun isAirPos(world: LevelReader, pos: BlockPos): Boolean {
        val blockState = world.getBlockState(pos)
        val aboveState = world.getBlockState(pos.above())
        val notFluid = world.getFluidState(pos.above()).isEmpty || blockState.`is`(Blocks.BUBBLE_COLUMN)
        val canPathfindThroughAbove = aboveState.isPathfindable(PathComputationType.LAND)
        val solidBelow = !blockState.isPathfindable(PathComputationType.LAND)

        return notFluid && canPathfindThroughAbove && solidBelow
    }

    companion object {
        val distraction = Distraction(DistractionType.DAMAGE)
    }

    class Config : ObjectiveConfig {
        val speedMultiplier: ExpressionOrEntityVariable = Either.left("0.5".asExpression())

        override fun getVariables(
            entity: LivingEntity,
            behaviourConfigurationContext: BehaviourConfigurationContext
        ): List<MoLangConfigVariable> {
            return listOf(speedMultiplier).asVariables()
        }

        override fun create(
            entity: LivingEntity,
            behaviourConfigurationContext: BehaviourConfigurationContext
        ): Objective {
            return FindAir(
                speedMultiplier = speedMultiplier.asSimplifiedExpression(entity),
            )
        }
    }
}