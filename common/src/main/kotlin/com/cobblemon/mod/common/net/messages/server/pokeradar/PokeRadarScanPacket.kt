/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.net.messages.server.pokeradar

import com.cobblemon.mod.common.api.net.NetworkPacket
import com.cobblemon.mod.common.util.cobblemonResource
import net.minecraft.network.RegistryFriendlyByteBuf

class PokeRadarScanPacket(val fishing: Boolean, val lureLevel: Int) : NetworkPacket<PokeRadarScanPacket> {
	override val id = ID
	override fun encode(buffer: RegistryFriendlyByteBuf) {
		buffer.writeBoolean(fishing)
		buffer.writeVarInt(lureLevel)
	}

	companion object {
		val ID = cobblemonResource("poke_radar_scan")
		fun decode(buffer: RegistryFriendlyByteBuf) = PokeRadarScanPacket(buffer.readBoolean(), buffer.readVarInt())
	}
}
