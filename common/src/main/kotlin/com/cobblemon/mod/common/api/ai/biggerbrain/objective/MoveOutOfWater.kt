/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.ai.biggerbrain.objective

import com.bedrockk.molang.Expression
import com.cobblemon.mod.common.CobblemonMemories
import com.cobblemon.mod.common.api.ai.*
import com.cobblemon.mod.common.api.ai.biggerbrain.*
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.Distraction
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.comfortDistraction
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.EntityFixation
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.MovementTrackerFixation
import com.cobblemon.mod.common.api.ai.config.objective.ObjectiveConfig
import com.cobblemon.mod.common.api.ai.movement.MovementIntent
import com.cobblemon.mod.common.api.ai.movement.PathValidation
import com.cobblemon.mod.common.api.ai.movement.TraversalPolicy
import com.cobblemon.mod.common.entity.ai.OmniPathNavigation
import com.cobblemon.mod.common.util.*
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.PathfinderMob
import net.minecraft.world.entity.TamableAnimal
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.entity.ai.util.LandRandomPos
import net.minecraft.world.entity.ai.util.RandomPos
import net.minecraft.world.level.pathfinder.Path
import net.minecraft.world.level.pathfinder.PathType
import net.minecraft.world.phys.Vec3

/**
 * Tries to path out of water if the entity usually water to avoid water.
 * Will pathfind through water even if the entity usually filters out water path nodes.
 * If land cannot be found in the entity's wander range it'll wander randomly in a spiral-ish pattern
 *
 * @author JazzMcNade
 * @since January 17th, 2026
 */
