package com.cobblemon.mod.common.net.messages.server.pokeradar

import com.cobblemon.mod.common.api.net.NetworkPacket
import com.cobblemon.mod.common.pokeradar.Navpoint
import com.cobblemon.mod.common.pokeradar.PokeRadarState
import com.cobblemon.mod.common.util.cobblemonResource
import net.minecraft.network.RegistryFriendlyByteBuf

class PokeRadarNavpointPacket(val action: Action, val navpoint: Navpoint) : NetworkPacket<PokeRadarNavpointPacket> {
	enum class Action { SAVE, DELETE, UPLOAD }

	override val id = ID
	override fun encode(buffer: RegistryFriendlyByteBuf) {
		buffer.writeEnum(action)
		buffer.writeUtf(PokeRadarState.GSON.toJson(navpoint))
	}

	companion object {
		val ID = cobblemonResource("poke_radar_navpoint")
		fun decode(buffer: RegistryFriendlyByteBuf) = PokeRadarNavpointPacket(
			buffer.readEnum(Action::class.java),
			PokeRadarState.GSON.fromJson(buffer.readUtf(), Navpoint::class.java)
		)
	}
}
