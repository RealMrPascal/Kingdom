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
import com.mojang.serialization.MapCodec

/** Player's eyes are (or are not) under water. */
data class UnderwaterCondition(val value: Boolean) : AudioCondition {
	override fun test(ctx: AudioContext) = ctx.player.isUnderWater == value
	override fun type() = BuiltinConditions.UNDERWATER

	companion object {
		val CODEC: MapCodec<UnderwaterCondition> =
			Codec.BOOL.optionalFieldOf("value", true).xmap(::UnderwaterCondition, UnderwaterCondition::value)
	}
}
