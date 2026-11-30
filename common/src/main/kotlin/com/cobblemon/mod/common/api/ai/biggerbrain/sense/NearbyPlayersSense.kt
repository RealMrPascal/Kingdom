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
import com.cobblemon.mod.common.api.ai.asSimplifiedExpression
import com.cobblemon.mod.common.api.ai.asVariables
import com.cobblemon.mod.common.api.ai.biggerbrain.BiggerBrain
import com.cobblemon.mod.common.api.ai.config.sense.SenseConfig
import com.cobblemon.mod.common.api.ai.resolveDouble
import com.cobblemon.mod.common.api.npc.configuration.MoLangConfigVariable
import com.cobblemon.mod.common.util.asExpression
import com.mojang.datafixers.util.Either
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.player.Player
import java.util.function.Predicate
import kotlin.math.cos

/**
 * Maintains [CobblemonMemories.NEARBY_PLAYERS], a more "ignorant" version of [MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES] for specifically players.
 * Used for more stealth related things, such as the Ancient Heavy Ball's catch rate multiplier.
 */
class NearbyPlayersSense(
    var cooldownTicks: Int = 100,
    var radiusXZ: Double = 6.0,
    var radiusY: Double = 6.0,
) : Sense {
    override var ticksUntilNextExecution: Int = 100
    override val memories = setOf(CobblemonMemories.NEARBY_PLAYERS)

    private fun isInFov(viewer: LivingEntity, target: Entity, fovDegrees: Double): Boolean {
        val toTarget = target.eyePosition.subtract(viewer.eyePosition).normalize()
        val look = viewer.getViewVector(1.0f).normalize()
        val threshold = cos(Math.toRadians(fovDegrees / 2.0))
        return look.dot(toTarget) >= threshold
    }

    override fun tick(
        entity: LivingEntity,
        brain: BiggerBrain
    ) {
        ticksUntilNextExecution = cooldownTicks

        if (entity.isSleeping) { // Pokemon cannot be aware if it is unconscious
            brain.setMemory(CobblemonMemories.NEARBY_PLAYERS, listOf())
        }

        val aabb = entity.boundingBox.inflate(radiusXZ, radiusY, radiusXZ)
        val entities = entity.level().getEntitiesOfClass(Player::class.java, aabb, Predicate {
            it is Player && it.isAlive && isInFov(entity, it, 70.0)
        })

        brain.setMemory(CobblemonMemories.NEARBY_PLAYERS, entities)
    }

    override fun merge(other: Sense): Boolean {
        if (other is NearbyPlayersSense) {
            this.radiusXZ = other.radiusXZ
            this.radiusY = other.radiusY
            this.cooldownTicks = other.cooldownTicks
            return true
        } else {
            return false
        }
    }

    class Config : SenseConfig {
        var cooldownTicks: ExpressionOrEntityVariable = Either.left("100".asExpression())
        var radiusXZ: ExpressionOrEntityVariable = Either.left("6.0".asExpression())
        var radiusY: ExpressionOrEntityVariable = Either.left("6.0".asExpression())

        override fun getVariables(
            entity: LivingEntity,
            behaviourConfigurationContext: BehaviourConfigurationContext
        ) = listOf(
            cooldownTicks,
            radiusXZ,
            radiusY
        ).asVariables()

        override fun create(
            entity: LivingEntity,
            behaviourConfigurationContext: BehaviourConfigurationContext
        ): Sense {
            return NearbyPlayersSense(
                cooldownTicks = cooldownTicks.resolveDouble(behaviourConfigurationContext.runtime).toInt(),
                radiusXZ = radiusXZ.resolveDouble(behaviourConfigurationContext.runtime),
                radiusY = radiusY.resolveDouble(behaviourConfigurationContext.runtime),
            )
        }
    }
}