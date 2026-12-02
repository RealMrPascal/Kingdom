/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.net.messages.client.pokeradar

import com.cobblemon.mod.common.api.net.NetworkPacket
import com.cobblemon.mod.common.util.cobblemonResource
import net.minecraft.network.RegistryFriendlyByteBuf

class PokeRadarSyncPacket(val json: String) : NetworkPacket<PokeRadarSyncPacket> {
    override val id = ID
    override fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeUtf(json, MAX_LENGTH)
    }

    companion object {
        const val MAX_LENGTH = 1 shl 20
        val ID = cobblemonResource("poke_radar_sync")
        fun decode(buffer: RegistryFriendlyByteBuf) = PokeRadarSyncPacket(buffer.readUtf(MAX_LENGTH))
    }
}
