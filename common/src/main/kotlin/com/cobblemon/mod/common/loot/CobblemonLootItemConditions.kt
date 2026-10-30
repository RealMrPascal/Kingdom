package com.cobblemon.mod.common.loot

import com.cobblemon.mod.common.loot.conditions.BiomeLootItemCondition
import com.cobblemon.mod.common.loot.conditions.PokemonPropertiesLootItemCondition
import com.cobblemon.mod.common.platform.PlatformRegistry
import com.cobblemon.mod.common.util.cobblemonResource
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType

object CobblemonLootItemConditions :
    PlatformRegistry<Registry<LootItemConditionType>, ResourceKey<Registry<LootItemConditionType>>, LootItemConditionType>() {

    @JvmField
    val POKEMON_PROPERTIES_CONDITION = create(
        cobblemonResource("pokemon_properties"),
        LootItemConditionType(PokemonPropertiesLootItemCondition.CODEC)
    )

    @JvmField
    val BIOME_CONDITION = create(
        cobblemonResource("biome"),
        LootItemConditionType(BiomeLootItemCondition.CODEC)
    )

    fun touch() = Unit

    override val registry: Registry<LootItemConditionType>
        get() = BuiltInRegistries.LOOT_CONDITION_TYPE
    override val resourceKey: ResourceKey<Registry<LootItemConditionType>>
        get() = Registries.LOOT_CONDITION_TYPE

}