package com.cobblemon.mod.common.loot.conditions

import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.loot.CobblemonLootItemConditions
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.world.level.storage.loot.LootContext
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType

class PokemonPropertiesLootItemCondition(
    val properties: PokemonProperties
) : LootItemCondition {
    override fun getType(): LootItemConditionType {
        return CobblemonLootItemConditions.POKEMON_PROPERTIES_CONDITION
    }

    override fun test(t: LootContext): Boolean {
        val pokemon = t.getParamOrNull(LootContextParams.THIS_ENTITY) as? PokemonEntity ?: return false
        return properties.matches(pokemon)
    }

    companion object {
        val CODEC: MapCodec<PokemonPropertiesLootItemCondition> = RecordCodecBuilder.mapCodec { instance ->
            instance.group(
                PokemonProperties.CODEC.fieldOf("properties")
                    .forGetter(PokemonPropertiesLootItemCondition::properties)
            ).apply(instance, ::PokemonPropertiesLootItemCondition)
        }
    }
}