class MoveOutOfWater(
    val ticksBetweenAttempts: Int = 60,
    val maxDistance: Expression = "14.0".asExpression(),
    val speedMultiplier: Expression = "0.4".asExpression()
) : Objective {
    var movementTask: EntityFixation? = null
    var remainingCooldownTicks = ticksBetweenAttempts
    var wanderDirection: Vec3? = null
    var isWanderTurnDirectionClockwise = true
    var wanderTurnChance = BASE_TURN_CHANCE
    var failCount = 0
    override fun getDescription(entity: LivingEntity) = "Move out of water"
    override fun perform(
        entity: LivingEntity,
        brain: BiggerBrain,
        activeObjectiveTags: MutableSet<String>
    ): ObjectiveStatus {
        brain.checkObjectivePrerequisites<TamableAnimal>(
            cooldownTicks = remainingCooldownTicks--,
            fixation = movementTask,
            ifIneligible = { remainingCooldownTicks = ticksBetweenAttempts }
        )?.let { return it }

        entity as TamableAnimal

        // Focus on not drowning first
        // TODO: 100% boned if in an underwater cave
        if (!entity.isInWater || entity.isUnderWater) return ObjectiveStatus.INACTIVE

        remainingCooldownTicks = ticksBetweenAttempts

        val maxDistance = molang.resolveInt(maxDistance)
        val speedMultiplier = molang.resolveFloat(speedMultiplier)

        val wanderControl = entity.brain.getMemorySafely(CobblemonMemories.WANDER_CONTROL).orElse(null)
        val allowLand = wanderControl?.allowLand
            ?: molang.resolveBoolean("(q.entity.movement.can_walk && !q.entity.movement.avoids_land) || q.entity.movement.can_fly".asExpression())
        val allowAir = wanderControl?.allowAir
            ?: molang.resolveBoolean("q.entity.movement.can_fly && !q.entity.movement.can_walk".asExpression())

        if (!allowLand && !allowAir) return ObjectiveStatus.INACTIVE
        if (!brain.distract(comfortDistraction)) return ObjectiveStatus.ACTIVE

        // Sample land targets; keep the one with the shortest physically valid path
        val policy = TraversalPolicy.forIntent(entity, MovementIntent.URGENT)
        val best = (0 until MAX_LAND_SAMPLES).asSequence()
            .mapNotNull { LandRandomPos.getPos(entity, maxDistance, maxDistance) }
            .map { BlockPos.containing(it.x, it.y, it.z) }
            .mapNotNull { pos -> validPath(entity, pos, policy)?.let { pos to it } }
            .minByOrNull { it.second.nodeCount }

        var tracker = best?.let {
            RegularMovementTracker.following(entity, WalkTarget(it.first, speedMultiplier, 0), it.second, policy)
        }

        if (tracker == null) {
            if (failCount < 5) {
                failCount++
                return ObjectiveStatus.ACTIVE
            }
            // No land found. Move as far as possible in a (very roughly) outward spiral, hoping to find a shoreline
            val wanderPosition = if (wanderDirection == null) {
                val offset = RandomPos.generateRandomDirection(entity.level().random, maxDistance / 2, 0)
                wanderDirection = offset.toVec3d().normalize()
                isWanderTurnDirectionClockwise = entity.random.nextInt(2) > 0
                wanderTurnChance = BASE_TURN_CHANCE
                entity.blockPosition().offset(offset.x, offset.y, offset.z)
            } else {
                if (entity.level().random.nextFloat() < wanderTurnChance) {
                    wanderDirection = wanderDirection!!.yRot(Math.PI.toFloat() / 3.0f * if (isWanderTurnDirectionClockwise) -1f else 1f)
                    wanderTurnChance *= 0.7
                }
                BlockPos.containing(entity.position().add(wanderDirection!!.scale(maxDistance.toDouble())))
            }
            val wanderTarget = generateWaterSafePosToward(entity, maxDistance, wanderPosition)
            val wanderPath = wanderTarget?.let { validPath(entity, it, policy) }
            if (wanderTarget == null || wanderPath == null) {
                wanderDirection = null // blocked (e.g. fenced in): pick a fresh direction next time instead of pushing into it
                return ObjectiveStatus.ACTIVE
            }
            tracker = RegularMovementTracker.following(entity, WalkTarget(wanderTarget, speedMultiplier, 0), wanderPath, policy)
                ?: return ObjectiveStatus.ACTIVE
        }

        failCount = 0
        movementTask = brain.fixate(StayOutOfWaterFixation(movementTracker = tracker))
        return ObjectiveStatus.ACTIVE
    }

    private fun validPath(entity: PathfinderMob, pos: BlockPos, policy: TraversalPolicy): Path? {
        val path = when (val nav = entity.navigation) {
            is OmniPathNavigation -> nav.planPath(pos, 0, policy)
            else -> nav.createPath(pos, 0)
        }
        return path?.takeIf { it.canReach() && PathValidation.isTraversable(entity.level(), entity, it) }
    }

    fun generateWaterSafePosToward(
        mob: PathfinderMob,
        range: Int,
        targetPos: BlockPos
    ): BlockPos? {
        repeat(5) {
            val candidate = RandomPos.generateRandomPosTowardDirection(mob, range, mob.level().random, targetPos) ?: return@repeat
            val pathType = mob.navigation.nodeEvaluator.getPathType(mob, candidate)
            // Don't actually care if it can be reached, only if it's not hazardous
            if (pathType == PathType.WATER || mob.getPathfindingMalus(pathType) <= 0) return candidate
        }
        return null
    }

    companion object {
        const val BASE_TURN_CHANCE = 0.8
        const val MAX_LAND_SAMPLES = 8
    }

    class StayOutOfWaterFixation(
        override val movementTracker: MovementTracker,
    ) : EntityFixation, MovementTrackerFixation {
        var ticksOutOfWater = 0
        private var lastCheckPos: Vec3? = null
        private var ticksSinceCheck = 0
        override fun getDescription(entity: LivingEntity) = "Moving out of water"
        override fun canDistract(distraction: Distraction, entity: LivingEntity): Boolean {
            // Easily distracted once we are no longer touching water.
            return distraction.isDamage || distraction.isForce || movementTracker.lastStatus == MovementStatus.COMPLETED
        }

        override fun onDistract(distraction: Distraction, entity: LivingEntity) {
            movementTracker.stop()
        }

        override fun tick(entity: LivingEntity, brain: BiggerBrain): Boolean {
            val movementStatus = tickMovementFixation()
            if (movementStatus == MovementStatus.COMPLETED) return false

            if (++ticksSinceCheck >= 40) {
                if (lastCheckPos?.let { entity.position().distanceToSqr(it) < 0.25 } == true) return false
                lastCheckPos = entity.position()
                ticksSinceCheck = 0
            }

            if (entity.isInWater) {
                ticksOutOfWater = 0
            } else if (++ticksOutOfWater > 20) {
                // Made it out of water, job done
                return false
            }
            return movementStatus != MovementStatus.FAILED
        }
    }

    class Config : ObjectiveConfig {
        val ticksBetweenAttempts = createVariable("60")
        val maxDistance = createVariable("10.0")
        val speedMultiplier = createVariable("0.4")

        override fun getVariables(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ) = variables(
            ticksBetweenAttempts,
            maxDistance,
            speedMultiplier
        )

        override fun create(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ): Objective {
            val ticksBetweenAttempts = ticksBetweenAttempts.resolveInt(ctx.runtime)
            return MoveOutOfWater(
                ticksBetweenAttempts = ticksBetweenAttempts,
                maxDistance = maxDistance.asSimplifiedExpression(entity),
                speedMultiplier = speedMultiplier.asSimplifiedExpression(entity)
            )
        }
    }
}