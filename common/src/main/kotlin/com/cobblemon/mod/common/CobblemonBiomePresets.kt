/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common

import com.cobblemon.mod.common.api.pangaea.preset.PresetSection
import com.cobblemon.mod.common.world.pangaea.preset.PresetMergers

/**
 * The registry of preset keys a Pangaea biome JSON understands, in the order they are merged. Mods can add
 * keys of their own with [register] before worlds load.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
object CobblemonBiomePresets {
	private val SECTIONS = linkedMapOf<String, PresetSection>()

	val all: Collection<PresetSection> get() = SECTIONS.values
	operator fun get(key: String) = SECTIONS[key]

	@JvmStatic
	fun register(section: PresetSection): PresetSection {
		SECTIONS.putIfAbsent(section.key, section)
		return section
	}

	val FEATURES = register(PresetSection("features", "feature", "features", PresetMergers.FEATURES, listValued = true))
	val CARVERS = register(PresetSection("carvers", "carver", "carvers", PresetMergers.MAP_OF_LISTS))
	val EFFECTS = register(PresetSection("effects", "effect", "effects", PresetMergers.OBJECT))
	val COLORS = register(PresetSection("colors", "color", "effects", PresetMergers.OBJECT))
	val AMBIENCE = register(PresetSection("ambience", "ambience", "effects", PresetMergers.OBJECT))
	val SPAWNERS = register(PresetSection("spawners", "creature", "spawners", PresetMergers.MAP_OF_LISTS))
	val SPAWN_COSTS = register(PresetSection("spawn_costs", "spawn_cost", "spawn_costs", PresetMergers.OBJECT))
	val CLIMATE = register(PresetSection("climate", "climate", null, PresetMergers.OBJECT))
	val PARAMETERS =
		register(PresetSection("parameters", "parameters", "parameters", PresetMergers.PLACEMENTS, listValued = true))
	val PLACEMENT =
		register(PresetSection("placement", "placement", "placement", PresetMergers.PLACEMENTS, listValued = true))
	val TERRAIN = register(PresetSection("terrain", "terrain", "terrain", PresetMergers.LIST, listValued = true))
}
