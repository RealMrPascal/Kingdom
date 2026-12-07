/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.ai.biggerbrain.sense

import com.cobblemon.mod.common.CobblemonMemories
import com.cobblemon.mod.common.api.ai.BehaviourConfigurationContext
import com.cobblemon.mod.common.api.ai.ExpressionOrEntityVariable
import com.cobblemon.mod.common.api.ai.biggerbrain.BiggerBrain
import com.cobblemon.mod.common.api.ai.asVariables
import com.cobblemon.mod.common.api.ai.config.sense.SenseConfig
import com.cobblemon.mod.common.api.ai.resolveDouble
import com.cobblemon.mod.common.util.asExpression
import com.mojang.datafixers.util.Either
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.npc.Villager
import net.minecraft.world.phys.AABB

/**
 * Call it what it is, I guess.
 */
class KidnappableEntitiesSense(
    var cooldownTicks: Int,
    var range: Double = 16.0
) : Sense {
    override var ticksUntilNextExecution = cooldownTicks
    override val memories = setOf(CobblemonMemories.KIDNAP_TARGET)

    override fun tick(
        entity: LivingEntity,
        brain: BiggerBrain
    ) {
        ticksUntilNextExecution = cooldownTicks
        val entities = entity.level()
            .getEntities(null, AABB(entity.blockPosition()).inflate(range))
            .also { list -> list.sortBy { it.distanceTo(entity) } }
            .filter { it is Villager && it.age < 0 }

        if (entities.isEmpty()) {
            brain.sendDebugMessage("[KidnappableEntitiesSense] No targets.")
            return
        }

        brain.sendDebugMessage("[KidnappableEntitiesSense] Target found.")
        brain.setMemory(CobblemonMemories.KIDNAP_TARGET, entities.first() as LivingEntity)
    }

    override fun merge(other: Sense): Boolean {
        if (other !is KidnappableEntitiesSense) {
            return false
        }

        cooldownTicks = minOf(cooldownTicks, other.cooldownTicks)
        range = maxOf(range, other.range)
        return true
    }

    class Config : SenseConfig {
        var cooldownTicks: ExpressionOrEntityVariable = Either.left("60".asExpression())
        var range: ExpressionOrEntityVariable = Either.left("16.0".asExpression())

        override fun getVariables(
            entity: LivingEntity,
            behaviourConfigurationContext: BehaviourConfigurationContext
        ) = listOf(cooldownTicks, range).asVariables()

        override fun create(
            entity: LivingEntity,
            behaviourConfigurationContext: BehaviourConfigurationContext
        ): Sense = KidnappableEntitiesSense(
            cooldownTicks = cooldownTicks.resolveDouble(behaviourConfigurationContext.runtime).toInt(),
            range = range.resolveDouble(behaviourConfigurationContext.runtime)
        )
    }
}