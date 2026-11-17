/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.block.appliances.washer

import com.cobblemon.mod.common.CobblemonBlockEntities
import com.cobblemon.mod.common.CobblemonRecipeTypes
import com.cobblemon.mod.common.CobblemonSounds
import com.cobblemon.mod.common.item.crafting.washer.WasherInput
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.sounds.SoundSource
import net.minecraft.world.Container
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
        setChanged()
        level?.let { level ->
            val block = level.getBlockState(pos).block as? CopperWasherBlock
            block?.attemptCraft(level, pos)
        }
    }

    fun craft() {
        val level = level ?: return
        if (level.isClientSide || theItem.isEmpty) return

        val input = WasherInput(theItem.copyWithCount(1))
        val recipe = level.recipeManager
            .getRecipeFor(CobblemonRecipeTypes.WASHER, input, level)
            .orElse(null) ?: return

        item = recipe.value().assemble(input, level.registryAccess())
        level.updateNeighborsAt(pos, state.block)
        setChanged()
        level.playSound(null, pos, CobblemonSounds.WASHER_WASH, SoundSource.BLOCKS)
        level.sendBlockUpdated(worldPosition, blockState, blockState, 3)
    }

    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        if (!theItem.isEmpty) {
            tag.put("Item", theItem.save(registries))
        }
    }

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        theItem = if (tag.contains("Item")) {
            ItemStack.parse(registries, tag.get("Item")).orElse(ItemStack.EMPTY)
        } else {
            ItemStack.EMPTY
        }
    }

    override fun canPlaceItem(slot: Int, stack: ItemStack) = theItem.isEmpty

    override fun canTakeItem(target: Container, slot: Int, stack: ItemStack): Boolean {
        setChanged()
        return !stack.isEmpty
    }
}