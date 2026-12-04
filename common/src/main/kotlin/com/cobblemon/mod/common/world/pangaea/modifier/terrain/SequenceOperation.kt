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
import com.cobblemon.mod.common.api.pangaea.modifier.terrain.TerrainStep
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder

/**
 * Runs several operations one after another inside the same area, with the same mask, falloff and variation, for
 * example raising a plateau and then terracing its sides. Each step may set its own `blend_mode`.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class SequenceOperation(val steps: List<TerrainStep>) : TerrainOperation {
	override fun codec() = CODEC

	override fun validate(): String? = if (steps.isEmpty()) "a sequence needs at least one step" else null

	override fun layers(context: TerrainContext): List<TerrainLayer> = steps.flatMap { it.layers(context) }

	companion object {
		@JvmField
		val CODEC: MapCodec<SequenceOperation> = RecordCodecBuilder.mapCodec { instance ->
			instance.group(TerrainStep.CODEC.listOf().fieldOf("steps").forGetter { it.steps })
				.apply(instance, ::SequenceOperation)
		}
	}
}
