package com.cobblemon.mod.common.net.messages.client.pokemon.update

import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.pokemon.PokemonMetData
import com.cobblemon.mod.common.util.cobblemonResource
import com.cobblemon.mod.common.util.writeString
import net.minecraft.core.registries.Registries
import net.minecraft.network.RegistryFriendlyByteBuf
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import kotlin.jvm.optionals.getOrNull

class MetDataUpdatePacket(pokemon: () -> Pokemon?, value: PokemonMetData): SingleUpdatePacket<PokemonMetData, MetDataUpdatePacket>(pokemon, value) {
    override val id = ID

    override fun encodeValue(buffer: RegistryFriendlyByteBuf) {
        val biome = value.biome?.unwrapKey()?.getOrNull()
        buffer.writeNullable(biome) { _, v -> buffer.writeResourceKey(v) }
        buffer.writeNullable(value.date?.atStartOfDay(ZoneId.systemDefault())?.toInstant()?.toEpochMilli()) { _, v -> buffer.writeLong(v) }
        buffer.writeNullable(value.level) { _, v -> buffer.writeInt(v) }
    }

    override fun set(
        pokemon: Pokemon,
        value: PokemonMetData
    ) {
        pokemon.metData = value
    }

    companion object {
        val ID = cobblemonResource("met_data_update")
        fun decode(buffer: RegistryFriendlyByteBuf): MetDataUpdatePacket {
            val pokemon = decodePokemon(buffer)
            val biomeKey = buffer.readNullable { buffer.readResourceKey(Registries.BIOME) }
            val dateTime = buffer.readNullable { buffer.readLong() }
            val date = dateTime?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() }
            val level = buffer.readNullable { buffer.readInt() }
            val biome = if (biomeKey != null) {
                buffer.registryAccess().lookupOrThrow(Registries.BIOME)
                    .get(biomeKey).orElse(null)
            } else null
            return MetDataUpdatePacket(pokemon, PokemonMetData(biome, date, level))
        }
    }
}