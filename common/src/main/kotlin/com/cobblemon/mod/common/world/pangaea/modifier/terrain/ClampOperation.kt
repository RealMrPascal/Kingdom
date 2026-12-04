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
import com.cobblemon.mod.common.world.pangaea.modifier.component.SimpleBlendMode
import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import java.util.*

/**
 * Keeps the surface between [min] and [max]: ground below [min] is filled up to it and ground above [max] is cut
 * down to it, while terrain in between is left as it is.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class ClampOperation(val min: Optional<Int>, val max: Optional<Int>) : TerrainOperation {
	override fun codec() = CODEC

	override fun validate(): String? = when {
		min.isEmpty && max.isEmpty -> "needs 'min', 'max' or both"
		min.isPresent && max.isPresent && min.get() >= max.get() -> "'min' ${min.get()} must be below 'max' ${max.get()}"
		else -> null
	}

	override fun layers(context: TerrainContext): List<TerrainLayer> =
		min.map { listOf(TerrainLayer(context.plane(it.toDouble()), SimpleBlendMode.MAX)) }.orElse(emptyList()) +
				max.map { listOf(TerrainLayer(context.plane(it.toDouble()), SimpleBlendMode.MIN)) }.orElse(emptyList())

	companion object {
		@JvmField
		val CODEC: MapCodec<ClampOperation> = RecordCodecBuilder.mapCodec { instance ->
			instance.group(
				Codec.INT.optionalFieldOf("min").forGetter { it.min },
				Codec.INT.optionalFieldOf("max").forGetter { it.max }
			).apply(instance, ::ClampOperation)
		}
	}
}
