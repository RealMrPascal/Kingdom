package com.cobblemon.mod.common.api.bag

import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.util.cobblemonResource
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.CreativeModeTabs
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack

object BagSortComparators {
    private val SORT_METHODS = mutableMapOf<ResourceLocation, Comparator<ItemStack>>()

    val INPUT_ORDER = cobblemonResource("input_order")
    val ALPHABETICAL = cobblemonResource("alphabetical")
    val CREATIVE_MENU = cobblemonResource("creative_menu")

    val DEFAULT_SORT = CREATIVE_MENU

    fun registerComparator(type: ResourceLocation, comparator: Comparator<ItemStack>) {
        SORT_METHODS[type] = comparator
    }

    fun getComparator(type: ResourceLocation): Comparator<ItemStack>? {
        return SORT_METHODS[type]
    }

    private val creativeItemOrder: Map<Item, Int> by lazy {
        buildMap {
            CreativeModeTabs.searchTab().displayItems.forEachIndexed { index, stack ->
                getOrPut(stack.item) { index }
            }
        }
    }

    fun setupComparators() {
        registerComparator(ALPHABETICAL, compareBy { it.displayName.toString() })
        registerComparator(CREATIVE_MENU, compareBy { creativeItemOrder[it.item] ?: Int.MAX_VALUE })
        registerComparator(INPUT_ORDER, compareBy { null })
        CobblemonEvents.BAG_SORTING_REGISTRATION.post(BagSortComparatorRegistryEvent()) { event ->
            event.comparators.forEach { (type, comparator) -> registerComparator(type, comparator) }
        }
    }
}