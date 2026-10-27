package com.cobblemon.mod.common.pokemon

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.Holder
import net.minecraft.world.level.biome.Biome
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Optional

/**
 * Stores information about the circumstances of a player's meeting with a [Pokemon]
 *
 * @param biome A [Holder] for the [Biome] the [Pokemon] was caught in
 * @param date A [LocalDate] of the real life date the [Pokemon] was caught
 * @param level The level the [Pokemon] was when caught
 */
data class PokemonMetData(
    val biome: Holder<Biome>? = null,
    val date: LocalDate? = null,
    val level: Int? = null
) {
    companion object {
        private val LOCAL_DATE_CODEC: Codec<LocalDate> = Codec.STRING.xmap(
            LocalDate::parse,
            LocalDate::toString
        )

        val CODEC: Codec<PokemonMetData> = RecordCodecBuilder.create { instance ->
            instance.group(
                Biome.CODEC
                    .optionalFieldOf("biome")
                    .forGetter { Optional.ofNullable(it.biome) },
                LOCAL_DATE_CODEC
                    .optionalFieldOf("date")
                    .forGetter { Optional.ofNullable(it.date) },
                Codec.INT
                    .optionalFieldOf("level")
                    .forGetter { Optional.ofNullable(it.level) }
            ).apply(instance) { biome, date, level ->
                PokemonMetData(
                    biome = biome.orElse(null),
                    date = date.orElse(null),
                    level = level.orElse(null)
                )
            }
        }
    }
}
