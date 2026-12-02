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
