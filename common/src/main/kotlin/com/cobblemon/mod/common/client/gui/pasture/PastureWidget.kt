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
import com.cobblemon.mod.common.client.CobblemonResources
import com.cobblemon.mod.common.client.gui.pc.PCGUI
import com.cobblemon.mod.common.client.gui.pc.StorageWidget
import com.cobblemon.mod.common.client.gui.summary.widgets.SoundlessWidget
import com.cobblemon.mod.common.client.render.drawScaledText
import com.cobblemon.mod.common.net.messages.server.pasture.UnpastureAllPokemonPacket
import com.cobblemon.mod.common.util.cobblemonResource
import com.cobblemon.mod.common.util.lang
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.sounds.SoundManager
import net.minecraft.network.chat.Component
import net.minecraft.client.gui.components.Button

class PastureWidget(
    val storageWidget: StorageWidget,
    val pasturePCGUIConfiguration: PasturePCGUIConfiguration,
    x: Int,
    y: Int
): SoundlessWidget(
    x, y, PCGUI.RIGHT_PANEL_WIDTH, PCGUI.RIGHT_PANEL_HEIGHT, Component.literal("PastureWidget")) {

    companion object {
        private val baseResource = cobblemonResource("textures/gui/pasture/pasture_panel.png")
        private val buttonResource = cobblemonResource("textures/gui/pasture/pasture_button.png")
        private val gearResource = cobblemonResource("textures/gui/pasture/pasture_range_gear.png")
    }

    private val recallButton = RecallButton(
        x = x + 6,
        y = y + 153
    ) {
        storageWidget.pcGui.playSound(CobblemonSounds.PC_CLICK)
        UnpastureAllPokemonPacket(pasturePCGUIConfiguration.pastureId).sendToServer()
    }

    private val rangeButton = object : Button(x + 6, y + 174, 27, 17, lang("ui.pasture.range"), {
        storageWidget.pcGui.setPastureRangeEditing(!pasturePCGUIConfiguration.editingRange)
    }, DEFAULT_NARRATION) {
        override fun playDownSound(soundManager: SoundManager) {
            storageWidget.pcGui.playSound(CobblemonSounds.PC_CLICK)
        }
    }

    val pastureScrollList = PasturePokemonScrollList(
        listX = x + 6,
        listY = y + 31,
        parent = this
    )

    override fun renderWidget(context: GuiGraphics, mouseX: Int, mouseY: Int, delta: Float) {
        blitk(
            matrixStack = context.pose(),
            texture = baseResource,
            x = x,
            y = y,
            width = PCGUI.RIGHT_PANEL_WIDTH,
            height = PCGUI.RIGHT_PANEL_HEIGHT
        )

        drawScaledText(
            context = context,
            font = CobblemonResources.DEFAULT_LARGE,
            text = lang("ui.pasture").bold(),
            x = x + 31.5,
            y = y + 3.5,
            centered = true
        )

        pastureScrollList.render(context, mouseX, mouseY, delta)

        recallButton.render(context, mouseX, mouseY, delta)
        rangeButton.message = lang(if (pasturePCGUIConfiguration.editingRange) "ui.pasture.storage" else "ui.pasture.range")
        val buttonX = rangeButton.x
        val buttonY = rangeButton.y
        val highlighted = pasturePCGUIConfiguration.editingRange || rangeButton.isMouseOver(mouseX.toDouble(), mouseY.toDouble())
        blitk(matrixStack = context.pose(), texture = buttonResource, x = buttonX, y = buttonY,
            width = 23, height = 17, textureWidth = 70, textureHeight = 34)
        blitk(matrixStack = context.pose(), texture = buttonResource, x = buttonX + 23, y = buttonY,
            width = 4, height = 17, uOffset = 66, textureWidth = 70, textureHeight = 34)
        if (highlighted) context.fill(buttonX + 2, buttonY + 2, buttonX + 26, buttonY + 15, 0x88FFFFFF.toInt())
        val gearSize = 11
        val gearX = buttonX + (rangeButton.width - gearSize) / 2
        val gearY = buttonY + (rangeButton.height - gearSize) / 2
        if (highlighted) blitk(matrixStack = context.pose(), texture = gearResource,
            x = gearX + 1, y = gearY + 1, width = gearSize, height = gearSize,
            red = 0.2F, green = 0.2F, blue = 0.2F)
        blitk(matrixStack = context.pose(), texture = gearResource,
            x = gearX, y = gearY, width = gearSize, height = gearSize)
    }

    override fun mouseClicked(pMouseX: Double, pMouseY: Double, pButton: Int): Boolean {
        if (rangeButton.mouseClicked(pMouseX, pMouseY, pButton)) return true
        if (recallButton.isHovered(pMouseX, pMouseY)) recallButton.mouseClicked(pMouseX, pMouseY, pButton)
        if (pastureScrollList.isHovered(pMouseX, pMouseY)) pastureScrollList.mouseClicked(pMouseX, pMouseY, pButton)
        return super.mouseClicked(pMouseX, pMouseY, pButton)
    }
}
