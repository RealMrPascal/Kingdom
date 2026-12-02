/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.gui.pokeradar

import com.cobblemon.mod.common.api.pokedex.PokedexEntryProgress
import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.api.text.gray
import com.cobblemon.mod.common.client.pokeradar.ClientPokeRadar
import com.cobblemon.mod.common.client.pokeradar.PokeRadarType
import com.cobblemon.mod.common.net.messages.server.pokeradar.PokeRadarScanPacket
import com.cobblemon.mod.common.pokemon.RenderablePokemon
import com.cobblemon.mod.common.pokeradar.PokeRadarConstants
import com.cobblemon.mod.common.pokeradar.PokeRadarPage
import com.cobblemon.mod.common.pokeradar.RadarEntry
import com.cobblemon.mod.common.util.lang
import com.cobblemon.mod.common.util.weightedSelection
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.Button
import net.minecraft.network.chat.Component
import net.minecraft.util.Mth

class RadarGUI(override val type: PokeRadarType) : PokeRadarGUI(type, PokeRadarPage.RADAR) {
	companion object {
		const val CELL_W = 46
		const val CELL_H = 58
		const val COLUMNS = 7
		const val ROWS = 3
		const val HERD_PICKS = 3
	}

	private var scrollRow = 0
	private lateinit var scanButton: Button
	private var awaitingScan = false

	private val herdPicks = mutableMapOf<String, List<RadarEntry.Member>>()
	private val renderables = mutableMapOf<String, RenderablePokemon?>()

	private val gridX get() = left + (WIDTH - COLUMNS * CELL_W) / 2
	private val gridY get() = top + 46

	private val entries: List<RadarEntry>?
		get() = ClientPokeRadar.results[ClientPokeRadar.fishing]?.let { list ->
			if (ClientPokeRadar.sortAscending) list.sortedBy { it.percentage } else list.sortedByDescending { it.percentage }
		}

	override fun initPage() {
		val fishing = ClientPokeRadar.fishing
		button(
			lang(if (fishing) "ui.poke_radar.mode.fishing" else "ui.poke_radar.mode.normal"), left + 4, top + 24, 72,
			tooltip = lang("ui.poke_radar.mode.tooltip")
		) {
			ClientPokeRadar.fishing = !ClientPokeRadar.fishing
			scrollRow = 0
			rebuildWidgets()
		}
		button(
			lang(if (ClientPokeRadar.sortAscending) "ui.poke_radar.sort.least" else "ui.poke_radar.sort.most"),
			left + 80,
			top + 24,
			78,
			tooltip = lang("ui.poke_radar.sort.tooltip")
		) {
			ClientPokeRadar.sortAscending = !ClientPokeRadar.sortAscending
			rebuildWidgets()
		}
		if (fishing) {
			(0..3).forEach { level ->
				button(
					Component.literal("$level"),
					left + 164 + level * 20,
					top + 24,
					18,
					tooltip = lang("ui.poke_radar.lure_level", level)
				) {
					ClientPokeRadar.lureLevel = level
					rebuildWidgets()
				}.active = ClientPokeRadar.lureLevel != level
			}
		}
		awaitingScan = false
		scanButton = button(
			lang("ui.poke_radar.scan"),
			left + WIDTH - 84,
			top + 24,
			80,
			tooltip = lang("ui.poke_radar.scan.tooltip")
		) {
			PokeRadarScanPacket(ClientPokeRadar.fishing, ClientPokeRadar.lureLevel).sendToServer()
			awaitingScan = true
		}
		updateScanButton()
	}

	private fun updateScanButton() {
		val seconds = ClientPokeRadar.cooldownSeconds
		scanButton.message =
			if (seconds > 0) lang("ui.poke_radar.scan.cooldown", seconds) else lang("ui.poke_radar.scan")
		scanButton.active = seconds == 0 && !awaitingScan
	}

	override fun tick() {
		super.tick()
		updateScanButton()
	}

	private fun pickModels(entry: RadarEntry): List<RadarEntry.Member> = if (!entry.isHerd) entry.members else
		herdPicks.getOrPut(entry.id) {
			List(HERD_PICKS) {
				entry.members.weightedSelection { it.weight } ?: entry.members.first()
			}
		}

	private fun renderable(member: RadarEntry.Member) = renderables.getOrPut(member.properties) {
		runCatching { PokemonProperties.parse(member.properties).asRenderablePokemon() }.getOrNull()
	}

