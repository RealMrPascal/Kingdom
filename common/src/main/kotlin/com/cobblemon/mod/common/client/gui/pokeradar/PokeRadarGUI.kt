/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.gui.pokeradar

import com.cobblemon.mod.common.CobblemonSounds
import com.cobblemon.mod.common.api.pokedex.PokedexEntryProgress
import com.cobblemon.mod.common.client.CobblemonClient
import com.cobblemon.mod.common.client.gui.CobblemonRenderable
import com.cobblemon.mod.common.client.gui.drawProfilePokemon
import com.cobblemon.mod.common.client.pokeradar.ClientPokeRadar
import com.cobblemon.mod.common.client.pokeradar.PokeRadarType
import com.cobblemon.mod.common.client.render.models.blockbench.FloatingState
import com.cobblemon.mod.common.net.messages.server.pokeradar.PokeRadarSettingsPacket
import com.cobblemon.mod.common.pokemon.RenderablePokemon
import com.cobblemon.mod.common.pokeradar.PokeRadarPage
import com.cobblemon.mod.common.util.cobblemonResource
import com.cobblemon.mod.common.util.lang
import com.cobblemon.mod.common.util.math.fromEulerXYZDegrees
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import org.joml.Quaternionf
import org.joml.Vector3f

/**
 * Base for every Poké Radar page
 */
abstract class PokeRadarGUI(
	open val type: PokeRadarType,
	val page: PokeRadarPage
) : Screen(Component.translatable("cobblemon.ui.poke_radar.title")), CobblemonRenderable {

	companion object {
		const val WIDTH = 340
		const val HEIGHT = 232
		const val BACKGROUND = 0xE0101820.toInt()
		const val BORDER = 0xFF5A6E8C.toInt()
		const val CELL = 0x40FFFFFF
		const val CELL_HOVER = 0x80FFFFFF.toInt()
		const val CELL_SELECTED = 0x8055AAFF.toInt()

		val CAUGHT_ICON = cobblemonResource("textures/gui/poke_radar/caught.png")
		val UNKNOWN_ICON = cobblemonResource("textures/gui/poke_radar/unknown.png")
		val SELECTED_ICON = cobblemonResource("textures/gui/poke_radar/selected.png")

		fun open(type: PokeRadarType) {
			Minecraft.getInstance().setScreen(create(type, ClientPokeRadar.state.lastPage))
			ClientPokeRadar.playUiSound(CobblemonSounds.POKEDEX_OPEN)
		}

		fun create(
			type: PokeRadarType,
			page: PokeRadarPage,
			preselect: List<ResourceLocation> = emptyList()
		): PokeRadarGUI = when (page) {
			PokeRadarPage.RADAR -> RadarGUI(type)
			PokeRadarPage.TRACKING -> TrackingGUI(type, preselect)
			PokeRadarPage.NAV -> NavGUI(type)
		}

		fun knowledge(species: ResourceLocation): PokedexEntryProgress =
			CobblemonClient.clientPokedexData.getHighestKnowledgeForSpecies(species)

		fun seen(species: ResourceLocation) = knowledge(species) != PokedexEntryProgress.UNREGISTERED

		fun toggleLabel(selected: Boolean, label: Component): Component =
			Component.literal(if (selected) "§a✔ §r" else "").append(label)
	}

	protected val left get() = (width - WIDTH) / 2
	protected val top get() = (height - HEIGHT) / 2
	private val pendingTooltip = mutableListOf<Component>()

	override fun init() {
		PokeRadarPage.entries.forEachIndexed { index, target ->
			addRenderableWidget(
				Button.builder(lang("ui.poke_radar.page.${target.name.lowercase()}")) { switchPage(target) }
					.bounds(left + 4 + index * 66, top + 4, 64, 16)
					.build()
			).active = target != page
		}
		initPage()
	}

	protected abstract fun initPage()

	protected abstract fun renderPage(context: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float)

	open fun onDataChanged() = rebuildWidgets()

	fun switchPage(target: PokeRadarPage, preselect: List<ResourceLocation> = emptyList()) {
		ClientPokeRadar.state.lastPage = target
		PokeRadarSettingsPacket(target, ClientPokeRadar.state.muted).sendToServer()
		minecraft?.setScreen(create(type, target, preselect))
	}

	protected fun showTooltip(lines: List<Component>) {
		pendingTooltip.clear()
		pendingTooltip.addAll(lines)
	}

	protected fun button(
		label: Component,
		x: Int,
		y: Int,
		w: Int,
		h: Int = 18,
		tooltip: Component? = null,
		onPress: () -> Unit
	): Button =
		addRenderableWidget(Button.builder(label) { onPress() }.bounds(x, y, w, h).build().also { b ->
			tooltip?.let {
				b.tooltip =
					Tooltip.create(it)
			}
		})

	override fun renderBackground(context: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
		super.renderBackground(context, mouseX, mouseY, partialTick)
		context.fill(left, top, left + WIDTH, top + HEIGHT, BACKGROUND)
		context.renderOutline(left, top, WIDTH, HEIGHT, BORDER)
	}

	override fun render(context: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
		super.render(context, mouseX, mouseY, partialTick)
		renderPage(context, mouseX, mouseY, partialTick)
		if (pendingTooltip.isNotEmpty()) {
			context.renderComponentTooltip(font, pendingTooltip, mouseX, mouseY)
			pendingTooltip.clear()
		}
	}

	protected fun isIn(mouseX: Number, mouseY: Number, x: Int, y: Int, w: Int, h: Int) =
		mouseX.toDouble() in x.toDouble()..(x + w).toDouble() && mouseY.toDouble() in y.toDouble()..(y + h).toDouble()

	protected fun drawPokemon(
		context: GuiGraphics,
		pokemon: RenderablePokemon,
		x: Int,
		y: Int,
		w: Int,
		h: Int,
		scale: Float
	) {
		context.enableScissor(x, y, x + w, y + h)
		val matrices = context.pose()
		matrices.pushPose()
		matrices.translate(x + w / 2.0, y + h * 0.1, 0.0)
		val state = FloatingState()
		state.currentAspects = pokemon.aspects
		drawProfilePokemon(
			renderablePokemon = pokemon,
			matrixStack = matrices,
			rotation = Quaternionf().fromEulerXYZDegrees(Vector3f(13F, 35F, 0F)),
			state = state,
			partialTicks = 0F,
			scale = scale
		)
		matrices.popPose()
		context.disableScissor()
	}

	protected fun drawUnknown(context: GuiGraphics, x: Int, y: Int, w: Int, h: Int) =
		context.blit(UNKNOWN_ICON, x + (w - 8) / 2, y + (h - 10) / 2, 0F, 0F, 8, 10, 8, 10)

	protected fun drawCaught(context: GuiGraphics, rightX: Int, y: Int) {
		context.pose().pushPose()
		context.pose().translate(0.0, 0.0, 200.0)
		context.blit(CAUGHT_ICON, rightX - 11, y, 0F, 0F, 11, 11, 11, 11)
		context.pose().popPose()
	}

	override fun isPauseScreen() = false
}
