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
import com.mojang.serialization.MapCodec

/** Every nested condition passes. */
data class AllOfCondition(val conditions: List<AudioCondition>) : AudioCondition {
	override fun test(ctx: AudioContext) = AudioCondition.all(conditions, ctx)
	override fun type() = BuiltinConditions.ALL_OF

	companion object {
		val CODEC: MapCodec<AllOfCondition> =
			AudioCondition.LIST_CODEC.fieldOf("conditions").xmap(::AllOfCondition, AllOfCondition::conditions)
	}
}
