/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.molang.function

import com.bedrockk.molang.runtime.MoParams
import com.bedrockk.molang.runtime.value.DoubleValue
import com.bedrockk.molang.runtime.value.MoValue
import com.bedrockk.molang.runtime.value.StringValue
import com.cobblemon.mod.common.api.ai.biggerbrain.BiggerBrain
import com.cobblemon.mod.common.api.ai.biggerbrain.LookingTracker
import com.cobblemon.mod.common.api.ai.biggerbrain.MovementTracker
import com.cobblemon.mod.common.api.ai.biggerbrain.RegularMovementTracker
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.Distraction
import com.cobblemon.mod.common.api.ai.biggerbrain.distraction.DistractionType
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.EntityFixation
import com.cobblemon.mod.common.api.ai.biggerbrain.fixation.LookAndMoveFixation
import com.cobblemon.mod.common.api.ai.movement.MovementIntent
import com.cobblemon.mod.common.api.ai.movement.TraversalPolicy
import com.cobblemon.mod.common.api.molang.ObjectValue
import com.cobblemon.mod.common.util.asExpressionLike
import com.cobblemon.mod.common.util.asUUID
import com.cobblemon.mod.common.util.getBooleanOrNull
import com.cobblemon.mod.common.util.getDoubleOrNull
import com.cobblemon.mod.common.util.getIntOrNull
import com.cobblemon.mod.common.util.getOrNull
import com.cobblemon.mod.common.util.getStringOrNull
import com.cobblemon.mod.common.util.resolve
import com.cobblemon.mod.common.util.resolveFromObjectOrString
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.PathfinderMob
import net.minecraft.world.entity.ai.behavior.BlockPosTracker
import net.minecraft.world.entity.ai.behavior.EntityTracker
import net.minecraft.world.entity.ai.memory.WalkTarget
import net.minecraft.world.phys.Vec3

object BiggerBrainMoLangFunctions : AbstractMoLangFunctionHolder<BiggerBrain>() {
    override fun BiggerBrain.moLangFunctions(): MutableMap<String, (MoParams) -> Any> {
        val functions = hashMapOf<String, (MoParams) -> Any>()

        functions["is_fixated"] = { params ->
            val fixation = (params.getOrNull<MoValue>(0) as? ObjectValue<EntityFixation>)?.obj
            DoubleValue(isFixation(fixation))
        }

        functions["position_movement_tracker"] = { params ->
            val x = params.getDouble(0)
            val y = params.getDouble(1)
            val z = params.getDouble(2)

            val movementSpeed = params.getDoubleOrNull(3) ?: 0.35
            val closeEnoughDistance = params.getIntOrNull(4) ?: 0
            val intent = MovementIntent.valueOf(params.getStringOrNull(5)?.uppercase() ?: "IDLE")

            val movementTracker = RegularMovementTracker.attempt(
                entity = entity as PathfinderMob,
                walkTarget = WalkTarget(Vec3(x, y, z), movementSpeed.toFloat(), closeEnoughDistance),
                policy = TraversalPolicy.forIntent(
                    entity = entity,
                    intent = intent
                )
            )

            movementTracker?.let { ObjectValue(movementTracker) } ?: DoubleValue.ZERO
        }

        functions["entity_movement_tracker"] = { params ->
            val followEntity = params.get<MoValue>(0).resolveFromObjectOrString {
                val uuid = it.asUUID
                val serverLevel = entity.level() as ServerLevel
                serverLevel.getEntity(uuid) as? LivingEntity
            }
            val movementSpeed = params.getDoubleOrNull(1) ?: 0.35
            val closeEnoughDistance = params.getIntOrNull(2) ?: 0
            val intent = MovementIntent.valueOf(params.getStringOrNull(3)?.uppercase() ?: "IDLE")

            val movementTracker = RegularMovementTracker.attempt(
                entity = entity as PathfinderMob,
                walkTarget = WalkTarget(followEntity, movementSpeed.toFloat(), closeEnoughDistance),
                policy = TraversalPolicy.forIntent(
                    entity = entity,
                    intent = intent
                )
            )

            movementTracker?.let { ObjectValue(movementTracker) } ?: DoubleValue.ZERO
        }

        functions["looking_tracker"] = { params ->
            val firstArg = params.get<MoValue>(0)
            if (firstArg is DoubleValue) {
                // It's a position looking tracker
                val x = firstArg.asDouble()
                val y = params.getDouble(1)
                val z = params.getDouble(2)

                val lookingTracker = LookingTracker(entity as PathfinderMob, BlockPosTracker(Vec3(x, y, z)))

                ObjectValue(lookingTracker)
            } else {
                // Assuming they gave us an entity then...
                val targetEntity = firstArg.resolveFromObjectOrString {
                    val uuid = it.asUUID
                    val serverLevel = entity.level() as ServerLevel
                    serverLevel.getEntity(uuid) as? LivingEntity
                }
                val trackEyeHeight = params.getBooleanOrNull(1) ?: true
                if (targetEntity == null) {
                    DoubleValue.ZERO
                } else {
                    ObjectValue(
                        LookingTracker(
                            entity = entity as PathfinderMob,
                            lookTarget = EntityTracker(
                                targetEntity,
                                trackEyeHeight
                            )
                        )
                    )
                }
            }
        }

        functions["look_and_move"] = { params ->
            val script = params.getStringOrNull(4)?.asExpressionLike()
            val fixation = LookAndMoveFixation(
                distractionTypes = DistractionType.atOrAbove(DistractionType.valueOf(params.getString(0).uppercase())),
                lookingTracker = params.get<ObjectValue<LookingTracker>>(1).obj,
                movementTracker = params.get<ObjectValue<MovementTracker>>(2).obj,
                description = params.getString(3),
                onMovementComplete = { _, _, status ->
                    if (script != null) {
                        runtime.resolve(script, mapOf("status" to StringValue(status!!.name)))
                    }
                }
            )

            distract(Distraction.FORCE)
            fixate(fixation)
            ObjectValue(fixation)
        }

        functions["can_distract"] = { params ->
            val distractionType = DistractionType.valueOf(params.getString(0).uppercase())
            val distraction = Distraction(distractionType)
            DoubleValue(canDistract(distraction))
        }

        functions["distract"] = { params ->
            val distractionType = DistractionType.valueOf(params.getString(0).uppercase())
            val distraction = Distraction(distractionType)
            DoubleValue(distract(distraction))
        }
        return functions
    }
}