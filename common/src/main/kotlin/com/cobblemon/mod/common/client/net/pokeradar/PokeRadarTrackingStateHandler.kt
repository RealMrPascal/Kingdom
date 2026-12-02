package com.cobblemon.mod.common.client.net.pokeradar

import com.cobblemon.mod.common.api.net.ClientNetworkPacketHandler
import com.cobblemon.mod.common.client.gui.pokeradar.PokeRadarGUI
import com.cobblemon.mod.common.client.pokeradar.ClientPokeRadar
import com.cobblemon.mod.common.net.messages.client.pokeradar.PokeRadarTrackingStatePacket
import net.minecraft.client.Minecraft

object PokeRadarTrackingStateHandler : ClientNetworkPacketHandler<PokeRadarTrackingStatePacket> {
	override fun handle(packet: PokeRadarTrackingStatePacket, client: Minecraft) {
		val wasActive = ClientPokeRadar.trackingActive
		ClientPokeRadar.onTrackingState(packet.active, packet.found, packet.navpoint, packet.pos)
		if (wasActive != packet.active) (client.screen as? PokeRadarGUI)?.onDataChanged()
	}
}