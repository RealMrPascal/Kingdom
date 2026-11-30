/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.ai.biggerbrain.objective

import com.bedrockk.molang.Expression
import com.cobblemon.mod.common.api.ai.BehaviourConfigurationContext
import com.cobblemon.mod.common.api.ai.asSimplifiedExpression
import com.cobblemon.mod.common.api.ai.biggerbrain.BiggerBrain
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.DistractionType
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.comfortDistraction
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.EntityFixation
import com.cobblemon.mod.common.api.ai.config.objective.ObjectiveConfig
import com.cobblemon.mod.common.api.npc.configuration.MoLangConfigVariable
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.util.asExpression
import com.cobblemon.mod.common.util.getBlockPositions
import com.cobblemon.mod.common.util.resolveDouble
import com.cobblemon.mod.common.util.resolveInt
import com.cobblemon.mod.common.util.toVec3d
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.level.Level
import net.minecraft.world.level.pathfinder.PathComputationType
import net.minecraft.world.phys.AABB

class SeekShelter(
    val ticksBetweenAttempts: Expression = "40".asExpression(),
    val searchDistance: Expression = "64.0".asExpression(),
    val speedMultiplier: Expression = "0.7".asExpression(),
    val preferredDepth: Expression = "2.0".asExpression()
) : Objective {
    var fixation: EntityFixation? = null
    var remainingCooldownTicks = molang.resolveInt(ticksBetweenAttempts)

    override fun getDescription(entity: LivingEntity) = "Seeking shelter"

    /** Returns 0 if there is rain on the block. Otherwise, the amount of blocks away from rain. **/
    private fun shelterDepth(level: Level, pos: BlockPos, maxDepth: Int): Int {
        if (level.isRainingAt(pos)) return 0
        for (r in 1..maxDepth) {
            for (dx in -r..r) for (dz in -r..r) {
                if (maxOf(kotlin.math.abs(dx), kotlin.math.abs(dz)) != r) continue // ring only
                if (level.isRainingAt(pos.offset(dx, 0, dz))) return r - 1
            }
        }
        return maxDepth
    }

    override fun perform(entity: LivingEntity, brain: BiggerBrain, activeObjectiveTags: MutableSet<String>): ObjectiveStatus {
        brain.checkObjectivePrerequisites<PokemonEntity>(
            fixation = fixation,
            cooldownTicks = remainingCooldownTicks--,
            ifIneligible = { remainingCooldownTicks = molang.resolveInt(ticksBetweenAttempts) }
        )?.let { return it }

        val level = entity.level()
        if (!level.isRaining) return ObjectiveStatus.INACTIVE
        if (remainingCooldownTicks > 0) return ObjectiveStatus.INACTIVE

        val here = entity.blockPosition()
        val hereDepth = shelterDepth(level, here, molang.resolveInt(preferredDepth))
        if (hereDepth >= molang.resolveInt(preferredDepth)) return ObjectiveStatus.INACTIVE
        remainingCooldownTicks = molang.resolveInt(ticksBetweenAttempts)

        val searchDist = molang.resolveDouble(searchDistance)

        val candidates = level
            .getBlockPositions(AABB.ofSize(entity.position(), searchDist, 5.0, searchDist))
            .asSequence()
            .filter {
                !level.isRainingAt(it) &&
                        level.getBlockState(it).isPathfindable(PathComputationType.LAND) &&
                        level.getBlockState(it.below()).isSolid &&
                        (entity.bbHeight <= 1.0 || level.getBlockState(it.above()).isAir) &&
                        !level.isWaterAt(it)
            }.map { it to shelterDepth(level, it, molang.resolveInt(preferredDepth)) }
            .filter { (_, depth) -> depth > hereDepth && depth > 1} // When I allowed depth = 1, pokemon ended up pathing to really weird spots. Better for it to only take spots that have wider cover
            .sortedWith(
                compareByDescending<Pair<BlockPos, Int>> { it.second >= molang.resolveInt(preferredDepth) } // deep spots first
                    .thenBy { entity.position().distanceTo(it.first.toVec3d()) } // then nearest
            ).take(5)
            .toList()

        brain.sendDebugMessage("Trying movement fixation on SeekShelter with candidate size ${candidates.size}")
        for ((pos, _) in candidates) {
            val (task, status) = brain.tryMovementFixation(
                blockPos = { pos },
                speedMultiplier = speedMultiplier,
                description = "Seeking shelter from rain",
                distraction = comfortDistraction,
                distractionTypes = setOf(DistractionType.DAMAGE, DistractionType.FORCE)
            )
            if (task == null) continue
            fixation = task
            return status
        }
        return ObjectiveStatus.INACTIVE
    }

    class Config: ObjectiveConfig {

        val searchDistance = createVariable("64.0")
        val speedMultiplier = createVariable("0.3")
        val ticksBetweenAttempts = createVariable("40")
        val preferredDepth = createVariable("3")

        override fun getVariables(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ): List<MoLangConfigVariable> = variables(
            searchDistance, speedMultiplier, preferredDepth, ticksBetweenAttempts
        )

        override fun create(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ): Objective {
            return SeekShelter(
                ticksBetweenAttempts.asSimplifiedExpression(entity),
                searchDistance.asSimplifiedExpression(entity),
                speedMultiplier.asSimplifiedExpression(entity),
                preferredDepth.asSimplifiedExpression(entity)
            )
        }

    }
}