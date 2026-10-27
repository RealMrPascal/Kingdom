/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.net.orientation

import com.cobblemon.mod.common.OrientationControllable
import com.cobblemon.mod.common.api.net.ClientNetworkPacketHandler
import com.cobblemon.mod.common.net.messages.client.orientation.ClientboundUpdateOrientationPacket
import net.minecraft.client.Minecraft

object ClientboundUpdateOrientationHandler : ClientNetworkPacketHandler<ClientboundUpdateOrientationPacket> {
    override fun handle(packet: ClientboundUpdateOrientationPacket, client: Minecraft) {
        val level = client.level ?: return
        val player = client.player ?: return
        val vehicle = level.getEntity(packet.entityId)
        val vehicleController = if (vehicle is OrientationControllable) vehicle.orientationController else return

        // If the client is also the driver of this entity then don't update it as the driver is the source
        // of truth on vehicle orientation updates.
        if (vehicle.controllingPassenger != player) {
            packet.active?.let { shouldUseCustomOrientation ->
                // Passenger look angles get seeded by the camera on its first rolling frame
                vehicle.orientationController.active = shouldUseCustomOrientation
            }
            vehicle.orientationController.updateOrientation { _ -> packet.orientation }
        }
    }
}
