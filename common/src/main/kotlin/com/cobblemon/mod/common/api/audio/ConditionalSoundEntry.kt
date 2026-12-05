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
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.ExtraCodecs

/**
 * An entry added to the target events, like an `"type": "event"` entry in `sounds.json`.
 *
 * @property sound Sound event id (from a `sounds.json`) to play. Must not itself be a target.
 * @property weight Weight against the target's other entries while conditions match; 0 otherwise. Default 1.
 * @property conditions Conditions for this entry only.
 */
data class ConditionalSoundEntry(val sound: ResourceLocation, val weight: Int, val conditions: List<AudioCondition>) {
	companion object {
		private val FULL_CODEC: Codec<ConditionalSoundEntry> = RecordCodecBuilder.create {
			it.group(
				ResourceLocation.CODEC.fieldOf("sound").forGetter(ConditionalSoundEntry::sound),
				ExtraCodecs.POSITIVE_INT.optionalFieldOf("weight", 1).forGetter(ConditionalSoundEntry::weight),
				AudioCondition.LIST_CODEC.optionalFieldOf("conditions", emptyList())
					.forGetter(ConditionalSoundEntry::conditions)
			).apply(it, ::ConditionalSoundEntry)
		}

		val CODEC: Codec<ConditionalSoundEntry> = Codec.withAlternative(
			FULL_CODEC,
			ResourceLocation.CODEC.xmap({ ConditionalSoundEntry(it, 1, emptyList()) }, ConditionalSoundEntry::sound)
		)
	}
}
