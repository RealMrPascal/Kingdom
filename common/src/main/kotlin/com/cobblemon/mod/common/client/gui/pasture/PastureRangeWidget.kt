/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.gui.pasture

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
import net.minecraft.core.Direction

class PastureRangeWidget(x: Int, y: Int, private val configuration: PasturePCGUIConfiguration) :
    SoundlessWidget(x, y, StorageWidget.SCREEN_WIDTH, StorageWidget.SCREEN_HEIGHT, lang("ui.pasture.range")) {

    private val rangeResource = cobblemonResource("textures/gui/pasture/pasture_range.png")
    private val glowResource = cobblemonResource("textures/gui/pc/wallpaper/basic/glow/wallpaper_basic_05.png")
    private val overlayResource = cobblemonResource("textures/gui/pc/pc_screen_overlay.png")
    private val directions = listOf(configuration.facing, configuration.facing.clockWise, configuration.facing.opposite, configuration.facing.counterClockWise)
    private val arrowPositions = listOf(90 to 32, 135 to 78, 90 to 123, 45 to 78)
    // Centers of the numeral shadows in pasture_range.png, relative to its (85, 27) panel origin.
    private val numberPositions = listOf(89 to 37, 125 to 77, 89 to 114, 53 to 77)
    private var hoveredDirection: Direction? = null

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
        val options = Minecraft.getInstance().options
        drawScaledText(context, text = lang("ui.pasture.range.increase", options.keyAttack.translatedKeyMessage), x = x + 5, y = y + 5, scale = 0.5F, colour = 0xFF002B36.toInt(), shadow = true)
        drawScaledText(context, text = lang("ui.pasture.range.decrease", options.keyUse.translatedKeyMessage), x = x + 5, y = y + 11, scale = 0.5F, colour = 0xFF002B36.toInt(), shadow = true)
        hoveredDirection = directionAt(mouseX.toDouble(), mouseY.toDouble())
        context.pose().pushPose()
        context.pose().translate(-0.5F, 0F, 0F)
        directions.forEachIndexed { index, direction ->
            val (numberX, numberY) = numberPositions[index]
            drawScaledText(context, text = net.minecraft.network.chat.Component.literal(configuration.range[direction].toString()),
                x = x + numberX + 1, y = y + numberY - 7, centered = true,
                colour = if (hoveredDirection == direction) 0xFFFFFFFF.toInt() else 0xFF002B36.toInt())
        }
        context.pose().popPose()
    }

    private fun directionAt(mouseX: Double, mouseY: Double): Direction? {
        val index = arrowPositions.indexOfFirst { (arrowX, arrowY) ->
            mouseX >= x + arrowX - 16 && mouseX < x + arrowX + 16 &&
                mouseY >= y + arrowY - 16 && mouseY < y + arrowY + 16
        }
        return directions.getOrNull(index)
    }

    private fun adjust(direction: Direction, increase: Boolean): Boolean {
        AdjustPastureRangePacket(configuration.pastureId, direction, increase).sendToServer()
        return true
    }

    override fun mouseClicked(pMouseX: Double, pMouseY: Double, pButton: Int): Boolean {
        val direction = directionAt(pMouseX, pMouseY) ?: return false
        val options = Minecraft.getInstance().options
        return when {
            options.keyAttack.matchesMouse(pButton) -> adjust(direction, true)
            options.keyUse.matchesMouse(pButton) -> adjust(direction, false)
            else -> false
        }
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
