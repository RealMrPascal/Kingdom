/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea

import com.mojang.datafixers.util.Pair
import net.minecraft.world.level.biome.Climate

class BiomeSelector<T>(
	vanilla: List<Pair<Climate.ParameterPoint, T>>,
	cobblemon: List<Pair<Climate.ParameterPoint, T>>
) {
	private val vanilla = Climate.ParameterList(vanilla.map { Pair.of(it.first, it) })
	private val cobblemon = Climate.ParameterList(cobblemon.map { Pair.of(it.first, it) })

	fun select(target: Climate.TargetPoint): T {
		val best = vanilla.findValue(target)
		val ours = cobblemon.findValue(target)
		return if (fitness(ours.first, target) <= fitness(best.first, target)) ours.second else best.second
	}

	companion object {
		@JvmStatic
		fun fitness(parameterPoint: Climate.ParameterPoint, targetPoint: Climate.TargetPoint): Long =
			sq(parameterPoint.temperature().distance(targetPoint.temperature())) + sq(
				parameterPoint.humidity().distance(targetPoint.humidity())
			) +
					sq(
						parameterPoint.continentalness().distance(targetPoint.continentalness())
					) + sq(parameterPoint.erosion().distance(targetPoint.erosion())) +
					sq(parameterPoint.depth().distance(targetPoint.depth())) + sq(
				parameterPoint.weirdness().distance(targetPoint.weirdness())
			) + sq(parameterPoint.offset())

		private fun sq(v: Long) = v * v
	}
}
