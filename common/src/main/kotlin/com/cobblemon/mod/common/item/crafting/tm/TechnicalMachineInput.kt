package com.cobblemon.mod.common.item.crafting.tm

import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.RecipeInput

class TechnicalMachineInput(val components: List<ItemStack>): RecipeInput {
    override fun getItem(index: Int): ItemStack {
        return components.elementAtOrNull(index) ?: ItemStack.EMPTY
    }

    override fun size(): Int {
        return components.size
    }
}