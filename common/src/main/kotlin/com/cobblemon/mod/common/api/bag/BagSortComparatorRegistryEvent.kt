package com.cobblemon.mod.common.api.bag

import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.ItemStack

/**
 * Event to register code-based functions to define sorting order
 * Function compares 2 itemStacks, returns 0 if they are equal, less than 0
 */
class BagSortComparatorRegistryEvent {
    val comparators = mutableMapOf<ResourceLocation, Comparator<ItemStack>>()

    fun registerFunction(id: ResourceLocation, comparator: Comparator<ItemStack>) {
        comparators[id] = comparator
    }
}