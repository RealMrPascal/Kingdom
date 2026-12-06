/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.modifier.component

import com.cobblemon.mod.common.api.pangaea.modifier.ModifierContext
import com.cobblemon.mod.common.api.pangaea.registry.PangaeaType
import net.minecraft.world.level.levelgen.DensityFunction

/**
 * An extra area a modifier is limited to on top of its biome, such as a circle around a point or wherever a noise
 * is high. A mask is a density function giving `1` at its centre, `0` at its edge and negative values outside, so
 * the modifier's falloff curve and edge noise can shape the border the same way for every mask.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
interface Mask : PangaeaType<Mask> {
	/**
	 * Builds the mask for one modifier.
	 *
	 * @param context The modifier being applied, for registry lookups and its salt.
	 * @param warp Block offsets to shift sample positions by for irregular borders, or `null` for none.
	 * @return A density function of how far inside the mask a position is.
	 */
	fun create(context: ModifierContext, warp: Warp?): DensityFunction

	/**
	 * Domain warp offsets in blocks, applied to the x and z coordinates of world-space masks.
	 */
	data class Warp(val x: DensityFunction, val z: DensityFunction)
}
