package com.cobblemon.mod.common.api.bag

import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.util.cobblemonResource
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.CreativeModeTabs
import net.minecraft.world.item.ItemStack

object BagSortComparators {
    private val SORT_METHODS = mutableMapOf<ResourceLocation, Comparator<ItemStack>>()
    val ALPHABETICAL = cobblemonResource("alphabetical")
    val CREATIVE_MENU = cobblemonResource("creative_menu")

    fun registerComparator(type: ResourceLocation, comparator: Comparator<ItemStack>) {
        SORT_METHODS[type] = comparator
    }

    fun getComparator(type: ResourceLocation): Comparator<ItemStack>? {
        return SORT_METHODS[type]
    }

    fun setupComparators() {
        registerComparator(ALPHABETICAL, compareBy { it.displayName.toString() })
        registerComparator(CREATIVE_MENU, compareBy { CreativeModeTabs.searchTab().displayItems.indexOf(it) } )
        CobblemonEvents.BAG_SORTING_REGISTRATION.post(BagSortComparatorRegistryEvent()) { event ->
            event.comparators.forEach { (type, comparator) -> registerComparator(type, comparator) }
        }
    }
}