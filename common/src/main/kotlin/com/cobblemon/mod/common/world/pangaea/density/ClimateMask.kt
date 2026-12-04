/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.density

import net.minecraft.world.level.biome.Climate

/**
 * The area of a Pangaea biome in climate space: its parameter boxes, widened into a gradient over [blend] climate
 * units at their edges. Modifiers use it to follow wherever the biome generates, including its fuzzy edges.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
class ClimateMask(private val boxes: List<Climate.ParameterPoint>, val blend: Float) {
	/**
	 * How far inside the nearest box a quantized climate point is, in units of [blend]: `0` on the edge, `1` at
	 * [blend] inside, negative outside, limited to `±`[MAX_RAMP]. With a blend of `0` it is `1` inside and `-1`
	 * outside.
	 */
	fun ramp(temperature: Long, humidity: Long, continentalness: Long, erosion: Long, weirdness: Long): Double =
		boxes.maxOf { box ->
			val inside = minOf(
				inside(box.temperature(), temperature),
				inside(box.humidity(), humidity),
				inside(box.continentalness(), continentalness),
				inside(box.erosion(), erosion),
				inside(box.weirdness(), weirdness)
			)
			if (blend <= 0F) (if (inside < 0) -1.0 else 1.0)
			else (inside.toDouble() / Climate.quantizeCoord(blend)).coerceIn(-MAX_RAMP, MAX_RAMP)
		}

	private fun inside(parameter: Climate.Parameter, value: Long) =
		minOf(value - parameter.min(), parameter.max() - value)

	companion object {
		const val MAX_RAMP = 4.0
	}
}
