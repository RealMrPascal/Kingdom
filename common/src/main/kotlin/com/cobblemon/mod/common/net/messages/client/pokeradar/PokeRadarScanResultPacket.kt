/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.net.messages.client.pokeradar

import com.cobblemon.mod.common.api.net.NetworkPacket
import com.cobblemon.mod.common.pokeradar.RadarEntry
import com.cobblemon.mod.common.util.cobblemonResource
import net.minecraft.network.RegistryFriendlyByteBuf

class PokeRadarScanResultPacket(val fishing: Boolean, val entries: List<RadarEntry>) : NetworkPacket<PokeRadarScanResultPacket> {
    override val id = ID

    override fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeBoolean(fishing)
        buffer.writeVarInt(entries.size)
        entries.forEach { it.encode(buffer) }
    }

    companion object {
        val ID = cobblemonResource("poke_radar_scan_result")
        fun decode(buffer: RegistryFriendlyByteBuf): PokeRadarScanResultPacket {
            val fishing = buffer.readBoolean()
            return PokeRadarScanResultPacket(fishing, List(buffer.readVarInt()) { RadarEntry.decode(buffer) })
        }
    }
}
