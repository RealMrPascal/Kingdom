/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.modifier.terrain

import com.cobblemon.mod.common.api.pangaea.modifier.component.NoiseSource
import com.cobblemon.mod.common.api.pangaea.modifier.terrain.TerrainContext
import com.cobblemon.mod.common.api.pangaea.modifier.terrain.TerrainLayer
import com.cobblemon.mod.common.api.pangaea.modifier.terrain.TerrainOperation
import com.cobblemon.mod.common.world.pangaea.modifier.component.SimpleBlendMode
import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.world.level.levelgen.DensityFunctions

/**
 * Adds bumps and dips of roughly [amount] blocks to the existing terrain, shaped by [noise]. Because it works on
 * the terrain density instead of a known height, the size is approximate: steep ground changes less, flat ground
 * more. Limited to the band around the original surface, so caves keep their shape.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class RoughnessOperation(val amount: Float, val noise: NoiseSource) : TerrainOperation {
	override fun codec() = CODEC

	override fun layers(context: TerrainContext): List<TerrainLayer> {
		val bumps = DensityFunctions.mul(
			DensityFunctions.constant(TerrainContext.STEEPNESS * amount),
			context.noise(noise, SALT)
		)
		return listOf(TerrainLayer(context.nearSurface(bumps), SimpleBlendMode.ADD))
	}

	companion object {
		private const val SALT = 1L

		@JvmField
		val CODEC: MapCodec<RoughnessOperation> = RecordCodecBuilder.mapCodec { instance ->
			instance.group(
				Codec.floatRange(0F, 256F).optionalFieldOf("amount", 4F).forGetter { it.amount },
				NoiseSource.mapCodec(24F).forGetter { it.noise }
			).apply(instance, ::RoughnessOperation)
		}
	}
}
