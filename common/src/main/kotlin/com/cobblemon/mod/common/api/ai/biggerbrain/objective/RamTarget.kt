/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.ai.biggerbrain.objective

import com.cobblemon.mod.common.CobblemonMemories
import com.cobblemon.mod.common.api.ai.BehaviourConfigurationContext
import com.cobblemon.mod.common.api.ai.asVariables
import com.cobblemon.mod.common.api.ai.biggerbrain.BiggerBrain
import com.cobblemon.mod.common.api.ai.biggerbrain.LookingTracker
import com.cobblemon.mod.common.api.ai.biggerbrain.MovementStatus
import com.cobblemon.mod.common.api.ai.biggerbrain.MovementTracker
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.Distraction
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.EntityFixation
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.LookingTrackerFixation
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.MovementTrackerFixation
import com.cobblemon.mod.common.api.ai.config.objective.ObjectiveConfig
import com.cobblemon.mod.common.api.ai.resolveInt
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.entity.pokemon.ai.PokemonMoveControl
import com.cobblemon.mod.common.pokemon.feature.GoatHornRegrowthSpeciesFeatureProvider
import com.cobblemon.mod.common.util.toBlockPos
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.PathfinderMob
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.phys.Vec3

class RamTarget(
    val timeToPrepare: Int = 80,
    val cooldownMin: Int = 600,
    val cooldownMax: Int = 6000
) : Objective {
    var cooldown = IntRange(cooldownMin, cooldownMax).random()
    override fun getDescription(entity: LivingEntity) = "Ram target (${cooldown})"

    override fun perform(
        entity: LivingEntity,
        brain: BiggerBrain,
        activeObjectiveTags: MutableSet<String>
    ): ObjectiveStatus {
        if (cooldown > 0) {
            cooldown--
            return ObjectiveStatus.INACTIVE
        }

        if (brain.fixation is RamFixation || brain.fixation is PrepareToRamFixation) return ObjectiveStatus.ACTIVE
        val target = brain.getMemory(CobblemonMemories.RAMMABLE_TARGET) as? LivingEntity ?: return ObjectiveStatus.INACTIVE

        entity as PathfinderMob

        val lookTracker = LookingTracker.forTargetEntity(entity, target, false)
        brain.fixate(PrepareToRamFixation(timeToPrepare, target, lookTracker))
        cooldown = IntRange(cooldownMin, cooldownMax).random()
        return ObjectiveStatus.ACTIVE
    }

    /**
     * Really just exists to stop the entity from doing anything for a little bit while it prepares to ram.
     */
    class PrepareToRamFixation(
        var countdown: Int,
        val target: Entity,
        override val lookingTracker: LookingTracker
    ) : EntityFixation, LookingTrackerFixation {

        override fun canDistract(
            distraction: Distraction,
            entity: LivingEntity
        ): Boolean {
            return distraction.isDamage || distraction.isForce
        }

        override fun tick(
            entity: LivingEntity,
            brain: BiggerBrain
        ): Boolean {
            lookingTracker.tick()
            if (target.y > entity.y) return false
            if (countdown > 0) {
                countdown--
                return true
            } else {
                entity as PathfinderMob
                val rammingDirection = target.position().subtract(entity.position()).normalize()
                val pastTarget = target.position().add(rammingDirection.scale(1.0))
                val tracker = RamMovementTracker(entity, pastTarget)
                brain.fixate(RamFixation(target, tracker))
                return false
            }
        }

        override fun getDescription(entity: LivingEntity) = "Preparing to ram target (${countdown} ticks left)"

    }

    class RamFixation(
        val target: Entity,
        override val movementTracker: MovementTracker
    ) : EntityFixation, MovementTrackerFixation {
        var timeTaken: Int = 0

        override fun canDistract(
            distraction: Distraction,
            entity: LivingEntity
        ) = distraction.isForce

        override fun onDistract(distraction: Distraction, entity: LivingEntity) {
            movementTracker.stop()
        }

        private fun collide(entity: LivingEntity, brain: BiggerBrain, isBlock: Boolean = false) {
            movementTracker.stop()
            entity as PokemonEntity
            if (!isBlock) (target as? LivingEntity)?.hurt(entity.damageSources().mobAttack(entity), 1.0f)
            val launchDirection = entity.position().subtract(target.position()).normalize()

            if (isBlock) {
                val goatHornFeature = GoatHornRegrowthSpeciesFeatureProvider.getFromPokemon(entity.pokemon)
                goatHornFeature?.onRam(entity)
            }

            entity.deltaMovement = Vec3(
                launchDirection.x * 0.6,
                0.35,
                launchDirection.z * 0.6
            )
        }

        override fun tick(
            entity: LivingEntity,
            brain: BiggerBrain
        ): Boolean {
            timeTaken++
            if (!target.isAlive || target.isRemoved || timeTaken > 500) return false
            entity as PathfinderMob
            entity.lookControl.setLookAt(target.x, entity.y - 1.0, target.z, 30.0f, 40.0f)
            val block = entity.level().getBlockState(entity.eyePosition.add(entity.lookAngle.yRot(0.0f).normalize().scale(2.0)).toBlockPos())

            if (block.isSolid) {
                collide(entity, brain, true)
                return false
            } else if (entity.distanceTo(target) < 1.0f) {
                collide(entity, brain, false)
                return false
            }

            if (movementTracker.tick() == MovementStatus.COMPLETED) {
                return false
            }

            return true
        }

        override fun getDescription(entity: LivingEntity) = "Ramming target"

    }

    private class RamMovementTracker(
        private val entity: PathfinderMob,
        private val destination: Vec3
    ) : MovementTracker {
        override val walkTarget = WalkTarget(destination, 1.5f, 0)
        override var lastStatus = MovementStatus.PENDING
        private var started = false

        override fun tick(): MovementStatus {
            if (lastStatus != MovementStatus.PENDING) return lastStatus

            if (entity.position().distanceToSqr(destination) <= 0.25) {
                stop()
                lastStatus = MovementStatus.COMPLETED
                return lastStatus
            }

            if (!started) {
                entity.navigation.stop()
                started = true
            }
            entity.moveControl.setWantedPosition(destination.x, destination.y, destination.z, walkTarget.speedModifier.toDouble())
            return lastStatus
        }

        override fun stop() {
            entity.navigation.stop()
            (entity as? PokemonEntity)?.let { pokemon ->
                (pokemon.moveControl as? PokemonMoveControl)?.stop()
            }
        }
    }

    class Config : ObjectiveConfig {

        var timeToPrepare = createVariable("80")
        var cooldownMin = createVariable("600")
        var cooldownMax = createVariable("6000")

        override fun getVariables(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ) = variables(timeToPrepare, cooldownMin, cooldownMax)

        override fun create(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ): Objective {
            return RamTarget(
                timeToPrepare.resolveInt(ctx.runtime),
                cooldownMin.resolveInt(ctx.runtime),
                cooldownMax.resolveInt(ctx.runtime)
            )
        }

    }
}