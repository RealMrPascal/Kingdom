/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea

import com.cobblemon.mod.common.CobblemonWorldgenModifiers
import com.cobblemon.mod.common.api.pangaea.biome.placement.PlacementRule
import com.cobblemon.mod.common.api.pangaea.modifier.WorldgenModifier
import com.cobblemon.mod.common.api.pangaea.modifier.component.BlendMode
import com.cobblemon.mod.common.api.pangaea.modifier.component.Falloff
import com.cobblemon.mod.common.api.pangaea.modifier.component.Mask
import com.cobblemon.mod.common.api.pangaea.modifier.terrain.TerrainOperation
import com.cobblemon.mod.common.api.pangaea.registry.PangaeaTypeRegistry

/**
 * The type registries of Pangaea, where mods add their own worldgen modifiers, terrain operations, masks, falloff
 * curves, blend modes and biome placement rules. Cobblemon's own types are registered by
 * [CobblemonWorldgenModifiers] the first time any of these registries is used.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
object PangaeaRegistries {
	private val bootstrap = { CobblemonWorldgenModifiers.bootstrap() }

	@JvmField
	val MODIFIERS = PangaeaTypeRegistry<WorldgenModifier>("worldgen modifier", bootstrap)

	@JvmField
	val TERRAIN_OPERATIONS = PangaeaTypeRegistry<TerrainOperation>("terrain operation", bootstrap)

	@JvmField
	val MASKS = PangaeaTypeRegistry<Mask>("mask", bootstrap)

	@JvmField
	val FALLOFFS = PangaeaTypeRegistry<Falloff>("falloff", bootstrap)

	@JvmField
	val BLEND_MODES = PangaeaTypeRegistry<BlendMode>("blend mode", bootstrap)

	@JvmField
	val PLACEMENT_RULES = PangaeaTypeRegistry<PlacementRule>("placement rule", bootstrap)
}
