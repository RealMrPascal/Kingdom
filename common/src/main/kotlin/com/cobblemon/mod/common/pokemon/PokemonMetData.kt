package com.cobblemon.mod.common.pokemon

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.Holder
import net.minecraft.world.level.biome.Biome
import java.time.LocalDate

/**
 * Stores information about the circumstances of a player's meeting with a [Pokemon]
 *
 * @param biome A [Holder] for the [Biome] the [Pokemon] was caught in
 * @param date A [LocalDate] of the real life date the [Pokemon] was caught
 * @param level The level the [Pokemon] was when caught
 */
data class PokemonMetData(
    val biome: Holder<Biome>,
    val date: LocalDate,
    val level: Int
) {
    companion object {
        private val LOCAL_DATE_CODEC: Codec<LocalDate> = Codec.STRING.xmap(
            LocalDate::parse,
            LocalDate::toString
        )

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
                    .forGetter { it.level }
            ).apply(instance) { biome, date, level ->
                PokemonMetData(
                    biome = biome,
                    date = date,
                    level = level
                )
            }
        }
    }
}