	private fun caught(entry: RadarEntry) =
		entry.members.map { it.species }.distinct().all { knowledge(it) == PokedexEntryProgress.OWNED }

	override fun renderPage(context: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
		val list = entries
		if (list.isNullOrEmpty()) {
			val key = if (list == null) "ui.poke_radar.empty.not_scanned" else "ui.poke_radar.empty.nothing"
			context.drawCenteredString(font, lang(key), left + WIDTH / 2, top + HEIGHT / 2, 0xAAAAAA)
			return
		}

		scrollRow = Mth.clamp(scrollRow, 0, maxScroll(list.size))
		val first = scrollRow * COLUMNS
		list.drop(first).take(COLUMNS * ROWS).forEachIndexed { i, entry ->
			val x = gridX + (i % COLUMNS) * CELL_W
			val y = gridY + (i / COLUMNS) * CELL_H
			val hovered = isIn(mouseX, mouseY, x, y, CELL_W - 2, CELL_H - 2)
			renderEntry(context, entry, x, y, hovered)
			if (hovered) showTooltip(tooltipFor(entry))
		}

		if (list.size > COLUMNS * ROWS) {
			context.drawString(
				font,
				"${scrollRow + 1}/${maxScroll(list.size) + 1}",
				left + WIDTH - 30,
				top + HEIGHT - 10,
				0x888888
			)
		}
	}

	private fun renderEntry(context: GuiGraphics, entry: RadarEntry, x: Int, y: Int, hovered: Boolean) {
		val w = CELL_W - 2
		val modelH = CELL_H - 14
		context.fill(x, y, x + w, y + CELL_H - 2, if (hovered) CELL_HOVER else CELL)
		if (ClientPokeRadar.fishing) {
			// TODO: Fishing Background
			context.fill(x + 2, y + modelH - 8, x + w - 2, y + modelH, 0x803366CC.toInt())
		}

		val picks = pickModels(entry)
		val slotW = w / picks.size
		picks.forEachIndexed { index, member ->
			val pokemon = renderable(member)
			val slotX = x + index * slotW
			if (pokemon != null && seen(member.species)) {
				drawPokemon(context, pokemon, slotX, y + 1, slotW, modelH, if (picks.size > 1) 7F else 11F)
			} else {
				drawUnknown(context, slotX, y, slotW, modelH)
			}
		}

		context.pose().pushPose()
		context.pose().translate(0.0, 0.0, 200.0)
		context.drawCenteredString(font, formatPercent(entry.percentage), x + w / 2, y + CELL_H - 12, 0xFFFFFF)
		context.pose().popPose()
		if (caught(entry)) drawCaught(context, x + w - 1, y + 1)
	}

	private fun formatPercent(percent: Float) = if (percent < 0.01F) "<0.01%" else "%.2f%%".format(percent)

	private fun tooltipFor(entry: RadarEntry): List<Component> {
		val names = entry.members.map { it.species }.distinct().map { id ->
			if (seen(id)) PokemonSpecies.getByIdentifier(id)?.translatedName
				?: Component.literal(id.path) else Component.literal("???")
		}
		return names + listOf(
			Component.literal(entry.id).gray(),
			lang("ui.poke_radar.chance", formatPercent(entry.percentage)).gray()
		)
	}

	private fun maxScroll(count: Int) = ((count + COLUMNS - 1) / COLUMNS - ROWS).coerceAtLeast(0)

	override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
		scrollRow = Mth.clamp(scrollRow - Mth.sign(scrollY), 0, maxScroll(entries?.size ?: 0))
		return true
	}

	override fun mouseClicked(mouseX: Double, mouseY: Double, button: Int): Boolean {
		if (super.mouseClicked(mouseX, mouseY, button)) return true
		val list = entries ?: return false
		val col = ((mouseX - gridX) / CELL_W).toInt()
		val row = ((mouseY - gridY) / CELL_H).toInt()
		if (mouseX < gridX || mouseY < gridY || col !in 0 until COLUMNS || row !in 0 until ROWS) return false
		val entry = list.getOrNull((scrollRow + row) * COLUMNS + col) ?: return false
		val species =
			entry.members.map { it.species }.distinct().filter(::seen).take(PokeRadarConstants.MAX_TRACKED_SPECIES)
		if (species.isEmpty()) return false
		switchPage(PokeRadarPage.TRACKING, species)
		return true
	}
}
