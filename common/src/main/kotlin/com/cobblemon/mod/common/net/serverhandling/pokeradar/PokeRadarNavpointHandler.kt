/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.net.serverhandling.pokeradar

import com.cobblemon.mod.common.api.net.ServerNetworkPacketHandler
import com.cobblemon.mod.common.net.messages.server.pokeradar.PokeRadarNavpointPacket
import com.cobblemon.mod.common.pokeradar.PokeRadarManager
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer

object PokeRadarNavpointHandler : ServerNetworkPacketHandler<PokeRadarNavpointPacket> {
	override fun handle(packet: PokeRadarNavpointPacket, server: MinecraftServer, player: ServerPlayer) =
		when (packet.action) {
			PokeRadarNavpointPacket.Action.SAVE -> PokeRadarManager.saveNavpoint(player, packet.navpoint)
			PokeRadarNavpointPacket.Action.DELETE -> PokeRadarManager.deleteNavpoint(player, packet.navpoint.id)
			PokeRadarNavpointPacket.Action.UPLOAD -> PokeRadarManager.uploadNavpoint(player, packet.navpoint.id)
		}
}
