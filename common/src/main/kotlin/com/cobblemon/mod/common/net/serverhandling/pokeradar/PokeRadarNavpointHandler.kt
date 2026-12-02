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
