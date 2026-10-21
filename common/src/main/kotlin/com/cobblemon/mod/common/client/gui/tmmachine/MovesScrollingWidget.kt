/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.gui.tmmachine

import com.cobblemon.mod.common.CobblemonSounds
import com.cobblemon.mod.common.api.gui.blitk
import com.cobblemon.mod.common.api.reactive.SettableObservable
import com.cobblemon.mod.common.api.text.bold
import com.cobblemon.mod.common.api.tms.TechnicalMachine
import com.cobblemon.mod.common.client.CobblemonResources
import com.cobblemon.mod.common.client.gui.MoveCategoryIcon
import com.cobblemon.mod.common.client.gui.ScrollingWidget
import com.cobblemon.mod.common.client.gui.TypeIcon
import com.cobblemon.mod.common.client.gui.interact.moveselect.MoveSlotButton
import com.cobblemon.mod.common.client.gui.summary.widgets.screens.moves.MoveSlotWidget
import com.cobblemon.mod.common.client.gui.tmmachine.MovesScrollingWidget.ScrollSlot
import com.cobblemon.mod.common.client.render.drawScaledText
import com.cobblemon.mod.common.util.cobblemonResource
import com.cobblemon.mod.common.util.lang
import com.cobblemon.mod.common.util.math.toRGB
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.util.ARGB
import net.minecraft.util.Mth

class MovesScrollingWidget(val pX: Int, val pY: Int, tmList: SettableObservable<MutableList<TechnicalMachine>>, val setTM: (TechnicalMachine?, Boolean) -> (Unit)): ScrollingWidget<ScrollSlot>(
    width = WIDTH,
    height = HEIGHT,
    left = pX,
    top = pY - HEIGHT,
    slotHeight = SLOT_HEIGHT + SLOT_SPACING
) {
    companion object {
        const val WIDTH = 115
        const val HEIGHT = 82
        const val SLOT_HEIGHT = 22
        const val SLOT_SPACING = 4

        val searchBar = cobblemonResource("textures/gui/tmmachine/search_bar.png")
    }

    var highlightedMoveId: Identifier? = null

    init {
        tmList.subscribeIncludingCurrent { tmList ->
            replaceEntries(tmList.map { tm -> ScrollSlot(tm, setTM) })
        }
    }

    fun setSlotHighlighted(id: Identifier?) {
        highlightedMoveId = id
        for (child in children()) {
            if (child is ScrollSlot) {
                child.highlighted = child.tm.id == highlightedMoveId
            }
        }
    }

    fun setDisabled(disabled: Boolean, exclude: TechnicalMachine? = null) {
        for (child in children()) {
            // Set disabled state for moves that do not match excluded move
            if (child is ScrollSlot) {
                val shouldDisable = child.tm != exclude
                child.highlighted = !shouldDisable
                child.disabled = disabled && shouldDisable
            }
        }
    }

    override fun scrollBarX(): Int = rowLeft + width - 3

    override fun extractWidgetRenderState(context: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        blitk(
            matrixStack = context.pose(),
            texture = searchBar,
            x = left - 4,
            y = y - 19,
            width = 120,
            height = 19
        )
        super.extractWidgetRenderState(context, mouseX, mouseY, delta)
    }

    override fun extractScrollbar(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        val xLeft = this.scrollBarX()
        val xRight = xLeft + 3

        val barHeight = this.bottom - this.y

        var yBottom = ((barHeight * barHeight).toFloat() / this.maxScrollAmount().toFloat()).toInt()
        yBottom = Mth.clamp(yBottom, 32, barHeight - 8)
        var yTop = scrollAmount().toInt() * (barHeight - yBottom) / this.maxScrollAmount() + this.y
        if (yTop < this.y) {
            yTop = this.y
        }

        graphics.fill(xLeft, this.y, xRight, this.bottom, ARGB.color(255, 75, 75, 75)) // background
        graphics.fill(xLeft,yTop, xRight, yTop + yBottom, ARGB.color(255, 141, 141, 141)) // base
    }

    class ScrollSlot(val tm: TechnicalMachine, val setTM : (TechnicalMachine?, clicked: Boolean) -> Unit): Slot<ScrollSlot>() {
        var posX: Int = 0
        var posY: Int = 0
        var highlighted = false
        var disabled = false

        override fun extractContent(
            graphics: GuiGraphicsExtractor,
            mouseX: Int,
            mouseY: Int,
            hovered: Boolean,
            a: Float
        ) {
            posX = x
            posY = y
            val moveTemplate = tm.moveName
            val rgb = moveTemplate.elementalType.hue.toRGB()
            val isHovered = hovered && (mouseX < x + (108)) // Prevent hover when over scrollbar
            val startPosY = y + SLOT_SPACING
            val startPosX = x + 1 // Hover border for move renders at x, so render move element to the right by 1

            val matrices = graphics.pose()
            blitk(
                matrixStack = matrices,
                texture = if (disabled) MoveSlotButton.moveDisabledResource else MoveSlotWidget.moveResource,
                x = startPosX,
                y = startPosY,
                width = MoveSlotWidget.MOVE_WIDTH,
                height = MoveSlotWidget.MOVE_HEIGHT,
                vOffset = if (isHovered) MoveSlotWidget.MOVE_HEIGHT else 0,
                textureHeight = MoveSlotWidget.MOVE_HEIGHT * 2,
                red = rgb.first,
                green = rgb.second,
                blue = rgb.third
            )

            blitk(
                matrixStack = matrices,
                texture = MoveSlotWidget.moveOverlayResource,
                x = startPosX,
                y = startPosY,
                width = MoveSlotWidget.MOVE_WIDTH,
                height = MoveSlotWidget.MOVE_HEIGHT
            )

            blitk(
                matrixStack = matrices,
                texture = MoveSlotWidget.moveOverlayBarResource,
                x = startPosX + 60,
                y = startPosY + 13,
                width = 47,
                height = 8
            )

            if (highlighted || (!disabled && isHovered)) {
                blitk(
                    matrixStack = matrices,
                    texture = MoveSlotWidget.moveSelectedOverlayResource,
                    x = startPosX - 1,
                    y = startPosY - 1,
                    width = MoveSlotWidget.MOVE_WIDTH + 2,
                    height = MoveSlotWidget.MOVE_HEIGHT + 2
                )
            }

            drawScaledText(
                context = graphics,
                font = CobblemonResources.DEFAULT_LARGE,
                text = lang("ui.moves.pp", moveTemplate.pp).bold(),
                x = startPosX + 93,
                y = startPosY + 13,
                centered = true
            )

            // Type Icon
            TypeIcon(
                x = x + 2,
                y = startPosY + 2,
                type = moveTemplate.elementalType
            ).render(graphics)

            // Move Category
            MoveCategoryIcon(
                x = x + 66,
                y = startPosY + 13.5,
                category = moveTemplate.damageCategory
            ).render(graphics)

            // Move Name
            drawScaledText(
                context = graphics,
                font = CobblemonResources.DEFAULT_LARGE,
                text = moveTemplate.displayName.bold(),
                x = x + 28,
                y = startPosY + 2,
                shadow = true
            )

            if (!disabled && isHovered) {
                setTM(tm, false)
            }
        }

        override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
            // Prevent clicking through scroll bar
            if (!disabled && (event.x < posX + (108))) {
                setTM(tm, true)
                Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(CobblemonSounds.GUI_CLICK, 1.0F))
            }
            return super.mouseClicked(event, doubleClick)
        }

        override fun getNarration(): Component {
            return tm.moveName.displayName
        }
    }
}
