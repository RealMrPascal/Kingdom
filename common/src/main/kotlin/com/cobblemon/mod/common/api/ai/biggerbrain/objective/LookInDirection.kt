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
import com.cobblemon.mod.common.api.ai.asExpression
import com.cobblemon.mod.common.api.ai.biggerbrain.BiggerBrain
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.LookingTrackerFixation
import com.cobblemon.mod.common.api.ai.booleanVariable
import com.cobblemon.mod.common.api.ai.config.objective.ObjectiveConfig
import com.cobblemon.mod.common.api.ai.config.task.SharedEntityVariables.LOOKING_CATEGORY
import com.cobblemon.mod.common.api.ai.numberVariable
import com.cobblemon.mod.common.util.resolveBoolean
import com.cobblemon.mod.common.util.resolveFloat
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.PathfinderMob
import kotlin.math.cos
import kotlin.math.sin

/**
 * Makes the entity just look in a particular yaw and pitch
 *
 * @author Hiroku
 * @since December 6th, 2026
 */
class LookInDirection(
    val shouldLock: Expression,
    val yaw: Expression,
    val pitch: Expression,
) : Objective {
    override fun getDescription(entity: LivingEntity) = "Look in a specific direction"

    override fun perform(
        entity: LivingEntity,
        brain: BiggerBrain,
        activeObjectiveTags: MutableSet<String>
    ): ObjectiveStatus {
        val fixation = brain.fixation
        if (fixation is LookingTrackerFixation) {
            return ObjectiveStatus.BLOCKED
        } else if (!molang.resolveBoolean(shouldLock)) {
            return ObjectiveStatus.INACTIVE
        } else if (entity !is PathfinderMob) {
            return ObjectiveStatus.INVALID
        }

        val yaw = (molang.resolveFloat(this.yaw) + 90) * Math.PI / 180.0
        val pitch = molang.resolveFloat(this.pitch) * Math.PI / 180.0 * -1

        val xDisp = cos(yaw)
        val yDisp = sin(pitch)
        val zDisp = sin(yaw)

        entity.lookControl.setLookAt(entity.x + xDisp, entity.y + entity.eyeHeight + yDisp, entity.z + zDisp)
        return ObjectiveStatus.ACTIVE
    }

    class Config : ObjectiveConfig {
        var condition = booleanVariable(LOOKING_CATEGORY, "locked_rotation", true).asExpressible()
        var yaw = numberVariable(LOOKING_CATEGORY, "locked_yaw", 0F).asExpressible()
        var pitch = numberVariable(LOOKING_CATEGORY, "locked_pitch", 0F).asExpressible()

        override fun getVariables(entity: LivingEntity, ctx: BehaviourConfigurationContext) = variables(condition, yaw, pitch)
        override fun create(entity: LivingEntity, ctx: BehaviourConfigurationContext): Objective {
            return LookInDirection(
                shouldLock = condition.asExpression(),
                yaw = yaw.asExpression(),
                pitch = pitch.asExpression(),
            )
        }
    }
}