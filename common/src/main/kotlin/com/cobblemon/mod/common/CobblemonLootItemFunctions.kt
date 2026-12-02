package com.cobblemon.mod.common

import com.cobblemon.mod.common.loot.SetNavChipDestinationFunction
import com.cobblemon.mod.common.platform.PlatformRegistry
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType

object CobblemonLootItemFunctions : PlatformRegistry<Registry<LootItemFunctionType<*>>, ResourceKey<Registry<LootItemFunctionType<*>>>, LootItemFunctionType<*>>() {
    override val registry: Registry<LootItemFunctionType<*>> = BuiltInRegistries.LOOT_FUNCTION_TYPE
    override val resourceKey: ResourceKey<Registry<LootItemFunctionType<*>>> = Registries.LOOT_FUNCTION_TYPE

    @JvmField
    val SET_NAV_CHIP_DESTINATION = create("set_nav_chip_destination", SetNavChipDestinationFunction.TYPE)
}