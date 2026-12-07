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
import com.cobblemon.mod.common.api.ai.asVariables
import com.cobblemon.mod.common.api.ai.biggerbrain.BiggerBrain
import com.cobblemon.mod.common.api.ai.config.sense.SenseConfig
import com.cobblemon.mod.common.api.ai.resolveDouble
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.util.asExpression
import com.cobblemon.mod.common.util.toBlockPos
import com.mojang.datafixers.util.Either
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

class RammableTargetSense(
    var minRange: Double = 4.0,
    var maxRange: Double = 16.0
) : Sense {
    override var ticksUntilNextExecution = 50
    override val memories = setOf(CobblemonMemories.RAMMABLE_TARGET)

    private fun isPathClear(entity: LivingEntity, target: Vec3): Boolean {
        var current = entity.position()
        val step = 0.5

        while (current.distanceTo(target) > 0.5) {
            val diff = target.subtract(current)
            val dist = diff.length()
            val moveDistance = minOf(step, dist)
            current = current.add(diff.normalize().scale(moveDistance))

            if (entity.level().getBlockState(current.toBlockPos()).isSolid) return false
        }

        return true
    }

    private fun isValidEntity(me: LivingEntity, target: Entity): Boolean {
        return ((target is Player && target != (me as PokemonEntity).owner) || target is PokemonEntity) && target.y <= me.y && target.distanceTo(me) > minRange && isPathClear(me, target.position())
    }

    override fun tick(
        entity: LivingEntity,
        brain: BiggerBrain
    ) {
        ticksUntilNextExecution = 50
        val possibleEntities = entity.level().getEntities(
            null,
            AABB(entity.blockPosition()).inflate(maxRange)
        ) { isValidEntity(entity, it) }

        if (possibleEntities.isEmpty()) {
            brain.eraseMemoryIfPresent(CobblemonMemories.RAMMABLE_TARGET)
            return
        }
        possibleEntities.sortBy { it.distanceTo(entity) }

        val selectedEntity = possibleEntities.first()
        brain.sendDebugMessage("[RammableTargetSense] Selected rammable target: ${selectedEntity.displayName?.string}")
        brain.setMemory(CobblemonMemories.RAMMABLE_TARGET, selectedEntity)
    }

    override fun merge(other: Sense): Boolean {
        if (other !is RammableTargetSense) {
            return false
        }

        minRange = minOf(minRange, other.minRange)
        maxRange = maxOf(maxRange, other.maxRange)
        return true
    }

    class Config : SenseConfig {

        var minRange: ExpressionOrEntityVariable = Either.left("4.0".asExpression())
        var maxRange: ExpressionOrEntityVariable = Either.left("16.0".asExpression())

        override fun getVariables(
            entity: LivingEntity,
            behaviourConfigurationContext: BehaviourConfigurationContext
        ) = listOf(minRange, maxRange).asVariables()

        override fun create(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ): Sense {
            return RammableTargetSense(
                minRange.resolveDouble(ctx.runtime),
                maxRange.resolveDouble(ctx.runtime)
            )
        }

    }
}