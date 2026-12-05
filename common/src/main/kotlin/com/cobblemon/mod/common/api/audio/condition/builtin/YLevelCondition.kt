/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.audio.condition.builtin

import com.cobblemon.mod.common.api.audio.condition.AudioCondition
import com.cobblemon.mod.common.api.audio.condition.AudioContext
import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder

/** Player's feet Y is within an inclusive range; either bound may be omitted. */
data class YLevelCondition(val min: Int, val max: Int) : AudioCondition {
	override fun test(ctx: AudioContext) = ctx.feetPos().y in min..max
	override fun type() = BuiltinConditions.Y_LEVEL

	companion object {
		val CODEC: MapCodec<YLevelCondition> = RecordCodecBuilder.mapCodec<YLevelCondition> {
			it.group(
				Codec.INT.optionalFieldOf("min", Int.MIN_VALUE).forGetter(YLevelCondition::min),
				Codec.INT.optionalFieldOf("max", Int.MAX_VALUE).forGetter(YLevelCondition::max)
			).apply(it, ::YLevelCondition)
		}
			.validate { if (it.min <= it.max) DataResult.success(it) else DataResult.error { "y_level: min must be <= max" } }
	}
}
