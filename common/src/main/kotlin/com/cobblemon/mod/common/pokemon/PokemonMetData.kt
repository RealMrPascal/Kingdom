/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.pokemon

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.Holder
import net.minecraft.util.StringRepresentable
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.biome.Biome
import java.time.LocalDate
import java.time.ZoneId


enum class PokemonMetDataVariant(private val string: String) : StringRepresentable {
    STANDARD("standard"),
    STARTER("starter");

    override fun getSerializedName(): String {
        return string
    }

    companion object {
        fun getFromName(name: String): PokemonMetDataVariant? {
            return entries.firstOrNull { it.string == name }
        }
    }
}

/**
 * Stores information about the circumstances of a player's meeting with a [Pokemon]
 *
 * @param biome A [Holder] for the [Biome] the [Pokemon] was caught in
 * @param date A [LocalDate] of the real life date the [Pokemon] was caught
 * @param level The level the [Pokemon] was when caught
 * @param variant The text variant to display. Defaults to [PokemonMetDataVariant.STANDARD]
 */
@ConsistentCopyVisibility
data class PokemonMetData private constructor(
    val biome: Holder<Biome>,
    val date: LocalDate,
    val level: Int,
    val variant: PokemonMetDataVariant = PokemonMetDataVariant.STANDARD
) {
    companion object {
        private val LOCAL_DATE_CODEC: Codec<LocalDate> = Codec.STRING.xmap(
            LocalDate::parse,
            LocalDate::toString
        )

        fun create(player: Player, pokemon: Pokemon, variant: PokemonMetDataVariant = PokemonMetDataVariant.STANDARD): PokemonMetData {
            return PokemonMetData(
                player.level().getBiome(player.blockPosition()),
                LocalDate.now(ZoneId.systemDefault()),
                pokemon.level, variant
            )
        }

        val CODEC: Codec<PokemonMetData> = RecordCodecBuilder.create { instance ->
            instance.group(
                Biome.CODEC
                    .fieldOf("biome")
                    .forGetter { it.biome },
                LOCAL_DATE_CODEC
                    .fieldOf("date")
                    .forGetter { it.date },
                Codec.INT
                    .fieldOf("level")
                    .forGetter { it.level },
                Codec.STRING
                    .fieldOf("variant")
                    .forGetter { it.variant.serializedName }
            ).apply(instance) { biome, date, level, variant ->
                PokemonMetData(
                    biome = biome,
                    date = date,
                    level = level,
                    variant = PokemonMetDataVariant.getFromName(variant) ?: PokemonMetDataVariant.STANDARD
                )
            }
        }
    }
}
