/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.gui.pokeradar

import com.cobblemon.mod.common.CobblemonItems
import com.cobblemon.mod.common.client.pokeradar.ClientPokeRadar
import com.cobblemon.mod.common.client.pokeradar.PokeRadarType
import com.cobblemon.mod.common.item.PokeRadarItem
import com.cobblemon.mod.common.net.messages.server.pokeradar.PokeRadarNavpointPacket
import com.cobblemon.mod.common.net.messages.server.pokeradar.PokeRadarTrackingPacket
import com.cobblemon.mod.common.pokeradar.Navpoint
import com.cobblemon.mod.common.pokeradar.PokeRadarPage
import com.cobblemon.mod.common.pokeradar.TrackingMode
import com.cobblemon.mod.common.pokeradar.TrackingQuery
import com.cobblemon.mod.common.util.lang
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.ConfirmScreen
import net.minecraft.network.chat.Component
import net.minecraft.util.Mth
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.ItemStack

class NavGUI(override val type: PokeRadarType) : PokeRadarGUI(type, PokeRadarPage.NAV) {
	companion object {
		const val ROW_H = 16
		const val ROWS = 9
		private var search = ""
		private var colorFilter: DyeColor? = null
	}

	private var scrollRow = 0
	private var selectedId: String? = null

	private val listX get() = left + 4
	private val listY get() = top + 58
	private val listW = WIDTH - 8

	private val visible: List<Navpoint>
		get() = ClientPokeRadar.state.navpoints
			.sortedByDescending { it.created }
			.filter { colorFilter == null || it.color == colorFilter!!.id }
			.filter { search.isBlank() || displayTitle(it).contains(search, ignoreCase = true) }

	private val selected get() = ClientPokeRadar.state.navpoints.find { it.id == selectedId }

	private fun displayTitle(navpoint: Navpoint) = if (navpoint.locked) Navpoint.HIDDEN_TITLE else navpoint.title

	private fun isTracked(navpoint: Navpoint) = ClientPokeRadar.trackingActive &&
			ClientPokeRadar.state.query?.let { it.mode == TrackingMode.NAVPOINT && it.navpointId == navpoint.id } == true

	override fun initPage() {
		addRenderableWidget(EditBox(font, left + 4, top + 24, 136, 16, lang("ui.poke_radar.search"))).apply {
			setHint(lang("ui.poke_radar.search"))
			value = search
			setResponder { search = it; scrollRow = 0 }
		}
		button(Component.literal("x"), left + 142, top + 24, 14, 16, tooltip = lang("ui.poke_radar.search.clear")) {
			search = ""
			rebuildWidgets()
		}
		val filterLabel =
			colorFilter?.let { Component.translatable("color.minecraft.${it.getName()}") } ?: lang("ui.poke_radar.any")
		button(
			lang("ui.poke_radar.nav.color_filter", filterLabel),
			left + 160,
			top + 24,
			120,
			16,
			tooltip = lang("ui.poke_radar.nav.color_filter.tooltip")
		) {
			colorFilter = colorFilter.let { current ->
				if (current == null) DyeColor.byId(0) else DyeColor.entries.getOrNull(current.id + 1)
			}
			scrollRow = 0
			rebuildWidgets()
		}
		button(Component.literal("+"), left + WIDTH - 24, top + 24, 20, 16, tooltip = lang("ui.poke_radar.nav.add")) {
			val player = minecraft!!.player!!
			minecraft!!.setScreen(NavEditGUI(type, Navpoint(id = "", x = player.blockX, z = player.blockZ)))
		}

		val navpoint = selected ?: return
		val y = top + HEIGHT - 22
		val w = (WIDTH - 8 - 6) / 4
		val locked = navpoint.locked
		button(lang("ui.poke_radar.nav.edit"), left + 4, y, w) {
			minecraft!!.setScreen(NavEditGUI(type, navpoint.copy()))
		}.active = !locked
		button(lang("ui.poke_radar.nav.delete"), left + 6 + w, y, w) {
			minecraft!!.setScreen(
				ConfirmScreen(
					{ confirmed ->
						if (confirmed) {
							PokeRadarNavpointPacket(PokeRadarNavpointPacket.Action.DELETE, navpoint).sendToServer()
							selectedId = null
						}
						minecraft!!.setScreen(this)
					},
					lang("ui.poke_radar.nav.delete.title"),
					lang("ui.poke_radar.nav.delete.message", displayTitle(navpoint))
				)
			)
		}
		val tracked = isTracked(navpoint)
		button(
			lang(if (tracked) "ui.poke_radar.tracking.stop" else "ui.poke_radar.nav.track"),
			left + 8 + w * 2,
			y,
			w
		) {
			PokeRadarTrackingPacket(
				if (tracked) null else TrackingQuery(
					mode = TrackingMode.NAVPOINT,
					navpointId = navpoint.id
				)
			).sendToServer()
		}.active = !locked
		button(
			lang("ui.poke_radar.nav.upload"),
			left + 10 + w * 3,
			y,
			w,
			tooltip = lang("ui.poke_radar.nav.upload.tooltip")
		) {
			PokeRadarNavpointPacket(PokeRadarNavpointPacket.Action.UPLOAD, navpoint).sendToServer()
		}.active = !navpoint.encrypted && !chip().isEmpty
	}

