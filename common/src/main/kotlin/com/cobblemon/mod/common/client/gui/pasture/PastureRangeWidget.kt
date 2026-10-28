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

class PastureRangeWidget(x: Int, y: Int, private val configuration: PasturePCGUIConfiguration) :
    SoundlessWidget(x, y, StorageWidget.SCREEN_WIDTH, StorageWidget.SCREEN_HEIGHT, lang("ui.pasture.range")) {

    private val rangeResource = cobblemonResource("textures/gui/pasture/pasture_range.png")
    private val glowResource = cobblemonResource("textures/gui/pc/wallpaper/basic/glow/wallpaper_basic_05.png")
    private val overlayResource = cobblemonResource("textures/gui/pc/pc_screen_overlay.png")
    private val infoResource = cobblemonResource("textures/gui/summary/summary_tab_icon_info.png")
    private val directions = listOf(configuration.facing, configuration.facing.clockWise, configuration.facing.opposite, configuration.facing.counterClockWise)
    private val arrowBounds = listOf(
        intArrayOf(75, 17, 103, 46), intArrayOf(116, 64, 152, 96),
        intArrayOf(75, 109, 103, 143), intArrayOf(26, 64, 62, 96)
    )
    // Centers of the numeral shadows in pasture_range.png, relative to its (85, 27) panel origin.
    private val numberPositions = listOf(89 to 37, 125 to 77, 89 to 114, 53 to 77)
    private var hoveredDirection: Direction? = null
    private var showInfo = false

    private val infoButtonX get() = x + 5
    private val infoButtonY get() = y + 5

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
        hoveredDirection = directionAt(mouseX.toDouble(), mouseY.toDouble())
        directions.indexOf(hoveredDirection).takeIf { it >= 0 }?.let { index ->
            renderArrowHighlight(context, index)
        }
        context.pose().pushPose()
        context.pose().translate(-0.5F, 0F, 0F)
        directions.forEachIndexed { index, direction ->
            val (numberX, numberY) = numberPositions[index]
            drawScaledText(context, text = net.minecraft.network.chat.Component.literal(configuration.range[direction].toString()),
                x = x + numberX + 1, y = y + numberY - 7, centered = true,
                colour = 0xFFFFFFFF.toInt())
        }
        context.pose().popPose()
        val infoHovered = mouseX in infoButtonX until infoButtonX + 12 && mouseY in infoButtonY until infoButtonY + 12
        context.fill(infoButtonX, infoButtonY, infoButtonX + 12, infoButtonY + 12,
            if (showInfo || infoHovered) 0xFFFFFFFF.toInt() else 0xFF91C5C9.toInt())
        context.fill(infoButtonX + 1, infoButtonY + 1, infoButtonX + 11, infoButtonY + 11, 0xFF006775.toInt())
        blitk(matrixStack = context.pose(), texture = infoResource,
            x = infoButtonX + 2, y = infoButtonY + 2, width = 8, height = 8)
        if (showInfo) {
            val options = Minecraft.getInstance().options
            val font = Minecraft.getInstance().font
            val increaseLines = font.split(lang("ui.pasture.range.increase", options.keyAttack.translatedKeyMessage), 120)
            val decreaseLines = font.split(lang("ui.pasture.range.decrease", options.keyUse.translatedKeyMessage), 120)
            val boxX = infoButtonX
            val boxY = y + 20
            val boxHeight = (increaseLines.size + decreaseLines.size) * 5 + 8
            context.fill(boxX, boxY, boxX + 66, boxY + boxHeight, 0xFF91C5C9.toInt())
            context.fill(boxX + 1, boxY + 1, boxX + 65, boxY + boxHeight - 1, 0xE0004C59.toInt())
            var lineY = boxY + 3
            for (line in increaseLines) {
                drawScaledText(context, text = line, x = boxX + 3, y = lineY, scaleX = 0.5F, scaleY = 0.5F,
                    colour = 0xFFFFFFFF.toInt(), shadow = true)
                lineY += 5
            }
            lineY += 2
            for (line in decreaseLines) {
                drawScaledText(context, text = line, x = boxX + 3, y = lineY, scaleX = 0.5F, scaleY = 0.5F,
                    colour = 0xFFFFFFFF.toInt(), shadow = true)
                lineY += 5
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

    override fun mouseClicked(pMouseX: Double, pMouseY: Double, pButton: Int): Boolean {
        if (pButton == 0 && pMouseX >= infoButtonX && pMouseX < infoButtonX + 12 &&
            pMouseY >= infoButtonY && pMouseY < infoButtonY + 12) {
            showInfo = !showInfo
            Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(CobblemonSounds.PC_CLICK, 1F))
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
        val direction = directionAt(mouseX, mouseY) ?: return false
        if (scrollY == 0.0) return false
        return adjust(direction, scrollY > 0)
    }

    override fun keyPressed(pKeyCode: Int, pScanCode: Int, pModifiers: Int): Boolean {
        val direction = hoveredDirection ?: return false
        val options = Minecraft.getInstance().options
        return when {
            options.keyAttack.matches(pKeyCode, pScanCode) -> adjust(direction, true)
            options.keyUse.matches(pKeyCode, pScanCode) -> adjust(direction, false)
            else -> false
        }
    }
}
