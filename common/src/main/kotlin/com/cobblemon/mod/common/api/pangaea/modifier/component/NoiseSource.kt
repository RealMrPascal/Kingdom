/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.modifier.component

import com.cobblemon.mod.common.api.pangaea.modifier.ModifierContext
import com.cobblemon.mod.common.util.cobblemonResource
import com.cobblemon.mod.common.world.pangaea.density.FractalNoiseFunction
import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.util.RandomSource
import net.minecraft.world.level.levelgen.DensityFunction
import net.minecraft.world.level.levelgen.synth.NormalNoise

/**
 * The settings of a 2D fractal noise used by modifiers for natural variation: which registered noise to sample,
 * how large its features are in blocks and how many finer octaves are layered on top. The noise is seeded from the
 * world seed by the game, and every use is shifted by a salt so two modifiers never share the same pattern, while
 * the same world always produces the same values at the same position, independent of chunk borders.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class NoiseSource(
	val noise: ResourceKey<NormalNoise.NoiseParameters>,
	val scale: Float,
	val octaves: Int,
	val persistence: Float,
	val lacunarity: Float
) {
	/**
	 * @param salt Distinguishes this use of the noise from every other use in the same world.
	 * @return A density function with values in `-1..1` that only depends on x and z.
	 */
	fun create(context: ModifierContext, salt: Long): DensityFunction {
		val random = RandomSource.create(salt)
		return FractalNoiseFunction(
			DensityFunction.NoiseHolder(context.getter(Registries.NOISE).getOrThrow(noise)),
			this,
			random.nextDouble() * OFFSET_RANGE,
			random.nextDouble() * OFFSET_RANGE
		)
	}

	companion object {
		private const val OFFSET_RANGE = 100_000.0

		@JvmField
		val DEFAULT_NOISE: ResourceKey<NormalNoise.NoiseParameters> =
			ResourceKey.create(Registries.NOISE, cobblemonResource("variation"))

		@JvmField
		val DEFAULT = NoiseSource(DEFAULT_NOISE, 40F, 3, 0.5F, 2F)

		fun mapCodec(defaultScale: Float): MapCodec<NoiseSource> = RecordCodecBuilder.mapCodec { instance ->
			instance.group(
				ResourceKey.codec(Registries.NOISE).optionalFieldOf("noise", DEFAULT.noise).forGetter { it.noise },
				Codec.floatRange(1F, 4096F).optionalFieldOf("scale", defaultScale).forGetter { it.scale },
				Codec.intRange(1, 8).optionalFieldOf("octaves", DEFAULT.octaves).forGetter { it.octaves },
				Codec.floatRange(0F, 1F).optionalFieldOf("persistence", DEFAULT.persistence)
					.forGetter { it.persistence },
				Codec.floatRange(1F, 4F).optionalFieldOf("lacunarity", DEFAULT.lacunarity).forGetter { it.lacunarity }
			).apply(instance, ::NoiseSource)
		}

		@JvmField
		val CODEC: Codec<NoiseSource> = mapCodec(DEFAULT.scale).codec()
	}
}
