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
import com.cobblemon.mod.common.api.ai.biggerbrain.LookingTracker
import com.cobblemon.mod.common.api.ai.biggerbrain.RegularMovementTracker
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.Distraction
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.DistractionType
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.EntityFixation
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.LookAndMoveFixation
import com.cobblemon.mod.common.api.ai.config.objective.ObjectiveConfig
import com.cobblemon.mod.common.api.ai.movement.MovementIntent
import com.cobblemon.mod.common.api.ai.movement.PathValidation
import com.cobblemon.mod.common.api.ai.movement.TraversalPolicy
import com.cobblemon.mod.common.entity.ai.OmniPathNavigation
import com.cobblemon.mod.common.util.distanceTo
import com.cobblemon.mod.common.util.getIsSubmerged
import com.cobblemon.mod.common.util.resolveFloat
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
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
        brain.checkObjectivePrerequisites<PathfinderMob>(fixation = fixation)?.let { return it }

        entity as PathfinderMob

        fixation = null

        if (!entity.getIsSubmerged() || entity.isInLava || cooldownTicks-- >= 0) {
            return ObjectiveStatus.INACTIVE
        }

        cooldownTicks = 20

        val speedMultiplier = molang.resolveFloat(speedMultiplier)

        if (!brain.canDistract(distraction)) {
            return ObjectiveStatus.BLOCKED
        }

        val level = entity.level()
        val iterable = BlockPos.betweenClosed(
            Mth.floor(entity.x - 4.0),
            entity.blockY - 1,
            Mth.floor(entity.z - 4.0),
            Mth.floor(entity.x + 4.0),
            Mth.floor(entity.y + 8.0),
            Mth.floor(entity.z + 4.0)
        )

        val policy = TraversalPolicy.forIntent(entity, MovementIntent.URGENT)
        val escape = iterable.asSequence()
            .map { it.immutable() }
            .filter { isAirPos(level, it) }
            .map { it.above() }
            .sortedBy { entity.distanceTo(it) }
            .take(MAX_CANDIDATES)
            .mapNotNull { target ->
                val path = when (val navigation = entity.navigation) {
                    is OmniPathNavigation -> navigation.planPath(target, 0, policy)
                    else -> navigation.createPath(target, 0)
                }
                if (path != null && path.canReach() && path.target == target &&
                    PathValidation.isTraversable(level, entity, path)
                ) target to path else null
            }
            .minByOrNull { it.second.nodeCount }
            ?: return ObjectiveStatus.INACTIVE

        val walkTarget = WalkTarget(escape.first, speedMultiplier, 0)
        val tracker = RegularMovementTracker.following(entity, walkTarget, escape.second, policy)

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
        val above = pos.above()
        val state = world.getBlockState(pos)
        val aboveState = world.getBlockState(above)
        val notFluid = world.getFluidState(above).isEmpty || state.`is`(Blocks.BUBBLE_COLUMN)
        val shape = state.getCollisionShape(world, pos)

        return notFluid &&
                aboveState.isPathfindable(PathComputationType.LAND) &&
                !shape.isEmpty && shape.max(Direction.Axis.Y) <= 1.0 &&
                aboveState.getCollisionShape(world, above).isEmpty
    }

    companion object {
        val distraction = Distraction(DistractionType.DAMAGE)
        private const val MAX_CANDIDATES = 8
    }

    class Config : ObjectiveConfig {
        val speedMultiplier = createVariable("0.5")
        override fun getVariables(entity: LivingEntity, ctx: BehaviourConfigurationContext) = variables(speedMultiplier)

        override fun create(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ): Objective = FindAir(speedMultiplier = speedMultiplier.asSimplifiedExpression(entity))
    }
}