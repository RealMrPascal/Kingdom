/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.item.crafting.washer

import com.cobblemon.mod.common.CobblemonRecipeSerializers
import com.cobblemon.mod.common.CobblemonRecipeTypes
import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.component.DataComponents
import net.minecraft.core.HolderLookup
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.item.crafting.Recipe
import net.minecraft.world.item.crafting.RecipeSerializer
import net.minecraft.world.level.Level

class WasherRecipe(
    val input: Ingredient,
    val result: ItemStack,
    val preserveInputComponents: Boolean = false,
    val removeDyedColor: Boolean = false
) : Recipe<WasherInput> {

    override fun getType() = CobblemonRecipeTypes.WASHER
    override fun canCraftInDimensions(width: Int, height: Int) = true
    override fun assemble(input: WasherInput, registries: HolderLookup.Provider): ItemStack {
        val output = if (preserveInputComponents) {
            input.item.transmuteCopy(result.item, result.count)
        } else {
            result.copy()
        }
        if (removeDyedColor) {
            output.remove(DataComponents.DYED_COLOR)
        }
        return output
    }
    override fun getSerializer() = CobblemonRecipeSerializers.WASHER
    override fun getResultItem(registries: HolderLookup.Provider): ItemStack = result.copy()
    override fun matches(input: WasherInput, level: Level) =
        this.input.test(input.item) && (!removeDyedColor || input.item.has(DataComponents.DYED_COLOR))

    class Serializer : RecipeSerializer<WasherRecipe> {
        companion object {
            val CODEC: MapCodec<WasherRecipe> = RecordCodecBuilder.mapCodec { instance ->
                instance.group(
                    Ingredient.CODEC.fieldOf("input").forGetter { recipe -> recipe.input },
                    ItemStack.STRICT_CODEC.fieldOf("result").forGetter { recipe -> recipe.result },
                    Codec.BOOL.optionalFieldOf("preserve_input_components", false)
                        .forGetter { recipe -> recipe.preserveInputComponents },
                    Codec.BOOL.optionalFieldOf("remove_dyed_color", false)
                        .forGetter { recipe -> recipe.removeDyedColor }
                ).apply(instance, ::WasherRecipe)
            }
        }

        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, WasherRecipe> =
            StreamCodec.of(::toNetwork, ::fromNetwork)

        private fun fromNetwork(buffer: RegistryFriendlyByteBuf): WasherRecipe {
            val input = Ingredient.CONTENTS_STREAM_CODEC.decode(buffer)
            val result = ItemStack.STREAM_CODEC.decode(buffer)
            val preserveInputComponents = buffer.readBoolean()
            val removeDyedColor = buffer.readBoolean()
            return WasherRecipe(input, result, preserveInputComponents, removeDyedColor)
        }

        private fun toNetwork(buffer: RegistryFriendlyByteBuf, recipe: WasherRecipe) {
            Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, recipe.input)
            ItemStack.STREAM_CODEC.encode(buffer, recipe.result)
            buffer.writeBoolean(recipe.preserveInputComponents)
            buffer.writeBoolean(recipe.removeDyedColor)
        }

        override fun codec() = CODEC
        override fun streamCodec() = STREAM_CODEC
    }

}