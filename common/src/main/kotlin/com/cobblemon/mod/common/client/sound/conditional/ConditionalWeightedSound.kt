/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.sound.conditional

import com.cobblemon.mod.common.api.audio.condition.AudioCondition
import net.minecraft.client.resources.sounds.Sound
import net.minecraft.client.sounds.SoundEngine
import net.minecraft.client.sounds.WeighedSoundEvents
import net.minecraft.client.sounds.Weighted
import net.minecraft.util.RandomSource

/**
 * An entry added to a vanilla [WeighedSoundEvents]. Its weight is 0 while its conditions fail, so vanilla's
 * own weighted pick (WeighedSoundEvents#getSound) simply skips it. Client thread only.
 */
class ConditionalWeightedSound(
	private val gate: List<AudioCondition>,
	private val conditions: List<AudioCondition>,
	private val weight: Int,
	private val delegate: WeighedSoundEvents
) : Weighted<Sound> {
	private val unconditional = gate.isEmpty() && conditions.isEmpty()
	private var version = -1
	private var matched = false

	override fun getWeight(): Int = if (matches()) weight else 0

	override fun getSound(random: RandomSource): Sound = delegate.getSound(random)

	override fun preloadIfRequired(engine: SoundEngine) {}

	private fun matches(): Boolean {
		if (unconditional) return true
		val ctx = ConditionalSoundContext.current() ?: return false
		if (version != ConditionalSoundContext.version) {
			version = ConditionalSoundContext.version
			matched = AudioCondition.all(gate, ctx) && AudioCondition.all(conditions, ctx)
		}
		return matched
	}
}
