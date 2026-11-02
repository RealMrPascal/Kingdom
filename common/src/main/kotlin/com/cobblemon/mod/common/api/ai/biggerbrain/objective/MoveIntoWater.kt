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
import com.cobblemon.mod.common.entity.ai.CobblemonWalkTarget
import com.cobblemon.mod.common.util.*
import com.mojang.datafixers.util.Either
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.PathfinderMob
import net.minecraft.world.entity.TamableAnimal
import net.minecraft.world.entity.ai.behavior.BehaviorUtils
import net.minecraft.world.entity.ai.util.RandomPos
import net.minecraft.world.level.pathfinder.PathType
import net.minecraft.world.phys.Vec3


/**
 * Tries to path into water if the entity usually avoids land.
 * Will pathfind through land even if the entity usually filters out land nodes.
 * If water cannot be found in the entity's wander range it'll wander randomly in a spiral-ish pattern
 *
 * @author JazzMcNade
 * @since January 25th, 2026
 */
class MoveIntoWater(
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
    override fun getDescription(entity: LivingEntity) = "Return to water"
    override fun perform(
        entity: LivingEntity,
        brain: BiggerBrain,
        activeObjectiveTags: MutableSet<String>
    ): ObjectiveStatus {
        if (entity !is TamableAnimal) {
            return ObjectiveStatus.INVALID
        }

        if (entity.isInWater) {
            // All good, nothing to do here
            return ObjectiveStatus.INACTIVE
        }

        if (brain.isFixation(movementTask)) {
            remainingCooldownTicks = ticksBetweenAttempts
            return ObjectiveStatus.FIXATED
        }

        if (remainingCooldownTicks > 0) {
            remainingCooldownTicks--
            return ObjectiveStatus.INACTIVE
        } else {
            remainingCooldownTicks = ticksBetweenAttempts
        }

        if (brain.distract(comfortDistraction)) {

            val maxDistance = mainThreadRuntime.resolveInt(maxDistance)
            val speedMultiplier = mainThreadRuntime.resolveFloat(speedMultiplier)

            val runtime = mainThreadRuntime
            val wanderControl = entity.brain.getMemorySafely(CobblemonMemories.WANDER_CONTROL).orElse(null)
            val allowLand = wanderControl?.allowLand
                ?: runtime.resolveBoolean("(q.entity.movement.can_walk && q.entity.movement.avoids_land) || q.entity.movement.can_fly".asExpression())
            val allowAir = wanderControl?.allowAir
                ?: runtime.resolveBoolean("q.entity.movement.can_fly && !q.entity.movement.can_walk".asExpression())

            val types = mutableSetOf<WanderType>()
            if (!(allowLand || allowAir)) {
                types.add(WanderType.WATER)
            }

            if (types.isEmpty()) {
                return ObjectiveStatus.INACTIVE
            }
            var walkTarget: CobblemonWalkTarget? = null

            val targetVec3 = BehaviorUtils.getRandomSwimmablePos(entity, 10, 7)

            if (targetVec3 != null) {
                walkTarget = CobblemonWalkTarget(
                    BlockPos.containing(targetVec3.x, targetVec3.y, targetVec3.z),
                    speedMultiplier,
                    0,
                    nodeTypeFilter = { nodeType ->
                        true
                    }
                )
            }

            if (walkTarget == null) {
                if (failCount >= 5) {
                    // No out of water target could be found.
                    // Need to choose a direction and move as far as possible, hoping we randomly find water
                    // Totally possible that a shoreline is *just* outside the entity's wander range and
                    // we choose a direction that's opposite of the shoreline
                    // To counteract this, the pokemon moves in a (very roughly) spiral pattern outward from the origin
                    var wanderPosition: BlockPos? = null
                    if (wanderDirection == null) {
                        val wanderOffset = RandomPos.generateRandomDirection(entity.level().random, maxDistance / 2, 0)
                        wanderDirection = wanderOffset.toVec3d().normalize()
                        isWanderTurnDirectionClockwise = entity.random.nextInt(2) > 0
                        wanderTurnChance = BASE_TURN_CHANCE
                        wanderPosition = entity.blockPosition().offset(wanderOffset.x, wanderOffset.y, wanderOffset.z)
                    } else {

                        if (entity.level().random.nextFloat() < wanderTurnChance) {
                            // Turn 30 degrees
                            wanderDirection =
                                wanderDirection!!.yRot(Math.PI.toFloat() / 3.0f * if (isWanderTurnDirectionClockwise) -1f else 1f)
                            wanderTurnChance *= 0.7
                        }
                        val wanderVec = entity.position().add(wanderDirection!!.scale(maxDistance.toDouble()))
                        wanderPosition = BlockPos.containing(wanderVec)

                    }
                    val wanderTarget = generateWaterSafePosToward(entity, maxDistance, wanderPosition)

                    if (wanderTarget != null) {
                        walkTarget = CobblemonWalkTarget(
                            wanderPosition,
                            speedMultiplier,
                            0,
                            nodeTypeFilter = { nodeType ->
                                true
                            }
                        )
                    } else {
                        return ObjectiveStatus.ACTIVE
                    }
                } else {
                    failCount++
                }

            }
            if (walkTarget != null) {
                failCount = 0
                val movementTracker = RegularMovementTracker.attempt(entity, walkTarget)
                    ?: return ObjectiveStatus.ACTIVE
                brain.distract(comfortDistraction)
                movementTask = brain.fixate(
                    fixation = MoveIntoWaterFixation(
                        movementTracker = movementTracker
                    )
                )
            }
        }
        return ObjectiveStatus.ACTIVE
    }

    fun generateWaterSafePosToward(
        mob: PathfinderMob,
        range: Int,
        targetPos: BlockPos
    ): BlockPos? {

        for (i in 0..4) {
            val candidate: BlockPos? = RandomPos.generateRandomPosTowardDirection(
                mob,
                range,
                mob.level().random,
                targetPos
            )

            if (candidate == null) continue

            val pathType = mob.navigation.nodeEvaluator.getPathType(mob, candidate)
            // Don't actually care if it can be reached, only if it's not hazardous
            if (pathType == PathType.WALKABLE || mob.getPathfindingMalus(pathType) <= 0)
                return candidate

        }
        return null
    }

    companion object {
        val BASE_TURN_CHANCE = 0.8
    }

    class MoveIntoWaterFixation(
        override val movementTracker: MovementTracker,
    ) : EntityFixation, MovementTrackerFixation {
        override fun getDescription(entity: LivingEntity) = "Moving into water"
        override fun canDistract(distraction: Distraction, entity: LivingEntity): Boolean {
            return distraction.isDamage || distraction.isForce || movementTracker.lastStatus == MovementStatus.COMPLETED
        }

        override fun onDistract(distraction: Distraction, entity: LivingEntity) {
            movementTracker.stop()
        }

        override fun tick(entity: LivingEntity, brain: BiggerBrain): Boolean {
            val movementStatus = tickMovementFixation()
            if (movementStatus == MovementStatus.COMPLETED) return false
            // We're done, yay!
            if (entity.isInWater) {
                return false
            }
            return movementStatus != MovementStatus.FAILED
        }
    }

    class Config : ObjectiveConfig {
        val ticksBetweenAttempts: ExpressionOrEntityVariable = Either.left("60".asExpression())
        val maxDistance: ExpressionOrEntityVariable = Either.left("10.0".asExpression())
        val speedMultiplier: ExpressionOrEntityVariable = Either.left("0.4".asExpression())

        override fun getVariables(
            entity: LivingEntity,
            behaviourConfigurationContext: BehaviourConfigurationContext
        ) = listOf(
            ticksBetweenAttempts,
            maxDistance,
            speedMultiplier
        ).asVariables()

        override fun create(
            entity: LivingEntity,
            behaviourConfigurationContext: BehaviourConfigurationContext
        ): Objective {
            val ticksBetweenAttempts = ticksBetweenAttempts.resolveInt(behaviourConfigurationContext.runtime)
            return MoveIntoWater(
                ticksBetweenAttempts = ticksBetweenAttempts,
                maxDistance = maxDistance.asSimplifiedExpression(entity),
                speedMultiplier = speedMultiplier.asSimplifiedExpression(entity)
            )
        }
    }
}