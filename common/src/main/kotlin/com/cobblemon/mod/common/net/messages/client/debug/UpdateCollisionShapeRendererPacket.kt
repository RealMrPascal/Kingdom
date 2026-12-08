/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.net.messages.client.debug

import com.cobblemon.mod.common.api.net.NetworkPacket
import com.cobblemon.mod.common.util.cobblemonResource
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.resources.ResourceLocation

/**
 * Updates the client with information about collision shapes fired from Pokemon realtime attacks.
 *
 * @author JazzMcNade
 * @since December 6th, 2026
 */
class UpdateCollisionShapeRendererPacket(val isClientRendering: Boolean) : NetworkPacket<UpdateCollisionShapeRendererPacket> {
    companion object {
        val ID = cobblemonResource("collision_shape_is_rendering")

        fun decode(buffer: RegistryFriendlyByteBuf): UpdateCollisionShapeRendererPacket {
            val isClientRendering = buffer.readBoolean()
            return UpdateCollisionShapeRendererPacket(isClientRendering)
        }
    }

    override val id: ResourceLocation = ID
    override fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeBoolean(isClientRendering)
    }
}