/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.modifier.component

import com.cobblemon.mod.common.api.pangaea.modifier.ModifierContext
import com.cobblemon.mod.common.api.pangaea.modifier.component.Mask
import com.cobblemon.mod.common.api.pangaea.modifier.component.NoiseSource
import com.cobblemon.mod.common.api.pangaea.density.PangaeaDensityFunction
import com.mojang.datafixers.util.Either
import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.registries.Registries
import net.minecraft.world.level.levelgen.DensityFunction
import net.minecraft.world.level.levelgen.DensityFunctions
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * The `cobblemon:scatter` mask: splits the world into square regions of [spacing] blocks and places at most one
 * circle in each, at a random position with a random radius between [minRadius] and [maxRadius]. [chance] is the
 * share of regions that get one. Positions differ per world and per modifier.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class ScatterMask(val spacing: Int, val minRadius: Float, val maxRadius: Float, val chance: Float) : Mask {
	override fun codec() = CODEC

	override fun validate(): String? = when {
		minRadius > maxRadius -> "radius minimum $minRadius is above its maximum $maxRadius"
		maxRadius > spacing -> "radius $maxRadius must not be larger than spacing $spacing"
		else -> null
	}

	override fun create(context: ModifierContext, warp: Mask.Warp?): DensityFunction = ScatterFunction(
		this,
		context.salt,
		DensityFunction.NoiseHolder(context.getter(Registries.NOISE).getOrThrow(NoiseSource.DEFAULT_NOISE)),
		warp?.x ?: DensityFunctions.zero(),
		warp?.z ?: DensityFunctions.zero()
	)

	/**
	 * The scatter shape as a density function. Every region's circle is picked by hashing the region with the world
	 * seed, so any position can be evaluated on its own and chunks always agree.
	 */
	private data class ScatterFunction(
		private val mask: ScatterMask,
		private val salt: Long,
		private val seedNoise: DensityFunction.NoiseHolder,
		private val warpX: DensityFunction,
		private val warpZ: DensityFunction
	) : PangaeaDensityFunction() {
		private val seed = java.lang.Double.doubleToLongBits(seedNoise.getValue(SEED_X, 0.0, SEED_Z)) xor salt

		override fun compute(context: DensityFunction.FunctionContext): Double {
			val x = context.blockX() + warpX.compute(context)
			val z = context.blockZ() + warpZ.compute(context)
			val cellX = floor(x / mask.spacing).toLong()
			val cellZ = floor(z / mask.spacing).toLong()
			var best = -1.0
			for (dx in -1L..1L) for (dz in -1L..1L) {
				val cx = cellX + dx
				val cz = cellZ + dz
				var hash = mix(seed + cx * CELL_X + cz * CELL_Z)
				if (unit(hash) >= mask.chance) continue
				hash = mix(hash)
				val radius = mask.minRadius + (mask.maxRadius - mask.minRadius) * unit(hash)
				hash = mix(hash)
				val centerX = (cx + unit(hash)) * mask.spacing
				hash = mix(hash)
				val centerZ = (cz + unit(hash)) * mask.spacing
				val distance = sqrt((x - centerX) * (x - centerX) + (z - centerZ) * (z - centerZ))
				best = maxOf(best, 1 - distance / radius)
			}
			return best.coerceAtLeast(-1.0)
		}

		override fun mapAll(visitor: DensityFunction.Visitor): DensityFunction = visitor.apply(
			ScatterFunction(mask, salt, visitor.visitNoise(seedNoise), warpX.mapAll(visitor), warpZ.mapAll(visitor))
		)

		override fun minValue() = -1.0
		override fun maxValue() = 1.0

		private fun unit(hash: Long) = (hash ushr 11).toDouble() / (1L shl 53)

		private fun mix(value: Long): Long {
			var z = value + -0x61c8864680b583ebL
			z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
			z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
			return z xor (z ushr 31)
		}
	}

	companion object {
		private const val SEED_X = 0.5137
		private const val SEED_Z = 0.7219
		private const val CELL_X = 341873128712L
		private const val CELL_Z = 132897987541L

		private val RADIUS = Codec.floatRange(1F, 4096F)

		@JvmField
		val CODEC: MapCodec<ScatterMask> = RecordCodecBuilder.mapCodec { instance ->
			instance.group(
				Codec.intRange(16, 8192).optionalFieldOf("spacing", 256).forGetter { it.spacing },
				Codec.either(RADIUS, RADIUS.listOf(2, 2)).fieldOf("radius").forGetter {
					if (it.minRadius == it.maxRadius) Either.left(it.minRadius)
					else Either.right(listOf(it.minRadius, it.maxRadius))
				},
				Codec.floatRange(0F, 1F).optionalFieldOf("chance", 1F).forGetter { it.chance }
			).apply(instance) { spacing, radius, chance ->
				val range = radius.map({ listOf(it, it) }, { it })
				ScatterMask(spacing, range[0], range[1], chance)
			}
		}
	}
}
