/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.modifier.component

import com.cobblemon.mod.common.api.pangaea.modifier.component.Falloff
import com.mojang.serialization.MapCodec

/**
 * The fixed falloff curves without settings, written in JSON by their id alone: `linear`, `smoothstep`, `smootherstep`, `ease_in` and `ease_out`.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
class SimpleFalloff private constructor(private val curve: (Double) -> Double) : Falloff {
	private val codec: MapCodec<SimpleFalloff> = MapCodec.unit(this)

	override fun codec() = codec
	override fun apply(t: Double) = curve(t)

	companion object {
		@JvmField
		val LINEAR = SimpleFalloff { it }

		@JvmField
		val SMOOTHSTEP = SimpleFalloff { it * it * (3 - 2 * it) }

		@JvmField
		val SMOOTHERSTEP = SimpleFalloff { it * it * it * (it * (it * 6 - 15) + 10) }

		@JvmField
		val EASE_IN = SimpleFalloff { it * it }

		@JvmField
		val EASE_OUT = SimpleFalloff { 1 - (1 - it) * (1 - it) }
	}
}
