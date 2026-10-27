/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.gui.dialogue.widgets

import com.cobblemon.mod.common.api.gui.blitk
import com.cobblemon.mod.common.api.text.text
import com.cobblemon.mod.common.client.gui.ScrollingWidget
import com.cobblemon.mod.common.client.gui.dialogue.DialogueScreen
import com.cobblemon.mod.common.client.render.TextClipping
import com.cobblemon.mod.common.client.render.drawScaledText
import com.cobblemon.mod.common.net.messages.client.dialogue.dto.DialogueInputDTO
import com.cobblemon.mod.common.net.messages.server.dialogue.InputToDialoguePacket
import com.cobblemon.mod.common.util.cobblemonResource
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.locale.Language
import net.minecraft.network.chat.MutableComponent
import net.minecraft.resources.Identifier
import net.minecraft.util.FormattedCharSequence
import net.minecraft.util.Mth

/**
 * UI element for showing the lines of dialogue text.
 *
 * @author Hiroku
 * @since December 29th, 2023
 */
class DialogueBox(
    val dialogueScreen: DialogueScreen,
    val listX: Int = 0,
    val listY: Int = 0,
    val frameWidth: Int,
    height: Int,
    val background: Identifier?,
    messages: MutableList<MutableComponent>,
    textColor: String?
): ScrollingWidget<DialogueBox.DialogueLine>(
    left = listX,
    top = listY,
    width = frameWidth,
    height = height,
    slotHeight = LINE_HEIGHT,
    scrollBarWidth = SCROLL_BAR_WIDTH
) {
    companion object {
        const val SCROLL_TRACK_WIDTH = 2
        const val SCROLL_BAR_WIDTH = 4
        const val LINE_HEIGHT = 12
        const val LINE_WIDTH = 168
        val boxResource = cobblemonResource("textures/gui/dialogue/dialogue_box.png")
    }

    val dialogue = dialogueScreen.dialogueDTO

    init {
        correctSize()

        val lineColor = textColor?.toInt(16) ?: 0x4C4C4C
        val textRenderer = Minecraft.getInstance().font

        messages.flatMap { Language.getInstance().getVisualOrder(textRenderer.splitter.splitLines(it, LINE_WIDTH, it.style)) }
            .forEach { addEntry(DialogueLine(it, lineColor)) }

        // Add empty line for bottom padding if text area height is larger than box height
        if (contentHeight() > (height - 2)) addEntry(DialogueLine(FormattedCharSequence.EMPTY, lineColor))
    }

    override fun renderScrollbar(context: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        val xLeft = this.scrollBarX()
        val yStart = y + 2

        val barHeight = this.bottom - yStart

        var yBottom = ((barHeight * barHeight).toFloat() / this.contentHeight().toFloat()).toInt()
        yBottom = Mth.clamp(yBottom, 32, barHeight - 8)
        var yTop = scrollAmount().toInt() * (barHeight - yBottom) / this.maxScrollAmount() + yStart
        if (yTop < yStart) yTop = yStart

        // Scroll Track
        blitk(
            texture = background ?: boxResource,
            context = context,
            x = xLeft + 1,
            y = yStart,
            width = SCROLL_TRACK_WIDTH,
            height = height - 4,
            uOffset = DialogueScreen.BOX_WIDTH + DialoguePortraitWidget.DIALOGUE_ARROW_WIDTH,
            textureHeight = DialogueScreen.BOX_HEIGHT,
            textureWidth = frameWidth + DialoguePortraitWidget.DIALOGUE_ARROW_WIDTH + SCROLL_BAR_WIDTH + SCROLL_TRACK_WIDTH
        )

        // Scroll Bar
        blitk(
            texture = background ?: boxResource,
            context = context,
            x = xLeft,
            y = yTop,
            width = SCROLL_BAR_WIDTH,
            height = yBottom,
            uOffset = DialogueScreen.BOX_WIDTH + DialoguePortraitWidget.DIALOGUE_ARROW_WIDTH + SCROLL_TRACK_WIDTH,
            textureHeight = DialogueScreen.BOX_HEIGHT,
            textureWidth = frameWidth + DialoguePortraitWidget.DIALOGUE_ARROW_WIDTH + SCROLL_BAR_WIDTH + SCROLL_TRACK_WIDTH
        )
    }

    private fun correctSize() {
        setSize(width, height)
        x = listX
        y = listY
    }

    override fun addEntry(entry: DialogueLine): Int {
        return super.addEntry(entry)
    }

    override fun getRowWidth(): Int {
        return LINE_WIDTH
    }

    override fun scrollBarX(): Int {
        return this.x + 186
    }

    override fun getBottom(): Int {
        return this.y + this.height - 2
    }

    override fun extractWidgetRenderState(context: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTicks: Float) {
        val gibber = dialogueScreen.gibber
        correctSize()
        blitk(
            context = context,
            texture = background ?: boxResource,
            x = x,
            y = y,
            height = height,
            width = frameWidth,
            textureWidth = frameWidth + DialoguePortraitWidget.DIALOGUE_ARROW_WIDTH + SCROLL_BAR_WIDTH + SCROLL_TRACK_WIDTH
        )
        TextClipping.doWithMaxCharacters(if (gibber?.graduallyShowText == true && !dialogueScreen.gibberDone) dialogueScreen.gibberIndex else -1) {
            super.extractWidgetRenderState(context, mouseX, mouseY, partialTicks)
        }
    }

    override fun enableScissor(context: GuiGraphicsExtractor) {
        val textBoxHeight = height
        context.enableScissor(
            this.x,
            this.y + 1,
            this.x + width - 1,
            this.y + textBoxHeight - 1
        )
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        // TODO change this coordinate check to just be "anywhere the scroll bar isn't"
        if (!dialogueScreen.waitingForServerUpdate &&
            event.x > this.x && event.x < this.scrollBarX() &&
            event.y > this.y && event.y < this.bottom
        ) {
            if (dialogue.dialogueInput.allowSkip && dialogue.dialogueInput.inputType in listOf(DialogueInputDTO.InputType.NONE, DialogueInputDTO.InputType.AUTO_CONTINUE)) {
                val gibber = dialogueScreen.gibber
                if (gibber != null && gibber.graduallyShowText && !dialogueScreen.gibberDone) {
                    if (gibber.allowSkip) {
                        dialogueScreen.gibberDone = true
                    }
                    return true
                }

                dialogueScreen.sendToServer(InputToDialoguePacket(dialogue.dialogueInput.inputId, "skip!"))
                return true
            }
        }

        return super.mouseClicked(event, doubleClick)
    }

    class DialogueLine(val line: FormattedCharSequence, val lineColor: Int) : Entry<DialogueLine>() {
        override fun getNarration() = "".text()

        override fun extractContent(
            context: GuiGraphicsExtractor,
            mouseX: Int,
            mouseY: Int,
            isHovered: Boolean,
            partialTicks: Float
        ) {
            drawScaledText(
                context,
                line,
                x + 14,
                y + 7,
                colour = lineColor
            )
        }
    }
}
