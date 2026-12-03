/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.density

import net.minecraft.world.level.biome.Climate

class ClimateMask(private val boxes: List<Climate.ParameterPoint>, private val blend: Float) {
	fun weight(temperature: Long, humidity: Long, continentalness: Long, erosion: Long, weirdness: Long): Double =
		boxes.maxOf { box ->
			val inside = minOf(
				inside(box.temperature(), temperature),
				inside(box.humidity(), humidity),
				inside(box.continentalness(), continentalness),
				inside(box.erosion(), erosion),
				inside(box.weirdness(), weirdness)
			)
			when {
				inside < 0 -> 0.0
				blend <= 0F -> 1.0
				else -> smoothstep(inside / (blend * 10000.0))
			}
		}

	private fun inside(parameter: Climate.Parameter, value: Long) =
		minOf(value - parameter.min(), parameter.max() - value)

	companion object {
		fun smoothstep(x: Double): Double {
			val t = x.coerceIn(0.0, 1.0)
			return t * t * (3 - 2 * t)
		}
	}
}
