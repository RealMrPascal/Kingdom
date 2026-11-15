/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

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