/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.gui.pc

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.gui.blitk
import com.cobblemon.mod.common.client.CobblemonClient
import com.cobblemon.mod.common.client.gui.CobblemonRenderable
import com.cobblemon.mod.common.client.gui.PokemonGUIAnimationStyle
import com.cobblemon.mod.common.client.gui.drawProfilePokemon
import com.cobblemon.mod.common.client.gui.pasture.PasturePCGUIConfiguration
import com.cobblemon.mod.common.client.render.drawScaledText
import com.cobblemon.mod.common.client.render.models.blockbench.FloatingState
import com.cobblemon.mod.common.client.render.renderScaledGuiItemIcon
import com.cobblemon.mod.common.pokemon.Gender
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.util.cobblemonResource
import com.cobblemon.mod.common.util.lang
import com.cobblemon.mod.common.util.math.fromEulerXYZDegrees
import juuxel.adorn.util.Colors
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.Button
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.sounds.SoundManager
import net.minecraft.network.chat.Component
import net.minecraft.util.Mth
import org.joml.Quaternionf
import org.joml.Vector3f
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

open class StorageSlot(
    x: Int, y: Int,
    private val parent: StorageWidget,
    onPress: OnPress
) : Button(x, y, SIZE, SIZE, Component.literal("StorageSlot"), onPress, DEFAULT_NARRATION), CobblemonRenderable {
    val state = FloatingState()

    companion object {
        const val SIZE = 25

        private val genderIconMale = cobblemonResource("textures/gui/pc/gender_icon_male.png")
        private val genderIconFemale = cobblemonResource("textures/gui/pc/gender_icon_female.png")
        private val selectPointerResource = cobblemonResource("textures/gui/pc/pc_pointer.png")
        private val slotOverlayResource = cobblemonResource("textures/gui/pc/pc_slot_overlay.png")
        private val slotOverlayPastureIconResource = cobblemonResource("textures/gui/pasture/pc_slot_icon_pasture.png")
        private val slotOverlayMoveIconResource = cobblemonResource("textures/gui/pasture/pc_slot_icon_move.png")
    }

    protected var isSlotSelected = false;

    override fun playDownSound(soundManager: SoundManager) {
    }

    override fun renderWidget(context: GuiGraphics, mouseX: Int, mouseY: Int, delta: Float) {
        val selectionArea = parent.pcGui.getSelectionArea()
        if (selectionArea != null && parent.getSelectedPokemon(selectionArea).contains(this)) {
            val highlightColor = 0x40FFFFFF
            context.fill(x + 1, y, x + (SIZE - 1), y + SIZE, highlightColor)
            context.fill(x, y + 1, x + 1, y + (SIZE - 1), highlightColor)
            context.fill(x + SIZE - 1, y + 1, x + SIZE, y + (SIZE - 1), highlightColor)
        }
        if (shouldRender()) {
            renderSlot(context, x, y, delta)
        }

    }

    fun renderSlot(context: GuiGraphics, posX: Int, posY: Int, partialTicks: Float) {
        val pokemon = getPokemon() ?: return
        val matrices = context.pose()
        context.enableScissor(
            posX - 2,
            posY + 2,
            posX + SIZE + 4,
            posY + SIZE + 4
        )

        // Render Pokémon
        matrices.pushPose()
        matrices.translate(posX + (SIZE / 2.0), posY + 1.0, 0.0)
        matrices.scale(2.5F, 2.5F, 1F)

        val animationConfig = if (this is PartyStorageSlot) Cobblemon.config.summaryProfileAnimations else Cobblemon.config.pcProfileAnimations
        val shouldAnimate = when (animationConfig) {
            PokemonGUIAnimationStyle.ALWAYS_ANIMATE -> true
            PokemonGUIAnimationStyle.NEVER_ANIMATE -> false
            PokemonGUIAnimationStyle.ANIMATE_SELECTED -> isHoveredOrFocused
        }

        drawProfilePokemon(
            renderablePokemon = pokemon.asRenderablePokemon(),
            matrixStack = matrices,
            rotation = Quaternionf().fromEulerXYZDegrees(Vector3f(13F, 35F, 0F)),
            state = state,
            partialTicks = if (shouldAnimate) partialTicks else 0F,
            scale = 4.5F
        )
        matrices.popPose()

        context.disableScissor()

        if (!isSlotSelected) {
            // Ensure elements are not hidden behind Pokémon render
            matrices.pushPose()
            matrices.translate(0.0, 0.0, 100.0)
            // Level
            drawScaledText(
                context = context,
                text = lang("ui.lv.number", pokemon.level),
                x = posX + 1,
                y = posY + 1,
                shadow = true,
                scale = PCGUI.SCALE
            )

            if (pokemon.gender != Gender.GENDERLESS) {
                blitk(
                    matrixStack = matrices,
                    texture = if (pokemon.gender == Gender.MALE) genderIconMale else genderIconFemale,
                    x = (posX + 21) / PCGUI.SCALE,
                    y = (posY + 1) / PCGUI.SCALE,
                    width = 6,
                    height = 8,
                    scale = PCGUI.SCALE
                )
            }

            // Held Item
            val heldItem = pokemon.heldItemNoCopy()
            if (!heldItem.isEmpty) {
                renderScaledGuiItemIcon(
                    itemStack = heldItem,
                    x = posX + 16.0,
                    y = posY + 16.0,
                    scale = 0.5,
                    matrixStack = matrices
                )
            }

            // Pokemon health
            // Taken from vanilla durability rendering
            val currentHealth = pokemon.currentHealth
            val maxHealth = pokemon.maxHealth.toFloat()
            if (currentHealth < maxHealth && CobblemonClient.pcHealthToggle) {
                val damageValue = maxHealth - currentHealth
                val f = max(0.0f, (maxHealth - (maxHealth - currentHealth)) / maxHealth)
                val color = Mth.hsvToRgb(f / 3.0f, 1.0f, 1.0f)
                val totalWidth = 12
                val width = (totalWidth - damageValue * totalWidth / pokemon.maxHealth.toFloat()).roundToInt();
                val k = posX + 1
                val l = posY + 6
                val bgColor = if (this is PartyStorageSlot) Colors.BLACK else 0xFF3E3E3E.toInt()
                context.fill(RenderType.guiOverlay(), k, l, k + totalWidth, l + 1, bgColor)
                context.fill(RenderType.guiOverlay(), k, l, k + width, l + 1, color or bgColor)
            }
            matrices.popPose()
        }

        // Ensure overlay elements are on top
        matrices.pushPose()
        matrices.translate(0.0, 0.0, 500.0)

        val config = parent.pcGui.configuration
        if (pokemon.tetheringId != null && !isSlotSelected) {
            if (isStationary()) {
                blitk(
                    matrixStack = matrices,
                    x = posX,
                    y = posY,
                    width = SIZE,
                    height = SIZE,
                    texture = slotOverlayResource
                )
            }

            val opacity = if (config is PasturePCGUIConfiguration && config.pasturedPokemon.get().none { it.pokemonId == pokemon.uuid }) 0.5F else 1F

            blitk(
                matrixStack = matrices,
                x = (posX + 7.5) / PCGUI.SCALE,
                y = (posY + 7.5) / PCGUI.SCALE,
                width = 20,
                height = 20,
                texture = slotOverlayPastureIconResource,
                scale = PCGUI.SCALE,
                alpha = opacity
            )
        }

        if (isHoveredOrFocused) {
            // If pasture UI and slot is not in pasture
            if (config is PasturePCGUIConfiguration
                && pokemon.tetheringId == null
                && isStationary()
                && config.permissions.canPasture
                && config.canSelect(pokemon)
                && config.pasturedPokemon.get().size < config.limit
                && config.pasturedPokemon.get().count { it.playerId == Minecraft.getInstance().player!!.uuid } < config.permissions.maxPokemon
            ) {
                blitk(
                    matrixStack = matrices,
                    x = posX,
                    y = posY,
                    width = SIZE,
                    height = SIZE,
                    texture = slotOverlayResource
                )

                blitk(
                    matrixStack = matrices,
                    x = (posX + 7.5) / PCGUI.SCALE,
                    y = (posY + 7.5) / PCGUI.SCALE,
                    width = 20,
                    height = 20,
                    texture = slotOverlayMoveIconResource,
                    scale = PCGUI.SCALE
                )
            }

            // Arrow pointer
            blitk(
                matrixStack = matrices,
                texture = selectPointerResource,
                x = (posX + 10) / PCGUI.SCALE,
                y = ((posY - 3) / PCGUI.SCALE) - parent.pcGui.selectPointerOffsetY,
                width = 11,
                height = 8,
                scale = PCGUI.SCALE
            )
        }
        matrices.popPose()
    }

    open fun isStationary(): Boolean {
        return true
    }

    open fun getPokemon(): Pokemon? {
        return null
    }

    override fun isHoveredOrFocused(): Boolean {
        return getPokemon() == parent.pcGui.previewPokemon
    }

    open fun shouldRender(): Boolean {
        return parent.pcGui.search.passes(getPokemon())
    }

    open fun clickable(): Boolean {
        return getPokemon() == null || parent.pcGui.search.passes(getPokemon())
    }

    override fun mouseClicked(mouseX: Double, mouseY: Double, button: Int): Boolean {
        return if (clickable()) super.mouseClicked(mouseX, mouseY, button) else false
    }

    fun isHovered(mouseX: Int, mouseY: Int) = mouseX.toFloat() in (x.toFloat()..(x.toFloat() + SIZE)) && mouseY.toFloat() in (y.toFloat()..(y.toFloat() + SIZE))
}