/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.biome.placement

import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.codecs.RecordCodecBuilder

/**
 * The block heights a placement may generate at, both ends inclusive, written as `"y": { "min": -64, "max": 0 }`.
 * Climate noise has no height axis, so the biome source checks this itself; biomes are stored per 4 blocks, so the
 * edge snaps to multiples of 4.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class HeightRange(val min: Int = Int.MIN_VALUE, val max: Int = Int.MAX_VALUE) {
	operator fun contains(y: Int) = y in min..max

	fun overlaps(other: HeightRange) = maxOf(min, other.min) <= minOf(max, other.max)

	companion object {
		@JvmField
		val ANY = HeightRange()

		@JvmField
		val CODEC: Codec<HeightRange> = RecordCodecBuilder.create<HeightRange> { instance ->
			instance.group(
				Codec.INT.optionalFieldOf("min", Int.MIN_VALUE).forGetter { it.min },
				Codec.INT.optionalFieldOf("max", Int.MAX_VALUE).forGetter { it.max }
			).apply(instance, ::HeightRange)
		}.validate {
			if (it.min > it.max) DataResult.error { "y min ${it.min} is above y max ${it.max}" } else DataResult.success(it)
		}
	}
}
