/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.biome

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
		fun fitness(p: Climate.ParameterPoint, t: Climate.TargetPoint): Long =
			sq(p.temperature().distance(t.temperature())) + sq(p.humidity().distance(t.humidity())) +
					sq(p.continentalness().distance(t.continentalness())) + sq(p.erosion().distance(t.erosion())) +
					sq(p.depth().distance(t.depth())) + sq(p.weirdness().distance(t.weirdness())) + sq(p.offset())

		private fun sq(v: Long) = v * v
	}
}
