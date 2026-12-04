/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.modifier.component

import com.cobblemon.mod.common.api.pangaea.modifier.component.BlendMode
import com.mojang.serialization.MapCodec

/**
 * The built-in ways to combine an operation's value with the existing one: `add`, `multiply`, `min`, `max` and `lerp`.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
class SimpleBlendMode private constructor(private val function: (Double, Double) -> Double) : BlendMode {
	private val codec: MapCodec<SimpleBlendMode> = MapCodec.unit(this)

	override fun codec() = codec
	override fun blend(original: Double, value: Double) = function(original, value)

	companion object {
		@JvmField
		val ADD = SimpleBlendMode { a, b -> a + b }

		@JvmField
		val MULTIPLY = SimpleBlendMode { a, b -> a * b }

		@JvmField
		val MIN = SimpleBlendMode(::minOf)

		@JvmField
		val MAX = SimpleBlendMode(::maxOf)

		@JvmField
		val LERP = SimpleBlendMode { _, b -> b }
	}
}
