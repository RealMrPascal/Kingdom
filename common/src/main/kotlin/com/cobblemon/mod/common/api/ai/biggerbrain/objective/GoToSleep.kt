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
import com.cobblemon.mod.common.api.ai.biggerbrain.MovementStatus
import com.cobblemon.mod.common.api.ai.biggerbrain.MovementTracker
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.Distraction
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.EntityFixation
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.MovementTrackerFixation
import com.cobblemon.mod.common.api.ai.config.objective.ObjectiveConfig
import com.cobblemon.mod.common.api.pokemon.status.Statuses
import com.cobblemon.mod.common.api.storage.party.PartyStore
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.pokemon.status.PersistentStatusContainer
import com.cobblemon.mod.common.util.asExpression
import com.cobblemon.mod.common.util.resolveBoolean
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.AABB

/**
 * Sleeps the entity.
 *
 * @author Hiroku
 * @since December 29th, 2025
 */
class GoToSleep(
    val onlyFromStatus: Expression = "false".asExpression(),
) : Objective {
    var fixation: EntityFixation? = null

    override fun getDescription(entity: LivingEntity) = "Sleeping"
    override fun perform(
        entity: LivingEntity,
        brain: BiggerBrain,
        activeObjectiveTags: MutableSet<String>
    ): ObjectiveStatus {
        brain.checkObjectivePrerequisites<PokemonEntity>(fixation = fixation)?.let { return it }

        entity as PokemonEntity

        if (brain.fixation != null) {
            fixation = null
            return ObjectiveStatus.BLOCKED
        }

        // Don't sleep if we're not tired
        brain.getMemory(CobblemonMemories.POKEMON_DROWSY)
            ?: return ObjectiveStatus.INACTIVE

        val hasSleepStatus = entity.pokemon.status?.status === Statuses.SLEEP
        if (entity.behaviour.resting.canSleep && entity.canSleepAt(entity.blockPosition().below()) || hasSleepStatus) {
            if (!hasSleepStatus) {
                if (molang.resolveBoolean(onlyFromStatus)) {
                    return ObjectiveStatus.BLOCKED
                }
                entity.pokemon.status = PersistentStatusContainer(Statuses.SLEEP)
            }
            brain.setMemory(CobblemonMemories.POKEMON_SLEEPING, true)

            // Become fixated
            fixation = brain.fixate(
                SleepFixation(
                    this,
                    null
                )
            )
            return ObjectiveStatus.FIXATED
        }
        return ObjectiveStatus.BLOCKED
    }

    class SleepFixation(
        val objective: GoToSleep,
        override val movementTracker: MovementTracker?,
    ) : EntityFixation, MovementTrackerFixation {

        override fun getDescription(entity: LivingEntity) = "Sleeping"
        override fun tickMovementFixation() = MovementStatus.PENDING
        override fun canDistract(distraction: Distraction, entity: LivingEntity): Boolean {
            if (distraction.isIdleBoredom) {
                return false
            }
            wakeUp(entity)
            return true
        }

        override fun tick(entity: LivingEntity, brain: BiggerBrain): Boolean {
            if (brain.getMemory(CobblemonMemories.POKEMON_DROWSY) != true) {
                wakeUp(entity)
                return false
            }

            entity as PokemonEntity

            // Players nearby will interrupt sleep, unless sneaking or invisible
            val nearbyPlayers = entity.level().getEntitiesOfClass(
                Player::class.java,
                entity.boundingBox.inflate(4.0, 2.0, 4.0)
            )
            val disturbedPlayer = nearbyPlayers.firstOrNull {
                !it.isCrouching && !it.hasEffect(MobEffects.INVISIBILITY) && !it.isSpectator
            }

            if (disturbedPlayer != null) {
                wakeUp(entity)
                entity.lookAt(disturbedPlayer, 30.0f, 30.0f)

                return false
            }

            return true
        }

        fun wakeUp(entity: LivingEntity) {
            if (entity !is PokemonEntity) return
            val hasSleepStatus = entity.pokemon.status?.status == Statuses.SLEEP
            if (hasSleepStatus && entity.pokemon.storeCoordinates.get()?.store is PartyStore) {
                return // You can't wake up if you're in the party with the sleep status.
            }
            if (hasSleepStatus) {
                entity.pokemon.status = null
            }
            entity.brain.eraseMemory(CobblemonMemories.POKEMON_DROWSY)
            entity.brain.eraseMemory(CobblemonMemories.POKEMON_SLEEPING)
        }
    }

    class Config : ObjectiveConfig {
        val onlyFromStatus = createVariable("false")
        override fun getVariables(entity: LivingEntity, ctx: BehaviourConfigurationContext) = variables(onlyFromStatus)
        override fun create(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ) = GoToSleep(onlyFromStatus = onlyFromStatus.asSimplifiedExpression(entity))
    }
}