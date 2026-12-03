/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.density

import com.cobblemon.mod.common.api.pangaea.density.PangaeaDensityFunction
import com.cobblemon.mod.common.world.pangaea.modifier.TerrainModifier
import net.minecraft.world.level.levelgen.DensityFunction

class TerrainFunction(
	private val base: DensityFunction,
	private val weight: DensityFunction,
	private val target: DensityFunction,
	private val mode: TerrainModifier.Mode
) : PangaeaDensityFunction() {
	override fun compute(context: DensityFunction.FunctionContext): Double {
		val b = base.compute(context)
		val w = weight.compute(context)
		if (w <= 0.0) return b
		return b + (mode.apply(b, target.compute(context)) - b) * w
	}

	override fun mapAll(visitor: DensityFunction.Visitor): DensityFunction =
		visitor.apply(TerrainFunction(base.mapAll(visitor), weight.mapAll(visitor), target.mapAll(visitor), mode))

	private fun corners(): List<Double> {
		val bases = listOf(base.minValue(), base.maxValue())
		val targets = listOf(target.minValue(), target.maxValue())
		return bases + bases.flatMap { b -> targets.map { mode.apply(b, it) } }
	}

	override fun minValue() = corners().min()
	override fun maxValue() = corners().max()
}
