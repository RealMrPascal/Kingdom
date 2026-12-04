/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea

import com.cobblemon.mod.common.api.pangaea.biome.BiomePlacement
import com.cobblemon.mod.common.api.pangaea.biome.placement.HeightRange
import com.mojang.datafixers.util.Pair
import net.minecraft.world.level.biome.Climate

/**
 * Chooses the biome at a climate point between a dimension's own biomes and Pangaea's. A Pangaea biome only
 * wins where it fits the climate at least as well as the best vanilla biome, so it never takes over whole
 * regions by accident. Entries with a height limit only compete at block heights inside it.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
class BiomeSelector<T>(
	vanilla: List<Pair<Climate.ParameterPoint, T>>,
	cobblemon: List<Pair<BiomePlacement, T>>
) {
	private val vanilla = Climate.ParameterList(vanilla.map { Pair.of(it.first, it) })

	private val groups = cobblemon.groupBy { it.first.y }
	private val ranges = groups.keys.toTypedArray()
	private val lists = groups.values.map { entries ->
		Climate.ParameterList(entries.map { Pair.of(it.first.point, Pair.of(it.first.point, it.second)) })
	}.toTypedArray()

	fun select(target: Climate.TargetPoint, y: Int?): T {
		val best = vanilla.findValue(target)
		var result = best.second
		var fitness = fitness(best.first, target)
		for (i in ranges.indices) {
			val range = ranges[i]
			if (if (y == null) range != HeightRange.ANY else y !in range) continue
			val ours = lists[i].findValue(target)
			val f = fitness(ours.first, target)
			if (f <= fitness) {
				result = ours.second
				fitness = f
			}
		}
		return result
	}

	companion object {
		/** The squared distance between a climate box and a point, the same measure vanilla uses to pick biomes. */
		@JvmStatic
		fun fitness(parameterPoint: Climate.ParameterPoint, targetPoint: Climate.TargetPoint): Long =
			sq(parameterPoint.temperature().distance(targetPoint.temperature())) +
					sq(parameterPoint.humidity().distance(targetPoint.humidity())) +
					sq(parameterPoint.continentalness().distance(targetPoint.continentalness())) +
					sq(parameterPoint.erosion().distance(targetPoint.erosion())) +
					sq(parameterPoint.depth().distance(targetPoint.depth())) +
					sq(parameterPoint.weirdness().distance(targetPoint.weirdness())) +
					sq(parameterPoint.offset())

		private fun sq(v: Long) = v * v
	}
}
