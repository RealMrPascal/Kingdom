/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.pokemon.ai.moves.collisionShapes

import com.cobblemon.mod.common.util.cobblemonResource
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.world.entity.Entity
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import kotlin.math.cos
import kotlin.math.sin

class CollisionSphere(
    val radius: Float = 3.0f
): CollisionShape() {

    override val typeId = cobblemonResource("collision_sphere")

    val renderSegments = 20
    val drawColour = floatArrayOf(1.0f, 0.0f, 0.0f) // default red

    override fun intersect(
        position: Vec3,
        yaw: Float,
        pitch: Float,
        target: Entity
    ): Boolean {

        val box = target.boundingBox

        val closestX = position.x.coerceIn(box.minX, box.maxX)
        val closestY = position.y.coerceIn(box.minY, box.maxY)
        val closestZ = position.z.coerceIn(box.minZ, box.maxZ)

        val dx = position.x - closestX
        val dy = position.y - closestY
        val dz = position.z - closestZ

        return dx * dx + dy * dy + dz * dz <= radius * radius
    }

    override fun AABB(
        position: Vec3,
        yaw: Float,
        pitch: Float,
    ) : AABB {
        return AABB(
            position.x - radius,
            position.y - radius,
            position.z - radius,
            position.x + radius,
            position.y + radius,
            position.z + radius
        )
    }

    override fun debugRender(
        poseStack: PoseStack,
        consumer: VertexConsumer,
    ) {
        val step = (Math.PI * 2.0 / renderSegments)

        for (i in 0 until renderSegments) {

            val a0 = (i * step).toFloat()
            val a1 = ((i + 1) * step).toFloat()

            val c0 = cos(a0)
            val s0 = sin(a0)

            val c1 = cos(a1)
            val s1 = sin(a1)

            // XZ circle
            drawLine(
                poseStack, consumer,
                radius * c0, 0f, radius * s0,
                radius * c1, 0f, radius * s1,
                drawColour[0], drawColour[1], drawColour[2], 1f
            )

            // XY circle
            drawLine(
                poseStack, consumer,
                radius * c0, radius * s0, 0f,
                radius * c1, radius * s1, 0f,
                drawColour[0], drawColour[1], drawColour[2], 1f
            )

            // YZ circle
            drawLine(
                poseStack, consumer,
                0f, radius * c0, radius * s0,
                0f, radius * c1, radius * s1,
                drawColour[0], drawColour[1], drawColour[2], 1f
            )
        }
    }

    override fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeResourceLocation(typeId)
        buffer.writeFloat(radius)
    }
}