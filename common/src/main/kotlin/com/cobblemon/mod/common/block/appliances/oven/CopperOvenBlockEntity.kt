/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.block.appliances.oven

import com.cobblemon.mod.common.CobblemonBlockEntities
import com.cobblemon.mod.common.CobblemonRecipeTypes
import com.cobblemon.mod.common.CobblemonSounds
import com.cobblemon.mod.common.api.cooking.Seasonings
import com.cobblemon.mod.common.block.appliances.oven.CopperOvenBlock.Companion.COOKING
import com.cobblemon.mod.common.block.appliances.oven.CopperOvenBlock.CookingState
import com.cobblemon.mod.common.item.crafting.CookingPotRecipeBase
import com.cobblemon.mod.common.util.lang
import com.cobblemon.mod.common.util.playSoundServer
import it.unimi.dsi.fastutil.ints.IntArrayList
import it.unimi.dsi.fastutil.ints.IntList
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.core.NonNullList
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.Container
import net.minecraft.world.ContainerHelper
import net.minecraft.world.WorldlyContainer
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.player.StackedContents
import net.minecraft.world.inventory.*
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.RecipeHolder
import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.HorizontalDirectionalBlock
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity
import net.minecraft.world.level.block.entity.ContainerOpenersCounter
import net.minecraft.world.level.block.entity.HopperBlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3
import java.util.*

