/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.audio.condition

import com.mojang.serialization.Codec

/**
 * A client-side check against the local player's situation, used to filter conditional sound entries.
 * Each condition reads what it needs from [AudioContext] itself. [test] runs on the client thread.
 */
interface AudioCondition {

	fun test(ctx: AudioContext): Boolean

	fun type(): ConditionType<*>

	companion object {
		val CODEC: Codec<AudioCondition> = Codec.lazyInitialized {
			ConditionType.CODEC.dispatch("type", AudioCondition::type) { it.codec }
		}

		val LIST_CODEC: Codec<List<AudioCondition>> = CODEC.listOf()

		fun all(conditions: List<AudioCondition>, ctx: AudioContext): Boolean {
			for (i in conditions.indices) if (!conditions[i].test(ctx)) return false
			return true
		}

		fun any(conditions: List<AudioCondition>, ctx: AudioContext): Boolean {
			for (i in conditions.indices) if (conditions[i].test(ctx)) return true
			return false
		}
	}
}
