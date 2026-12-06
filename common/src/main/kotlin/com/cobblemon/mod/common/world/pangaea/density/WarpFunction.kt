/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.density

import com.cobblemon.mod.common.api.pangaea.density.PangaeaDensityFunction
import net.minecraft.world.level.levelgen.DensityFunction
import net.minecraft.world.level.levelgen.DensityFunctions

/**
 * Samples [input] at a position shifted by [offsetX] and [offsetZ] blocks (domain warp), which bends straight or
 * regular borders into natural-looking ones.
 *
 * The input is evaluated at other columns than the current one. Use [of] to build it: it removes the game's
 * per-chunk caches from the input, whose values depend on which chunk asks, so the result is a pure function of the
 * position and neighbouring chunks agree.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class WarpFunction private constructor(
	private val input: DensityFunction,
	private val offsetX: DensityFunction,
	private val offsetZ: DensityFunction
) : PangaeaDensityFunction() {
	override fun compute(context: DensityFunction.FunctionContext): Double = input.compute(
		DensityFunction.SinglePointContext(
			context.blockX() + offsetX.compute(context).toInt(),
			context.blockY(),
			context.blockZ() + offsetZ.compute(context).toInt()
		)
	)

	override fun mapAll(visitor: DensityFunction.Visitor): DensityFunction =
		visitor.apply(WarpFunction(input.mapAll(visitor), offsetX.mapAll(visitor), offsetZ.mapAll(visitor)))

	override fun minValue() = input.minValue()
	override fun maxValue() = input.maxValue()

	companion object {
		private val UNCACHED = DensityFunction.Visitor { if (it is DensityFunctions.MarkerOrMarked) it.wrapped() else it }

		/**
		 * @param input The function to warp; its caching markers are removed.
		 * @return [input] sampled at the warped position.
		 */
		fun of(input: DensityFunction, offsetX: DensityFunction, offsetZ: DensityFunction): DensityFunction =
			WarpFunction(input.mapAll(UNCACHED), offsetX, offsetZ)
	}
}
