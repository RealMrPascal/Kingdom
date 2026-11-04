package com.cobblemon.mod.common.item.crafting.washer

import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.item.crafting.RecipeInput

class WasherInput(
    val item: ItemStack = ItemStack.EMPTY
) : RecipeInput {

    override fun getItem(index: Int): ItemStack? {
        return if (index == 0) item else null
    }

    override fun size() = 1
}