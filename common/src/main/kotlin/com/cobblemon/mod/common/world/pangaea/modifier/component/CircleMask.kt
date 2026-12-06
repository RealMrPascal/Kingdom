/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.modifier.component

import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import kotlin.math.sqrt

/**
 * A round area of [radius] blocks around the block ([x], [z]), strongest in the middle.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class CircleMask(override val x: Double, override val z: Double, val radius: Float) : ShapeMask() {
	override fun codec() = CODEC
	override fun ramp(u: Double, v: Double) = 1 - sqrt(u * u + v * v) / radius

	companion object {
		@JvmField
		val CODEC: MapCodec<CircleMask> = RecordCodecBuilder.mapCodec { instance ->
			instance.group(
				Codec.DOUBLE.fieldOf("x").forGetter { it.x },
				Codec.DOUBLE.fieldOf("z").forGetter { it.z },
				Codec.floatRange(1F, 100_000F).fieldOf("radius").forGetter { it.radius }
			).apply(instance, ::CircleMask)
		}
	}
}
