/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.net.messages.server.pokeradar

import com.cobblemon.mod.common.api.net.NetworkPacket
import com.cobblemon.mod.common.pokeradar.PokeRadarState
import com.cobblemon.mod.common.pokeradar.TrackingQuery
import com.cobblemon.mod.common.util.cobblemonResource
import net.minecraft.network.RegistryFriendlyByteBuf

class PokeRadarTrackingPacket(val query: TrackingQuery?) : NetworkPacket<PokeRadarTrackingPacket> {
	override val id = ID
	override fun encode(buffer: RegistryFriendlyByteBuf) {
		buffer.writeNullable(query) { buf, q -> buf.writeUtf(PokeRadarState.GSON.toJson(q)) }
	}

	companion object {
		val ID = cobblemonResource("poke_radar_tracking")
		fun decode(buffer: RegistryFriendlyByteBuf) = PokeRadarTrackingPacket(
			buffer.readNullable { PokeRadarState.GSON.fromJson(it.readUtf(), TrackingQuery::class.java) }
		)
	}
}