class CopperOvenBlockEntity(pos: BlockPos, state: BlockState) : BaseContainerBlockEntity(
    CobblemonBlockEntities.COPPER_OVEN,
    pos, state
), WorldlyContainer, CraftingContainer, StackedContentsCompatible, RecipeCraftingHolder {

    companion object {

        const val RESULT_SLOT = 0
        val CRAFTING_GRID_SLOTS = 1..9
        val SEASONING_SLOTS = 10..12
        const val ITEMS_SIZE = 13

        val PLAYER_INVENTORY_SLOTS = 13..39
        val PLAYER_HOTBAR_SLOTS = 40..48

        const val CRAFTING_GRID_WIDTH = 3
        const val PLAYER_INVENTORY_WIDTH = 9

        const val COOKING_TOTAL_TIME = 200
        const val COOKING_PROGRESS_PER_TICK = 2
        const val EJECT_DELAY_TICKS = 4
        const val NO_EJECT_PENDING = -1

        const val COOKING_PROGRESS_INDEX = 0
        const val COOKING_PROGRESS_TOTAL_TIME_INDEX = 1
        const val IS_DOOR_OPEN_INDEX = 2
        const val COOKING_POT_COLOR_INDEX = 3
        const val DISABLED_SLOTS_INDEX = 4

        fun clientTick(level: Level, pos: BlockPos, state: BlockState, ovenBlockEntity: CopperOvenBlockEntity) {
            if (!level.isClientSide) return

            val isCooking = state.getValue(CopperOvenBlock.COOKING) == CopperOvenBlock.CookingState.COOKING
//            val isRunningSoundActive = BlockEntitySoundTracker.isActive(pos, campfireBlockEntity.runningSound.location)
            val containsItems = ovenBlockEntity.getSeasonings().isNotEmpty() || ovenBlockEntity.getIngredients().isNotEmpty()

//            if (containsItems) {
//                if (isCooking) {
////                    if (!isRunningSoundActive) BlockEntitySoundTracker.play(pos, CancellableSoundInstance(campfireBlockEntity.runningSound, pos, true, 1.0f, 1.0f))
//                } else {
////                    BlockEntitySoundTracker.stop(pos, campfireBlockEntity.runningSound.location)
//                }
//            } else {
////                BlockEntitySoundTracker.stop(pos, campfireBlockEntity.runningSound.location)
//            }
        }

        fun serverTick(level: Level, pos: BlockPos, state: BlockState, ovenBlockEntity: CopperOvenBlockEntity) {
            if (level.isClientSide) return

            ovenBlockEntity.stateManager.recheckOpeners(level, pos, state)
            var hasChanged = false
            val craftingInput = CraftingInput.of(3, 3, ovenBlockEntity.items.subList(1, 10))

            val powered = level.hasNeighborSignal(pos)
            val powerRose = powered && !ovenBlockEntity.lastPowered
            val powerFell = !powered && ovenBlockEntity.lastPowered
            if (powerRose || powerFell) {
                ovenBlockEntity.lastPowered = powered
                ovenBlockEntity.setChanged()
            }

            var currentState = level.getBlockState(pos)
            if (powered) {
                ovenBlockEntity.ejectDelay = NO_EJECT_PENDING
                ovenBlockEntity.closeDelay = 0
                if (currentState.getValue(COOKING) != CookingState.COOKING ||
                    currentState.getValue(CopperOvenBlock.EJECTING)
                ) {
                    currentState = currentState
                        .setValue(COOKING, CookingState.COOKING)
                        .setValue(CopperOvenBlock.EJECTING, false)
                    level.setBlockAndUpdate(pos, currentState)
                }
            } else if (powerFell) {
                ovenBlockEntity.ejectDelay = EJECT_DELAY_TICKS
                ovenBlockEntity.closeDelay = 0
                currentState = currentState
                    .setValue(COOKING, CookingState.CLOSED)
                    .setValue(CopperOvenBlock.EJECTING, true)
                level.setBlockAndUpdate(pos, currentState)
            } else {
                if (currentState.getValue(COOKING) == CookingState.COOKING) {
                    currentState = currentState.setValue(COOKING, CookingState.CLOSED)
                    level.setBlockAndUpdate(pos, currentState)
                }
            }

            val previousEjectDelay = ovenBlockEntity.ejectDelay
            if (!powered && !powerFell && ovenBlockEntity.ejectDelay in 1..EJECT_DELAY_TICKS) {
                ovenBlockEntity.ejectDelay--
            }
            if (ovenBlockEntity.ejectDelay != previousEjectDelay) {
                ovenBlockEntity.setChanged()
            }

            fun <T : CookingPotRecipeBase> fetchRecipe(
                recipeType: RecipeType<T>
            ): Optional<RecipeHolder<CookingPotRecipeBase>> {
                val optional = level.recipeManager.getRecipeFor(recipeType, craftingInput, level)
                @Suppress("UNCHECKED_CAST")
                return optional.map { it as RecipeHolder<CookingPotRecipeBase> }
            }

            val isCookingBefore = ovenBlockEntity.cookingProgress > 0

            // Check for all Cooking Pot Recipe Types recipes
            val optionalRecipe = fetchRecipe(CobblemonRecipeTypes.COOKING_POT_COOKING)
                .orElseGet { fetchRecipe(CobblemonRecipeTypes.COOKING_POT_SHAPELESS).orElse(null) }

            if (optionalRecipe == null) {
                ovenBlockEntity.cookingProgress = 0
            }
            else {
                val recipe = optionalRecipe.value()
                val cookedItem = recipe.assemble(craftingInput, level.registryAccess())
                val resultSlotItem = ovenBlockEntity.getItem(0)

                recipe.applySeasoning(cookedItem, ovenBlockEntity.getSeasonings().filter { it.`is`(recipe.seasoningTag) })

                if (!powered) {
                    ovenBlockEntity.cookingProgress = 0
                } else {
                    val resultCanAccept = resultSlotItem.isEmpty ||
                        (ItemStack.isSameItemSameComponents(resultSlotItem, cookedItem) &&
                            resultSlotItem.count + cookedItem.count <= resultSlotItem.maxStackSize)

                    if (!resultCanAccept) {
                        ovenBlockEntity.cookingProgress = 0
                    } else {
                        ovenBlockEntity.cookingProgress += COOKING_PROGRESS_PER_TICK
                        if (ovenBlockEntity.cookingProgress == ovenBlockEntity.cookingTotalTime) {
                            ovenBlockEntity.cookingProgress = 0

                            if (!cookedItem.isEmpty) {
                                (ovenBlockEntity as RecipeCraftingHolder).recipeUsed = optionalRecipe

                                if (resultSlotItem.isEmpty) {
                                    ovenBlockEntity.setItem(0, cookedItem)
                                } else {
                                    resultSlotItem.grow(cookedItem.count)
                                }

                                val remainders = recipe.getRemainingItems(craftingInput)
                                ovenBlockEntity.queueRemainders(remainders)
                                ovenBlockEntity.consumeCraftingIngredients(
                                    recipe,
                                    level,
                                    pos,
                                    state,
                                    ovenBlockEntity
                                )

                                level.playSoundServer(
                                    position = pos.bottomCenter,
                                    sound = CobblemonSounds.CAMPFIRE_POT_COOK,
                                )

                                hasChanged = true
                            }
                        }
                    }
                }
            }

            val isCookingNow = ovenBlockEntity.cookingProgress > 0

//            if (isCookingBefore != isCookingNow) {
//                hasChanged = true
//                val newCookingState = if (isCookingNow) CopperOvenBlock.CookingState.COOKING else CopperOvenBlock.CookingState.CLOSED
//                level.setBlock(pos, state.setValue(CopperOvenBlock.COOKING, newCookingState), 3)
//            }

            if (!powered && ovenBlockEntity.ejectDelay == 0 && ovenBlockEntity.getItem(RESULT_SLOT).isEmpty) {
                ovenBlockEntity.ejectDelay = NO_EJECT_PENDING
                ovenBlockEntity.setChanged()
                currentState = level.getBlockState(pos)
                if (currentState.getValue(CopperOvenBlock.EJECTING)) {
                    level.setBlockAndUpdate(pos, currentState.setValue(CopperOvenBlock.EJECTING, false))
                }
            }

            if (!powered && ovenBlockEntity.ejectDelay == 0 && !ovenBlockEntity.getItem(RESULT_SLOT).isEmpty) {
                ovenBlockEntity.eject(level as ServerLevel, level.getBlockState(pos), pos)
            } else if (!powered && ovenBlockEntity.ejectDelay == NO_EJECT_PENDING) {
                if (ovenBlockEntity.closeDelay > 0) ovenBlockEntity.closeDelay--
                if (level.getBlockState(pos).getValue(CopperOvenBlock.EJECTING) && ovenBlockEntity.closeDelay == 0) {
                    currentState = level.getBlockState(pos)
                    level.setBlockAndUpdate(pos, currentState.setValue(CopperOvenBlock.EJECTING, false))
                }
            }

            if (hasChanged) setChanged(level, pos, state)
        }
    }

    private val recipesUsed: Object2IntOpenHashMap<ResourceLocation> = Object2IntOpenHashMap()
    private var recipe: RecipeHolder<*>? = null
    private var items: NonNullList<ItemStack> = NonNullList.withSize(ITEMS_SIZE, ItemStack.EMPTY)
    private val pendingRemainders: MutableList<ItemStack> = mutableListOf()
    private var cookingProgress: Int = 0
    private var cookingTotalTime: Int = COOKING_TOTAL_TIME
    private var ejectDelay: Int = NO_EJECT_PENDING
    private var lastPowered: Boolean = state.getValue(COOKING) == CookingState.COOKING
    var time: Int = 0
    private val disabledSlots = BooleanArray(ITEMS_SIZE)
    var closeDelay: Int = 0

    private val stateManager: ContainerOpenersCounter = object : ContainerOpenersCounter() {
        override fun onOpen(
            level: Level,
            pos: BlockPos,
            state: BlockState
        ) {
            level.setBlockAndUpdate(pos, state.setValue(COOKING, CookingState.OPEN))
            level.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS)
        }

        override fun onClose(
            level: Level,
            pos: BlockPos,
            state: BlockState
        ) {
            level.setBlockAndUpdate(pos, state.setValue(COOKING, CookingState.CLOSED))
            level.playSound(null, pos, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS)
        }

        override fun openerCountChanged(
            level: Level,
            pos: BlockPos,
            state: BlockState,
            old: Int,
            new: Int
        ) {
            this@CopperOvenBlockEntity.onViewerCountUpdate(level, pos, state, old, new)
        }

        override fun isOwnContainer(player: Player): Boolean {
            if (player.containerMenu is CopperOvenMenu) {
                val inventory = (player.containerMenu as CopperOvenMenu).container
                return inventory === this@CopperOvenBlockEntity
            }
            return false
        }
    }

    override fun startOpen(player: Player) {
        if (!this.remove && !player.isSpectator) {
            stateManager.incrementOpeners(player, level, blockPos, blockState)
        }
    }

    override fun stopOpen(player: Player) {
        if (!this.remove && !player.isSpectator) {
            stateManager.decrementOpeners(player, level, blockPos, blockState)
        }
    }

    fun onViewerCountUpdate(world: Level, pos: BlockPos, state: BlockState, oldViewerCount: Int, newViewerCount: Int) {
        val block = state.block
        world.blockEvent(pos, block, 1, newViewerCount)
    }

    val dataAccess: ContainerData = object : ContainerData {
        override fun get(index: Int): Int = when (index) {
            COOKING_PROGRESS_INDEX -> cookingProgress
            COOKING_PROGRESS_TOTAL_TIME_INDEX -> cookingTotalTime
            IS_DOOR_OPEN_INDEX -> if (blockState.getValue(COOKING) == CookingState.OPEN) 1 else 0
            COOKING_POT_COLOR_INDEX -> 0
            DISABLED_SLOTS_INDEX -> {
                (CRAFTING_GRID_SLOTS.first..SEASONING_SLOTS.last).fold(0) { mask, slot ->
                    if (disabledSlots[slot]) mask or (1 shl slot) else mask
                }
            }
            else -> 0
        }

        override fun set(index: Int, value: Int) {
            when (index) {
                COOKING_PROGRESS_INDEX -> cookingProgress = value
                COOKING_PROGRESS_TOTAL_TIME_INDEX -> cookingTotalTime = value
                DISABLED_SLOTS_INDEX -> {
                    for (slot in CRAFTING_GRID_SLOTS.first..SEASONING_SLOTS.last) {
                        disabledSlots[slot] = value and (1 shl slot) != 0
                    }
                    setChanged()
                }
            }
        }

        override fun getCount() = 5
    }

    fun eject(level: ServerLevel, state: BlockState, pos: BlockPos) {
        val result = items[RESULT_SLOT]
        if (result.isEmpty) return

        val dispenseCount = result.count
        val facing = level.getBlockState(pos).getValue(HorizontalDirectionalBlock.FACING)
        val container = level.getBlockEntity(pos.relative(facing)) as? Container
        val remaining = result.copyWithCount(dispenseCount)

        if (container != null) {
            for (slot in 0 until container.containerSize) {
                if (!container.canPlaceItem(slot, remaining)) continue

                val slotStack = container.getItem(slot)
                if (slotStack.isEmpty) {
                    val count = minOf(remaining.count, remaining.maxStackSize, container.maxStackSize)
                    if (count > 0) {
                        container.setItem(slot, remaining.copyWithCount(count))
                        remaining.shrink(count)
                    }
                } else if (ItemStack.isSameItemSameComponents(slotStack, remaining)) {
                    val count = minOf(
                        remaining.count,
                        slotStack.maxStackSize - slotStack.count,
                        container.maxStackSize - slotStack.count
                    )
                    if (count > 0) {
                        slotStack.grow(count)
                        remaining.shrink(count)
                    }
                }

                if (remaining.isEmpty) break
            }
        }

        if (!remaining.isEmpty) {
            val spawnPos = Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(facing.normal).scale(0.6))

            val entity = ItemEntity(level, spawnPos.x, spawnPos.y, spawnPos.z, remaining.copy())
            entity.deltaMovement = Vec3.atLowerCornerOf(facing.normal).scale(0.2)
            if (!level.addFreshEntity(entity)) {
                val insertedCount = dispenseCount - remaining.count
                if (insertedCount > 0) {
                    result.shrink(insertedCount)
                    if (result.isEmpty) items[RESULT_SLOT] = ItemStack.EMPTY
                    container?.setChanged()
                    onItemUpdate(level)
                }
                return
            }
        }

        result.shrink(dispenseCount)
        if (result.isEmpty) items[RESULT_SLOT] = ItemStack.EMPTY
        container?.setChanged()
        dispenseRemainders(level, pos, container, facing)
        level.setBlockAndUpdate(pos, level.getBlockState(pos).setValue(CopperOvenBlock.EJECTING, true))
        level.playSound(null, pos, SoundEvents.DISPENSER_DISPENSE, SoundSource.BLOCKS)
        closeDelay = 10
        onItemUpdate(level)
    }

    fun isSlotDisabled(slot: Int): Boolean {
        if (slot !in 1..12) return false
        return disabledSlots[slot]
    }

    override fun getDefaultName() = lang("container.copper_oven")

    override fun createMenu(
        containerId: Int,
        inventory: Inventory
    ): AbstractContainerMenu {
        return CopperOvenMenu(containerId, inventory, this, dataAccess)
    }

    override fun getWidth() = 3
    override fun getHeight() = 3

    override fun getItems(): NonNullList<ItemStack> {
        return this.items
    }

    override fun setItems(items: NonNullList<ItemStack>) {
        val copiedItems = items.map(ItemStack::copy)
        this.items.clear()
        this.items.addAll(copiedItems)
        level?.let { onItemUpdate(it) }
    }

    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        ContainerHelper.saveAllItems(tag, items, registries)
        val remainderList = ListTag()
        pendingRemainders.filterNot(ItemStack::isEmpty).forEach { remainderList.add(it.save(registries)) }
        tag.put("PendingRemainders", remainderList)
        tag.putInt("CookingProgress", cookingProgress)
        tag.putInt("EjectDelay", ejectDelay)
        tag.putBoolean("LastPowered", lastPowered)
        val intList: IntList = IntArrayList()

        for (slot in CRAFTING_GRID_SLOTS.first..SEASONING_SLOTS.last) {
            if (disabledSlots[slot]) intList.add(slot)
        }

        tag.putIntArray("DisabledSlots", intList)
    }

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        items.clear()
        ContainerHelper.loadAllItems(tag, items, registries)
        pendingRemainders.clear()
        val remainderList = tag.getList("PendingRemainders", CompoundTag.TAG_COMPOUND.toInt())
        remainderList.forEach { encoded ->
            ItemStack.parse(registries, encoded as CompoundTag).orElse(ItemStack.EMPTY)
                .takeUnless(ItemStack::isEmpty)
                ?.let(pendingRemainders::add)
        }
        cookingProgress = tag.getInt("CookingProgress")
        ejectDelay = if (tag.contains("EjectDelay")) {
            tag.getInt("EjectDelay").coerceIn(NO_EJECT_PENDING, EJECT_DELAY_TICKS)
        } else {
            NO_EJECT_PENDING
        }
        lastPowered = if (tag.contains("LastPowered")) {
            tag.getBoolean("LastPowered")
        } else {
            blockState.getValue(COOKING) == CookingState.COOKING
        }
        val slots = tag.getIntArray("DisabledSlots")

        disabledSlots.fill(false)
        for (slot in slots) {
            if (slot in 1..12) {
                disabledSlots[slot] = true
            }
        }
    }

    fun setDoorOpen(open: Boolean) {
        val level = level ?: return
        if (level.isClientSide) return

        val state = level.getBlockState(worldPosition)
        if (state.block !is CopperOvenBlock) return

        val newCookingState = if (open) CookingState.OPEN else CookingState.CLOSED
        if (state.getValue(COOKING) != newCookingState) {
            level.setBlock(worldPosition, state.setValue(COOKING, newCookingState), Block.UPDATE_ALL)
            setChanged()
        }
    }

    override fun getContainerSize() = items.size

    override fun getSlotsForFace(side: Direction): IntArray {
        val inputSlots = (CRAFTING_GRID_SLOTS + SEASONING_SLOTS)
            .filterNot(::isSlotDisabled)
        return if (side == Direction.DOWN) {
            inputSlots.toIntArray()
        } else {
            (inputSlots + RESULT_SLOT).toIntArray()
        }
    }

    override fun canPlaceItemThroughFace(index: Int, itemStack: ItemStack, direction: Direction?): Boolean {
        return (index in CRAFTING_GRID_SLOTS || index in SEASONING_SLOTS) &&
            !isSlotDisabled(index)
    }

    override fun canTakeItemThroughFace(index: Int, stack: ItemStack, direction: Direction): Boolean {
        return if (direction == Direction.DOWN) {
            index in CRAFTING_GRID_SLOTS || index in SEASONING_SLOTS
        } else {
            index == RESULT_SLOT
        }
    }

    override fun fillStackedContents(contents: StackedContents) {
        for (itemStack in this.items) {
            contents.accountSimpleStack(itemStack);
        }
    }

    override fun setRecipeUsed(recipe: RecipeHolder<*>?) {
        this.recipe = recipe
        if (recipe != null) {
            val resourceLocation = recipe.id()
            this.recipesUsed.addTo(resourceLocation, 1)
        }
    }

    override fun getRecipeUsed() = null

    override fun setChanged() {
        super.setChanged()
        level?.let { level ->
            val state = level.getBlockState(worldPosition)
            level.updateNeighborsAt(worldPosition, state.block)
            level.updateNeighbourForOutputSignal(worldPosition, state.block)
        }
    }

    private fun onItemUpdate(level: Level) {
        val oldState = level.getBlockState(blockPos)
        level.sendBlockUpdated(blockPos, oldState, level.getBlockState(blockPos), Block.UPDATE_ALL)
        setChanged()
    }

    fun consumeCraftingIngredients(recipe: CookingPotRecipeBase, level: Level, pos: BlockPos, state: BlockState,  ovenBlockEntity: CopperOvenBlockEntity) {
        fun consumeItem(slot: Int) {
            val itemInSlot = getItem(slot)
            if (!itemInSlot.isEmpty) {
                itemInSlot.shrink(1)
                if (itemInSlot.count <= 0) setItem(slot, ItemStack.EMPTY)
            }
        }

        for (i in CRAFTING_GRID_SLOTS.first..CRAFTING_GRID_SLOTS.last) {
            if (!Seasonings.isSeasoning(getItem(i))) consumeItem(i)
        }
        for (i in 1..12) {
            if (getItem(i).`is`(recipe.seasoningTag) && recipe.seasoningProcessors.any { it.consumesItem(getItem(i)) }) consumeItem(i)
        }
    }

    private fun queueRemainders(remainders: List<ItemStack>) {
        for (remainder in remainders) {
            if (remainder.isEmpty) continue
            var remaining = remainder.copy()
            for (pending in pendingRemainders) {
                if (!ItemStack.isSameItemSameComponents(pending, remaining)) continue
                val count = minOf(remaining.count, pending.maxStackSize - pending.count)
                if (count > 0) {
                    pending.grow(count)
                    remaining.shrink(count)
                }
                if (remaining.isEmpty) break
            }
            while (!remaining.isEmpty) {
                val count = minOf(remaining.count, remaining.maxStackSize)
                pendingRemainders.add(remaining.copyWithCount(count))
                remaining.shrink(count)
            }
        }
        setChanged()
    }

    private fun dispenseRemainders(
        level: ServerLevel,
        pos: BlockPos,
        container: Container?,
        facing: Direction
    ) {
        val remainderPos = Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(facing.normal).scale(0.6))
        val iterator = pendingRemainders.iterator()
        while (iterator.hasNext()) {
            val pending = iterator.next()
            var remaining = pending.copy()
            if (container != null) {
                remaining = HopperBlockEntity.addItem(this, container, remaining, facing.opposite)
            }
            if (remaining.isEmpty) {
                iterator.remove()
                continue
            }

            val itemEntity = ItemEntity(level, remainderPos.x, remainderPos.y, remainderPos.z, remaining.copy())
            itemEntity.deltaMovement = Vec3.atLowerCornerOf(facing.normal).scale(0.2)
            if (level.addFreshEntity(itemEntity)) {
                iterator.remove()
            } else {
                pending.shrink(pending.count - remaining.count)
            }
        }

        container?.setChanged()
        setChanged()
    }

    fun getSeasonings(): List<ItemStack> =
        items.subList(1, ITEMS_SIZE)
            .filter { !it.isEmpty && Seasonings.isSeasoning(it) }

    fun getIngredients(): List<ItemStack> =
        items.subList(CRAFTING_GRID_SLOTS.first, CRAFTING_GRID_SLOTS.last + 1)
            .filter { it != null && !it.isEmpty }

    override fun canPlaceItem(slot: Int, stack: ItemStack): Boolean {
        if (slot !in CRAFTING_GRID_SLOTS && slot !in SEASONING_SLOTS || isSlotDisabled(slot)) return false

        val itemStack = items[slot]
        if (!itemStack.isEmpty &&
            (!ItemStack.isSameItemSameComponents(itemStack, stack) || itemStack.count >= itemStack.maxStackSize)
        ) {
            return false
        }

        return !smallerStackExists(itemStack.count, stack, slot)
    }

    private fun smallerStackExists(currentSize: Int, stack: ItemStack, slot: Int): Boolean {
        for (candidateSlot in slot + 1..SEASONING_SLOTS.last) {
            if (isSlotDisabled(candidateSlot)) continue

            val candidate = items[candidateSlot]
            if (candidate.isEmpty && currentSize > 0) return true
            if (!candidate.isEmpty &&
                ItemStack.isSameItemSameComponents(candidate, stack) &&
                candidate.count < currentSize &&
                candidate.count < candidate.maxStackSize
            ) {
                return true
            }
        }

        return false
    }

    override fun getUpdateTag(registries: HolderLookup.Provider): CompoundTag {
        return saveWithoutMetadata(registries)
    }

    override fun getUpdatePacket(): ClientboundBlockEntityDataPacket {
        return ClientboundBlockEntityDataPacket.create(this)
    }
}