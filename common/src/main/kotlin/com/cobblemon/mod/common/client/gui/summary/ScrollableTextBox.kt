/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.gui.summary

import com.cobblemon.mod.common.client.gui.CobblemonRenderable
import com.cobblemon.mod.common.client.render.drawScaledText
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.ObjectSelectionList
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.util.Mth

class ScrollableTextBoxEntry(
    var line : MutableComponent
) :
    ObjectSelectionList.Entry<ScrollableTextBoxEntry>() {

    override fun render(
        context: GuiGraphics,
        index: Int,
        rowTop: Int,
        rowLeft: Int,
        rowWidth: Int,
        rowHeight: Int,
        mouseX: Int,
        mouseY: Int,
        isHovered: Boolean,
        partialTicks: Float
    ) {
        drawScaledText(
            context = context,
            text = line,
            x = rowLeft + 82,
            y = rowTop,
            scale = 0.5F,
            shadow = true
        )
    }

    override fun getNarration(): Component {
        return line
    }
}

class ScrollableTextBox(
    private val listX: Int,
    private val listY: Int,
    height: Int,
    width: Int,
    slotHeight: Int
) : ObjectSelectionList<ScrollableTextBoxEntry>(
    Minecraft.getInstance(),
    width, // width
    height, // height
    0, // top
    slotHeight
), CobblemonRenderable {
    private var scrolling = false

    init {
        this.y = this.listY
        this.x = this.listX
        this.setRenderHeader(false, 0)
    }

    override fun getScrollbarPosition(): Int {
        return x + width - 3
    }

    override fun getMaxPosition(): Int {
        return super.getMaxPosition() + 3 // add bottom padding
    }

    // we do our own scrollbar rendering, and this being true renders the vanilla one
    override fun scrollbarVisible() = false

    override fun renderWidget(context: GuiGraphics, pMouseX: Int, pMouseY: Int, f: Float) {
        isHovered = pMouseX >= x && pMouseY >= y && pMouseX < x + width && pMouseY < y + height

        if (maxScroll > 0) {
            val right = x + width
            val bottom = y + height
            val darkGray = 0xFF5B595B.toInt()
            val lightGray = 0xFF8C8C8C.toInt()
            context.fill(right - 2, y + 2, right - 4, bottom - 2, darkGray)
            // vanilla scrollbar mumbo jumbo
            var scrollHeight = ((height * height).toFloat() / maxPosition.toFloat()).toInt()
            scrollHeight = Mth.clamp(scrollHeight, 32, height - 8)
            var scrollY = scrollAmount.toInt() * (height - scrollHeight + 2) / maxScroll + y - 1
            if (scrollY < y) { scrollY = y }

            context.fill(right - 2, scrollY + 2, right - 4, scrollY + scrollHeight - 3, lightGray)
        }

        context.enableScissor(
            x,
            y,
            x + width,
            y + height
        )
        super.renderWidget(context, pMouseX, pMouseY, f)
        context.disableScissor()
    }

    override fun mouseClicked(mouseX: Double, mouseY: Double, button: Int): Boolean {
        updateScrollingState(mouseX, mouseY)
        if (scrolling) isDragging = true

        return isDragging
    }

    override fun mouseDragged(mouseX: Double, mouseY: Double, button: Int, deltaX: Double, deltaY: Double): Boolean {
        if (scrolling) {
            if (mouseY < y) {
                scrollAmount = 0.0
            } else if (mouseY > bottom) {
                scrollAmount = maxScroll.toDouble()
            } else {
                scrollAmount += deltaY
            }
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY)
    }

    override fun renderListBackground(guiGraphics: GuiGraphics) {}

    private fun updateScrollingState(mouseX: Double, mouseY: Double) {
        scrolling = mouseX >= getScrollbarPosition().toDouble()
                && mouseX < (getScrollbarPosition() + 3).toDouble()
                && mouseY >= y
                && mouseY < bottom
    }

    fun setText(moveDescription: MutableComponent) {
        clearEntries()
        val splitWidth = 100
        val text = moveDescription.string
        val words = text.split(" ")
        val splitText = mutableListOf<String>()
        var currentLine = StringBuilder()

        for (word in words) {
            if (Minecraft.getInstance().font.width(currentLine.toString() + word) > splitWidth) {
                splitText.add(currentLine.toString())
                currentLine = StringBuilder(word)
            } else {
                if (currentLine.isNotEmpty()) {
                    currentLine.append(" ")
                }
                currentLine.append(word)
            }
        }
        if (currentLine.isNotEmpty()) {
            splitText.add(currentLine.toString())
        }

        for (part in splitText) {
            addEntry(ScrollableTextBoxEntry(Component.literal(part)))
        }
        scrollAmount = 0.0
    }
}
