package com.cobblemon.mod.common.item.crafting.tm

import com.cobblemon.mod.common.CobblemonItems
import com.cobblemon.mod.common.CobblemonRecipeSerializers
import com.cobblemon.mod.common.CobblemonRecipeTypes
import com.cobblemon.mod.common.util.readList
import com.cobblemon.mod.common.util.writeCollection
import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.world.entity.animal.fish.Cod
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.ItemStackTemplate
import net.minecraft.world.item.crafting.*
import net.minecraft.world.item.crafting.display.RecipeDisplay
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay
import net.minecraft.world.item.crafting.display.SlotDisplay
import net.minecraft.world.level.Level


class TechnicalMachineRecipe(
    val groupName: String,
    val inputs: List<TechnicalMachineIngredient>,
    val result: ItemStackTemplate
)  : Recipe<TechnicalMachineInput> {
    override fun matches(
        input: TechnicalMachineInput,
        level: Level
    ): Boolean {
        return inputs.all {
            val match = input.components.firstOrNull { component -> it.item.test(component)} ?: return@all false
            match.count >= it.count
        }
    }

    override fun assemble(input: TechnicalMachineInput): ItemStack = result.create()

    override fun showNotification(): Boolean = false // this is handled through their obtainment methods

    override fun group(): String = groupName

    override fun getSerializer(): RecipeSerializer<out Recipe<TechnicalMachineInput>> = CobblemonRecipeSerializers.TECHNICAL_MACHINE

    override fun getType(): RecipeType<out Recipe<TechnicalMachineInput>> = CobblemonRecipeTypes.TECHNICAL_MACHINE

    override fun placementInfo(): PlacementInfo {
        return PlacementInfo.create(inputs.map { it.item })
    }

    override fun display(): List<RecipeDisplay> {
        return listOf(ShapelessCraftingRecipeDisplay(
            inputs.map { it.item.display() }, //TODO FUCK WITH THIS TO GET COUNT IN
            SlotDisplay.ItemStackSlotDisplay(result),
            SlotDisplay.ItemSlotDisplay(CobblemonItems.TM_MACHINE)
        ))
    }

    override fun recipeBookCategory(): RecipeBookCategory = RecipeBookCategory() // dont want it displaying in recipe book either

    companion object {
        val INGREDIENT_CODEC: Codec<TechnicalMachineIngredient> = RecordCodecBuilder.create { instance ->
            instance.group(
                Codec.INT.fieldOf("count").forGetter { it.count },
                Ingredient.CODEC.fieldOf("item").forGetter { it.item }
            ).apply(instance, ::TechnicalMachineIngredient)
        }

        val CODEC: MapCodec<TechnicalMachineRecipe> = RecordCodecBuilder.mapCodec { instance ->
            instance.group(
                Codec.STRING.optionalFieldOf("group", "").forGetter { recipe -> recipe.groupName },
                INGREDIENT_CODEC.listOf().fieldOf("inputs").forGetter { recipe -> recipe.inputs },
                ItemStackTemplate.CODEC.fieldOf("result").forGetter { recipe -> recipe.result }
            ).apply(instance, ::TechnicalMachineRecipe)
        }

        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, TechnicalMachineRecipe> =
            StreamCodec.of(::toNetwork, ::fromNetwork)
        val SERIALIZER: RecipeSerializer<TechnicalMachineRecipe> = RecipeSerializer(CODEC, STREAM_CODEC)

        private fun fromNetwork(buffer: RegistryFriendlyByteBuf): TechnicalMachineRecipe {
            val group = buffer.readUtf(32767)
            val inputs = buffer.readList {
                TechnicalMachineIngredient(buffer.readInt(), Ingredient.CONTENTS_STREAM_CODEC.decode(buffer))
            }
            val result = ItemStackTemplate.STREAM_CODEC.decode(buffer)
            return TechnicalMachineRecipe(group, inputs, result)
        }

        private fun toNetwork(buffer: RegistryFriendlyByteBuf, recipe: TechnicalMachineRecipe) {
            buffer.writeUtf(recipe.groupName)
            buffer.writeCollection(recipe.inputs) { _, value ->
                buffer.writeInt(value.count)
                Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, value.item)
            }
            ItemStackTemplate.STREAM_CODEC.encode(buffer, recipe.result)
        }
    }
}

data class TechnicalMachineIngredient(val count: Int, val item: Ingredient)