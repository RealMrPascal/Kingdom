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
import com.cobblemon.mod.common.api.ai.asExpression
import com.cobblemon.mod.common.api.ai.biggerbrain.BiggerBrain
import com.cobblemon.mod.common.api.ai.biggerbrain.MovementStatus
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.Distraction
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.DistractionType
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.EntityFixation
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.MovementTrackerFixation
import com.cobblemon.mod.common.api.ai.config.objective.ObjectiveConfig
import com.cobblemon.mod.common.api.ai.movement.MovementIntent
import com.cobblemon.mod.common.api.ai.movement.TraversalPolicy
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.util.resolveInt
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.level.block.BedBlock

class SleepOnTrainerBed(
    val speedMultiplier: Expression,
    val maxDistanceToPlayer: Expression,
    val cooldownTicks: Expression,
) : Objective {
    companion object {
        val distraction = Distraction(DistractionType.DAMAGE, DistractionType.FORCE)
    }

    var fixation: EntityFixation? = null
    var remainingCooldown: Int = 1

    override fun getDescription(entity: LivingEntity) = "Sleep on trainer's bed"
    override fun perform(
        entity: LivingEntity,
        brain: BiggerBrain,
        activeObjectiveTags: MutableSet<String>
    ): ObjectiveStatus {
        brain.checkObjectivePrerequisites<PokemonEntity>(
            cooldownTicks = remainingCooldown--,
            fixation = fixation
        )?.let { return it }

        val owner = (entity as PokemonEntity).owner ?: return ObjectiveStatus.INACTIVE

        remainingCooldown = molang.resolveInt(cooldownTicks)

        if (!owner.isSleeping || owner.distanceTo(entity) > molang.resolveInt(maxDistanceToPlayer)) {
            return ObjectiveStatus.INACTIVE
        }

        val blockPos = owner.blockPosition()
        val blockState = entity.level().getBlockState(blockPos)

        val bedPos = blockState.getOptionalValue(BedBlock.FACING).orElse(null)
            ?.let { direction -> blockPos.relative(direction.opposite) }
            ?: BlockPos(blockPos)

        val (fixation, status) = brain.tryMovementFixation(
            blockPos = { bedPos },
            speedMultiplier = speedMultiplier,
            closeEnoughDistance = 0,
            traversalPolicy = { TraversalPolicy.forIntent(entity, MovementIntent.IDLE) },
            description = "Go to trainer's bed",
            distraction = distraction,
            onMovementStopped = { _, _, status ->
                if (status == MovementStatus.COMPLETED) {
                    brain.fixate(SleepFixation(this))
                }
            }
        )

        this.fixation = fixation

        return status
    }

    class SleepFixation(
        val objective: SleepOnTrainerBed,
    ) : EntityFixation, MovementTrackerFixation {
        override val movementTracker = null

        override fun getDescription(entity: LivingEntity) = "Sleeping"
        override fun tickMovementFixation() = MovementStatus.PENDING
        override fun canDistract(distraction: Distraction, entity: LivingEntity) = !distraction.isIdleBoredom
        override fun onDistract(distraction: Distraction, entity: LivingEntity) {
            entity.brain.eraseMemory(CobblemonMemories.POKEMON_SLEEPING)
        }

        override fun tick(entity: LivingEntity, brain: BiggerBrain): Boolean {
            entity as PokemonEntity
            val owner = entity.owner
            if (owner == null || !owner.isSleeping) {
                brain.eraseMemory(CobblemonMemories.POKEMON_SLEEPING)
                return false
            } else {
                brain.setMemory(CobblemonMemories.POKEMON_SLEEPING, true)
                return true
            }
        }
    }

    class Config : ObjectiveConfig {
        val speedMultiplier = createVariable("0.4")
        val maxDistanceToPlayer = createVariable("12")
        val cooldownTicks = createVariable("10")

        override fun getVariables(entity: LivingEntity, ctx: BehaviourConfigurationContext) = variables(
            speedMultiplier,
            maxDistanceToPlayer,
            cooldownTicks
        )

        override fun create(entity: LivingEntity, ctx: BehaviourConfigurationContext) = SleepOnTrainerBed(
            speedMultiplier = speedMultiplier.asExpression(),
            maxDistanceToPlayer = maxDistanceToPlayer.asExpression(),
            cooldownTicks = cooldownTicks.asExpression(),
        )
    }
}