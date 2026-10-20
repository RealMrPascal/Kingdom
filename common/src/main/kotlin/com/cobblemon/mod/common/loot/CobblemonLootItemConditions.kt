package com.cobblemon.mod.common.loot

import com.cobblemon.mod.common.loot.conditions.BiomeLootItemCondition
import com.cobblemon.mod.common.loot.conditions.PokemonPropertiesLootItemCondition
import com.cobblemon.mod.common.util.cobblemonResource
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType

object CobblemonLootItemConditions {

    @JvmField
    val POKEMON_PROPERTIES_CONDITION = Registry.register(
        BuiltInRegistries.LOOT_CONDITION_TYPE,
        cobblemonResource("pokemon_properties"),
        LootItemConditionType(PokemonPropertiesLootItemCondition.CODEC)
    )

    @JvmField
    val BIOME_CONDITION = Registry.register(
        BuiltInRegistries.LOOT_CONDITION_TYPE,
        cobblemonResource("biome"),
        LootItemConditionType(BiomeLootItemCondition.CODEC)
    )

    fun touch() = Unit

}