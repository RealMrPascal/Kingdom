/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.ai.biggerbrain.objective

import com.bedrockk.molang.Expression
import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonMemories
import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.ai.BehaviourConfigurationContext
import com.cobblemon.mod.common.api.ai.ExpressionOrEntityVariable
import com.cobblemon.mod.common.api.ai.asSimplifiedExpression
import com.cobblemon.mod.common.api.ai.asVariables
import com.cobblemon.mod.common.api.ai.biggerbrain.BiggerBrain
import com.cobblemon.mod.common.api.ai.biggerbrain.LookingTracker
import com.cobblemon.mod.common.api.ai.biggerbrain.RegularMovementTracker
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.Distraction
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.DistractionType
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.EntityFixation
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.LookAndMoveFixation
import com.cobblemon.mod.common.api.ai.config.objective.ObjectiveConfig
import com.cobblemon.mod.common.api.molang.MoLangFunctions.asMostSpecificMoLangValue
import com.cobblemon.mod.common.api.npc.configuration.MoLangConfigVariable
import com.cobblemon.mod.common.api.tags.CobblemonBlockTags
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.util.asExpression
import com.cobblemon.mod.common.util.distanceTo
import com.cobblemon.mod.common.util.mainThreadRuntime
import com.cobblemon.mod.common.util.resolveFloat
import com.cobblemon.mod.common.util.toVec3d
import com.cobblemon.mod.common.util.withQueryValue
import com.mojang.datafixers.util.Either
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.level.pathfinder.Path
import net.minecraft.world.phys.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

