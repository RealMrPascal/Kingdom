/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.ai.biggerbrain.objective

import com.bedrockk.molang.Expression
import com.cobblemon.mod.common.CobblemonBlockEntities
import com.cobblemon.mod.common.api.ai.BehaviourConfigurationContext
import com.cobblemon.mod.common.api.ai.ExpressionOrEntityVariable
import com.cobblemon.mod.common.api.ai.asExpression
import com.cobblemon.mod.common.api.ai.biggerbrain.BiggerBrain
import com.cobblemon.mod.common.api.ai.biggerbrain.LookingTracker
import com.cobblemon.mod.common.api.ai.biggerbrain.MovementStatus
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.Distraction
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.DistractionType
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.EntityFixation
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.LookingTrackerFixation
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.MovementTrackerFixation
import com.cobblemon.mod.common.api.ai.booleanVariable
import com.cobblemon.mod.common.api.ai.config.objective.ObjectiveConfig
import com.cobblemon.mod.common.api.ai.config.task.GoToHealingMachineTaskConfig.Companion.SELF_HEALING
import com.cobblemon.mod.common.api.ai.config.task.GoToHealingMachineTaskConfig.Companion.USE_HEALING_MACHINES
import com.cobblemon.mod.common.api.ai.config.task.SharedEntityVariables
import com.cobblemon.mod.common.api.ai.movement.MovementIntent
import com.cobblemon.mod.common.api.ai.movement.TraversalPolicy
import com.cobblemon.mod.common.api.ai.numberVariable
import com.cobblemon.mod.common.api.ai.resolveInt
import com.cobblemon.mod.common.block.entity.HealingMachineBlockEntity
import com.cobblemon.mod.common.entity.npc.NPCEntity
import com.cobblemon.mod.common.util.asExpression
import com.cobblemon.mod.common.util.getNearbyBlockEntities
import com.cobblemon.mod.common.util.mainThreadRuntime
import com.cobblemon.mod.common.util.resolveBoolean
import com.cobblemon.mod.common.util.resolveDouble
import com.cobblemon.mod.common.util.resolveFloat
import com.mojang.datafixers.util.Either
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.phys.AABB

