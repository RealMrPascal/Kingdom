/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.ai.biggerbrain

import com.bedrockk.molang.Expression
import com.bedrockk.molang.runtime.MoLangRuntime
import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonMemories
import com.cobblemon.mod.common.CobblemonNetwork.sendPacket
import com.cobblemon.mod.common.api.PrioritizedList
import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.Distraction
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.DistractionType
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.EntityFixation
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.LookAndMoveFixation
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.Objective
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.ObjectiveStatus
import com.cobblemon.mod.common.api.ai.biggerbrain.sense.Sense
import com.cobblemon.mod.common.api.ai.movement.TraversalPolicy
import com.cobblemon.mod.common.api.molang.MoLangFunctions.asMostSpecificMoLangValue
import com.cobblemon.mod.common.api.molang.MoLangFunctions.setup
import com.cobblemon.mod.common.api.text.text
import com.cobblemon.mod.common.net.messages.client.debug.UpdateTrackedBrainDataPacket
import com.cobblemon.mod.common.util.getMemorySafely
import com.cobblemon.mod.common.util.getPlayer
import com.cobblemon.mod.common.util.mainThreadRuntime
import com.cobblemon.mod.common.util.resolveFloat
import com.cobblemon.mod.common.util.withQueryValue
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.PathfinderMob
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.MemoryStatus
import net.minecraft.world.entity.ai.memory.WalkTarget
import java.util.UUID

/**
 * A better* version of Minecraft's [net.minecraft.world.entity.ai.Brain] system that makes development more
 * straightforward and allows easier debugging.
 *
 * We could name this thing better.
 *
 * There are three main principles inside this system:
 *
 * 1: Senses
 *
 * Senses are simple ticking objects that are instantiated per entity and are expected to just update memories based
 * on properties about the entity or its surroundings. This is an analogue of SensorType from Brains.
 *
 * 2: Objectives
 *
 * Objectives are also ticking objects that are instantiated per entity. They represent a goal for the entity and
 * run in a fixed order.
 *
 * 3: Fixations
 *
 * Fixations are a task that can be set on the brain that represents a more total commitment to a certain task. Only
 * a single fixation can be active at a time, and they can be 'distracted' by other objectives or potentially external
 * factors.
 *
 * These can also be debugged using the /debugcobblemonai command while looking at a Pokémon or NPC entity.
 *
 * *that remains to be seen
 *
 * @author Hiroku
 * @since December 29th, 2025
 */
class BiggerBrain(val entity: LivingEntity) {
    val runtime = MoLangRuntime().setup().withQueryValue("entity", entity.asMostSpecificMoLangValue())

    val senses = mutableListOf<Sense>()
    val objectives = mutableListOf<Objective>()
    val subscriptions = mutableMapOf<MemoryModuleType<*>, PrioritizedList<MemorySubscription<*>>>()

    class MemorySubscription<U>(
        val subscription: (U?, labels: MutableSet<String>) -> Boolean
    ) {
        fun handle(value: Any?, labels: MutableSet<String>): Boolean {
            val castValue = value as? U
            return subscription(castValue, labels)
        }
    }

    fun <U, M : MemoryModuleType<U>> subscribe(priority: Priority = Priority.NORMAL, memory: M, handler: (U?, labels: MutableSet<String>) -> Boolean) {
        subscriptions
            .getOrPut(memory, ::PrioritizedList)
            .add(priority, MemorySubscription(handler))
    }

    var fixation: EntityFixation? = null

    var debuggingPlayers = mutableSetOf<UUID>()

    fun registerObjective(objective: Objective) {
        objectives.add(objective)
        objective.onRegister(entity, this)
    }

    fun isFixation(fixation: EntityFixation?): Boolean {
        return fixation != null && this.fixation == fixation
    }

    fun sendDebugMessage(message: String) {
        debuggingPlayers.forEach {
            it.getPlayer()?.sendSystemMessage(message.text())
        }
    }

    fun tick() {
        mainThreadRuntime.withQueryValue("entity", entity.asMostSpecificMoLangValue())

        senses.forEach {
            it.ticksUntilNextExecution--
            if (it.ticksUntilNextExecution <= 0) {
                it.tick(entity, this)
            }
        }

        getMemory(CobblemonMemories.NEARBY_PLAYERS)?.let { players ->
            players.forEach {
                sendDebugMessage(it.toString())
            }
            sendDebugMessage("----------------------")
        }

        val f = fixation
        if (f?.tick(entity, this) == false && fixation === f) {
            fixation = null
        }

        val objectiveStatuses = mutableMapOf<Objective, ObjectiveStatus>()

        val activeObjectiveTags = mutableSetOf<String>()
        for (objective in objectives) {
            val status = objective.perform(entity, this, activeObjectiveTags)
            objectiveStatuses[objective] = status
        }

        if (debuggingPlayers.isNotEmpty()) {
            val state = BiggerBrainState(entity = entity, brain = this, objectiveStatuses = objectiveStatuses)
            val packet = UpdateTrackedBrainDataPacket(entity.id, state)
            debuggingPlayers.removeIf { uuid ->
                val player = uuid.getPlayer()
                if (player != null && Cobblemon.serverPlayerDebuggingPokemonBrainEntities[player.uuid] != entity.uuid) {
                    return@removeIf true
                } else {
                    player?.sendPacket(packet)
                }
                return@removeIf player == null
            }
        }
    }

