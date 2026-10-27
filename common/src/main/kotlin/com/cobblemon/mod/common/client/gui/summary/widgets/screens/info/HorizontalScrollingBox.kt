package com.cobblemon.mod.common.client.gui.summary.widgets.screens.info

import com.cobblemon.mod.common.client.CobblemonClient
import com.cobblemon.mod.common.client.gui.CobblemonRenderable
import com.cobblemon.mod.common.client.render.drawScaledText
import juuxel.adorn.util.Colors
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.narration.NarrationElementOutput
import net.minecraft.client.sounds.SoundManager
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent

class HorizontalScrollingBox(
    x: Int, y: Int, width: Int, height: Int,
    val scale: Float = 0.5f,
    var textLines: MutableList<MutableComponent> = mutableListOf()
) : AbstractWidget(x, y, width, height, Component.literal("")), CobblemonRenderable {

    var horizontalScroll = 0

    override fun playDownSound(handler: SoundManager) {
    }

    fun getMaxScroll(): Int {
        val longestLine = textLines.maxByOrNull {
            Minecraft.getInstance().font.width(it)
        } ?: Component.literal("")

        return maxOf(
            0,
            (Minecraft.getInstance().font.width(longestLine) * scale).toInt() - width + 5
        )
    }

    override fun renderWidget(
        context: GuiGraphics,
        mouseX: Int,
        mouseY: Int,
        partialTick: Float
    ) {
//        context.fill(x, y, x + width, y + height, Colors.WHITE)
        context.enableScissor(x, y, x + width, y + height)
        var currentY = y
        for (i in textLines) {
            drawScaledText(
                context = context,
                text = i,
                x = x - horizontalScroll,
                y = currentY,
                scale = scale
            )
            currentY += 5
        }
        context.disableScissor()
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        if (!isMouseOver(mouseX, mouseY)) return false

        val amount = if (scrollX != 0.0) scrollX else scrollY
        horizontalScroll -= (amount * 10).toInt()

        horizontalScroll = horizontalScroll.coerceIn(0, getMaxScroll())

        return true
    }

    override fun updateWidgetNarration(narrationElementOutput: NarrationElementOutput) {
        defaultButtonNarrationText(narrationElementOutput)
    }
}