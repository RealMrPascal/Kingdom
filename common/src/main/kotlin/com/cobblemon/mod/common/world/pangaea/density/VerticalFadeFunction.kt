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

/**
 * [input] faded in above [minY] and out below [maxY] over [fade] blocks (`0` cuts off sharply). It runs for every
 * block, so it works on primitives only.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class VerticalFadeFunction(
	private val input: DensityFunction,
	private val minY: Int,
	private val maxY: Int,
	private val fade: Int
) : PangaeaDensityFunction() {
	override fun compute(context: DensityFunction.FunctionContext): Double {
		val y = context.blockY()
		return input.compute(context) * (fade(y.toLong() - minY) * fade(maxY.toLong() - y))
	}

	private fun fade(distance: Long) =
		if (fade <= 0) (if (distance >= 0) 1.0 else 0.0) else (distance.toDouble() / fade).coerceIn(0.0, 1.0)

	override fun mapAll(visitor: DensityFunction.Visitor): DensityFunction =
		visitor.apply(VerticalFadeFunction(input.mapAll(visitor), minY, maxY, fade))

	override fun minValue() = 0.0
	override fun maxValue() = 1.0
}
