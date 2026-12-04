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
import kotlin.math.abs
import kotlin.math.min

/**
 * A rectangular area of [width] by [length] blocks centred on the block ([x], [z]), turned by [rotation] degrees.
 * It is strongest along its centre lines and fades towards each side.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class RectangleMask(
	override val x: Double,
	override val z: Double,
	val width: Float,
	val length: Float,
	override val rotation: Float
) : ShapeMask() {
	override fun codec() = CODEC
	override fun ramp(u: Double, v: Double) = min(1 - abs(u) * 2 / width, 1 - abs(v) * 2 / length)

	companion object {
		@JvmField
		val CODEC: MapCodec<RectangleMask> = RecordCodecBuilder.mapCodec { instance ->
			instance.group(
				Codec.DOUBLE.fieldOf("x").forGetter { it.x },
				Codec.DOUBLE.fieldOf("z").forGetter { it.z },
				Codec.floatRange(1F, 200_000F).fieldOf("width").forGetter { it.width },
				Codec.floatRange(1F, 200_000F).fieldOf("length").forGetter { it.length },
				Codec.FLOAT.optionalFieldOf("rotation", 0F).forGetter { it.rotation }
			).apply(instance, ::RectangleMask)
		}
	}
}
