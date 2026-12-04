/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.modifier.component

import com.cobblemon.mod.common.api.pangaea.PangaeaRegistries
import com.cobblemon.mod.common.api.pangaea.modifier.ModifierContext
import com.cobblemon.mod.common.api.pangaea.modifier.ModifierEntry
import com.cobblemon.mod.common.world.pangaea.density.ClimateMask
import com.cobblemon.mod.common.world.pangaea.density.CombineFunction
import com.cobblemon.mod.common.world.pangaea.density.WarpFunction
import com.cobblemon.mod.common.world.pangaea.modifier.component.SimpleFalloff
import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.world.level.levelgen.DensityFunction
import net.minecraft.world.level.levelgen.DensityFunctions
import java.util.*

/**
 * Where and how strongly a modifier applies, shared by every modifier that changes the world gradually: the biome's
 * climate area, an optional extra [mask], the [falloff] curve towards the edges, the [strength], an optional height
 * range and the [variation] that makes edges irregular. Its fields sit directly in the modifier's JSON object.
 *
 * [weight] combines all of it into one density function from `0` (unchanged) to `1` (fully applied).
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class ModifierArea(
	val mask: Optional<Mask>,
	val falloff: Falloff,
	val strength: Strength,
	val minY: Optional<Int>,
	val maxY: Optional<Int>,
	val yFade: Int,
	val variation: Variation
) {
	/**
	 * Builds the weight of a modifier. The fade at the biome's climate edge is centred on the border, so terrain starts
	 * changing [ModifierEntry.blend] climate units before the biome begins and reaches full strength as far inside it.
	 * [Variation.warp] bends both the climate edge and the [mask].
	 */
	fun weight(context: ModifierContext): DensityFunction {
		val salt = context.salt
		val warp = if (variation.warp > 0F) Mask.Warp(
			DensityFunctions.mul(
				DensityFunctions.constant(variation.warp.toDouble()),
				variation.noise.create(context, salt + WARP_X_SALT)
			),
			DensityFunctions.mul(
				DensityFunctions.constant(variation.warp.toDouble()),
				variation.noise.create(context, salt + WARP_Z_SALT)
			)
		) else null
		val biome = warp?.let { WarpFunction.of(context.climate(), it.x, it.z) } ?: context.climate()
		val climate = CombineFunction(
			listOf(biome),
			-ClimateMask.MAX_RAMP,
			ClimateMask.MAX_RAMP
		) { _, values -> (values[0] + 1) / 2 }
		val ramps = listOf(climate) + mask.map { listOf(it.create(context, warp)) }.orElse(emptyList())
		val edge =
			if (variation.edge > 0F) variation.noise.create(context, salt + EDGE_SALT) else DensityFunctions.zero()
		val inputs = buildList {
			addAll(ramps)
			add(edge)
			add(this@ModifierArea.strength.create(context, this@ModifierArea.variation.noise, salt + STRENGTH_SALT))
		}
		val horizontal = DensityFunctions.interpolated(DensityFunctions.cache2d(CombineFunction(inputs, 0.0, 1.0) { _, values ->
			val jitter = values[ramps.size] * variation.edge
			var weight = values.last()
			for (i in ramps.indices) weight *= falloff.apply((values[i] + jitter).coerceIn(0.0, 1.0))
			weight
		}))
		if (minY.isEmpty && maxY.isEmpty) return horizontal
		return CombineFunction(
			listOf(horizontal),
			0.0,
			1.0
		) { context, values -> values[0] * vertical(context.blockY()) }
	}

	private fun vertical(y: Int): Double {
		fun fade(distance: Int) =
			if (yFade <= 0) (if (distance >= 0) 1.0 else 0.0) else (distance.toDouble() / yFade).coerceIn(0.0, 1.0)
		return minY.map { fade(y - it) }.orElse(1.0) * maxY.map { fade(it - y) }.orElse(1.0)
	}

	companion object {
		private const val EDGE_SALT = 1L
		private const val WARP_X_SALT = 2L
		private const val WARP_Z_SALT = 3L
		private const val STRENGTH_SALT = 4L

		@JvmField
		val DEFAULT = ModifierArea(
			Optional.empty(),
			SimpleFalloff.SMOOTHSTEP,
			Strength.FULL,
			Optional.empty(),
			Optional.empty(),
			8,
			Variation.DEFAULT
		)

		@JvmField
		val MAP_CODEC: MapCodec<ModifierArea> = RecordCodecBuilder.mapCodec<ModifierArea> { instance ->
			instance.group(
				PangaeaRegistries.MASKS.codec.optionalFieldOf("mask").forGetter { it.mask },
				PangaeaRegistries.FALLOFFS.codec.optionalFieldOf("falloff", DEFAULT.falloff).forGetter { it.falloff },
				Strength.CODEC.optionalFieldOf("strength", DEFAULT.strength).forGetter { it.strength },
				Codec.INT.optionalFieldOf("min_y").forGetter { it.minY },
				Codec.INT.optionalFieldOf("max_y").forGetter { it.maxY },
				Codec.intRange(0, 256).optionalFieldOf("y_fade", DEFAULT.yFade).forGetter { it.yFade },
				Variation.CODEC.optionalFieldOf("variation", DEFAULT.variation).forGetter { it.variation }
			).apply(instance, ::ModifierArea)
		}.validate { area ->
			if (area.minY.isPresent && area.maxY.isPresent && area.minY.get() >= area.maxY.get()) {
				DataResult.error { "min_y ${area.minY.get()} must be below max_y ${area.maxY.get()}" }
			} else DataResult.success(area)
		}
	}
}