    fun fixate(fixation: EntityFixation): EntityFixation {
        this.fixation = fixation
        return fixation
    }

    fun distract(distraction: Distraction): Boolean {
        if (fixation?.canDistract(distraction, entity) != false) {
            fixation?.onDistract(distraction, entity)
            this.fixation = null
            return true
        }
        return false
    }

    fun canDistract(distraction: Distraction): Boolean {
        return fixation?.canDistract(distraction, entity) != false
    }

    fun <T> setMemory(memory: MemoryModuleType<T>, value: T, expiry: Long? = null) {
        if (expiry != null) {
            entity.brain.setMemoryWithExpiry(memory, value, expiry)
        } else {
            entity.brain.setMemory(memory, value)
        }
        val labels = mutableSetOf<String>()
        subscriptions[memory]?.forEach { it.handle(value = value, labels = labels) }
    }

    fun <T> setMemoryIfChanged(memory: MemoryModuleType<T>, value: T, expiry: Long? = null) {
        if (entity.brain.getMemorySafely(memory).orElse(null) != value) {
            setMemory(memory, value, expiry)
        }
    }

    fun <T> eraseMemory(memory: MemoryModuleType<T>) {
        entity.brain.eraseMemory(memory)
        val labels = mutableSetOf<String>()
        subscriptions[memory]?.forEach { it.handle(value = null, labels = labels) }
    }

    fun <T> eraseMemoryIfPresent(memory: MemoryModuleType<T>) {
        if (entity.brain.hasMemoryValue(memory)) {
            eraseMemory(memory)
        }
    }

    fun hasMemoryValue(memory: MemoryModuleType<*>): Boolean {
        return entity.brain.checkMemory(memory, MemoryStatus.VALUE_PRESENT)
    }

    fun <T> getMemory(memory: MemoryModuleType<T>): T? {
        return entity.brain.getMemorySafely(memory).orElse(null)
    }

    fun tryMovementFixation(
        blockPos: () -> BlockPos?,
        speedMultiplier: Expression,
        closeEnoughDistance: Int = 0,
        traversalPolicy: () -> TraversalPolicy? = { null },
        description : String,
        distraction: Distraction,
        lookAtWalkTarget: Boolean = true,
        distractionTypes: Set<DistractionType> = setOf(DistractionType.FORCE),
        onMovementStopped : ((entity: LivingEntity, brain: BiggerBrain, status: MovementStatus?) -> Unit)? = null,
    ) : Pair<EntityFixation?, ObjectiveStatus> {
        if (entity !is PathfinderMob) {
            return null to ObjectiveStatus.INVALID
        }

        val speedMultiplier = mainThreadRuntime.resolveFloat(speedMultiplier)

        if (!canDistract(distraction)) {
            return null to ObjectiveStatus.BLOCKED // We couldn't take over.
        }

        val pos = blockPos() ?: return null to ObjectiveStatus.INACTIVE // Couldn't resolve the walk target

        val movementTracker = RegularMovementTracker.attempt(
            entity = entity,
            walkTarget = WalkTarget(
                pos,
                speedMultiplier,
                closeEnoughDistance
            ),
            policy = traversalPolicy(),
        )
        if (movementTracker != null && (fixation == null || (distraction != null && distract(distraction)))) {
            val fixation = fixate(
                LookAndMoveFixation(
                    distractionTypes = distractionTypes,
                    lookingTracker = if (lookAtWalkTarget) {
                        LookingTracker.fromNavigationPathOrWalkTarget(
                            entity,
                            movementTracker.walkTarget
                        )
                    } else {
                        null
                    },
                    movementTracker = movementTracker,
                    description = description,
                    onMovementComplete = onMovementStopped
                )
            )
            return fixation to ObjectiveStatus.ACTIVE
        }
        return null to ObjectiveStatus.INACTIVE
    }

    inline fun <reified T : LivingEntity> checkObjectivePrerequisites(
        cooldownTicks: Int = -1,
        fixations: List<EntityFixation> = emptyList(),
        ifIneligible: () -> Unit = {},
    ): ObjectiveStatus? {
        val status = if (entity !is T) {
            ObjectiveStatus.INVALID
        } else if (fixations.isNotEmpty() && fixations.any { isFixation(it) }) {
            ObjectiveStatus.FIXATED
        } else if (cooldownTicks > 0) {
            ObjectiveStatus.INACTIVE
        } else null

        if (status != null && status != ObjectiveStatus.INACTIVE) {
            ifIneligible()
        }

        return status
    }

    inline fun <reified T : LivingEntity> checkObjectivePrerequisites(
        cooldownTicks: Int = -1,
        fixation: EntityFixation? = null,
        ifIneligible: () -> Unit = {},
    ): ObjectiveStatus? {
        return checkObjectivePrerequisites<T>(cooldownTicks, fixation?.let(::listOf) ?: emptyList(), ifIneligible)
    }
}