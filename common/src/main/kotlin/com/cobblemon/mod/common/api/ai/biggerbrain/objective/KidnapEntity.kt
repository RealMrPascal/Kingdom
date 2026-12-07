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
import com.cobblemon.mod.common.api.ai.biggerbrain.BiggerBrain
import com.cobblemon.mod.common.api.ai.biggerbrain.LookingTracker
import com.cobblemon.mod.common.api.ai.biggerbrain.MovementStatus
import com.cobblemon.mod.common.api.ai.biggerbrain.MovementTracker
import com.cobblemon.mod.common.api.ai.biggerbrain.RegularMovementTracker
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.Distraction
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.DistractionType
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.DisconnectAwareFixation
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.EntityFixation
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.LookAndMoveFixation
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.MovementTrackerFixation
import com.cobblemon.mod.common.api.ai.config.objective.ObjectiveConfig
import com.cobblemon.mod.common.api.ai.movement.MovementIntent
import com.cobblemon.mod.common.api.ai.movement.TraversalPolicy
import com.cobblemon.mod.common.api.ai.resolveInt
import com.cobblemon.mod.common.api.npc.configuration.MoLangConfigVariable
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.PathfinderMob
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.entity.ai.util.LandRandomPos
import net.minecraft.world.phys.Vec3
import java.util.UUID

