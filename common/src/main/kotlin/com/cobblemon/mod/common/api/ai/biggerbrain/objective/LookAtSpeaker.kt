/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.ai.biggerbrain.objective

import com.cobblemon.mod.common.CobblemonMemories
import com.cobblemon.mod.common.api.ai.BehaviourConfigurationContext
import com.cobblemon.mod.common.api.ai.asExpression
import com.cobblemon.mod.common.api.ai.biggerbrain.BiggerBrain
import com.cobblemon.mod.common.api.ai.biggerbrain.LookingTracker
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.Distraction
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.DistractionType
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.EntityFixation
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.LookAndLockFixation
import com.cobblemon.mod.common.api.ai.config.objective.ObjectiveConfig
import com.cobblemon.mod.common.util.resolveFloat
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.PathfinderMob

/**
 * The NPC will look at the player/s that are chatting to them in a Dialogue.
 *
 * @author Hiroku
 * @since December 6th, 2026
 */
class LookAtSpeaker(
    val closeEnough: Float,
) : Objective {
    companion object {
        val distraction = Distraction(DistractionType.IDLE_BOREDOM)
    }

    var fixation: EntityFixation? = null

    override fun getDescription(entity: LivingEntity) = "Look at speaker"

    override fun perform(
        entity: LivingEntity,
        brain: BiggerBrain,
        activeObjectiveTags: MutableSet<String>
    ): ObjectiveStatus {
        if (brain.isFixation(fixation)) {
            return ObjectiveStatus.FIXATED
        } else if (entity !is PathfinderMob) {
            return ObjectiveStatus.INVALID
        }

        val possibleLookTargets = getChattingPlayers(entity, brain)

        val lookEntity = possibleLookTargets.randomOrNull() ?: return ObjectiveStatus.INACTIVE

        if (brain.distract(distraction)) {
            fixation = brain.fixate(
                LookAndLockFixation(
                    lookingTracker = LookingTracker.forTargetEntity(entity, lookEntity, trackEyeHeight = true),
                    distractionTypes = DistractionType.above(DistractionType.IDLE_BOREDOM),
                    condition = { lookEntity in getChattingPlayers(entity, brain) },
                    description = "Look at chatting player"
                )
            )
            return ObjectiveStatus.FIXATED
        }

        return ObjectiveStatus.INACTIVE
    }

    private fun getChattingPlayers(entity: LivingEntity, brain: BiggerBrain): List<ServerPlayer> {
        val dialogues = brain.getMemory(CobblemonMemories.DIALOGUES) ?: return emptyList()
        return dialogues.map { it.playerEntity }.filter { it.distanceTo(entity) <= closeEnough }
    }

    class Config : ObjectiveConfig {
        val closeEnough = createVariable("6")
        override fun getVariables(entity: LivingEntity, ctx: BehaviourConfigurationContext) = variables(closeEnough)
        override fun create(entity: LivingEntity, ctx: BehaviourConfigurationContext) = LookAtSpeaker(
            closeEnough = ctx.runtime.resolveFloat(closeEnough.asExpression())
        )
    }
}