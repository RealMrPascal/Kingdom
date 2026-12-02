package com.cobblemon.mod.common.client.net.pokeradar

import com.cobblemon.mod.common.api.net.ClientNetworkPacketHandler
import com.cobblemon.mod.common.client.gui.pokeradar.PokeRadarGUI
import com.cobblemon.mod.common.client.pokeradar.ClientPokeRadar
import com.cobblemon.mod.common.net.messages.client.pokeradar.PokeRadarSyncPacket
import com.cobblemon.mod.common.pokeradar.PokeRadarState
import net.minecraft.client.Minecraft

object PokeRadarSyncHandler : ClientNetworkPacketHandler<PokeRadarSyncPacket> {
	override fun handle(packet: PokeRadarSyncPacket, client: Minecraft) {
		ClientPokeRadar.onSync(PokeRadarState.fromJson(packet.json))
		(client.screen as? PokeRadarGUI)?.onDataChanged()
	}
}