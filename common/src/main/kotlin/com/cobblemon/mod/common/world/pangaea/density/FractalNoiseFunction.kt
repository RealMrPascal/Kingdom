/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.density

import com.cobblemon.mod.common.api.pangaea.density.PangaeaDensityFunction
import com.cobblemon.mod.common.api.pangaea.modifier.component.NoiseSource
import net.minecraft.world.level.levelgen.DensityFunction

/**
 * Layered 2D noise in `-1..1` for natural variation: several octaves of a registered noise, each smaller and
 * weaker than the last, sampled at the block's x and z shifted by a salt offset. The noise itself is seeded from
 * the world seed when the game wires it through [mapAll], so the result only depends on the world seed, the salt
 * and the position, which keeps it identical across chunk borders and between runs.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class FractalNoiseFunction(
	private val noise: DensityFunction.NoiseHolder,
	private val source: NoiseSource,
	private val offsetX: Double,
	private val offsetZ: Double
) : PangaeaDensityFunction() {
	override fun compute(context: DensityFunction.FunctionContext): Double =
		sample(context.blockX().toDouble(), context.blockZ().toDouble())

	fun sample(x: Double, z: Double): Double {
		var sum = 0.0
		var total = 0.0
		var amplitude = 1.0
		var frequency = 1.0 / source.scale
		for (octave in 0 until source.octaves) {
			sum += amplitude * noise.getValue(
				(x + offsetX) * frequency + octave * OCTAVE_SHIFT,
				0.0,
				(z + offsetZ) * frequency - octave * OCTAVE_SHIFT
			)
			total += amplitude
			amplitude *= source.persistence
			frequency *= source.lacunarity
		}
		return (sum / total).coerceIn(-1.0, 1.0)
	}

	override fun mapAll(visitor: DensityFunction.Visitor): DensityFunction =
		visitor.apply(FractalNoiseFunction(visitor.visitNoise(noise), source, offsetX, offsetZ))

	override fun minValue() = -1.0
	override fun maxValue() = 1.0

	companion object {
		private const val OCTAVE_SHIFT = 37.31
	}
}
