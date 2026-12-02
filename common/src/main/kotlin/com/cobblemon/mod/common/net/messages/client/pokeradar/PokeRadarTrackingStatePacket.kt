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
import net.minecraft.world.phys.Vec3

class PokeRadarTrackingStatePacket(
    val active: Boolean,
    val found: Boolean,
    val navpoint: Boolean = false,
    val pos: Vec3 = Vec3.ZERO
) : NetworkPacket<PokeRadarTrackingStatePacket> {
    override val id = ID
    override fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeBoolean(active)
        buffer.writeBoolean(found)
        buffer.writeBoolean(navpoint)
        buffer.writeVec3(pos)
    }

    companion object {
        val ID = cobblemonResource("poke_radar_tracking_state")
        fun decode(buffer: RegistryFriendlyByteBuf) =
            PokeRadarTrackingStatePacket(buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean(), buffer.readVec3())
    }
}
