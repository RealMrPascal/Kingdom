/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.density

import com.cobblemon.mod.common.api.pangaea.density.PangaeaDensityFunction
import com.cobblemon.mod.common.api.pangaea.modifier.terrain.TerrainLayer
import net.minecraft.world.level.levelgen.DensityFunction

/**
 * The terrain density after a `cobblemon:terrain` modifier: starts from the [base] density and applies each
 * [TerrainLayer] in order, moving the density towards the layer's blended value by the modifier's [weight] times
 * the layer's amount. Where the weight is `0` the base density is returned untouched, so terrain outside the
 * modifier's area costs nothing extra.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class TerrainFunction(
	private val base: DensityFunction,
	private val weight: DensityFunction,
	private val layers: List<TerrainLayer>
) : PangaeaDensityFunction() {
	override fun compute(context: DensityFunction.FunctionContext): Double {
		var density = base.compute(context)
		val w = weight.compute(context)
		if (w <= 0.0) return density
		for (layer in array) {
			val strength = w * layer.amount
			if (strength <= 0.0) continue
			density += (layer.blend.blend(density, layer.target.compute(context)) - density) * strength
		}
		return density
	}

	private val array = layers.toTypedArray()

	override fun mapAll(visitor: DensityFunction.Visitor): DensityFunction = visitor.apply(
		TerrainFunction(
			base.mapAll(visitor),
			weight.mapAll(visitor),
			layers.map { it.copy(target = it.target.mapAll(visitor)) })
	)

	private val range: Pair<Double, Double> by lazy {
		layers.fold(base.minValue() to base.maxValue()) { (low, high), layer ->
			val targets = listOf(layer.target.minValue(), layer.target.maxValue())
			val values = listOf(low, high) + listOf(low, high).flatMap { d -> targets.map { layer.blend.blend(d, it) } }
			values.min() to values.max()
		}
	}

	override fun minValue() = range.first
	override fun maxValue() = range.second
}
