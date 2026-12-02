/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.net.messages.client.debug

import com.cobblemon.mod.common.api.net.NetworkPacket
import com.cobblemon.mod.common.pokemon.ai.moves.collisionShapes.CollisionShape
import com.cobblemon.mod.common.util.cobblemonResource
import com.cobblemon.mod.common.util.writeString
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.resources.ResourceLocation

/**
 * Updates the client with information about collision shapes fired from Pokemon realtime attacks.
 *
 * @author JazzMcNade
 * @since November 16th, 2026
 */
class CollisionShapeDataPacket(val entityId: Int, val collisionShape: CollisionShape) : NetworkPacket<CollisionShapeDataPacket> {
    companion object {
        val ID = cobblemonResource("collision_shape_data")

        fun decode(buffer: RegistryFriendlyByteBuf): CollisionShapeDataPacket {
            val entityId = buffer.readInt()
            val collisionShape = buffer.readNullable { CollisionShape.decode(buffer) }
            return CollisionShapeDataPacket(entityId, collisionShape!!)
        }
    }

    override val id: ResourceLocation = ID
    override fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeInt(entityId)
        buffer.writeNullable(collisionShape) { _, state-> collisionShape.encode(buffer) }

    }
}