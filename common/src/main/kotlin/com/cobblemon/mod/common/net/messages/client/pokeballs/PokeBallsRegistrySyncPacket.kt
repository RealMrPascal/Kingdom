/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.net.messages.client.pokeballs

import com.cobblemon.mod.common.api.pokeball.PokeBalls
import com.cobblemon.mod.common.net.messages.client.data.DataRegistrySyncPacket
import com.cobblemon.mod.common.pokeball.PokeBall
import com.cobblemon.mod.common.util.adapters.CobblemonCatchRateModifierAdapter
import com.cobblemon.mod.common.util.adapters.RegistryAccessResolver
import com.cobblemon.mod.common.util.cobblemonResource
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.resources.ResourceLocation
import java.awt.Color

class PokeBallsRegistrySyncPacket(balls: Map<ResourceLocation, PokeBall>) : DataRegistrySyncPacket<PokeBall, PokeBallsRegistrySyncPacket>(balls.values) {

    companion object {
        val ID = cobblemonResource("poke_balls")

        fun decode(buffer: RegistryFriendlyByteBuf): PokeBallsRegistrySyncPacket {
            return PokeBallsRegistrySyncPacket(emptyMap()).apply { decodeBuffer(buffer) }
        }
    }

    override val id = ID

    override fun encodeEntry(buffer: RegistryFriendlyByteBuf, entry: PokeBall) {
        buffer.writeResourceLocation(entry.name)
        buffer.writeResourceLocation(entry.model2d)
        buffer.writeResourceLocation(entry.model3d)
        buffer.writeFloat(entry.throwPower)
        buffer.writeFloat(entry.waterDragValue)
        buffer.writeBoolean(entry.ancient)
        buffer.writeInt(entry.beamColor.rgb)
        CobblemonCatchRateModifierAdapter.encode(entry.catchRateModifier, buffer)
    }

    override fun decodeEntry(buffer: RegistryFriendlyByteBuf): PokeBall {
        val name = buffer.readResourceLocation()
        val model2d = buffer.readResourceLocation()
        val model3d = buffer.readResourceLocation()
        val throwPower = buffer.readFloat()
        val waterDrag = buffer.readFloat()
        val ancient = buffer.readBoolean()
        val color = Color(buffer.readInt())
        val catchRateModifier = CobblemonCatchRateModifierAdapter.decode(buffer)

        return PokeBall(
            name = name,
            model2d = model2d,
            model3d = model3d,
            throwPower = throwPower,
            waterDragValue = waterDrag,
            ancient = ancient,
            beamColor = color,
            catchRateModifier = catchRateModifier,
            effects = listOf(),
        )
    }

    override fun synchronizeDecoded(entries: Collection<PokeBall>) {
        PokeBalls.reload(entries.associateBy { it.name }, RegistryAccessResolver.getAccess())
    }
}
