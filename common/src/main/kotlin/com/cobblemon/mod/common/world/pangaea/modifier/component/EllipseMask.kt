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
 * An oval area around the block ([x], [z]) with separate radii along its own x and z axes, turned by [rotation]
 * degrees, for valleys and ridges that are longer than they are wide.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class EllipseMask(
	override val x: Double,
	override val z: Double,
	val radiusX: Float,
	val radiusZ: Float,
	override val rotation: Float
) : ShapeMask() {
	override fun codec() = CODEC

	override fun ramp(u: Double, v: Double): Double {
		val a = u / radiusX
		val b = v / radiusZ
		return 1 - sqrt(a * a + b * b)
	}

	companion object {
		@JvmField
		val CODEC: MapCodec<EllipseMask> = RecordCodecBuilder.mapCodec { instance ->
			instance.group(
				Codec.DOUBLE.fieldOf("x").forGetter { it.x },
				Codec.DOUBLE.fieldOf("z").forGetter { it.z },
				Codec.floatRange(1F, 100_000F).fieldOf("radius_x").forGetter { it.radiusX },
				Codec.floatRange(1F, 100_000F).fieldOf("radius_z").forGetter { it.radiusZ },
				Codec.FLOAT.optionalFieldOf("rotation", 0F).forGetter { it.rotation }
			).apply(instance, ::EllipseMask)
		}
	}
}
