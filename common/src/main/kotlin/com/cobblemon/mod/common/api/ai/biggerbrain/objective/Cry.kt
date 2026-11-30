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
import com.cobblemon.mod.common.api.ai.config.objective.ObjectiveConfig
import com.cobblemon.mod.common.api.ai.resolveBoolean
import com.cobblemon.mod.common.api.ai.resolveInt
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.player.Player

/**
 * Behaviour for performing a cry. Can be random, at other entities, or both.
 */
class Cry(
    val cooldownTicks: Int,
    val variation: Int,
    val atEntities: Boolean,
    val atRandom: Boolean
) : Objective {
    var remainingCooldownTicks = 0

    override fun getDescription(entity: LivingEntity) = if (!atEntities && atRandom) {
        "Cry (Random)"
    } else if (atEntities && !atRandom) {
        "Cry (Entities)"
    } else {
        "Cry (Both)"
    }

    private fun doRandomCry(entity: PokemonEntity): ObjectiveStatus {
        entity.cry()
        remainingCooldownTicks = ((cooldownTicks - variation)..(cooldownTicks + variation)).random()
        return ObjectiveStatus.ACTIVE
    }

    private fun doEntityCry(entity: PokemonEntity, brain: BiggerBrain): ObjectiveStatus {
        val nearbyEntities = brain.getMemory(MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES) ?: return ObjectiveStatus.INVALID
        val toleratedLeaderPokemon = entity.pokemon.species.behaviour.herd.toleratedLeaders.mapNotNull { it.pokemon.species }

        val otherEntity = nearbyEntities.findAll {
            (it is Player && !it.isSpectator && !it.hasEffect(MobEffects.INVISIBILITY)) ||
                    (it as? PokemonEntity)?.pokemon?.species == entity.pokemon.species ||
                    toleratedLeaderPokemon.contains((it as? PokemonEntity)?.pokemon?.species.toString())
        }.minByOrNull { it.distanceTo(entity) }

        if (otherEntity == null) {
            brain.sendDebugMessage("Tried to cry, but no candidates found")
            return ObjectiveStatus.INACTIVE
        }

        brain.sendDebugMessage("Crying at entity ${otherEntity.name}")

        entity.lookAt(otherEntity, 30.0f, 30.0f)
        entity.cry()
        remainingCooldownTicks = ((cooldownTicks - variation)..(cooldownTicks + variation)).random()
        return ObjectiveStatus.ACTIVE
    }

    override fun perform(
        entity: LivingEntity,
        brain: BiggerBrain,
        activeObjectiveTags: MutableSet<String>
    ): ObjectiveStatus {
        if (remainingCooldownTicks > 0) {
            remainingCooldownTicks--
            return ObjectiveStatus.INACTIVE
        }

        entity as PokemonEntity

        return if (atRandom && !atEntities) {
            doRandomCry(entity)
        } else if (!atRandom && atEntities) {
            doEntityCry(entity, brain)
        } else if (atRandom && atEntities) {
            if ((1..2).random() == 1) {
                doRandomCry(entity)
            } else {
                doEntityCry(entity, brain)
            }
        } else {
            ObjectiveStatus.INVALID // Why are you here?
        }
    }

    class Config : ObjectiveConfig {
        val cooldownTicks = createVariable("400")
        val variation = createVariable("200")
        val atEntities = createVariable("false")
        val atRandom = createVariable("false")

        override fun getVariables(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ) = variables(cooldownTicks, variation, atEntities, atRandom)

        override fun create(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ) = Cry(
            cooldownTicks.resolveInt(ctx.runtime),
            variation.resolveInt(ctx.runtime),
            atEntities.resolveBoolean(ctx.runtime),
            atRandom.resolveBoolean(ctx.runtime)
        )

    }
}