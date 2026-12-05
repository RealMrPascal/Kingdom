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

/** The nested condition fails. */
data class NotCondition(val condition: AudioCondition) : AudioCondition {
	override fun test(ctx: AudioContext) = !condition.test(ctx)
	override fun type() = BuiltinConditions.NOT

	companion object {
		val CODEC: MapCodec<NotCondition> =
			AudioCondition.CODEC.fieldOf("condition").xmap(::NotCondition, NotCondition::condition)
	}
}
