package com.cobblemon.mod.common.net.serverhandling.pokeradar

import com.cobblemon.mod.common.api.net.ServerNetworkPacketHandler
import com.cobblemon.mod.common.net.messages.server.pokeradar.PokeRadarSettingsPacket
import com.cobblemon.mod.common.pokeradar.PokeRadarManager
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer

object PokeRadarSettingsHandler : ServerNetworkPacketHandler<PokeRadarSettingsPacket> {
	override fun handle(packet: PokeRadarSettingsPacket, server: MinecraftServer, player: ServerPlayer) =
		PokeRadarManager.updateSettings(player, packet.page, packet.muted)
}
