/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.net.debug

import com.cobblemon.mod.common.api.net.ClientNetworkPacketHandler
import com.cobblemon.mod.common.client.CobblemonClient
import com.cobblemon.mod.common.net.messages.client.debug.UpdateCollisionShapeRendererPacket
import net.minecraft.client.Minecraft

object UpdateCollisionShapeRendererHandler : ClientNetworkPacketHandler<UpdateCollisionShapeRendererPacket> {
    override fun handle(packet: UpdateCollisionShapeRendererPacket, client: Minecraft) {
        CobblemonClient.renderRealTimeMoveCollisions = packet.isClientRendering
    }
}