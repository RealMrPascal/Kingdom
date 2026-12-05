/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.audio

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.ExtraCodecs

/**
 * One file in `assets/<namespace>/situational_sounds/`: extra entries added to existing sound events (from any
 * `sounds.json`), each only eligible while its conditions match. Vanilla still picks the event and does the weighted
 * random pick; these entries just join that pick.
 *
 * @property targets Sound event ids to extend. An id ending in `*` matches every event with that prefix.
 * @property conditions Conditions shared by every entry in this file.
 * @property sounds The entries to add.
 */
data class SituationalSounds(val targets: List<String>, val conditions: List<AudioCondition>, val sounds: List<SituationalSoundEntry>) {
    companion object {
        val CODEC: Codec<SituationalSounds> = RecordCodecBuilder.create {
            it.group(
                STRING_OR_LIST.fieldOf("targets").forGetter(SituationalSounds::targets),
                AudioCondition.LIST_CODEC.optionalFieldOf("conditions", emptyList()).forGetter(SituationalSounds::conditions),
                ExtraCodecs.nonEmptyList(SituationalSoundEntry.CODEC.listOf()).fieldOf("sounds").forGetter(SituationalSounds::sounds)
            ).apply(it, ::SituationalSounds)
        }
    }
}

/**
 * An entry added to the target events, like an `"type": "event"` entry in `sounds.json`.
 *
 * @property sound Sound event id (from a `sounds.json`) to play. Must not itself be a target.
 * @property weight Weight against the target's other entries while conditions match; 0 otherwise. Default 1.
 * @property conditions Conditions for this entry only.
 */
data class SituationalSoundEntry(val sound: ResourceLocation, val weight: Int, val conditions: List<AudioCondition>) {
    companion object {
        private val FULL_CODEC: Codec<SituationalSoundEntry> = RecordCodecBuilder.create {
            it.group(
                ResourceLocation.CODEC.fieldOf("sound").forGetter(SituationalSoundEntry::sound),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("weight", 1).forGetter(SituationalSoundEntry::weight),
                AudioCondition.LIST_CODEC.optionalFieldOf("conditions", emptyList()).forGetter(SituationalSoundEntry::conditions)
            ).apply(it, ::SituationalSoundEntry)
        }

        /** An object, or a bare sound event id. */
        val CODEC: Codec<SituationalSoundEntry> = Codec.withAlternative(
            FULL_CODEC,
            ResourceLocation.CODEC.xmap({ SituationalSoundEntry(it, 1, emptyList()) }, SituationalSoundEntry::sound)
        )
    }
}
