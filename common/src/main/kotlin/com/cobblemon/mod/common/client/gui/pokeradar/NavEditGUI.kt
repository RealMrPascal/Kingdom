/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.gui.pokeradar

import com.cobblemon.mod.common.client.pokeradar.PokeRadarType
import com.cobblemon.mod.common.net.messages.server.pokeradar.PokeRadarNavpointPacket
import com.cobblemon.mod.common.pokeradar.Navpoint
import com.cobblemon.mod.common.pokeradar.PokeRadarPage
import com.cobblemon.mod.common.util.lang
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.network.chat.Component
import net.minecraft.world.item.DyeColor
import net.minecraft.world.level.Level
import kotlin.math.abs

class NavEditGUI(
	override val type: PokeRadarType,
	private val navpoint: Navpoint
) : PokeRadarGUI(type, PokeRadarPage.NAV) {
	companion object {
		const val SWATCH = 16
		private val COORDINATE = Regex("-?\\d{0,8}")
	}

	private var title = navpoint.title
	private var xText = navpoint.x.toString()
	private var zText = navpoint.z.toString()
	private lateinit var saveButton: Button

	private val swatchX get() = left + 8
	private val swatchY get() = top + 82

	private fun parse(text: String) = text.toIntOrNull()?.takeIf { abs(it) <= Level.MAX_LEVEL_SIZE }

	override fun initPage() {
		addRenderableWidget(EditBox(font, left + 8, top + 50, 200, 16, lang("ui.poke_radar.nav.name"))).apply {
			setMaxLength(Navpoint.MAX_TITLE_LENGTH)
			value = title
			setResponder { title = it }
		}
		coordinateBox(left + 28, xText) { xText = it }
		coordinateBox(left + 128, zText) { zText = it }
		button(lang("ui.poke_radar.nav.here"), left + 220, top + 140, 112) {
			val player = minecraft!!.player!!
			xText = player.blockX.toString()
			zText = player.blockZ.toString()
			rebuildWidgets()
		}

		saveButton = button(lang("ui.poke_radar.nav.save"), left + WIDTH - 104, top + HEIGHT - 22, 100) {
			val x = parse(xText) ?: return@button
			val z = parse(zText) ?: return@button
			PokeRadarNavpointPacket(
				PokeRadarNavpointPacket.Action.SAVE,
				navpoint.copy(title = title, x = x, z = z)
			).sendToServer()
			minecraft!!.setScreen(NavGUI(type))
		}
		button(lang("ui.poke_radar.nav.cancel"), left + WIDTH - 208, top + HEIGHT - 22, 100) {
			minecraft!!.setScreen(NavGUI(type))
		}
	}

	private fun coordinateBox(x: Int, value: String, onChange: (String) -> Unit) {
		addRenderableWidget(EditBox(font, x, top + 140, 80, 16, lang("ui.poke_radar.nav.coordinate"))).apply {
			setFilter { COORDINATE.matches(it) }
			this.value = value
			setResponder { onChange(it); setTextColor(if (parse(it) == null) 0xFF5555 else 0xE0E0E0) }
		}
	}

	override fun onDataChanged() {}

	override fun renderPage(context: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
		saveButton.active = parse(xText) != null && parse(zText) != null
		context.drawString(
			font,
			lang(if (navpoint.id.isEmpty()) "ui.poke_radar.nav.add" else "ui.poke_radar.nav.edit"),
			left + 8,
			top + 28,
			0xFFFFFF
		)
		context.drawString(font, lang("ui.poke_radar.nav.name"), left + 8, top + 40, 0xAAAAAA)
		context.drawString(font, lang("ui.poke_radar.nav.color"), left + 8, top + 72, 0xAAAAAA)
		context.drawString(font, "X", left + 16, top + 144, 0xAAAAAA)
		context.drawString(font, "Z", left + 116, top + 144, 0xAAAAAA)

		DyeColor.entries.forEach { color ->
			val x = swatchX + (color.id % 8) * (SWATCH + 4)
			val y = swatchY + (color.id / 8) * (SWATCH + 4)
			context.fill(x, y, x + SWATCH, y + SWATCH, (0xFF000000 or color.textureDiffuseColor.toLong()).toInt())
			if (color.id == navpoint.color) context.renderOutline(
				x - 2,
				y - 2,
				SWATCH + 4,
				SWATCH + 4,
				0xFFFFFFFF.toInt()
			)
			if (isIn(
					mouseX,
					mouseY,
					x,
					y,
					SWATCH,
					SWATCH
				)
			) showTooltip(listOf(Component.translatable("color.minecraft.${color.getName()}")))
		}
	}

	override fun mouseClicked(mouseX: Double, mouseY: Double, button: Int): Boolean {
		if (super.mouseClicked(mouseX, mouseY, button)) return true
		DyeColor.entries.forEach { color ->
			val x = swatchX + (color.id % 8) * (SWATCH + 4)
			val y = swatchY + (color.id / 8) * (SWATCH + 4)
			if (isIn(mouseX, mouseY, x, y, SWATCH, SWATCH)) {
				navpoint.color = color.id
				return true
			}
		}
		return false
	}
}
