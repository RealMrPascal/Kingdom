/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.modifier.terrain

import com.cobblemon.mod.common.api.pangaea.modifier.terrain.TerrainContext
import com.cobblemon.mod.common.api.pangaea.modifier.terrain.TerrainLayer
import com.cobblemon.mod.common.api.pangaea.modifier.terrain.TerrainOperation
import com.cobblemon.mod.common.world.pangaea.density.CombineFunction
import com.cobblemon.mod.common.world.pangaea.modifier.component.SimpleBlendMode
import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import kotlin.math.floor

/**
 * Cuts slopes into flat steps every [step] blocks, starting at [offset]. It adds density that grows within each
 * step and drops back at the next one, so the surface snaps up to the step tops; [sharpness] is the part of each
 * step that becomes a steep riser. Limited to the band around the original surface, so caves keep their shape.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class TerraceOperation(val step: Int, val sharpness: Float, val offset: Int) : TerrainOperation {
	override fun codec() = CODEC

	override fun layers(context: TerrainContext): List<TerrainLayer> {
		val terrace = CombineFunction(emptyList(), 0.0, STRENGTH * step) { position, _ ->
			STRENGTH * (position.blockY() - staircase(position.blockY().toDouble()))
		}
		return listOf(TerrainLayer(context.nearSurface(terrace), SimpleBlendMode.ADD))
	}

	private fun staircase(y: Double): Double {
		val u = (y - offset) / step
		val f = u - floor(u)
		val rise = if (f < sharpness) 0.0 else ((f - sharpness) / (1 - sharpness)).let { it * it * (3 - 2 * it) }
		return offset + step * (floor(u) + rise)
	}

	companion object {
		private const val STRENGTH = 0.1

		@JvmField
		val CODEC: MapCodec<TerraceOperation> = RecordCodecBuilder.mapCodec { instance ->
			instance.group(
				Codec.intRange(1, 128).optionalFieldOf("step", 8).forGetter { it.step },
				Codec.floatRange(0F, 0.95F).optionalFieldOf("sharpness", 0.6F).forGetter { it.sharpness },
				Codec.INT.optionalFieldOf("offset", 0).forGetter { it.offset }
			).apply(instance, ::TerraceOperation)
		}
	}
}
