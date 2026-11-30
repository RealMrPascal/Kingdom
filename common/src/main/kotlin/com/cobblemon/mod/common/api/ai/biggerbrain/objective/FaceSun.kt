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
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.EntityFixation
import com.cobblemon.mod.common.api.ai.biggerbrain.LookingTracker
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.Distraction
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.LookingTrackerFixation
import com.cobblemon.mod.common.api.ai.config.objective.ObjectiveConfig
import com.cobblemon.mod.common.api.ai.resolveInt
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.PathfinderMob
import net.minecraft.world.entity.ai.behavior.BlockPosTracker
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.MemoryStatus
import net.minecraft.world.phys.Vec3
import kotlin.math.cos
import kotlin.math.sin

/**
 * Randomly faces the sun. Very easily distracted once doing so.
 */
class FaceSun(
    val minDuration: Int = 20,
    val maxDuration: Int = 200
) : Objective {
    var fixation: EntityFixation? = null

    override fun getDescription(entity: LivingEntity) = "Face sun"
    override fun perform(
        entity: LivingEntity,
        brain: BiggerBrain,
        activeObjectiveTags: MutableSet<String>
    ): ObjectiveStatus {
        if (brain.isFixation(fixation)) {
            return ObjectiveStatus.FIXATED
        } else if (brain.fixation != null) {
            fixation = null
            return ObjectiveStatus.BLOCKED
        } else if (!entity.brain.checkMemory(MemoryModuleType.LOOK_TARGET, MemoryStatus.REGISTERED)
            || !entity.brain.checkMemory(MemoryModuleType.WALK_TARGET, MemoryStatus.VALUE_ABSENT)
        ) {
            return ObjectiveStatus.BLOCKED
        }

        val level = entity.level()
        if (!level.dimensionType().hasSkyLight()) return ObjectiveStatus.INACTIVE

        val angle = level.getTimeOfDay(1.0f) * 2.0 * Math.PI
        val direction = Vec3(-sin(angle), cos(angle), 0.0)

        if (direction.y <= 0.0) return ObjectiveStatus.INACTIVE

        val target = entity.eyePosition.add(direction.scale(64.0))

        brain.setMemory(MemoryModuleType.LOOK_TARGET, BlockPosTracker(target))

        fixation = brain.fixate(
            IdleLookFixation(
                this,
                target,
                (minDuration..maxDuration).random()
            )
        )
        return ObjectiveStatus.FIXATED
    }

    class IdleLookFixation(
        val objective: FaceSun,
        val targetPosition: Vec3,
        var remainingTicks: Int
    ) : EntityFixation, LookingTrackerFixation {
        override var lookingTracker: LookingTracker? = null

        override fun getDescription(entity: LivingEntity): String {
            return "Looking at sun ($remainingTicks ticks left)"
        }

        override fun canDistract(distraction: Distraction, entity: LivingEntity): Boolean {
            return true
        }

        override fun tick(entity: LivingEntity, brain: BiggerBrain): Boolean {
            if (entity !is PathfinderMob) {
                return false
            }
            if (lookingTracker == null) {
                lookingTracker = LookingTracker(entity, BlockPosTracker(targetPosition))
            }
            val lookingTracker = lookingTracker!!
            remainingTicks--
            lookingTracker.tick()
            return remainingTicks > 0
        }
    }

    class Config : ObjectiveConfig {
        val minDuration = createVariable("20")
        val maxDuration = createVariable("80")

        override fun getVariables(entity: LivingEntity, ctx: BehaviourConfigurationContext) = variables(minDuration, maxDuration)

        override fun create(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ): Objective {
            val minDuration = minDuration.resolveInt(ctx.runtime)
            val maxDuration = maxDuration.resolveInt(ctx.runtime)
            return FaceSun(
                minDuration = minDuration,
                maxDuration = maxDuration
            )
        }
    }
}