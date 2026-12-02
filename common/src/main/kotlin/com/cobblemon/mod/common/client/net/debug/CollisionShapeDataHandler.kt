/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.net.debug

import com.cobblemon.mod.common.api.net.ClientNetworkPacketHandler
import com.cobblemon.mod.common.net.messages.client.debug.CollisionShapeDataPacket
import com.example.mod.entity.RealtimeMoveAreaEffect
import net.minecraft.client.Minecraft

object CollisionShapeDataHandler : ClientNetworkPacketHandler<CollisionShapeDataPacket> {
    override fun handle(packet: CollisionShapeDataPacket, client: Minecraft) {
        val entity = client.level?.getEntity(packet.entityId)
        if (entity != null && entity is RealtimeMoveAreaEffect) {
            entity.shape = packet.collisionShape
        }
    }
}