	private fun chip() =
		minecraft?.player?.let(PokeRadarItem::heldRadar)?.let(PokeRadarItem::getChip) ?: ItemStack.EMPTY

	override fun renderPage(context: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
		val chip = chip()
		val chipText = when {
			chip.isEmpty -> lang("ui.poke_radar.nav.chip.none")
			chip.`is`(CobblemonItems.BLANK_NAV_CHIP) -> lang("ui.poke_radar.nav.chip.blank")
			else -> lang("ui.poke_radar.nav.chip.written", chip.hoverName)
		}
		context.drawString(font, chipText, left + 6, top + 46, 0xAAAAAA)

		val list = visible
		if (list.isEmpty()) {
			context.drawCenteredString(
				font,
				lang("ui.poke_radar.empty.no_navpoints"),
				left + WIDTH / 2,
				listY + 50,
				0xAAAAAA
			)
			return
		}
		scrollRow = Mth.clamp(scrollRow, 0, maxScroll(list.size))
		list.drop(scrollRow).take(ROWS).forEachIndexed { index, navpoint ->
			val y = listY + index * ROW_H
			val hovered = isIn(mouseX, mouseY, listX, y, listW, ROW_H - 2)
			context.fill(
				listX, y, listX + listW, y + ROW_H - 2,
				if (navpoint.id == selectedId) CELL_SELECTED else if (hovered) CELL_HOVER else CELL
			)
			context.fill(
				listX + 3,
				y + 2,
				listX + 13,
				y + 12,
				(0xFF000000 or navpoint.dyeColor().textureDiffuseColor.toLong()).toInt()
			)
			context.drawString(font, displayTitle(navpoint), listX + 18, y + 3, 0xFFFFFF)
			val right = if (navpoint.locked) "X: ?  Z: ?" else "X: ${navpoint.x}  Z: ${navpoint.z}"
			context.drawString(font, right, listX + listW - font.width(right) - 4, y + 3, 0xAAAAAA)
			if (isTracked(navpoint)) context.drawString(
				font,
				"◎",
				listX + listW - font.width(right) - 16,
				y + 3,
				0x55FF55
			)
			if (hovered) {
				showTooltip(
					listOfNotNull(
						Component.literal(displayTitle(navpoint)),
						Component.translatable("color.minecraft.${navpoint.dyeColor().getName()}"),
						if (navpoint.locked) lang("ui.poke_radar.nav.encrypted") else null
					)
				)
			}
		}
	}

	private fun maxScroll(count: Int) = (count - ROWS).coerceAtLeast(0)

	override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
		scrollRow = Mth.clamp(scrollRow - Mth.sign(scrollY), 0, maxScroll(visible.size))
		return true
	}

	override fun mouseClicked(mouseX: Double, mouseY: Double, button: Int): Boolean {
		if (super.mouseClicked(mouseX, mouseY, button)) return true
		if (!isIn(mouseX, mouseY, listX, listY, listW, ROWS * ROW_H)) return false
		val navpoint = visible.getOrNull(scrollRow + ((mouseY - listY) / ROW_H).toInt()) ?: return false
		selectedId = if (selectedId == navpoint.id) null else navpoint.id
		rebuildWidgets()
		return true
	}
}
