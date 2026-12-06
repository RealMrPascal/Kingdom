/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.ai.biggerbrain.objective

import com.cobblemon.mod.common.api.ai.BehaviourConfigurationContext
import com.cobblemon.mod.common.api.ai.biggerbrain.BiggerBrain
import com.cobblemon.mod.common.api.ai.biggerbrain.LookingTracker
import com.cobblemon.mod.common.api.ai.biggerbrain.MovementStatus
import com.cobblemon.mod.common.api.ai.biggerbrain.RegularMovementTracker
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.Distraction
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.DistractionType
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.EntityFixation
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.LookingTrackerFixation
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.MovementTrackerFixation
import com.cobblemon.mod.common.api.ai.config.objective.ObjectiveConfig
import com.cobblemon.mod.common.api.ai.resolveDouble
import com.cobblemon.mod.common.api.ai.resolveFloat
import com.cobblemon.mod.common.api.ai.resolveInt
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.PathfinderMob
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.AABB

class RandomFollowPlayer(
    val rangeMin: Double,
    val rangeMax: Double,
    val timeMin: Int,
    val timeMax: Int,
    val speedMultiplier: Float
) : Objective {
    var cooldown: Int = 600

    override fun getDescription(entity: LivingEntity) = "Randomly follow player ($cooldown)"

    override fun perform(
        entity: LivingEntity,
        brain: BiggerBrain,
        activeObjectiveTags: MutableSet<String>
    ): ObjectiveStatus {
        if (cooldown > 0) {
            cooldown--
            return ObjectiveStatus.INACTIVE
        }
        val target = entity.level().getEntities(null, AABB(entity.blockPosition()).inflate(rangeMax))  {
            it is Player && !it.isSpectator && !it.hasEffect(MobEffects.INVISIBILITY) && entity.distanceTo(it) > rangeMin
        }.also { entities -> entities.sortBy { it.distanceTo(entity) } }.firstOrNull() as? Player ?: return ObjectiveStatus.INACTIVE

        if (brain.fixation is FollowPlayerFixation) return ObjectiveStatus.ACTIVE

        entity as PathfinderMob

        val walkTarget = WalkTarget(target.position(), speedMultiplier, FollowPlayerFixation.FOLLOW_DISTANCE)
        val movementTracker = RegularMovementTracker.attempt(entity, walkTarget)
            ?: return ObjectiveStatus.INACTIVE
        val lookingTracker = LookingTracker.forTargetEntity(entity, target)
        brain.fixate(FollowPlayerFixation(
            target,
            movementTracker,
            lookingTracker,
            IntRange(timeMin, timeMax).random(),
            speedMultiplier
        ))
        cooldown = 600
        return ObjectiveStatus.FIXATED
    }

    class FollowPlayerFixation(
        val target: Player,
        override var movementTracker: RegularMovementTracker?,
        override val lookingTracker: LookingTracker,
        val time: Int,
        val speedMultiplier: Float
    ) : EntityFixation, MovementTrackerFixation, LookingTrackerFixation {
        companion object {
            const val FOLLOW_DISTANCE = 3
            private const val RETRY_DELAY_TICKS = 20
        }

        var timeRemaining = time
        private var retryTicks = 0

        override fun canDistract(
            distraction: Distraction,
            entity: LivingEntity
        ) = distraction.hasAnyOf(DistractionType.FORCE, DistractionType.DAMAGE, DistractionType.COMFORT)

        override fun onDistract(distraction: Distraction, entity: LivingEntity) {
            movementTracker?.stop()
        }

        private fun newWalkTarget() = WalkTarget(target.position(), speedMultiplier, FOLLOW_DISTANCE)

        private fun newMovementTracker(entity: LivingEntity): RegularMovementTracker? {
            return RegularMovementTracker.attempt(entity as PathfinderMob, newWalkTarget())
        }

        private fun isWithinFollowDistance(entity: LivingEntity): Boolean {
            return target.blockPosition().distManhattan(entity.blockPosition()) <= FOLLOW_DISTANCE
        }

        override fun tick(
            entity: LivingEntity,
            brain: BiggerBrain
        ): Boolean {
            if (timeRemaining > 0) {
                timeRemaining--
            } else {
                movementTracker?.stop()
                return false
            }

            if (retryTicks > 0) retryTicks--

            // Once a second
            if (timeRemaining % 20 == 0) {
                movementTracker?.walkTarget = newWalkTarget()
            }

            lookingTracker.tick()

            movementTracker?.let { tracker ->
                if (tracker.tick() != MovementStatus.PENDING) {
                    tracker.stop()
                    movementTracker = null
                    if (tracker.lastStatus == MovementStatus.FAILED) { retryTicks = RETRY_DELAY_TICKS }
                }
            } ?: run {
                if (!isWithinFollowDistance(entity) && retryTicks == 0) {
                    movementTracker = newMovementTracker(entity)
                    if (movementTracker == null) {
                        retryTicks = RETRY_DELAY_TICKS
                    }
                }
            }

            return true
        }

        override fun getDescription(entity: LivingEntity) = "Following ${target.displayName?.string} (${timeRemaining} ticks left)"

    }

    class Config : ObjectiveConfig {
        val rangeMin = createVariable("5.0")
        val rangeMax = createVariable("16.0")
        val timeMin = createVariable("300")
        val timeMax = createVariable("600")
        val speedMultiplier = createVariable("0.5")

        override fun getVariables(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ) = variables(rangeMin, rangeMax, timeMin, timeMax, speedMultiplier)

        override fun create(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ) = RandomFollowPlayer(
            rangeMin = rangeMin.resolveDouble(ctx.runtime),
            rangeMax = rangeMax.resolveDouble(ctx.runtime),
            timeMin = timeMin.resolveInt(ctx.runtime),
            timeMax = timeMax.resolveInt(ctx.runtime),
            speedMultiplier = speedMultiplier.resolveFloat(ctx.runtime)
        )
    }
}