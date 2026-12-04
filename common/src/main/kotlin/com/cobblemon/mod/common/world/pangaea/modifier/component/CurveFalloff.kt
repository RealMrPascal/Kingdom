/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.modifier.component

import com.cobblemon.mod.common.api.pangaea.modifier.component.Falloff
import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder

/**
 * A falloff curve drawn by the data pack as `[t, value]` points, joined by straight lines. It allows shapes the
 * fixed curves cannot make, such as a rim that rises before dropping into a crater.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class CurveFalloff(val points: List<List<Float>>) : Falloff {
	override fun codec() = CODEC

	override fun validate(): String? = when {
		points.size < 2 -> "a curve needs at least 2 points"
		points.any { p -> p.any { it !in 0F..1F } } -> "curve points must be within [0, 1], got $points"
		points.zipWithNext().any { (a, b) -> b[0] <= a[0] } -> "curve points must have increasing t, got $points"
		else -> null
	}

	override fun apply(t: Double): Double {
		if (t <= points.first()[0]) return points.first()[1].toDouble()
		for ((a, b) in points.zipWithNext()) {
			if (t <= b[0]) return a[1] + (b[1] - a[1]) * (t - a[0]) / (b[0] - a[0])
		}
		return points.last()[1].toDouble()
	}

	companion object {
		private val POINT: Codec<List<Float>> = Codec.FLOAT.listOf().validate {
			if (it.size == 2) DataResult.success(it) else DataResult.error { "a curve point is [t, value], got $it" }
		}

		@JvmField
		val CODEC: MapCodec<CurveFalloff> = RecordCodecBuilder.mapCodec { instance ->
			instance.group(POINT.listOf().fieldOf("points").forGetter { it.points }).apply(instance, ::CurveFalloff)
		}
	}
}
