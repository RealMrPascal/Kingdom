/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.net.messages.client.ui

import com.cobblemon.mod.common.api.net.NetworkPacket
import com.cobblemon.mod.common.api.tms.TechnicalMachine
import com.cobblemon.mod.common.api.tms.TechnicalMachines
import com.cobblemon.mod.common.item.crafting.tm.TechnicalMachineIngredient
import com.cobblemon.mod.common.util.cobblemonResource
import com.cobblemon.mod.common.util.readList
import com.cobblemon.mod.common.util.writeCollection
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.world.item.crafting.Ingredient

class SynchronizeActiveTMPacket(val tm: TechnicalMachine?, val ingredients: List<TechnicalMachineIngredient>): NetworkPacket<SynchronizeActiveTMPacket> {
    override val id = ID

    override fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeNullable(tm?.id) { pb, value -> pb.writeIdentifier(value) }
        buffer.writeCollection(ingredients) { _, value ->
            buffer.writeInt(value.count)
            Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, value.item)
        }
    }

    companion object {
        val ID = cobblemonResource("synchronize_active_tm")
        fun decode(buffer: RegistryFriendlyByteBuf): SynchronizeActiveTMPacket {
            val identifier = buffer.readNullable { it.readIdentifier() }
            val ingredients = buffer.readList {
                TechnicalMachineIngredient(buffer.readInt(), Ingredient.CONTENTS_STREAM_CODEC.decode(buffer))
            }
            if (identifier == null) return SynchronizeActiveTMPacket(null, emptyList())
            val tm = TechnicalMachines.tmMap[identifier]
            return SynchronizeActiveTMPacket(tm, ingredients)
        }
    }
}