/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.modifier

import com.mojang.serialization.MapCodec
import net.minecraft.util.KeyDispatchDataCodec
import net.minecraft.world.level.levelgen.DensityFunction
import kotlin.math.abs

class TerrainFunction(
	private val base: DensityFunction,
	private val weight: DensityFunction,
	private val roughness: DensityFunction,
	private val terrain: WorldgenModifier.Terrain
) : DensityFunction {
	override fun compute(context: DensityFunction.FunctionContext): Double {
		val b = base.compute(context)
		val w = weight.compute(context)
		if (w <= 0.0) return b
		val height = terrain.height + terrain.roughness * roughness.compute(context)
		val modified = terrain.mode.apply(b, STEEPNESS * (height - context.blockY()))
		return b + (modified - b) * w
	}

	override fun fillArray(array: DoubleArray, provider: DensityFunction.ContextProvider) =
		provider.fillAllDirectly(array, this)

	override fun mapAll(visitor: DensityFunction.Visitor): DensityFunction =
		visitor.apply(TerrainFunction(base.mapAll(visitor), weight.mapAll(visitor), roughness.mapAll(visitor), terrain))

	private fun corners(): List<Double> {
		val spread = abs(terrain.roughness) * roughness.maxValue()
		val shapes =
			listOf(STEEPNESS * (terrain.height - spread - MAX_Y), STEEPNESS * (terrain.height + spread - MIN_Y))
		return listOf(base.minValue(), base.maxValue()).flatMap { b -> shapes.map { terrain.mode.apply(b, it) } + b }
	}

	override fun minValue() = corners().min()
	override fun maxValue() = corners().max()
	override fun codec(): KeyDispatchDataCodec<TerrainFunction> = CODEC

	companion object {
		private const val STEEPNESS = 0.05
		private const val MIN_Y = -2048.0
		private const val MAX_Y = 2048.0

		private val CODEC = KeyDispatchDataCodec.of(MapCodec.unit<TerrainFunction> { error("not serializable") })
	}
}
