/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.modifier

import com.cobblemon.mod.common.world.pangaea.density.TerrainFunction
import com.cobblemon.mod.common.api.pangaea.modifier.ModifierContext
import com.cobblemon.mod.common.api.pangaea.modifier.WorldgenModifier
import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import java.util.Optional
import net.minecraft.core.registries.Registries
import net.minecraft.util.StringRepresentable
import net.minecraft.world.level.levelgen.DensityFunction
import net.minecraft.world.level.levelgen.DensityFunctions
import net.minecraft.world.level.levelgen.Noises

data class TerrainModifier(
	val mode: Mode,
	val height: Optional<Int>,
	val roughness: Float,
	val shape: Optional<DensityFunction>
) : WorldgenModifier {
	enum class Mode(private val serialized: String, val apply: (terrain: Double, target: Double) -> Double) : StringRepresentable {
		RAISE("raise", ::maxOf),
		LOWER("lower", ::minOf),
		SET("set", { _, target -> target });

		override fun getSerializedName() = serialized
	}

	override fun codec() = CODEC

	override fun apply(context: ModifierContext) {
		val target = shape.orElseGet { heightTarget(context) }
		val weight = context.weight()
		context.reshapeDensity { TerrainFunction(it, weight, target, mode) }
	}

	private fun heightTarget(context: ModifierContext): DensityFunction {
		val h = height.get().toDouble()
		val gradient = DensityFunctions.yClampedGradient(MIN_Y, MAX_Y, STEEPNESS * (h - MIN_Y), STEEPNESS * (h - MAX_Y))
		if (roughness == 0F) return gradient
		val noise = DensityFunctions.noise(context.getter(Registries.NOISE).getOrThrow(Noises.SURFACE), 2.0, 0.0)
		return DensityFunctions.add(gradient, DensityFunctions.mul(DensityFunctions.constant(STEEPNESS * roughness), noise))
	}

	companion object {
		private const val STEEPNESS = 0.05
		private const val MIN_Y = -2048
		private const val MAX_Y = 2048

		@JvmField
		val CODEC: MapCodec<TerrainModifier> = RecordCodecBuilder.mapCodec<TerrainModifier> { instance ->
			instance.group(
				StringRepresentable.fromEnum(Mode::values).fieldOf("mode").forGetter { it.mode },
				Codec.INT.optionalFieldOf("height").forGetter { it.height },
				Codec.FLOAT.optionalFieldOf("roughness", 0F).forGetter { it.roughness },
				DensityFunction.HOLDER_HELPER_CODEC.optionalFieldOf("shape").forGetter { it.shape }
			).apply(instance, ::TerrainModifier)
		}.validate {
			if (it.height.isPresent == it.shape.isPresent) DataResult.error { "terrain modifier needs exactly one of 'height' or 'shape'" }
			else DataResult.success(it)
		}
	}
}
