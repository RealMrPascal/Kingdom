/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.ai.biggerbrain.sense

import com.bedrockk.molang.ast.StringExpression
import com.bedrockk.molang.runtime.value.StringValue
import com.cobblemon.mod.common.api.ai.BehaviourConfigurationContext
import com.cobblemon.mod.common.api.ai.ExpressionOrEntityVariable
import com.cobblemon.mod.common.api.ai.biggerbrain.BiggerBrain
import com.cobblemon.mod.common.api.ai.config.sense.SenseConfig
import com.cobblemon.mod.common.api.ai.resolveInt
import com.cobblemon.mod.common.api.ai.resolveString
import com.cobblemon.mod.common.entity.MoLangScriptingEntity
import com.cobblemon.mod.common.entity.npc.NPCEntity
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.mojang.datafixers.util.Either
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.memory.MemoryModuleType

class MemoryAspectSense(
    val cooldownTicks: Int,
    val memory: MemoryModuleType<*>,
    var aspect: ExpressionOrEntityVariable = Either.left(StringExpression(StringValue("")))
) : Sense {
    override var ticksUntilNextExecution: Int = cooldownTicks
    override val memories = setOf(memory)

    override fun merge(other: Sense) = false
    override fun tick(entity: LivingEntity, brain: BiggerBrain) {
        ticksUntilNextExecution = cooldownTicks
        val aspect = aspect.resolveString(brain.runtime)
        if (entity !is MoLangScriptingEntity) return
        val hasMemory = entity.biggerBrain.hasMemoryValue(memory)
        if (entity is PokemonEntity) {
            if (!hasMemory && aspect in entity.pokemon.forcedAspects) {
                entity.pokemon.forcedAspects -= aspect
            } else if (hasMemory && aspect !in entity.pokemon.forcedAspects) {
                entity.pokemon.forcedAspects += aspect
            } else return
            entity.pokemon.updateAspects()
        } else if (entity is NPCEntity) {
            if (!hasMemory && aspect in entity.appliedAspects) {
                entity.appliedAspects -= aspect
            } else if (hasMemory && aspect !in entity.appliedAspects) {
                entity.appliedAspects += aspect
            } else return
            entity.updateAspects()
        }
    }

    class Config : SenseConfig {
        val aspect = createVariable("''")
        val cooldownTicks = createVariable("5")
        val memory: MemoryModuleType<*> = MemoryModuleType.DUMMY

        override fun getVariables(
            entity: LivingEntity,
            behaviourConfigurationContext: BehaviourConfigurationContext
        ) = variables(aspect, cooldownTicks)

        override fun create(
            entity: LivingEntity,
            behaviourConfigurationContext: BehaviourConfigurationContext
        ) = MemoryAspectSense(cooldownTicks.resolveInt(behaviourConfigurationContext.runtime), memory, aspect)
    }
}