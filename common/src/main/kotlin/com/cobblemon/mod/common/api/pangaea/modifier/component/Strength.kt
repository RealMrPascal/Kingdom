/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.modifier.component

import com.cobblemon.mod.common.api.pangaea.modifier.ModifierContext
import com.cobblemon.mod.common.world.pangaea.density.CombineFunction
import com.mojang.datafixers.util.Either
import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import net.minecraft.world.level.levelgen.DensityFunction
import net.minecraft.world.level.levelgen.DensityFunctions

/**
 * How strongly a modifier applies at the centre of its area, from `0` (not at all) to `1` (fully). Written as one
 * number for a fixed strength, or as `[min, max]` to let the variation noise pick a strength in that range at every
 * position, so a lowered area is deeper in some places than in others.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class Strength(val min: Float, val max: Float) {
	/**
	 * @param noise The noise that picks a value inside a range; unused for a fixed strength.
	 * @return A density function with the strength at every position.
	 */
	fun create(context: ModifierContext, noise: NoiseSource, salt: Long): DensityFunction {
		if (min == max) return DensityFunctions.constant(min.toDouble())
		return CombineFunction(listOf(noise.create(context, salt)), min.toDouble(), max.toDouble()) { _, values ->
			min + (max - min) * (values[0] + 1) / 2
		}
	}

	companion object {
		@JvmField
		val FULL = Strength(1F, 1F)

		private val VALUE = Codec.floatRange(0F, 1F)

		@JvmField
		val CODEC: Codec<Strength> = Codec.either(VALUE, VALUE.listOf()).comapFlatMap(
			{ either ->
				either.map({ DataResult.success(Strength(it, it)) }) { range ->
					when {
						range.size != 2 -> DataResult.error { "strength must be a number or [min, max], got $range" }
						range[0] > range[1] -> DataResult.error { "strength minimum ${range[0]} is above its maximum ${range[1]}" }
						else -> DataResult.success(Strength(range[0], range[1]))
					}
				}
			},
			{ if (it.min == it.max) Either.left(it.min) else Either.right(listOf(it.min, it.max)) }
		)
	}
}