class HealUsingHealingMachine(
    val healerUseRange: Expression,
    val cooldownTicks: Int,
    val horizontalSearchRange: Expression,
    val verticalSearchRange: Expression,
    val walkSpeed: Expression,
) : Objective {
    companion object {
        val distraction = Distraction(DistractionType.IDLE_BOREDOM)
    }

    var remainingCooldownTicks = cooldownTicks
    var fixation: EntityFixation? = null

    var blockPos = BlockPos(0, 0, 0)
    var nearestHealer: HealingMachineBlockEntity? = null

    override fun getDescription(entity: LivingEntity) = "Heal using machines"

    override fun perform(
        entity: LivingEntity,
        brain: BiggerBrain,
        activeObjectiveTags: MutableSet<String>
    ): ObjectiveStatus {
        brain.checkObjectivePrerequisites<NPCEntity>(
            cooldownTicks = remainingCooldownTicks--,
            fixation = fixation,
        )?.let { return it }

        remainingCooldownTicks = cooldownTicks


        entity as NPCEntity

        val party = entity.party ?: return ObjectiveStatus.INVALID // It needs a fuckin party bro
        val partyNeedsHealing = party.getHealingRemainderPercent() > 0.0F
        if (!partyNeedsHealing) {
            return ObjectiveStatus.INACTIVE
        }

        if (brain.hasMemoryValue(MemoryModuleType.HURT_BY)) {
            brain.sendDebugMessage("I won't try healing when I'm being hurt :(")
            return ObjectiveStatus.INACTIVE
        }

        if (!brain.canDistract(distraction)) {
            return ObjectiveStatus.BLOCKED
        }

        if (nearestHealer == null || nearestHealer !== entity.level().getBlockEntity(blockPos)) {
            // Let's look for a healer :)))
            val horizontalSearchRange = mainThreadRuntime.resolveDouble(horizontalSearchRange)
            val verticalSearchRange = mainThreadRuntime.resolveDouble(verticalSearchRange)

            val npcPos = entity.blockPosition()
            val posAndHealer = entity.level()
                .getNearbyBlockEntities(
                    box = AABB.ofSize(
                        entity.position(),
                        horizontalSearchRange,
                        verticalSearchRange,
                        horizontalSearchRange
                    ),
                    blockEntityType = CobblemonBlockEntities.HEALING_MACHINE
                )
                    .filterNot {
                        brain.sendDebugMessage("Healer at ${it.first} was in use or not charged enough.")
                        it.second.isInUse || !it.second.canHeal(party)
                    }
                    .minByOrNull { it.first.distSqr(npcPos) }
            if (posAndHealer != null) {
                blockPos = posAndHealer.first
                nearestHealer = posAndHealer.second
            } else {
                return ObjectiveStatus.ACTIVE // Just for a moment to kinda indicate we searched
            }
        }

        val useRange = molang.resolveFloat(healerUseRange)

        val (fixation, status) = brain.tryMovementFixation(
            blockPos = { blockPos },
            closeEnoughDistance = 1,
            distraction = distraction,
            speedMultiplier = walkSpeed,
            description = "Moving towards healer",
            distractionTypes = DistractionType.atOrAbove(DistractionType.COMFORT),
            lookAtWalkTarget = true,
            traversalPolicy = { TraversalPolicy.forIntent(entity, MovementIntent.IDLE) },
            onMovementStopped = { _, _, status ->
                val party = entity.party ?: return@tryMovementFixation
                if (status == MovementStatus.COMPLETED && isHealerStillThere(entity, useRange)) {
                    nearestHealer!!.activate(entity.uuid, party)
                    entity.playAnimation("punch_right")
                    fixation = brain.fixate(
                        UsingHealingMachine(
                            entity = entity,
                            objective = this@HealUsingHealingMachine,
                            useRange = useRange,
                        )
                    )
                }
            }
        )

        this.fixation = fixation
        return status
    }

    fun isHealerStillThere(entity: NPCEntity, useRange: Float) = entity.level().getBlockEntity(blockPos) === nearestHealer
            && blockPos.distToCenterSqr(entity.position()) <= useRange * useRange
            && entity.party?.let { nearestHealer!!.canHeal(it) } == true

    class UsingHealingMachine(
        val entity: NPCEntity,
        val objective: HealUsingHealingMachine,
        val useRange: Float,
    ) : LookingTrackerFixation, MovementTrackerFixation, EntityFixation {
        override val lookingTracker = LookingTracker.forBlockPos(entity, objective.blockPos)
        override val movementTracker = null
        override fun canDistract(distraction: Distraction, entity: LivingEntity) = distraction.isForce || distraction.isDamage
        override fun getDescription(entity: LivingEntity) = "Healing using machine"

        var healingTicks = 40

        override fun tick(entity: LivingEntity, brain: BiggerBrain): Boolean {
            lookingTracker.tick()
            return objective.isHealerStillThere(this.entity, useRange) && healingTicks-- > 0
        }
    }

    class Config : ObjectiveConfig {
        val condition = booleanVariable(SELF_HEALING, USE_HEALING_MACHINES, true).asExpressible()
        val healerUseRange = createVariable("1.5")
        val cooldownTicks = createVariable("10")
        val horizontalSearchRange: ExpressionOrEntityVariable = Either.left("10".asExpression())
        val verticalSearchRange: ExpressionOrEntityVariable = Either.left("5".asExpression())
        val walkSpeed = numberVariable(SharedEntityVariables.MOVEMENT_CATEGORY, SharedEntityVariables.WALK_SPEED, 0.35).asExpressible()

        override fun getVariables(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ) = variables(condition, healerUseRange, cooldownTicks, horizontalSearchRange, verticalSearchRange, walkSpeed)

        override fun create(entity: LivingEntity, ctx: BehaviourConfigurationContext): Objective? {
            if (!ctx.runtime.resolveBoolean(condition.asExpression())) return null
            return HealUsingHealingMachine(
                healerUseRange = healerUseRange.asExpression(),
                horizontalSearchRange = horizontalSearchRange.asExpression(),
                verticalSearchRange = verticalSearchRange.asExpression(),
                walkSpeed = walkSpeed.asExpression(),
                cooldownTicks = cooldownTicks.resolveInt(ctx.runtime),
            )
        }
    }
}