/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.block.appliances.oven

import com.cobblemon.mod.common.CobblemonMenuType
import com.cobblemon.mod.common.CobblemonRecipeBookTypes.COOKING_POT
import com.cobblemon.mod.common.CobblemonRecipeTypes
import com.cobblemon.mod.common.api.cooking.Seasonings
import com.cobblemon.mod.common.item.crafting.CookingPotRecipe
import com.cobblemon.mod.common.item.crafting.CookingPotRecipeBase
import net.minecraft.recipebook.ServerPlaceRecipe
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.util.Mth
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.player.StackedContents
import net.minecraft.world.inventory.*
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.RecipeHolder
import net.minecraft.world.item.crafting.RecipeManager
import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.level.Level
import java.util.*

class CopperOvenMenu : RecipeBookMenu<CraftingInput, CookingPotRecipeBase>, ContainerListener {

    private val player: Player
    private val level: Level
    private val playerInventory: Inventory
    val container: CraftingContainer
    val containerData: ContainerData
    private val recipeType: RecipeType<CookingPotRecipe> = CobblemonRecipeTypes.COOKING_POT_COOKING
    private val quickCheck = RecipeManager.createCheck(CobblemonRecipeTypes.COOKING_POT_COOKING)
    var currentActiveRecipe: RecipeHolder<CookingPotRecipeBase>? = null
    var previewItem = ItemStack.EMPTY

    constructor(containerId: Int, playerInventory: Inventory) : super(CobblemonMenuType.COPPER_OVEN, containerId) {
        this.playerInventory = playerInventory
        this.container = CopperOvenContainer(this,
            CopperOvenBlockEntity.CRAFTING_GRID_WIDTH,
            CopperOvenBlockEntity.CRAFTING_GRID_WIDTH
        )
        this.containerData = SimpleContainerData(5)
        this.addDataSlots(containerData)
        this.player = playerInventory.player
        this.level = playerInventory.player.level()
        initializeSlots(playerInventory)
        this.addSlotListener(this)
    }

    constructor(containerId: Int, playerInventory: Inventory, container: CraftingContainer, containerData: ContainerData) : super(
        CobblemonMenuType.COPPER_OVEN, containerId) {
        this.playerInventory = playerInventory
        this.container = container
        this.containerData = containerData
        this.addDataSlots(containerData)
        this.player = playerInventory.player
        this.level = playerInventory.player.level()
        container.startOpen(playerInventory.player)
        initializeSlots(playerInventory)
        this.addSlotListener(this)
    }

    fun setSlotState(slot: Int, enabled: Boolean) {
        if (slot !in 1..12) return

        val maskIndex = CopperOvenBlockEntity.DISABLED_SLOTS_INDEX
        val slotMask = 1 shl (slot - 1)
        val disabledSlots = containerData.get(maskIndex)
        containerData.set(maskIndex,
            if (enabled) disabledSlots and slotMask.inv() else disabledSlots or slotMask
        )
        this.broadcastChanges()
    }

    fun isSlotDisabled(slot: Int): Boolean {
        if (slot !in 1..12) return false
        val mask = containerData.get(CopperOvenBlockEntity.DISABLED_SLOTS_INDEX)
        return mask and (1 shl (slot - 1)) != 0
    }

    override fun clicked(slotId: Int, button: Int, clickType: ClickType, player: Player) {
        val slot = slots.getOrNull(slotId)
        if (slot !is OvenInputSlot
            || clickType != ClickType.PICKUP
            || player.isSpectator
            || slot.hasItem()) {
            super.clicked(slotId, button, clickType, player)
            return
        }

        if (carried.isEmpty) {
            if (isSlotDisabled(slot.index)) {
                setSlotState(slot.index, true)
                player.playSound(SoundEvents.UI_BUTTON_CLICK.value())
            } else {
                setSlotState(slot.index, false)
                player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 1.0f, 0.75f)
            }
            return
        }

