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
 * A density function that computes its value from other density functions with a Kotlin function, so masks,
 * falloffs and terrain operations can combine their parts without a dedicated class each. The [inputs] are passed
 * through the game's visitors, so noises inside them are seeded and caches are wired as usual.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class CombineFunction(
	private val inputs: List<DensityFunction>,
	private val min: Double,
	private val max: Double,
	private val combine: (DensityFunction.FunctionContext, DoubleArray) -> Double
) : PangaeaDensityFunction() {
	override fun compute(context: DensityFunction.FunctionContext): Double =
		combine(context, DoubleArray(inputs.size) { inputs[it].compute(context) })

	override fun mapAll(visitor: DensityFunction.Visitor): DensityFunction =
		visitor.apply(CombineFunction(inputs.map { it.mapAll(visitor) }, min, max, combine))

	override fun minValue() = min
	override fun maxValue() = max
}
