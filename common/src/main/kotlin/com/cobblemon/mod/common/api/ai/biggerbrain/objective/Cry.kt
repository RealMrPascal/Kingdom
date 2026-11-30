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
import com.cobblemon.mod.common.util.effectiveName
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
    var remainingCooldownTicks = ((cooldownTicks - variation)..(cooldownTicks + variation)).random()

    override fun getDescription(entity: LivingEntity) = when {
        !atEntities && atRandom -> {
            "Cry (Random)"
        }
        atEntities && !atRandom -> {
            "Cry (Entities)"
        }
        else -> {
            "Cry (Both)"
        }
    }.plus(" (${remainingCooldownTicks})")

    private fun doRandomCry(entity: PokemonEntity, brain: BiggerBrain): ObjectiveStatus {
        brain.sendDebugMessage("[CryObjective] Running random cry")
        brain.sendDebugMessage("[CryObjective] Running random cry")
        if (!entity.cry()) {
            brain.sendDebugMessage("[CryObjective] entity.cry() ran, but was on cooldown.")
            return ObjectiveStatus.BLOCKED
        }
        remainingCooldownTicks = ((cooldownTicks - variation)..(cooldownTicks + variation)).random()
        return ObjectiveStatus.ACTIVE
    }

    private fun doEntityCry(entity: PokemonEntity, brain: BiggerBrain): ObjectiveStatus {
        brain.sendDebugMessage("[CryObjective] Running entity cry")
        val nearbyEntities = brain.getMemory(MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES) ?: return ObjectiveStatus.INACTIVE

        val otherEntity = nearbyEntities.findAll {
            (it is Player && !it.isSpectator && !it.hasEffect(MobEffects.INVISIBILITY)) || it is PokemonEntity
        }.minByOrNull { it.distanceTo(entity) }

        if (otherEntity == null) {
            brain.sendDebugMessage("[CryObjective] Tried to cry, but no candidates found")
            return ObjectiveStatus.INACTIVE
        }

        brain.sendDebugMessage("[CryObjective] Crying at entity ${otherEntity.displayName?.string}")

        if (!entity.cry()) {
            brain.sendDebugMessage("[CryObjective] entity.cry() ran, but was on cooldown.")
            return ObjectiveStatus.BLOCKED
        }
        entity.lookAt(otherEntity, 30.0f, 30.0f)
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

        if (entity.isBattling) return ObjectiveStatus.BLOCKED

        return if (atRandom && !atEntities) {
            doRandomCry(entity, brain)
        } else if (!atRandom && atEntities) {
            doEntityCry(entity, brain)
        } else if (atRandom && atEntities) {
            brain.sendDebugMessage("[CryObjective] Type is both; Picking random type")
            if ((1..2).random() == 1) {
                doRandomCry(entity, brain)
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