class KidnapEntity(
    val cooldownTicks: Int,
    val minimumLocationDistance: Int,
    val maximumLocationDistance: Int
) : Objective {
    var remainingCooldownTicks = 0
    var fixation: EntityFixation? = null

    override fun getDescription(entity: LivingEntity) = "Kidnap entity ($remainingCooldownTicks)"

    override fun perform(
        entity: LivingEntity,
        brain: BiggerBrain,
        activeObjectiveTags: MutableSet<String>
    ): ObjectiveStatus {
        if (remainingCooldownTicks > 0) {
            remainingCooldownTicks--
        }
        brain.checkObjectivePrerequisites<PokemonEntity>(
            cooldownTicks = remainingCooldownTicks,
            fixation = fixation
        )?.let { return it }

        entity as PathfinderMob

        val target = brain.getMemory(CobblemonMemories.KIDNAP_TARGET) ?: return ObjectiveStatus.INACTIVE
        val tracker = RegularMovementTracker.attempt(
            entity = entity,
            walkTarget = WalkTarget(target, 0.5f, 0),
            policy = TraversalPolicy.forIntent(entity, MovementIntent.URGENT)
        ) ?: return ObjectiveStatus.INACTIVE

        fixation = brain.fixate(
            LookAndMoveFixation(
                distractionTypes = setOf(DistractionType.FORCE, DistractionType.DAMAGE),
                description = "Moving towards kidnap target",
                lookingTracker = LookingTracker.forTargetEntity(entity, target),
                movementTracker = tracker,
                onMovementComplete = callback@{ entity, brain, status ->
                    if (status != MovementStatus.COMPLETED) {
                        fixation = null
                        return@callback
                    }

                    entity as PokemonEntity
                    val minDistance = minOf(minimumLocationDistance, maximumLocationDistance).toDouble()
                    val maxDistance = maxOf(minimumLocationDistance, maximumLocationDistance).toDouble()
                    val minDistanceSquared = minDistance * minDistance
                    val maxDistanceSquared = maxDistance * maxDistance
                    val kidnapLocation = (1..16)
                        .asSequence()
                        .mapNotNull { LandRandomPos.getPos(entity, maximumLocationDistance, 7) }
                        .firstOrNull { pos ->
                            val dx = pos.x - entity.x
                            val dz = pos.z - entity.z
                            val distanceSquared = dx * dx + dz * dz
                            distanceSquared in minDistanceSquared..maxDistanceSquared
                        } ?: return@callback
                    val tracker = RegularMovementTracker.attempt(
                        entity = entity,
                        walkTarget = WalkTarget(kidnapLocation, 0.5f, 0),
                        policy = TraversalPolicy.forIntent(entity, MovementIntent.URGENT)
                    ) ?: return@callback

                    target as PathfinderMob

                    val kidnapFixation = KidnapEntityFixation(
                        target = target,
                        carrier = entity,
                        movementTracker = tracker
                    )
                    KidnapState.mark(target, kidnapFixation)
                    target.isNoAi = true
                    target.isNoGravity = true
                    fixation = brain.fixate(kidnapFixation)
                }
            )
        )

        remainingCooldownTicks = cooldownTicks
        return ObjectiveStatus.FIXATED
    }

    /**
     * Allows us to store the previous state of an entity's NoAI and NoGravity values,
     * so that we can restore them when the fixation ends.
     */
    object KidnapState {
        private const val KIDNAPPED = "cobblemon_kidnapped"
        private const val HAD_NO_AI = "cobblemon_kidnapped_had_no_ai"
        private const val HAD_NO_GRAVITY = "cobblemon_kidnapped_had_no_gravity"

        private val active = mutableMapOf<UUID, KidnapEntityFixation>()

        fun mark(target: Mob, fixation: KidnapEntityFixation) {
            target.addTag(KIDNAPPED)
            if (target.isNoAi) target.addTag(HAD_NO_AI)
            if (target.isNoGravity) target.addTag(HAD_NO_GRAVITY)
            active[target.uuid] = fixation
        }

        fun restore(target: Mob) {
            active.remove(target.uuid)
            if (KIDNAPPED !in target.tags) return

            target.isNoAi = HAD_NO_AI in target.tags
            target.isNoGravity = HAD_NO_GRAVITY in target.tags
            target.deltaMovement = Vec3.ZERO
            target.fallDistance = 0F

            target.removeTag(KIDNAPPED)
            target.removeTag(HAD_NO_AI)
            target.removeTag(HAD_NO_GRAVITY)
        }
    }

    class KidnapEntityFixation(
        val target: PathfinderMob,
        private val carrier: PokemonEntity,
        override val movementTracker: MovementTracker
    ) : EntityFixation, MovementTrackerFixation, DisconnectAwareFixation {
        private var cleanedUp = false

        override fun canDistract(distraction: Distraction, entity: LivingEntity) =
            distraction.hasAnyOf(DistractionType.DAMAGE, DistractionType.FORCE)

        override fun onDistract(distraction: Distraction, entity: LivingEntity) {
            cleanup()
        }

        override fun tick(entity: LivingEntity, brain: BiggerBrain): Boolean {
            if (target.isRemoved) {
                cleanup()
                return false
            }

            target.setPos(entity.x, entity.y + entity.bbHeight, entity.z)
            target.deltaMovement = Vec3.ZERO
            target.fallDistance = 0F
            target.walkAnimation.setSpeed(0.0F)

            return if (tickMovementFixation() == MovementStatus.PENDING) {
                true
            } else {
                cleanup()
                false
            }
        }

        // TODO make this not run for every player, only when necessary
        override fun onPlayerDisconnect(player: ServerPlayer) {
            cleanup()
            if (carrier.biggerBrain.fixation === this) {
                carrier.biggerBrain.fixation = null
            }
        }

        override fun onEntityUnload() {
            cleanup()
            if (carrier.biggerBrain.fixation === this) {
                carrier.biggerBrain.fixation = null
            }
        }

        private fun cleanup() {
            if (cleanedUp) return
            cleanedUp = true
            movementTracker.stop()
            target.setPos(carrier.x, carrier.y, carrier.z)
            KidnapState.restore(target)
        }

        override fun getDescription(entity: LivingEntity) = "Kidnapping entity"
    }

    class Config : ObjectiveConfig {
        val cooldownTicks = createVariable("1200")
        val minimumLocationDistance = createVariable("40")
        val maximumLocationDistance = createVariable("50")

        override fun getVariables(entity: LivingEntity, ctx: BehaviourConfigurationContext): List<MoLangConfigVariable> =
            variables(cooldownTicks, minimumLocationDistance, maximumLocationDistance)

        override fun create(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ): Objective = KidnapEntity(
            cooldownTicks = cooldownTicks.resolveInt(ctx.runtime),
            minimumLocationDistance = minimumLocationDistance.resolveInt(ctx.runtime),
            maximumLocationDistance = maximumLocationDistance.resolveInt(ctx.runtime)
        )
    }
}