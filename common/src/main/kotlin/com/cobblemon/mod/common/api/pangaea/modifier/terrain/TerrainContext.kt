/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.modifier.terrain

import com.cobblemon.mod.common.api.pangaea.modifier.ModifierContext
import com.cobblemon.mod.common.api.pangaea.modifier.component.NoiseSource
import com.cobblemon.mod.common.api.pangaea.modifier.component.Variation
import com.cobblemon.mod.common.world.pangaea.density.CombineFunction
import net.minecraft.world.level.levelgen.DensityFunction
import net.minecraft.world.level.levelgen.DensityFunctions
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * The building blocks a [TerrainOperation] uses to describe its change in density terms: flat target planes at a
 * height (optionally varied by the modifier's [variation]), seeded noises, and a limit to the band around the
 * existing surface so additive changes do not fill caves deep underground.
 *
 * Planes change by [STEEPNESS] per block, so a plane at height `h` is `0` at `h`, positive (solid) below it and
 * negative (air) above it.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
class TerrainContext(val modifier: ModifierContext, val variation: Variation) {
	private val surface: DensityFunction =
		DensityFunctions.interpolated(modifier.router.initialDensityWithoutJaggedness())

	/**
	 * @param height The surface Y of the plane.
	 * @param depth How many blocks the variation noise moves the plane up and down; `0` keeps it flat.
	 */
	fun plane(height: Double, depth: Float = 0F): DensityFunction {
		val plane =
			DensityFunctions.yClampedGradient(MIN_Y, MAX_Y, STEEPNESS * (height - MIN_Y), STEEPNESS * (height - MAX_Y))
		if (depth <= 0F) return plane
		val offset =
			DensityFunctions.mul(DensityFunctions.constant(STEEPNESS * depth), noise(variation.noise, DEPTH_SALT))
		return DensityFunctions.add(plane, offset)
	}

	fun noise(source: NoiseSource, salt: Long): DensityFunction =
		DensityFunctions.cache2d(source.create(modifier, modifier.salt + OPERATION_SALT + salt))

	fun nearSurface(function: DensityFunction): DensityFunction =
		CombineFunction(
			listOf(surface, function),
			min(function.minValue(), 0.0),
			max(function.maxValue(), 0.0)
		) { _, values ->
			values[1] * (1 - abs(values[0]) / SURFACE_BAND).coerceAtLeast(0.0)
		}

	companion object {
		const val STEEPNESS = 0.05
		const val MIN_Y = -2048
		const val MAX_Y = 2048

		const val SURFACE_BAND = 1.0

		private const val DEPTH_SALT = 0L
		private const val OPERATION_SALT = 100L
	}
}
