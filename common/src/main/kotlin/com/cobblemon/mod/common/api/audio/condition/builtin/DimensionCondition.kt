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
import com.cobblemon.mod.common.api.audio.condition.KeyMatcher
import com.mojang.serialization.MapCodec
import net.minecraft.core.registries.Registries
import net.minecraft.world.level.Level

/** Current dimension matches one of the ids. Tags are not supported for dimensions. */
data class DimensionCondition(val dimensions: KeyMatcher<Level>) : AudioCondition {
	override fun test(ctx: AudioContext) = dimensions.matches(ctx.level.dimension())
	override fun type() = BuiltinConditions.DIMENSION

	companion object {
		val CODEC: MapCodec<DimensionCondition> = KeyMatcher.codec(Registries.DIMENSION, false).fieldOf("dimensions")
			.xmap(::DimensionCondition, DimensionCondition::dimensions)
	}
}
