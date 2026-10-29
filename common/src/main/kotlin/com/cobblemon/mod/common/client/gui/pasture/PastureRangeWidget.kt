/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.gui.pasture

import com.cobblemon.mod.common.CobblemonSounds
import com.cobblemon.mod.common.api.gui.blitk
import com.cobblemon.mod.common.api.text.bold
import com.cobblemon.mod.common.api.text.font
import com.cobblemon.mod.common.client.CobblemonResources
import com.cobblemon.mod.common.client.gui.pc.StorageWidget
import com.cobblemon.mod.common.client.gui.summary.widgets.SoundlessWidget
import com.cobblemon.mod.common.client.render.drawScaledText
import com.cobblemon.mod.common.client.render.gui.PCBoxWallpaperRepository
import com.cobblemon.mod.common.net.messages.server.pasture.AdjustPastureRangePacket
import com.cobblemon.mod.common.util.cobblemonResource
import com.cobblemon.mod.common.util.lang
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.core.Direction
import net.minecraft.network.chat.Component

class PastureRangeWidget(x: Int, y: Int, private val configuration: PasturePCGUIConfiguration) :
    SoundlessWidget(x, y, StorageWidget.SCREEN_WIDTH, StorageWidget.SCREEN_HEIGHT, lang("ui.pasture.range")) {

    private val rangeResource = cobblemonResource("textures/gui/pasture/pasture_range.png")
    private val glowResource = cobblemonResource("textures/gui/pc/wallpaper/basic/glow/wallpaper_basic_05.png")
    private val overlayResource = cobblemonResource("textures/gui/pc/pc_screen_overlay.png")
    private val infoResource = cobblemonResource("textures/gui/pasture/pasture_range_help.png")
    private val infoButtonResource = cobblemonResource("textures/gui/pasture/pasture_button.png")
    private val infoButtonSize = 17
    private val directions = listOf(configuration.facing, configuration.facing.clockWise, configuration.facing.opposite, configuration.facing.counterClockWise)
    private val arrowBounds = listOf(
        intArrayOf(75, 17, 103, 46), intArrayOf(116, 64, 152, 96),
        intArrayOf(75, 109, 103, 143), intArrayOf(26, 64, 62, 96)
    )
    // Centers of the numeral shadows in pasture_range.png, relative to its (85, 27) panel origin.
    private val numberPositions = listOf(89 to 37, 125 to 77, 89 to 114, 53 to 77)
    private var hoveredDirection: Direction? = null
    private var showInfo = false
    val isInfoOpen get() = showInfo
    fun closeInfo() { showInfo = false }

    private val infoButtonX get() = x + 5
    private val infoButtonY get() = y + 5
    private val infoPanelX get() = x + 7
    private val infoPanelY get() = y + 40
    private val infoPanelWidth = 160
    private val infoPanelHeight = 74

    override fun renderWidget(context: GuiGraphics, mouseX: Int, mouseY: Int, delta: Float) {
        blitk(
            matrixStack = context.pose(), texture = PCBoxWallpaperRepository.defaultWallpaper,
            x = x, y = y, width = width, height = height
        )
        blitk(
            matrixStack = context.pose(), texture = rangeResource,
            x = x + 3, y = y + 3, width = width - 6, height = height - 6,
            uOffset = 88, vOffset = 30, textureWidth = 349, textureHeight = 205
        )
        blitk(
            matrixStack = context.pose(), texture = glowResource,
            x = x - 17, y = y - 17, width = 208, height = 189
        )
        blitk(matrixStack = context.pose(), texture = overlayResource, x = x, y = y, width = width, height = height)
        hoveredDirection = if (showInfo) null else directionAt(mouseX.toDouble(), mouseY.toDouble())
        directions.indexOf(hoveredDirection).takeIf { it >= 0 }?.let { index ->
            renderArrowHighlight(context, index)
        }
        context.pose().pushPose()
        context.pose().translate(-0.5F, 0F, 0F)
        directions.forEachIndexed { index, direction ->
            val (numberX, numberY) = numberPositions[index]
            drawScaledText(context, text = Component.literal(configuration.range[direction].toString()),
                x = x + numberX + 1, y = y + numberY - 7, centered = true,
                colour = 0xFFFFFFFF.toInt())
        }
        context.pose().popPose()
        if (showInfo) context.fill(x + 3, y + 3, x + width - 3, y + height - 3, 0xAA002730.toInt())
        val infoHovered = isOverInfoButton(mouseX.toDouble(), mouseY.toDouble())
        // Use the same button face and persistent open-state highlight as the gear.
        blitk(matrixStack = context.pose(), texture = infoButtonResource,
            x = infoButtonX, y = infoButtonY, width = 13, height = infoButtonSize,
            textureWidth = 70, textureHeight = 34)
        blitk(matrixStack = context.pose(), texture = infoButtonResource,
            x = infoButtonX + 13, y = infoButtonY, width = 4, height = infoButtonSize,
            uOffset = 66, textureWidth = 70, textureHeight = 34)
        if (showInfo || infoHovered) context.fill(infoButtonX + 2, infoButtonY + 2,
            infoButtonX + 16, infoButtonY + 15, 0x88FFFFFF.toInt())
        blitk(matrixStack = context.pose(), texture = infoResource,
            x = infoButtonX + 4.5F, y = infoButtonY + 3.5F, width = 8, height = 10)
        if (showInfo) {
            val options = Minecraft.getInstance().options
            val boxX = infoPanelX
            val boxY = infoPanelY
            val boxWidth = infoPanelWidth
            val boxHeight = infoPanelHeight
            context.fill(boxX + 1, boxY, boxX + boxWidth - 1, boxY + boxHeight, 0x96FFFFFF.toInt())
            context.fill(boxX, boxY + 1, boxX + boxWidth, boxY + boxHeight - 1, 0x96FFFFFF.toInt())
            blitk(matrixStack = context.pose(), texture = PCBoxWallpaperRepository.defaultWallpaper,
                x = boxX + 1, y = boxY + 1, width = boxWidth - 2, height = boxHeight - 2,
                textureWidth = StorageWidget.SCREEN_WIDTH, textureHeight = StorageWidget.SCREEN_HEIGHT)
            val increaseBinding = if (options.keyAttack.matchesMouse(0)) lang("ui.pasture.range.left_click")
                else options.keyAttack.translatedKeyMessage.copy()
            val decreaseBinding = if (options.keyUse.matchesMouse(1)) lang("ui.pasture.range.right_click")
                else options.keyUse.translatedKeyMessage.copy()
            val columns = listOf(
                Triple(boxX + 43, lang("ui.pasture.range.increase").bold(), listOf(increaseBinding, lang("ui.pasture.range.scroll_up"))),
                Triple(boxX + 117, lang("ui.pasture.range.decrease").bold(), listOf(decreaseBinding, lang("ui.pasture.range.scroll_down")))
            )
            val detailWidth = columns.flatMap { it.third }.maxOf {
                Minecraft.getInstance().font.width(it.copy().font(CobblemonResources.DEFAULT_LARGE))
            }
            val detailScale = minOf(1F, 72F / detailWidth)
            drawScaledText(context, font = CobblemonResources.DEFAULT_LARGE,
                text = lang("ui.pasture.range.help_title").bold(), x = boxX + 80, y = boxY + 8,
                centered = true, shadow = true)
            context.fill(boxX + 8, boxY + 22, boxX + boxWidth - 8, boxY + 23, 0x96FFFFFF.toInt())
            context.fill(boxX + 80, boxY + 27, boxX + 81, boxY + 66, 0x96FFFFFF.toInt())
            columns.forEach { (centerX, title, details) ->
                drawScaledText(context, font = CobblemonResources.DEFAULT_LARGE,
                    text = title, x = centerX, y = boxY + 29, centered = true, shadow = true)
                details.forEachIndexed { index, line ->
                    drawScaledText(context, font = CobblemonResources.DEFAULT_LARGE,
                        text = line, x = centerX, y = boxY + 44 + index * 14,
                        scale = detailScale, centered = true, shadow = true)
                }
            }
        }
    }

    private fun renderArrowHighlight(context: GuiGraphics, index: Int) {
        fun fill(left: Int, top: Int, right: Int, bottom: Int) {
            context.fill(x + left, y + top, x + right, y + bottom, 0x66FFFFFF)
        }
        // Trace the arrow faces in pasture_range.png; horizontal arrows have longer stems.
        // Keep their offset drop shadows visible instead of brightening the surrounding background.
        when (index) {
            0 -> {
                for (row in 0..14) {
                    val halfWidth = 3 + minOf(row, 11)
                    fill(89 - halfWidth, 17 + row, 89 + halfWidth, 18 + row)
                }
                fill(81, 32, 97, 41)
            }
            1, 3 -> {
                for (row in 0..26) {
                    val tip = 141 + minOf(row, 11, 26 - row)
                    if (index == 1) fill(137, 64 + row, tip, 65 + row)
                    else fill(178 - tip, 64 + row, 41, 65 + row)
                }
                if (index == 1) fill(116, 72, 137, 83)
                else fill(41, 72, 62, 83)
            }
            2 -> {
                fill(81, 109, 97, 123)
                for (row in 0..14) {
                    val halfWidth = 14 - maxOf(0, row - 3)
                    fill(89 - halfWidth, 123 + row, 89 + halfWidth, 124 + row)
                }
            }
        }
    }

    private fun directionAt(mouseX: Double, mouseY: Double): Direction? {
        val index = arrowBounds.indexOfFirst { (left, top, right, bottom) ->
            mouseX >= x + left && mouseX < x + right &&
                mouseY >= y + top && mouseY < y + bottom
        }
        return directions.getOrNull(index)
    }

    private fun adjust(direction: Direction, increase: Boolean): Boolean {
        AdjustPastureRangePacket(configuration.pastureId, direction, increase).sendToServer()
        return true
    }

    private fun isOverInfoButton(mouseX: Double, mouseY: Double) =
        mouseX >= infoButtonX && mouseX < infoButtonX + infoButtonSize &&
            mouseY >= infoButtonY && mouseY < infoButtonY + infoButtonSize

    override fun mouseClicked(pMouseX: Double, pMouseY: Double, pButton: Int): Boolean {
        if (pButton == 0 && isOverInfoButton(pMouseX, pMouseY)) {
            showInfo = !showInfo
            Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(CobblemonSounds.PC_CLICK, 1F))
            return true
        }
        if (showInfo) {
            if (pMouseX < infoPanelX || pMouseX >= infoPanelX + infoPanelWidth ||
                pMouseY < infoPanelY || pMouseY >= infoPanelY + infoPanelHeight) closeInfo()
            return true
        }
        val direction = directionAt(pMouseX, pMouseY) ?: return false
        val options = Minecraft.getInstance().options
        return when {
            options.keyAttack.matchesMouse(pButton) -> adjust(direction, true)
            options.keyUse.matchesMouse(pButton) -> adjust(direction, false)
            else -> false
        }
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        if (showInfo) return true
        val direction = directionAt(mouseX, mouseY) ?: return false
        if (scrollY == 0.0) return false
        return adjust(direction, scrollY > 0)
    }

    override fun keyPressed(pKeyCode: Int, pScanCode: Int, pModifiers: Int): Boolean {
        if (showInfo) return !Minecraft.getInstance().options.keyInventory.matches(pKeyCode, pScanCode)
        val direction = hoveredDirection ?: return false
        val options = Minecraft.getInstance().options
        return when {
            options.keyAttack.matches(pKeyCode, pScanCode) -> adjust(direction, true)
            options.keyUse.matches(pKeyCode, pScanCode) -> adjust(direction, false)
            else -> false
        }
    }
}
