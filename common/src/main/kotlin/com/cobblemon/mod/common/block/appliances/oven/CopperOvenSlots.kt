/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.block.appliances.oven

import com.cobblemon.mod.common.CobblemonItemComponents
import com.cobblemon.mod.common.CobblemonSounds
import net.minecraft.sounds.SoundSource
import net.minecraft.world.Container
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.CraftingContainer
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack

abstract class OvenInputSlot(
    container: Container, slot: Int, x: Int, y: Int, val menu: CopperOvenMenu
) : Slot(container, slot, x, y) {
    val containerSlotIndex = slot

    override fun setChanged() {
        super.setChanged()
        this.menu.slotsChanged(this.container)
    }
}

class OvenSeasoningSlot(menu: CopperOvenMenu, container: Container, slot: Int, x: Int, y: Int) : OvenInputSlot(container, slot, x, y, menu) {
    override fun mayPlace(stack: ItemStack): Boolean {
        val recipe = menu.currentActiveRecipe?.value() ?: return false
        return stack.`is`(recipe.seasoningTag) && super.mayPlace(stack)
    }
}

class OvenIngredientSlot(container: Container, slot: Int, x: Int, y: Int, menu: CopperOvenMenu) : OvenInputSlot(container, slot, x, y, menu) {
    override fun mayPlace(stack: ItemStack): Boolean {
        return !this.menu.isSlotDisabled(this.containerSlotIndex) && super.mayPlace(stack)
    }
}
