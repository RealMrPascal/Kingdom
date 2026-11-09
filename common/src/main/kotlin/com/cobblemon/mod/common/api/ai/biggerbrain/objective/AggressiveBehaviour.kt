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
import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.ai.BehaviourConfigurationContext
import com.cobblemon.mod.common.api.ai.asSimplifiedExpression
import com.cobblemon.mod.common.api.ai.biggerbrain.BiggerBrain
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.Distraction
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.DistractionType
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.AttackFixation
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.EntityFixation
import com.cobblemon.mod.common.api.ai.config.objective.ObjectiveConfig
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.util.asExpression
import com.cobblemon.mod.common.util.resolveInt
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.memory.MemoryModuleType

class AggressiveBehaviour(
    speedMultiplier: Expression = "0.5".asExpression(), // How do we transfer speed to the attack behaviour? Do we want to?
    engageRange: Expression = "15.0".asExpression(),
    disengageRange: Expression = "20.0".asExpression(),
    condition: Expression = "true".asExpression(), // Self/environment condition check
    targetCondition: Expression = "true".asExpression(), // target condition (will be checked on entity interaction)
    description: Expression = "'Aggressive Behaviour'".asExpression(),
    val maxAttackDuration: Expression = "300".asExpression(),
) : EntityResponseObjective(
    speedMultiplier = speedMultiplier, // How do we transfer speed to the attack behaviour? Do we want to?
    engageRange = engageRange,
    disengageRange = disengageRange,
    condition = condition, // Self/environment condition check
    targetCondition = targetCondition, // target condition (will be checked on entity interaction)
    description = description,
) {

    private var remainingCooldownTicks = 0
    private var attackFixation : EntityFixation? = null


    override fun perform(
        entity: LivingEntity,
        brain: BiggerBrain,
        activeObjectiveTags: MutableSet<String>
    ): ObjectiveStatus {
        if (entity !is PokemonEntity || !entity.isAlive) return ObjectiveStatus.INVALID
        if (brain.getMemory(MemoryModuleType.AVOID_TARGET) != null) {
            return ObjectiveStatus.BLOCKED
        }
        val attackTarget = brain.getMemory(MemoryModuleType.ATTACK_TARGET)
        if (trackedEntity != null) {
            // has active target
            if (attackTarget != null && trackedEntity?.uuid == attackTarget.uuid) {
                // Check if we continue
                if (shouldContinue(entity, brain)) {
                    return ObjectiveStatus.ACTIVE
                } else {
                    brain.distract(Distraction.FORCE)
                    attackFixation = null
                    brain.eraseMemory(MemoryModuleType.ATTACK_TARGET)
                    brain.eraseMemory(CobblemonMemories.ATTACK_TARGET_DATA)
                    return ObjectiveStatus.INACTIVE
                }
            } else {
                // Something has overridden us and independently set the attack target
                trackedEntity = null
                attackFixation = null
                return ObjectiveStatus.BLOCKED
            }
        } else {
            // No active target
            if (remainingCooldownTicks > 0) {
                remainingCooldownTicks--
                return ObjectiveStatus.INACTIVE
            } else {
                remainingCooldownTicks = 20
            }
            val targetEntity = scanForValidTargets(entity, brain)
            if (targetEntity != null && brain.distract(Distraction.FORCE)) {
                val attackDuration = molang.resolveInt(maxAttackDuration)
                trackedEntity = targetEntity
                brain.setMemory(MemoryModuleType.ATTACK_TARGET, targetEntity, attackDuration.toLong())
                attackFixation = brain.fixate(
                    AttackFixation(
                        targetEntity = trackedEntity!!,
                        speedMultiplier = speedMultiplier,
                        distractionTypes =  setOf(DistractionType.FORCE),
                        availableMoves = getRealTimeMoves(entity)
                    )
                )
            }
        }
        return if (trackedEntity != null) ObjectiveStatus.ACTIVE else ObjectiveStatus.INACTIVE
    }

    override fun onRegister(entity: LivingEntity, brain: BiggerBrain) {
        brain.subscribe(
            priority = Priority.LOW,
            memory = CobblemonMemories.ATTACK_TARGET_DATA
        ) { attackData, labels ->
            val targetEntity = brain.getMemory(MemoryModuleType.ATTACK_TARGET) ?: return@subscribe true
            if (trackedEntity?.uuid == targetEntity.uuid) {
                // We smacked them, refresh our attack timer
                val attackDuration = molang.resolveInt(maxAttackDuration)
                brain.setMemory(MemoryModuleType.ATTACK_TARGET, targetEntity, attackDuration.toLong())
            }
            return@subscribe true
        }
    }

    class Config : ObjectiveConfig {
        val speedMultiplier = createVariable("0.5")
        val engageRange = createVariable("15.0")
        val disengageRange = createVariable("20.0")
        val condition = createVariable("true")
        val targetCondition = createVariable("false")
        val maxAttackDuration = createVariable("300")
        val description = createVariable("'Aggressive Behaviour'")
        override fun getVariables(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ) = variables(
            condition,
            targetCondition,
            speedMultiplier,
            engageRange,
            disengageRange,
            maxAttackDuration,
            description
        )

        override fun create(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ): Objective {
            return AggressiveBehaviour(
                condition = condition.asSimplifiedExpression(entity),
                targetCondition = targetCondition.asSimplifiedExpression(entity),
                speedMultiplier = speedMultiplier.asSimplifiedExpression(entity),
                engageRange = engageRange.asSimplifiedExpression(entity),
                disengageRange = disengageRange.asSimplifiedExpression(entity),
                maxAttackDuration = maxAttackDuration.asSimplifiedExpression(entity),
                description = description.asSimplifiedExpression(entity)
            )
        }
    }
}
