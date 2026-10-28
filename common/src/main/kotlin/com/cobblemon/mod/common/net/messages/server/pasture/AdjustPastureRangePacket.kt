/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.net.messages.server.pasture

import com.cobblemon.mod.common.api.net.NetworkPacket
import com.cobblemon.mod.common.util.cobblemonResource
import net.minecraft.core.Direction
import net.minecraft.network.RegistryFriendlyByteBuf
import java.util.UUID

class AdjustPastureRangePacket(val pastureId: UUID, val direction: Direction, val increase: Boolean) : NetworkPacket<AdjustPastureRangePacket> {
    override val id = ID

    override fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeUUID(pastureId)
        buffer.writeEnum(direction)
        buffer.writeBoolean(increase)
    }

    companion object {
        val ID = cobblemonResource("adjust_pasture_range")
        fun decode(buffer: RegistryFriendlyByteBuf) = AdjustPastureRangePacket(
            buffer.readUUID(), buffer.readEnum(Direction::class.java), buffer.readBoolean()
        )
    }
}