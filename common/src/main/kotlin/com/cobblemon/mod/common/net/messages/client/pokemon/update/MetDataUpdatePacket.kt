package com.cobblemon.mod.common.net.messages.client.pokemon.update

import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.pokemon.PokemonMetData
import com.cobblemon.mod.common.util.cobblemonResource
import net.minecraft.core.registries.Registries
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import java.time.Instant
import java.time.ZoneId
import kotlin.jvm.optionals.getOrNull

class MetDataUpdatePacket(pokemon: () -> Pokemon?, value: PokemonMetData): SingleUpdatePacket<PokemonMetData, MetDataUpdatePacket>(pokemon, value) {
    override val id = ID

    override fun encodeValue(buffer: RegistryFriendlyByteBuf) {
        val biome = value.biome.unwrapKey().getOrNull()
            ?: ResourceKey.create(Registries.BIOME, ResourceLocation.parse("minecraft:plains"))
        buffer.writeResourceKey(biome)
        buffer.writeLong(value.date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())
        buffer.writeInt(value.level)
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
            val biomeKey = buffer.readResourceKey(Registries.BIOME)
            val dateTime = buffer.readLong()
            val date = Instant.ofEpochMilli(dateTime).atZone(ZoneId.systemDefault()).toLocalDate()
            val level = buffer.readInt()
            val biome = buffer.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(biomeKey)
            return MetDataUpdatePacket(pokemon, PokemonMetData(biome, date, level))
        }
    }
}