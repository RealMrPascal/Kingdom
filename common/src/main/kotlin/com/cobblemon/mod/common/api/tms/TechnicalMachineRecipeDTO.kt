/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.tms

import com.google.gson.annotations.SerializedName
import net.minecraft.core.HolderLookup
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.tags.TagKey
import net.minecraft.world.item.Items
import net.minecraft.world.item.crafting.Ingredient

/**
 * DTO used for [TechnicalMachineRecipe] JSON loading because Gson cannot deserialize Minecraft Ingredients.
 */
data class TechnicalMachineRecipeDTO(
    val item: Identifier?,
    val tag: Identifier?,
    @SerializedName("count") private val _count: Int?,
) {
    private val count: Int
        get() = _count ?: 1

    fun toTechnicalMachineRecipe(registry: HolderLookup.Provider): TechnicalMachineRecipe {
        val ingredient = when {
            item != null ->
                Ingredient.of(
                    registry.lookup(Registries.ITEM).get().get(ResourceKey.create(Registries.ITEM, item)).get().value()
                )

            tag != null ->
                Ingredient.of(
                    Items.STICK
                    //registry.lookup(Registries.ITEM).get().get(TagKey.create(Registries.ITEM, tag)).get().stream().map { it.value() }
                )

            else ->
                error("Recipe entry must define either 'item' or 'tag'")
        }

        return TechnicalMachineRecipe(
            ingredient = ingredient,
            count = count
        )
    }
}