        if (isSlotDisabled(slot.index)) {
            setSlotState(slot.index, true)
            player.playSound(SoundEvents.UI_BUTTON_CLICK.value())
        }
        super.clicked(slotId, button, clickType, player)
    }

    private fun initializeSlots(playerInventory: Inventory) {
        for ((index, slotIndex) in CopperOvenBlockEntity.CRAFTING_GRID_SLOTS.withIndex()) {
            val i = index / CopperOvenBlockEntity.CRAFTING_GRID_WIDTH
            val j = index % CopperOvenBlockEntity.CRAFTING_GRID_WIDTH
            addSlot(OvenIngredientSlot(this.container, slotIndex, 33 + j * 18, 18 + i * 18, this))
        }

        for ((index, slotIndex) in CopperOvenBlockEntity.SEASONING_SLOTS.withIndex()) {
            addSlot(OvenSeasoningSlot(this, this.container, slotIndex, 110 + index * 18, 18))
        }

        for ((index, _) in CopperOvenBlockEntity.PLAYER_INVENTORY_SLOTS.withIndex()) {
            val i = index / CopperOvenBlockEntity.PLAYER_INVENTORY_WIDTH
            val j = index % CopperOvenBlockEntity.PLAYER_INVENTORY_WIDTH
            addSlot(Slot(playerInventory, index + 9, 8 + j * 18, 84 + i * 18))
        }

        for ((index, _) in CopperOvenBlockEntity.PLAYER_HOTBAR_SLOTS.withIndex()) {
            addSlot(Slot(playerInventory, index, 8 + index * 18, 142))
        }
    }

    override fun fillCraftSlotsStackedContents(itemHelper: StackedContents) {
        this.container.fillStackedContents(itemHelper)
    }

    override fun clearCraftingContent() {
        container.clearContent()
    }

    override fun recipeMatches(recipe: RecipeHolder<CookingPotRecipeBase>): Boolean {
        val craftInput = CraftingInput.of(3,3, container.items.subList(1,10))
        val recipeValue = recipe.value()
        return if (recipeValue is CookingPotRecipeBase) {
            recipeValue.matches(craftInput, level)
        } else {
            false
        }
    }
    private fun recalculateRecipe() {
        val craftInput = CraftingInput.of(3,3, container.items.subList(1,10))
        fun <T : CookingPotRecipeBase> fetchRecipe(
            recipeType: RecipeType<T>
        ): Optional<RecipeHolder<CookingPotRecipeBase>> {
            val optional = level.recipeManager.getRecipeFor(recipeType, craftInput, level)
            @Suppress("UNCHECKED_CAST")
            return optional.map { it as RecipeHolder<CookingPotRecipeBase> }
        }

        val recipe = fetchRecipe(CobblemonRecipeTypes.COOKING_POT_COOKING)
            .orElseGet { fetchRecipe(CobblemonRecipeTypes.COOKING_POT_SHAPELESS).orElse(null) }

        currentActiveRecipe = recipe
        if (recipe != null) {
            previewItem = recipe.value.assemble(craftInput, level.registryAccess())
            // Apply seasoning to the preview item
            recipe.value.applySeasoning(
                previewItem,
                container.items.subList(CopperOvenBlockEntity.SEASONING_SLOTS.first,
                    CopperOvenBlockEntity.SEASONING_SLOTS.last + 1)
                    .filterNotNull()
                    .filter { !it.isEmpty && it.`is`(recipe.value.seasoningTag) })

        } else previewItem = ItemStack.EMPTY
    }

    override fun getResultSlotIndex(): Int {
        return -1
    }

    override fun getGridWidth(): Int {
        return CopperOvenBlockEntity.CRAFTING_GRID_WIDTH
    }

    override fun getGridHeight(): Int {
        return CopperOvenBlockEntity.CRAFTING_GRID_WIDTH
    }

    override fun getSize(): Int {
        return CopperOvenBlockEntity.CRAFTING_GRID_SLOTS.count() +
            CopperOvenBlockEntity.SEASONING_SLOTS.count()
    }

    override fun getRecipeBookType(): RecipeBookType {
        return COOKING_POT
    }

    override fun shouldMoveToInventory(slotIndex: Int): Boolean {
        val containerSlot = slotIndex + CopperOvenBlockEntity.CRAFTING_GRID_SLOTS.first
        return containerSlot !in CopperOvenBlockEntity.SEASONING_SLOTS
    }

    override fun quickMoveStack(
        player: Player,
        index: Int
    ): ItemStack {
        var itemStack = ItemStack.EMPTY
        val slot = slots.getOrNull(index) ?: return ItemStack.EMPTY

        if (slot.hasItem()) {
            val slotItemStack = slot.item
            itemStack = slotItemStack.copy()

            val gridStart = 0
            val gridEnd = gridStart + CopperOvenBlockEntity.CRAFTING_GRID_SLOTS.count()
            val seasoningEnd = gridEnd + CopperOvenBlockEntity.SEASONING_SLOTS.count()
            val playerInventoryStart = seasoningEnd
            if (index >= playerInventoryStart) {
                if (Seasonings.isSeasoning(slotItemStack)) {
                    if (!this.moveItemStackTo(slotItemStack, gridStart, gridEnd, false) &&
                        !this.moveItemStackTo(slotItemStack, gridEnd, seasoningEnd, false)
                    ) {
                        return ItemStack.EMPTY
                    }
                } else if (!this.moveItemStackTo(slotItemStack, gridStart, gridEnd, false)) {
                    return ItemStack.EMPTY
                }
            } else if (index in gridStart until seasoningEnd &&
                !this.moveItemStackTo(slotItemStack, playerInventoryStart, slots.size, false)
            ) {
                return ItemStack.EMPTY
            }

            if (slotItemStack.isEmpty) {
                slot.setByPlayer(ItemStack.EMPTY)
            } else {
                slot.setChanged()
            }

            if (slotItemStack.count == itemStack.count) {
                return ItemStack.EMPTY
            }

            slot.onTake(player, slotItemStack)
        }

        return itemStack
    }

    override fun stillValid(player: Player): Boolean {
        return this.container.stillValid(player)
    }

    override fun slotChanged(
        containerToSend: AbstractContainerMenu,
        dataSlotIndex: Int,
        stack: ItemStack
    ) {
        if (CopperOvenBlockEntity.CRAFTING_GRID_SLOTS.contains(dataSlotIndex) || CopperOvenBlockEntity.SEASONING_SLOTS.contains(dataSlotIndex)) recalculateRecipe()
        broadcastChanges()
    }

    override fun dataChanged(
        containerMenu: AbstractContainerMenu,
        dataSlotIndex: Int,
        value: Int
    ) {
    }

    override fun handlePlacement(placeAll: Boolean, recipe: RecipeHolder<*>, player: ServerPlayer) {
        val recipeValue = recipe.value()
        if (recipeValue is CookingPotRecipeBase) {
            @Suppress("UNCHECKED_CAST")
            val castedRecipe = recipe as RecipeHolder<CookingPotRecipeBase>

            // Save seasoning contents
            val seasoningSlots = CopperOvenBlockEntity.SEASONING_SLOTS
            val preservedSeasonings = seasoningSlots.map { container.getItem(it).copy() }

            this.beginPlacingRecipe()
            try {
                val serverPlaceRecipe = ServerPlaceRecipe(this)
                serverPlaceRecipe.recipeClicked(player, castedRecipe, placeAll)
            } finally {
                this.finishPlacingRecipe(castedRecipe)
            }

            seasoningSlots.forEachIndexed { index, slot ->
                container.setItem(slot, preservedSeasonings[index])
            }
        } else {
            throw IllegalArgumentException("Unsupported recipe type: ${recipeValue::class.java.name}")
        }
    }

    fun getBurnProgress(): Float {
        val i = this.containerData.get(0)
        val j = this.containerData.get(1)
        return if (j != 0 && i != 0) {
            Mth.clamp((i.toFloat() / j.toFloat()), 0.0F, 1.0F)
        } else {
            0.0F;
        }
    }
}