/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.gui.cookingpot

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.gui.blitk
import com.cobblemon.mod.common.block.appliances.oven.CopperOvenMenu
import com.cobblemon.mod.common.block.appliances.oven.OvenSeasoningSlot
import com.cobblemon.mod.common.block.appliances.oven.OvenIngredientSlot
import com.cobblemon.mod.common.block.appliances.oven.OvenInputSlot
import com.cobblemon.mod.common.integration.jei.CobblemonJeiPlugin
import com.cobblemon.mod.common.integration.jei.cooking.CampfirePotRecipeCategory
import com.cobblemon.mod.common.util.cobblemonResource
import com.cobblemon.mod.common.util.lang
import net.fabricmc.api.EnvType
import net.fabricmc.api.Environment
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.network.chat.Component
import net.minecraft.references.Items
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.Slot
import kotlin.math.ceil

@Environment(EnvType.CLIENT)
class CopperOvenScreen(
    menu: CopperOvenMenu,
    val playerInventory: Inventory,
    title: Component
) : AbstractContainerScreen<CopperOvenMenu>(
    menu, playerInventory, lang("container.copper_oven")
) {

    companion object {
        private const val BACKGROUND_HEIGHT = 166
        private const val BACKGROUND_WIDTH = 176

        const val COOK_PROGRESS_HEIGHT = 11
        const val COOK_PROGRESS_WIDTH = 23

        private val BACKGROUND = cobblemonResource("textures/gui/campfirepot/copper_oven.png")
        val COOK_PROGRESS_SPRITE: ResourceLocation = cobblemonResource("textures/gui/campfirepot/powered_redstone.png")
        private val DISABLED_SLOT_LOCATION_SPRITE: ResourceLocation = ResourceLocation.withDefaultNamespace("container/crafter/disabled_slot")
    }

    init {
        this.imageWidth = BACKGROUND_WIDTH
        this.imageHeight = BACKGROUND_HEIGHT
    }

    override fun init() {
        super.init()

        this.titleLabelX = this.imageWidth - (BACKGROUND_WIDTH / 2) - (this.font.width(this.title) / 2)
        this.titleLabelY = 6
    }

    override fun renderLabels(guiGraphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        guiGraphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 4210752, false)
    }

    override fun renderBg(
        context: GuiGraphics,
        partialTick: Float,
        mouseX: Int,
        mouseY: Int
    ) {
        blitk(
            matrixStack = context.pose(),
            texture = BACKGROUND,
            x = leftPos, y = (height - BACKGROUND_HEIGHT) / 2,
            width = BACKGROUND_WIDTH, height = BACKGROUND_HEIGHT
        )

        val cookProgress = ceil(menu.getBurnProgress() * COOK_PROGRESS_WIDTH).toInt()
        blitk(
            matrixStack = context.pose(),
            texture = COOK_PROGRESS_SPRITE,
            x = leftPos + 95,
            y = topPos + 48,
            width = cookProgress,
            height = COOK_PROGRESS_HEIGHT,
            textureWidth = COOK_PROGRESS_WIDTH
        )
    }

    override fun render(
        context: GuiGraphics,
        mouseX: Int,
        mouseY: Int,
        partialTicks: Float
    ) {
        super.render(context, mouseX, mouseY, partialTicks)

        this.renderTooltip(context, mouseX, mouseY)
        if (hoveredSlot is OvenInputSlot && !menu.isSlotDisabled(hoveredSlot!!.index) && hoveredSlot!!.item.isEmpty) {
            context.renderTooltip(font, Component.translatable("gui.togglable_slot"), mouseX, mouseY)
        }

        val recipe = menu.currentActiveRecipe
        recipe?.value()?.result?.let {
            context.renderFakeItem(it, leftPos + 128, topPos + 55)
            context.renderItemDecorations(font, it, leftPos + 128, topPos + 55)
            if (isHovering(128, 55, 16, 16, mouseX.toDouble(), mouseY.toDouble()) && menu.carried.isEmpty) {
                context.renderTooltip(font, getTooltipFromContainerItem(it), it.tooltipImage, mouseX, mouseY)
            }
        }
    }

    override fun renderSlot(guiGraphics: GuiGraphics, slot: Slot) {
        if (slot is OvenSeasoningSlot && ((!menu.carried.isEmpty && !slot.mayPlace(menu.carried)) || (slot.hasItem() && !slot.mayPlace(slot.item))) ) {
            val x = slot.x
            val y = slot.y
            guiGraphics.fill(x,y,x+16,y+16,822018048)
        }

        if (slot is OvenInputSlot) {
            if ((menu as CopperOvenMenu).isSlotDisabled(slot.index)) {
                guiGraphics.blitSprite(DISABLED_SLOT_LOCATION_SPRITE, slot.x - 1, slot.y - 1, 18, 18)
                return
            }
        }

        super.renderSlot(guiGraphics, slot)
    }

    override fun mouseClicked(mouseX: Double, mouseY: Double, button: Int): Boolean {
        val progressX = leftPos + 96
        val progressY = topPos + 39
        if (Cobblemon.implementation.isModInstalled("jei") &&
            mouseX >= progressX && mouseX < progressX + COOK_PROGRESS_WIDTH &&
            mouseY >= progressY && mouseY < progressY + COOK_PROGRESS_HEIGHT
        ) {
            CobblemonJeiPlugin.jeiRuntime?.recipesGui?.showTypes(
                listOf(CampfirePotRecipeCategory.RECIPE_TYPE)
            )
            return true
        }

        return super.mouseClicked(mouseX, mouseY, button)
    }

    override fun renderTooltip(
        guiGraphics: GuiGraphics,
        mouseX: Int,
        mouseY: Int
    ) {
        val progressX = leftPos + 96
        val progressY = topPos + 39
        if (Cobblemon.implementation.isModInstalled("jei") &&
            mouseX >= progressX && mouseX < progressX + COOK_PROGRESS_WIDTH &&
            mouseY >= progressY && mouseY < progressY + COOK_PROGRESS_HEIGHT
        ) {
            guiGraphics.renderTooltip(
                this.font,
                Component.translatable("jei.tooltip.show.recipes"),
                mouseX,
                mouseY
            )
            return
        }
        super.renderTooltip(guiGraphics, mouseX, mouseY)
    }
}