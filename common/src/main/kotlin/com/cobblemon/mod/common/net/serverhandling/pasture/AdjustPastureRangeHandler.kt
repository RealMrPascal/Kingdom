/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.net.serverhandling.pasture

import com.cobblemon.mod.common.api.net.ServerNetworkPacketHandler
import com.cobblemon.mod.common.api.pasture.PastureLinkManager
import com.cobblemon.mod.common.api.pasture.PastureRange
import com.cobblemon.mod.common.block.entity.PokemonPastureBlockEntity
import com.cobblemon.mod.common.net.messages.client.pasture.UpdatePastureRangePacket
import com.cobblemon.mod.common.net.messages.server.pasture.AdjustPastureRangePacket
import net.minecraft.core.Direction
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer

object AdjustPastureRangeHandler : ServerNetworkPacketHandler<AdjustPastureRangePacket> {
    override fun handle(packet: AdjustPastureRangePacket, server: MinecraftServer, player: ServerPlayer) {
        val link = PastureLinkManager.getLinkByPlayer(player) ?: return
        if (link.linkId != packet.pastureId || packet.direction.axis == Direction.Axis.Y) return
        val pasture = player.serverLevel().getBlockEntity(link.pos) as? PokemonPastureBlockEntity ?: return
        val range = pasture.getRange().adjusted(packet.direction, if (packet.increase) 1 else -1)
        if (!range.isValid(PastureRange.MAX_DISTANCE)) {
            UpdatePastureRangePacket(link.linkId, pasture.getRange()).sendToPlayer(player)
            return
        }
        pasture.setRange(range)
        for (viewer in player.serverLevel().players()) {
            val viewerLink = PastureLinkManager.getLinkByPlayer(viewer) ?: continue
            if (viewerLink.pos == link.pos && viewerLink.dimension == link.dimension) {
                UpdatePastureRangePacket(viewerLink.linkId, range).sendToPlayer(viewer)
            }
        }
    }
}
