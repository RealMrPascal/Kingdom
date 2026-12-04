/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.density

import com.cobblemon.mod.common.api.pangaea.density.PangaeaDensityFunction
import net.minecraft.world.level.biome.Climate
import net.minecraft.world.level.levelgen.DensityFunction
import net.minecraft.world.level.levelgen.NoiseRouter

/**
 * Evaluates a [ClimateMask] in the world: samples the router's climate noises at a position and returns how
 * far inside the biome's climate area it is.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class BiomeWeightFunction(
	private val mask: ClimateMask,
	private val temperature: DensityFunction,
	private val humidity: DensityFunction,
	private val continentalness: DensityFunction,
	private val erosion: DensityFunction,
	private val weirdness: DensityFunction
) : PangaeaDensityFunction() {
	override fun compute(context: DensityFunction.FunctionContext) = mask.ramp(
		q(temperature, context),
		q(humidity, context),
		q(continentalness, context),
		q(erosion, context),
		q(weirdness, context)
	)

	private fun q(function: DensityFunction, context: DensityFunction.FunctionContext) =
		Climate.quantizeCoord(function.compute(context).toFloat())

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

	override fun minValue() = -ClimateMask.MAX_RAMP
	override fun maxValue() = ClimateMask.MAX_RAMP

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
	}
}
