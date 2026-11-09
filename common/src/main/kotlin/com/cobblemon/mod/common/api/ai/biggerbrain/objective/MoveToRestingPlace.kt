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
import com.cobblemon.mod.common.api.ai.BehaviourConfigurationContext
import com.cobblemon.mod.common.api.ai.asSimplifiedExpression
import com.cobblemon.mod.common.api.ai.biggerbrain.BiggerBrain
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.comfortDistraction
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.EntityFixation
import com.cobblemon.mod.common.api.ai.config.objective.ObjectiveConfig
import com.cobblemon.mod.common.api.ai.movement.MovementIntent
import com.cobblemon.mod.common.api.ai.movement.TraversalPolicy
import com.cobblemon.mod.common.api.ai.resolveInt
import com.cobblemon.mod.common.api.pokemon.status.Statuses
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.util.asExpression
import com.cobblemon.mod.common.util.getBlockPositions
import com.cobblemon.mod.common.util.random
import com.cobblemon.mod.common.util.resolveBoolean
import com.cobblemon.mod.common.util.resolveDouble
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.phys.AABB


/**
 * Looks for a resting place if the Pokemon is drowsy, and if available paths to it.
 *
 * @author JazzMcNade
 * @since February 3rd, 2026
 */
class MoveToRestingPlace(
    val ticksBetweenAttempts: Int = 80,
    val horizontalSearchDistance: Expression = "14.0".asExpression(),
    val verticalSearchDistance: Expression = "6.0".asExpression(),
    val onlyFromStatus: Expression = "false".asExpression(),
    val speedMultiplier: Expression = "0.4".asExpression()
) : Objective {
    var movementTask: EntityFixation? = null
    var remainingCooldownTicks = ticksBetweenAttempts
    override fun getDescription(entity: LivingEntity) = "Moving to a resting place"
    override fun perform(
        entity: LivingEntity,
        brain: BiggerBrain,
        activeObjectiveTags: MutableSet<String>
    ): ObjectiveStatus {
        brain.checkObjectivePrerequisites<PokemonEntity>(
            fixation = movementTask,
            cooldownTicks = remainingCooldownTicks--,
            ifIneligible = { remainingCooldownTicks = ticksBetweenAttempts }
        )?.let { return it }

        entity as PokemonEntity

        brain.getMemory(CobblemonMemories.POKEMON_DROWSY)
            ?: return ObjectiveStatus.INACTIVE

        val hasSleepStatus = entity.pokemon.status?.status === Statuses.SLEEP
        if (hasSleepStatus) return ObjectiveStatus.INACTIVE // Already sleeping

        if (entity.behaviour.resting.canSleep) {
            if (molang.resolveBoolean(onlyFromStatus)) {
                return ObjectiveStatus.BLOCKED
            }

            if (remainingCooldownTicks > 0 || entity.canSleepAt(entity.blockPosition().below())) {
                // Can sleep where we're at, no need to go anywhere
                return ObjectiveStatus.INACTIVE
            }

            val hSearchDistance = molang.resolveDouble(horizontalSearchDistance)
            val vSearchDistance = molang.resolveDouble(verticalSearchDistance)

            val (movementTask, status) = brain.tryMovementFixation(
                blockPos = {
                    val positionList = entity.level()
                        .getBlockPositions(AABB.ofSize(entity.position(), hSearchDistance, vSearchDistance, hSearchDistance))
                        .filter(entity::canSleepAt)
                    if (positionList.isEmpty()) null else positionList.random(1).firstOrNull()
                },
                speedMultiplier = speedMultiplier,
                closeEnoughDistance = 0,
                traversalPolicy = { TraversalPolicy.forIntent(entity, MovementIntent.IDLE) },
                description = "Moving to a resting place",
                distraction = comfortDistraction
            )

            this.movementTask = movementTask
            return status
        }
        return ObjectiveStatus.INACTIVE
    }

    class Config : ObjectiveConfig {
        val ticksBetweenAttempts = createVariable("60")
        val horizontalSearchDistance = createVariable("10.0")
        val verticalSearchDistance = createVariable("10.0")
        val speedMultiplier = createVariable("0.4")
        val onlyFromStatus = createVariable("false")

        override fun getVariables(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ) = variables(
            ticksBetweenAttempts,
            horizontalSearchDistance,
            verticalSearchDistance,
            speedMultiplier,
            onlyFromStatus
        )

        override fun create(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ): Objective {
            val ticksBetweenAttempts = ticksBetweenAttempts.resolveInt(ctx.runtime)
            return MoveToRestingPlace(
                ticksBetweenAttempts = ticksBetweenAttempts,
                horizontalSearchDistance = horizontalSearchDistance.asSimplifiedExpression(entity),
                verticalSearchDistance = verticalSearchDistance.asSimplifiedExpression(entity),
                speedMultiplier = speedMultiplier.asSimplifiedExpression(entity),
                onlyFromStatus = onlyFromStatus.asSimplifiedExpression(entity)
            )
        }
    }
}