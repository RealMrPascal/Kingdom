/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.mechanics

import com.cobblemon.mod.common.util.readList
import com.cobblemon.mod.common.util.readString
import com.cobblemon.mod.common.util.writeCollection
import com.cobblemon.mod.common.util.writeMap
import com.cobblemon.mod.common.util.writeString
import net.minecraft.network.RegistryFriendlyByteBuf

/**
 * Settings for the mechanic that handles goat horn dropping.
 *
 * @author whatsy
 * @since December 3rd 2026
 */
class GoatHornsMechanic {
    var includedPokemon = listOf(
        "cobblemon:skiddo",
        "cobblemon:gogoat"
    )
    var onlyRegrowWhenSentOut = false
    var regrowthSeconds = 1200
    var aspectThresholds = mapOf<Int, String>()

    fun getAspects(regrowthSeconds: Int, right: Boolean): Set<String> {
        val returnVal = aspectThresholds
            .filter { regrowthSeconds < it.key }
            .map { it.value }
            .toSet()
        return if (!right) returnVal else returnVal.map { "$it-right" }.toSet()

    }

    fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeCollection(includedPokemon) { _, pokemon -> buffer.writeString(pokemon) }
        buffer.writeBoolean(onlyRegrowWhenSentOut)
        buffer.writeVarInt(regrowthSeconds)
        buffer.writeMap(
            aspectThresholds,
            { _, threshold -> buffer.writeVarInt(threshold) },
            { _, aspect -> buffer.writeString(aspect) }
        )
    }

    companion object {
        fun decode(buffer: RegistryFriendlyByteBuf): GoatHornsMechanic {
            val includedPokemon = buffer.readList { it.readString() }
            val onlyRegrowWhenSentOut = buffer.readBoolean()
            val regrowthSeconds = buffer.readVarInt()
            val aspectThresholds = buffer.readMap(
                { buffer.readVarInt() },
                { buffer.readString() }
            )

            return GoatHornsMechanic().apply {
                this.includedPokemon = includedPokemon
                this.onlyRegrowWhenSentOut = onlyRegrowWhenSentOut
                this.regrowthSeconds = regrowthSeconds
                this.aspectThresholds = aspectThresholds
            }
        }
    }
}
