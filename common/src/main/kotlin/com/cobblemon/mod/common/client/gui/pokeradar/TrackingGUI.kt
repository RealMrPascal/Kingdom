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
import com.cobblemon.mod.common.api.pokemon.Natures
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.client.pokeradar.ClientPokeRadar
import com.cobblemon.mod.common.client.pokeradar.PokeRadarType
import com.cobblemon.mod.common.net.messages.server.pokeradar.PokeRadarSettingsPacket
import com.cobblemon.mod.common.net.messages.server.pokeradar.PokeRadarTrackingPacket
import com.cobblemon.mod.common.pokemon.Gender
import com.cobblemon.mod.common.pokemon.PokemonSizeCategory
import com.cobblemon.mod.common.pokemon.RenderablePokemon
import com.cobblemon.mod.common.pokemon.Species
import com.cobblemon.mod.common.pokeradar.*
import com.cobblemon.mod.common.util.asIdentifierDefaultingNamespace
import com.cobblemon.mod.common.util.lang
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.EditBox
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.Mth

class TrackingGUI(
	override val type: PokeRadarType,
	preselect: List<ResourceLocation> = emptyList()
) : PokeRadarGUI(type, PokeRadarPage.TRACKING) {
	companion object {
		const val SLOT = 30
		const val COLUMNS = 6
		const val ROWS = 4
	}

	private val query: TrackingQuery = ClientPokeRadar.draft
		?: ClientPokeRadar.state.query?.takeIf { it.mode != TrackingMode.NAVPOINT }?.copyDeep()
		?: TrackingQuery()

	private var search = ""
	private var scrollRow = 0

	private val gridX get() = left + 4
	private val gridY get() = top + 66
	private val previewX get() = left + 196
	private val previewY get() = top + 46
	private val previewW = 140

	init {
		if (preselect.isNotEmpty()) {
			query.mode = TrackingMode.POKEMON
			query.species = preselect.map { it.toString() }.toMutableList()
			clearSpeciesAttributes()
			selectionChanged()
		}
		ClientPokeRadar.draft = query
	}

	private val selectedSpecies: List<Species>
		get() = query.species.mapNotNull { PokemonSpecies.getByIdentifier(it.asIdentifierDefaultingNamespace()) }

	private val visibleSpecies: List<Species>
		get() = PokemonSpecies.implemented.sortedBy { it.nationalPokedexNumber }.filter {
			search.isBlank() || (seen(it.resourceIdentifier) && it.translatedName.string.contains(
				search,
				ignoreCase = true
			))
		}

	override fun initPage() {
		val pokemonMode = query.mode == TrackingMode.POKEMON
		button(lang("ui.poke_radar.tracking.general"), left + 4, top + 24, 72) {
			query.mode = TrackingMode.GENERAL; rebuildWidgets()
		}
			.active = pokemonMode
		button(lang("ui.poke_radar.tracking.pokemon"), left + 80, top + 24, 72) {
			query.mode = TrackingMode.POKEMON; rebuildWidgets()
		}
			.active = !pokemonMode
		button(
			lang(if (ClientPokeRadar.state.muted) "ui.poke_radar.sound.off" else "ui.poke_radar.sound.on"),
			left + WIDTH - 54, top + 24, 50,
			tooltip = lang("ui.poke_radar.sound.tooltip")
		) {
			ClientPokeRadar.state.muted = !ClientPokeRadar.state.muted
			ClientPokeRadar.playUiSound(CobblemonSounds.POKE_RADAR_MUTE_TOGGLE)
			PokeRadarSettingsPacket(page, ClientPokeRadar.state.muted).sendToServer()
			rebuildWidgets()
		}

		if (pokemonMode) initPokemon() else initGeneral()

		val tracking = ClientPokeRadar.trackingActive
		button(
			lang(if (tracking) "ui.poke_radar.tracking.stop" else "ui.poke_radar.tracking.start"),
			left + WIDTH - 104,
			top + HEIGHT - 22,
			100
		) {
			PokeRadarTrackingPacket(if (tracking) null else query.copyDeep()).sendToServer()
		}.active = tracking || canStart()
	}

	private fun canStart() = when (query.mode) {
		TrackingMode.GENERAL -> query.general.isNotEmpty()
		else -> query.species.isNotEmpty()
	}

	private fun initGeneral() {
		GeneralAttribute.entries.forEachIndexed { index, attribute ->
			val selected = attribute in query.general
			button(
				toggleLabel(selected, lang("ui.poke_radar.attribute.${attribute.name.lowercase()}")),
				left + 8 + (index % 2) * 164, top + 48 + (index / 2) * 22, 160,
				tooltip = lang("ui.poke_radar.attribute.${attribute.name.lowercase()}.tooltip")
			) {
				if (!query.general.add(attribute)) query.general.remove(attribute)
				selectionChanged()
			}
		}
	}

	private fun initPokemon() {
		addRenderableWidget(EditBox(font, gridX, previewY, COLUMNS * SLOT, 16, lang("ui.poke_radar.search"))).apply {
			setHint(lang("ui.poke_radar.search"))
			value = search
			setResponder { search = it; scrollRow = 0 }
		}
		button(
			Component.literal("x"),
			gridX + COLUMNS * SLOT + 2,
			previewY,
			14,
			16,
			tooltip = lang("ui.poke_radar.search.clear")
		) {
			search = ""
			rebuildWidgets()
		}

		val species = selectedSpecies.singleOrNull() ?: return
		val x = previewX
		var y = previewY + 58
		listOf(
			"shiny" to query::shiny,
			"alpha" to query::alpha,
			"max_iv" to query::maxIv
		).forEachIndexed { index, (key, property) ->
			button(
				toggleLabel(property.get(), lang("ui.poke_radar.attribute.$key")), x + index * 47, y, 45,
				tooltip = lang("ui.poke_radar.attribute.$key.tooltip")
			) {
				property.set(!property.get())
				selectionChanged()
			}
		}

		y += 20
		val abilities = species.abilities.map { it.template }.distinctBy { it.name }
		val ability = abilities.find { it.name == query.ability }
		button(
			lang(
				"ui.poke_radar.ability",
				ability?.let { Component.translatable(it.displayName) } ?: lang("ui.poke_radar.any")), x, y, previewW) {
			query.ability = cycle(abilities.map { it.name }, query.ability)
			selectionChanged()
		}

		y += 20
		val natures = Natures.all().sortedBy { it.name.path }
		val nature = natures.find { it.name.toString() == query.nature }
		button(
			lang(
				"ui.poke_radar.nature",
				nature?.let { Component.translatable(it.displayName) } ?: lang("ui.poke_radar.any")), x, y, previewW) {
			query.nature = cycle(natures.map { it.name.toString() }, query.nature)
			selectionChanged()
		}

		y += 20
		val genders = when {
			species.maleRatio < 0 -> emptyList()
			species.maleRatio == 0F -> listOf(Gender.FEMALE)
			species.maleRatio == 1F -> listOf(Gender.MALE)
			else -> listOf(Gender.MALE, Gender.FEMALE)
		}
		genders.forEachIndexed { index, gender ->
			button(
				toggleLabel(gender.name in query.genders, lang("gender.${gender.name.lowercase()}")),
				x + index * 70,
				y,
				68
			) {
				if (!query.genders.add(gender.name)) query.genders.remove(gender.name)
				selectionChanged()
			}
		}

		y += 20
		PokemonSizeCategory.entries.forEachIndexed { index, size ->
			button(
				toggleLabel(size.name in query.sizes, Component.literal(size.name)), x + index * 28, y, 27,
				tooltip = lang("ui.poke_radar.size.tooltip")
			) {
				if (!query.sizes.add(size.name)) query.sizes.remove(size.name)
				selectionChanged()
			}
		}
	}

	private fun cycle(options: List<String>, current: String?): String? {
		val index = options.indexOf(current)
		return options.getOrNull(index + 1)
	}

	private fun clearSpeciesAttributes() {
		query.shiny = false
		query.alpha = false
		query.maxIv = false
		query.ability = null
		query.nature = null
		query.genders.clear()
		query.sizes.clear()
	}

	private fun selectionChanged() {
		if (ClientPokeRadar.trackingActive) PokeRadarTrackingPacket(null).sendToServer()
		if (minecraft != null) rebuildWidgets()
	}

	override fun renderPage(context: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
		val chainSpecies =
			ClientPokeRadar.state.chainSpecies?.let { PokemonSpecies.getByIdentifier(it.asIdentifierDefaultingNamespace()) }
		val chainText = lang("ui.poke_radar.chain", ClientPokeRadar.state.chainCount)
		chainSpecies?.let { chainText.append(" (").append(it.translatedName).append(")") }
		context.drawString(font, chainText, left + 158, top + 29, 0xFFFFFF)

		val status = when {
			ClientPokeRadar.targetFound -> lang("ui.poke_radar.tracking.locked")
			ClientPokeRadar.trackingActive -> lang("ui.poke_radar.tracking.searching")
			else -> null
		}
		status?.let { context.drawString(font, it, left + 8, top + HEIGHT - 17, 0x55FF55) }

		if (query.mode == TrackingMode.POKEMON) renderPokemonPage(context, mouseX, mouseY)
	}

	private fun renderPokemonPage(context: GuiGraphics, mouseX: Int, mouseY: Int) {
		val list = visibleSpecies
		scrollRow = Mth.clamp(scrollRow, 0, maxScroll(list.size))
		if (list.isEmpty()) {
			context.drawCenteredString(
				font,
				lang("ui.poke_radar.empty.no_pokemon"),
				gridX + COLUMNS * SLOT / 2,
				gridY + 40,
				0xAAAAAA
			)
		}
		list.drop(scrollRow * COLUMNS).take(COLUMNS * ROWS).forEachIndexed { index, species ->
			val x = gridX + (index % COLUMNS) * SLOT
			val y = gridY + (index / COLUMNS) * SLOT
			val id = species.resourceIdentifier
			val selected = id.toString() in query.species
			val hovered = isIn(mouseX, mouseY, x, y, SLOT - 2, SLOT - 2)
			context.fill(
				x,
				y,
				x + SLOT - 2,
				y + SLOT - 2,
				if (selected) CELL_SELECTED else if (hovered) CELL_HOVER else CELL
			)
			val knowledge = knowledge(id)
			if (knowledge == PokedexEntryProgress.UNREGISTERED) drawUnknown(context, x, y, SLOT - 2, SLOT - 2)
			else drawPokemon(
				context,
				RenderablePokemon(species, species.standardForm.aspects.toSet()),
				x,
				y,
				SLOT - 2,
				SLOT - 2,
				6F
			)
			if (knowledge == PokedexEntryProgress.OWNED) drawCaught(context, x + SLOT - 2, y)
			if (hovered) showTooltip(listOf(if (knowledge == PokedexEntryProgress.UNREGISTERED) Component.literal("???") else species.translatedName))
		}

		val selected = selectedSpecies
		context.fill(previewX, previewY, previewX + previewW, previewY + 56, CELL)
		when (selected.size) {
			0 -> context.drawCenteredString(
				font,
				lang("ui.poke_radar.tracking.select_hint"),
				previewX + previewW / 2,
				previewY + 24,
				0xAAAAAA
			)

			1 -> {
				val species = selected.single()
				drawPokemon(
					context,
					RenderablePokemon(species, species.standardForm.aspects.toSet()),
					previewX,
					previewY,
					previewW,
					56,
					16F
				)
				context.blit(SELECTED_ICON, previewX + 2, previewY + 2, 0F, 0F, 14, 14, 14, 14)
				context.drawString(font, species.translatedName, previewX + 18, previewY + 5, 0xFFFFFF)
			}

			else -> {
				val slotW = previewW / 3
				selected.forEachIndexed { index, species ->
					drawPokemon(
						context, RenderablePokemon(species, species.standardForm.aspects.toSet()),
						previewX + (index % 3) * slotW, previewY + (index / 3) * 28, slotW, 28, 6F
					)
				}
				context.drawString(font, lang("ui.poke_radar.tracking.multi_hint"), previewX, previewY + 62, 0xAAAAAA)
			}
		}
	}

	private fun maxScroll(count: Int) = ((count + COLUMNS - 1) / COLUMNS - ROWS).coerceAtLeast(0)

	override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
		scrollRow = Mth.clamp(scrollRow - Mth.sign(scrollY), 0, maxScroll(visibleSpecies.size))
		return true
	}

	override fun mouseClicked(mouseX: Double, mouseY: Double, button: Int): Boolean {
		if (super.mouseClicked(mouseX, mouseY, button)) return true
		if (query.mode != TrackingMode.POKEMON) return false
		val col = ((mouseX - gridX) / SLOT).toInt()
		val row = ((mouseY - gridY) / SLOT).toInt()
		if (mouseX < gridX || mouseY < gridY || col !in 0 until COLUMNS || row !in 0 until ROWS) return false
		val species = visibleSpecies.getOrNull((scrollRow + row) * COLUMNS + col) ?: return false
		val id = species.resourceIdentifier.toString()
		when {
			id in query.species -> query.species.remove(id)
			!seen(species.resourceIdentifier) -> return false
			query.species.size >= PokeRadarConstants.MAX_TRACKED_SPECIES -> return false
			else -> query.species.add(id)
		}
		clearSpeciesAttributes()
		selectionChanged()
		return true
	}
}
