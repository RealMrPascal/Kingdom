/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.audio

import com.cobblemon.mod.common.api.audio.condition.AudioCondition
import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.util.ExtraCodecs

/**
 * One file in `assets/<namespace>/conditional_sounds/`: extra entries added to existing sound events (from any
 * `sounds.json`), each only eligible while its conditions match. Vanilla still picks the event and does the weighted
 * random pick; these entries just join that pick.
 *
 * @property targets Sound event ids to extend. An id ending in `*` matches every event with that prefix.
 * @property conditions Conditions shared by every entry in this file.
 * @property sounds The entries to add.
 */
data class ConditionalSounds(
	val targets: List<String>,
	val conditions: List<AudioCondition>,
	val sounds: List<ConditionalSoundEntry>
) {
	companion object {
		val CODEC: Codec<ConditionalSounds> = RecordCodecBuilder.create {
			it.group(
				AudioCodecs.STRING_OR_LIST.fieldOf("targets").forGetter(ConditionalSounds::targets),
				AudioCondition.LIST_CODEC.optionalFieldOf("conditions", emptyList())
					.forGetter(ConditionalSounds::conditions),
				ExtraCodecs.nonEmptyList(ConditionalSoundEntry.CODEC.listOf()).fieldOf("sounds")
					.forGetter(ConditionalSounds::sounds)
			).apply(it, ::ConditionalSounds)
		}
	}
}
