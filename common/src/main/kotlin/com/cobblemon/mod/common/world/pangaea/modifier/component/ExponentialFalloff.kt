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
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import kotlin.math.abs
import kotlin.math.exp

/**
 * An exponential falloff curve with an adjustable [exponent]: positive values keep the edge gentle and make the
 * change rise sharply towards the centre, negative values do the opposite, and values near `0` are linear.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class ExponentialFalloff(val exponent: Float) : Falloff {
	override fun codec() = CODEC

	override fun apply(t: Double): Double {
		if (abs(exponent) < 1e-3F) return t
		return (exp(exponent * t) - 1) / (exp(exponent.toDouble()) - 1)
	}

	companion object {
		@JvmField
		val CODEC: MapCodec<ExponentialFalloff> = RecordCodecBuilder.mapCodec { instance ->
			instance.group(
				Codec.floatRange(-32F, 32F).optionalFieldOf("exponent", 4F).forGetter { it.exponent }
			).apply(instance, ::ExponentialFalloff)
		}
	}
}
