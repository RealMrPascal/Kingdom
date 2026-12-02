package com.cobblemon.mod.common.net.messages.server.pokeradar

import com.cobblemon.mod.common.api.net.NetworkPacket
import com.cobblemon.mod.common.pokeradar.PokeRadarPage
import com.cobblemon.mod.common.util.cobblemonResource
import net.minecraft.network.RegistryFriendlyByteBuf

class PokeRadarSettingsPacket(val page: PokeRadarPage, val muted: Boolean) : NetworkPacket<PokeRadarSettingsPacket> {
	override val id = ID
	override fun encode(buffer: RegistryFriendlyByteBuf) {
		buffer.writeEnum(page)
		buffer.writeBoolean(muted)
	}

	companion object {
		val ID = cobblemonResource("poke_radar_settings")
		fun decode(buffer: RegistryFriendlyByteBuf) =
			PokeRadarSettingsPacket(buffer.readEnum(PokeRadarPage::class.java), buffer.readBoolean())
	}
}