class AvoidScarekrow(
    private val speedMultiplier: Expression = "0.5".asExpression(),
) : Objective {
    private var movementTask: EntityFixation? = null
    private var remainingCooldownTicks = 0

    override fun getDescription(entity: LivingEntity) = "Avoiding target block"

    override fun perform(
        entity: LivingEntity,
        brain: BiggerBrain,
        activeObjectiveTags: MutableSet<String>
    ): ObjectiveStatus {
        if (entity !is PokemonEntity || !entity.isAlive) return ObjectiveStatus.INVALID

        val target = brain.getMemory(CobblemonMemories.NEARBY_SCAREKROW)
            ?: return ObjectiveStatus.INACTIVE

        // if the scarekrow is gone we dont need to be scared anymore
        if (!entity.level().getBlockState(target).`is`(CobblemonBlockTags.SCAREKROWS)) {
            brain.eraseMemory(CobblemonMemories.NEARBY_SCAREKROW)
            return ObjectiveStatus.INACTIVE
        }

        if (entity.pokemon.isAlpha) {
            if (brain.isFixation(movementTask)) {
                brain.distract(Distraction.FORCE)
                movementTask = null
            }
            return ObjectiveStatus.INACTIVE
        }

        if (entity.distanceTo(target) > Cobblemon.config.scarekrowRadius) {
            brain.eraseMemory(CobblemonMemories.NEARBY_SCAREKROW)
            return ObjectiveStatus.INACTIVE
        }

        // aggro against the player should take priority
        if (brain.getMemory(MemoryModuleType.ATTACK_TARGET) != null) {
            if (brain.isFixation(movementTask)) {
                brain.distract(Distraction.FORCE)
                movementTask = null
            }
            return ObjectiveStatus.BLOCKED
        }

        // finish existing movement task
        if (brain.isFixation(movementTask)) {
            return ObjectiveStatus.FIXATED
        }

        if (remainingCooldownTicks > 0) {
            remainingCooldownTicks--
        }
        val runtime = mainThreadRuntime.withQueryValue("entity", entity.asMostSpecificMoLangValue())
        val speed = runtime.resolveFloat(speedMultiplier)

        if (!brain.distract(Distraction.FORCE)) return ObjectiveStatus.BLOCKED
        val exit = findFastestExit(entity, target, Cobblemon.config.scarekrowRadius)
            ?: return ObjectiveStatus.ACTIVE

        val walkTarget = WalkTarget(exit.first, speed, 0)
        val movementTracker = RegularMovementTracker.following(entity, walkTarget, exit.second, null)
            ?: return ObjectiveStatus.ACTIVE
        movementTask = brain.fixate(
            LookAndMoveFixation(
                distractionTypes = setOf(DistractionType.FORCE),
                lookingTracker = LookingTracker.fromNavigationPathOrWalkTarget(entity, movementTracker.walkTarget),
                movementTracker = movementTracker,
                description = "Moving away from target block",
            )
        )
        return ObjectiveStatus.FIXATED
    }

    private fun findFastestExit(entity: PokemonEntity, scarekrow: BlockPos, radius: Int): Pair<BlockPos, Path>? {
        val candidatePositions = mutableSetOf<BlockPos>()
        val radiusSquared = radius * radius.toDouble()
        val searchDistances = listOf(radius + 1.0, radius * 2.0 + 1.0, radius * 3.0 + 1.0)

        fun addCandidate(direction: Vec3, targetDistance: Double, keepEntityHeight: Boolean = false) {
            if (direction.lengthSqr() == 0.0) return
            val normalizedDirection = direction.normalize()
            val verticalOffset = entity.blockPosition().y - scarekrow.y
            val exitDistance = if (keepEntityHeight) {
                sqrt(maxOf(0.0, targetDistance * targetDistance - verticalOffset.toDouble() * verticalOffset))
            } else {
                targetDistance
            }

            fun positionAt(extraDistance: Double) = BlockPos(
                (scarekrow.x + normalizedDirection.x * (exitDistance + extraDistance)).roundToInt(),
                if (keepEntityHeight) entity.blockPosition().y else
                    (scarekrow.y + normalizedDirection.y * (exitDistance + extraDistance)).roundToInt(),
                (scarekrow.z + normalizedDirection.z * (exitDistance + extraDistance)).roundToInt(),
            )

            var candidate = positionAt(0.0)
            if (candidate.distSqr(scarekrow) <= radiusSquared) {
                candidate = positionAt(2.0)
            }
            if (candidate.distSqr(scarekrow) > radiusSquared) {
                candidatePositions.add(candidate)
            }
        }

        for (distance in searchDistances) {
            addCandidate(entity.position().subtract(scarekrow.toVec3d()), distance)
            for (index in 0 until 16) {
                val angle = 2.0 * PI * index / 16.0
                addCandidate(Vec3(cos(angle), 0.0, sin(angle)), distance, keepEntityHeight = true)
            }
        }

        var shortestPathLength = Double.MAX_VALUE
        var fastestExit: Pair<BlockPos, Path>? = null
        var farthestReachableDistance = 0.0
        var farthestReachablePath: Pair<BlockPos, Path>? = null
        for (candidate in candidatePositions) {
            val path = entity.navigation.createPath(candidate, 0) ?: continue
            val endNode = path.endNode ?: continue
            val exitPos = BlockPos(endNode.x, endNode.y, endNode.z)
            val exitPosition = Vec3(endNode.x + 0.5, endNode.y.toDouble(), endNode.z + 0.5)
            if (path.nodeCount == 0) continue

            val distanceFromScarekrow = exitPosition.distanceTo(scarekrow.toVec3d())
            if (distanceFromScarekrow > farthestReachableDistance) {
                farthestReachableDistance = distanceFromScarekrow
                farthestReachablePath = exitPos to path
            }

            var pathLength = 0.0
            var previousPosition = entity.position()
            for (index in 0 until path.nodeCount) {
                val node = path.getNode(index)
                val nodePosition = Vec3(node.x + 0.5, node.y.toDouble(), node.z + 0.5)
                pathLength += previousPosition.distanceTo(nodePosition)
                previousPosition = nodePosition
            }

            if (distanceFromScarekrow > radius && pathLength < shortestPathLength) {
                shortestPathLength = pathLength
                fastestExit = exitPos to path
            }
        }

        return fastestExit ?: farthestReachablePath
    }

    override fun onRegister(entity: LivingEntity, brain: BiggerBrain) {
        brain.subscribe(
            priority = Priority.LOW,
            memory = CobblemonMemories.NEARBY_SCAREKROW,
        ) { value, labels ->
            if (value == null) {
                if (brain.isFixation(movementTask)) {
                    brain.distract(Distraction.FORCE)
                    movementTask = null
                }
            }
            return@subscribe true
        }
    }

    class Config : ObjectiveConfig {
        val speedMultiplier: ExpressionOrEntityVariable = Either.left("0.5".asExpression())

        override fun getVariables(
            entity: LivingEntity,
            behaviourConfigurationContext: BehaviourConfigurationContext
        ): List<MoLangConfigVariable> {
            return listOf(speedMultiplier).asVariables()
        }

        override fun create(
            entity: LivingEntity,
            behaviourConfigurationContext: BehaviourConfigurationContext
        ): Objective {
            return AvoidScarekrow(
                speedMultiplier = speedMultiplier.asSimplifiedExpression(entity),
            )
        }
    }
}
