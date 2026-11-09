package com.cobblemon.mod.common.block.appliances

import com.cobblemon.mod.common.CobblemonBlockEntities
import com.cobblemon.mod.common.CobblemonRecipeTypes
import com.cobblemon.mod.common.CobblemonSounds
import com.cobblemon.mod.common.item.crafting.washer.WasherInput
import com.cobblemon.mod.common.util.isServerSide
import net.minecraft.core.BlockPos
import net.minecraft.sounds.SoundSource
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.ticks.ContainerSingleItem

class CopperWasherBlockEntity(val pos: BlockPos, val state: BlockState): BlockEntity(
    CobblemonBlockEntities.COPPER_WASHER,
    pos, state
), ContainerSingleItem.BlockContainerSingleItem {

    private var item: ItemStack = ItemStack.EMPTY

    override fun getContainerBlockEntity() = this
    override fun getTheItem() = item
    override fun setTheItem(item: ItemStack) {
        this.item = item
        level?.updateNeighborsAt(pos, state.block)
    }

    fun craft() {
        val level = level ?: return
        if (level.isClientSide || theItem.isEmpty) return

        val input = WasherInput(theItem.copyWithCount(1))
        val recipe = level.recipeManager
            .getRecipeFor(CobblemonRecipeTypes.WASHER, input, level)
            .orElse(null) ?: return

        theItem = recipe.value().assemble(input, level.registryAccess())
        setChanged()
        level.playSound(null, pos, CobblemonSounds.WASHER_WASH, SoundSource.BLOCKS)
        level.sendBlockUpdated(worldPosition, blockState, blockState, 3)
    }
}