/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.net.serverhandling.pokeradar

import com.cobblemon.mod.common.api.net.ServerNetworkPacketHandler
import com.cobblemon.mod.common.net.messages.server.pokeradar.PokeRadarTrackingPacket
import com.cobblemon.mod.common.pokeradar.PokeRadarManager
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer

object PokeRadarTrackingHandler : ServerNetworkPacketHandler<PokeRadarTrackingPacket> {
	override fun handle(packet: PokeRadarTrackingPacket, server: MinecraftServer, player: ServerPlayer) =
		PokeRadarManager.setTracking(player, packet.query)
}
