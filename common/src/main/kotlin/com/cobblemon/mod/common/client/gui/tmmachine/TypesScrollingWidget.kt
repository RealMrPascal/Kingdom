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
import com.cobblemon.mod.common.api.text.text
import com.cobblemon.mod.common.api.types.ElementalType
import com.cobblemon.mod.common.api.types.ElementalTypes
import com.cobblemon.mod.common.client.gui.ScrollingWidget
import com.cobblemon.mod.common.client.gui.TypeIcon
import com.cobblemon.mod.common.client.gui.tmmachine.TypesScrollingWidget.ScrollSlotRow
import com.cobblemon.mod.common.util.cobblemonResource
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.network.chat.Component
import net.minecraft.util.ARGB
import net.minecraft.util.Mth

class TypesScrollingWidget(val pX: Int, val pY: Int, val setType: (ElementalType?) -> (Unit)): ScrollingWidget<ScrollSlotRow>(
    width = WIDTH,
    height = HEIGHT,
    left = pX,
    top = pY - HEIGHT,
    slotHeight = SLOT_SIZE + SLOT_SPACING,
    scrollBarWidth = 3
) {
    companion object {
        const val WIDTH = 113
        const val HEIGHT = 100
        const val SLOT_SIZE = 24
        const val SLOT_SPACING = 3
    }

    init {
        (listOf(null) + ElementalTypes.all()).chunked(4)
            .forEachIndexed { index, listChunk -> addEntry(ScrollSlotRow(listChunk, setType))
        }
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

    override fun enableScissor(context: GuiGraphicsExtractor) {
        context.enableScissor(
            this.x,
            this.y,
            this.x + width,
            this.y + height
        )
    }

    fun setDisabled(disabled: Boolean, vararg exclusions: ElementalType?) {
        children().forEach { row ->
            row.disabled = disabled
            row.disabledExclusions = exclusions.toSet() + null
        }
    }

    class ScrollSlotRow(val types:  List<ElementalType?>, val setType : (ElementalType?) -> Unit): Slot<ScrollSlotRow>() {
        companion object {
            private val allIconResource = cobblemonResource("textures/gui/tmmachine/type_slot_icon_all.png")
            private val slotResource = cobblemonResource("textures/gui/tmmachine/type_slot.png")
            private val slotDisabledResource = cobblemonResource("textures/gui/tmmachine/type_slot_disabled.png")
        }

        var disabled: Boolean = false
        var disabledExclusions: Set<ElementalType?> = setOf(null)

        override fun extractContent(
            graphics: GuiGraphicsExtractor,
            mouseX: Int,
            mouseY: Int,
            hovered: Boolean,
            a: Float
        ) {
            types.forEachIndexed { index, type ->
                val startPosX = x + ((SLOT_SPACING + SLOT_SIZE) * index)
                val startPosY = y + SLOT_SPACING + 1

                val slotHovered = getHoveredSlotIndex(mouseX, mouseY) == index
                blitk(
                    graphics,
                    texture = if (disabled && !disabledExclusions.contains(type)) slotDisabledResource else slotResource,
                    x = startPosX,
                    y = startPosY,
                    width = SLOT_SIZE,
                    height = SLOT_SIZE,
                    vOffset = if (slotHovered) SLOT_SIZE else 0,
                    textureHeight = SLOT_SIZE * 2
                )

                if (type != null) {
                    TypeIcon(startPosX + 3, startPosY + 3, type).render(graphics)
                } else {
                    blitk(
                        graphics,
                        texture = allIconResource,
                        x = startPosX + 7,
                        y = startPosY + 7,
                        width = 11,
                        height = 11
                    )
                }
            }
        }

        override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
            var disable = false

            val hoverIndex = getHoveredSlotIndex(event.x.toInt(), event.y.toInt())
            if (hoverIndex > -1 && hoverIndex < types.size) {
                val type = types[hoverIndex]
                disable = disabled && !disabledExclusions.contains(type)
                if (!disable) {
                    setType.invoke(type)
                    Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(CobblemonSounds.GUI_CLICK, 1.0F))
                }
            }

            return !disable
        }

        private fun getHoveredSlotIndex(mouseX: Int, mouseY: Int): Int {
            types.forEachIndexed { index, _ ->
                val startPosX = x + ((SLOT_SPACING + SLOT_SIZE) * index)
                val startPosY = y + SLOT_SPACING + 1

                if (mouseX in startPosX..(startPosX + SLOT_SIZE) && mouseY in startPosY..(startPosY + SLOT_SIZE)) {
                    return index
                }
            }
            return -1
        }

        override fun getNarration(): Component {
            if (types.isNotEmpty()) {
                return "${types[0]}-${types[types.size - 1]}".text()
            }
            return "".text()
        }
    }
}
