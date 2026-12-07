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
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.Entity
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import kotlin.collections.mutableMapOf
import kotlin.math.sqrt

abstract class CollisionShape {

    abstract val typeId: ResourceLocation

    abstract fun intersect(
        position: Vec3,
        yaw: Float,
        pitch: Float,
        target: Entity
    ): Boolean

    abstract fun AABB(
        position: Vec3,
        yaw: Float,
        pitch: Float,
    ) : AABB

    abstract fun debugRender(
        poseStack: PoseStack,
        consumer: VertexConsumer
    )

    abstract fun encode(buffer: RegistryFriendlyByteBuf)


    companion object {
        fun drawLine(
            poseStack: PoseStack,
            consumer: VertexConsumer,
            x1: Float,
            y1: Float,
            z1: Float,
            x2: Float,
            y2: Float,
            z2: Float,
            r: Float,
            g: Float,
            b: Float,
            a: Float
        ) {
            val pose = poseStack.last()

            val dx = x2 - x1
            val dy = y2 - y1
            val dz = z2 - z1

            val length = sqrt(dx * dx + dy * dy + dz * dz)

            val nx = dx / length
            val ny = dy / length
            val nz = dz / length

            consumer.addVertex(pose.pose(), x1, y1, z1)
                .setColor(r, g, b, a)
                .setNormal(pose, nx, ny, nz)

            consumer.addVertex(pose.pose(), x2, y2, z2)
                .setColor(r, g, b, a)
                .setNormal(pose, nx, ny, nz)
        }

        // TODO: the collision type is repeated as a resource at least 3 times. Need to find a way to clean this up
        val typesToClass = mutableMapOf(
            cobblemonResource("collision_sphere") to CollisionSphere::class.java,
//            cobblemonResource("cylinder") to Cylinder::class.java,
        )

        fun decode(
            buffer: RegistryFriendlyByteBuf
        ) : CollisionShape? {
            val typeId = buffer.readResourceLocation()
            return when (typeId) {
                cobblemonResource("collision_sphere") -> CollisionSphere(buffer.readFloat())
                else -> null
            }
        }

    }



}