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
import net.minecraft.world.level.biome.Climate
import net.minecraft.world.level.levelgen.DensityFunction
import net.minecraft.world.level.levelgen.NoiseRouter

class ClimateMask(private val boxes: List<Climate.ParameterPoint>, private val blend: Float) {
	fun weight(temperature: Long, humidity: Long, continentalness: Long, erosion: Long, weirdness: Long): Double =
		boxes.maxOf { box ->
			val inside = minOf(
				inside(box.temperature(), temperature),
				inside(box.humidity(), humidity),
				inside(box.continentalness(), continentalness),
				inside(box.erosion(), erosion),
				inside(box.weirdness(), weirdness)
			)
			when {
				inside < 0 -> 0.0
				blend <= 0F -> 1.0
				else -> smoothstep(inside / (blend * 10000.0))
			}
		}

	private fun inside(parameter: Climate.Parameter, value: Long) =
		minOf(value - parameter.min(), parameter.max() - value)

	companion object {
		fun smoothstep(x: Double): Double {
			val t = x.coerceIn(0.0, 1.0)
			return t * t * (3 - 2 * t)
		}
	}
}

class BiomeWeightFunction(
	private val mask: ClimateMask,
	private val temperature: DensityFunction,
	private val humidity: DensityFunction,
	private val continentalness: DensityFunction,
	private val erosion: DensityFunction,
	private val weirdness: DensityFunction
) : DensityFunction {
	override fun compute(context: DensityFunction.FunctionContext) = mask.weight(
		q(temperature, context),
		q(humidity, context),
		q(continentalness, context),
		q(erosion, context),
		q(weirdness, context)
	)

	private fun q(function: DensityFunction, context: DensityFunction.FunctionContext) =
		Climate.quantizeCoord(function.compute(context).toFloat())

	override fun fillArray(array: DoubleArray, provider: DensityFunction.ContextProvider) =
		provider.fillAllDirectly(array, this)

	override fun mapAll(visitor: DensityFunction.Visitor): DensityFunction = visitor.apply(
		BiomeWeightFunction(
			mask,
			temperature.mapAll(visitor),
			humidity.mapAll(visitor),
			continentalness.mapAll(visitor),
			erosion.mapAll(visitor),
			weirdness.mapAll(visitor)
		)
	)

	override fun minValue() = 0.0
	override fun maxValue() = 1.0
	override fun codec(): KeyDispatchDataCodec<BiomeWeightFunction> = CODEC

	companion object {
		fun of(mask: ClimateMask, router: NoiseRouter) =
			BiomeWeightFunction(
				mask,
				router.temperature(),
				router.vegetation(),
				router.continents(),
				router.erosion(),
				router.ridges()
			)

		private val CODEC = KeyDispatchDataCodec.of(MapCodec.unit<BiomeWeightFunction> { error("not serializable") })
	}
}
