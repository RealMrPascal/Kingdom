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
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.world.level.levelgen.Heightmap

/**
 * Underground means no sky access AND at least [minDepth] blocks below the surface, so tree cover does not count.
 * Depth is measured from the WORLD_SURFACE heightmap (synced to clients) to the player's eyes.
 */
data class UndergroundCondition(val value: Boolean, val minDepth: Int) : AudioCondition {
	override fun test(ctx: AudioContext): Boolean {
		val eye = ctx.eyePos()
		val underground = !ctx.level.canSeeSky(eye) && ctx.level.getHeight(
			Heightmap.Types.WORLD_SURFACE,
			eye.x,
			eye.z
		) - eye.y >= minDepth
		return underground == value
	}

	override fun type() = BuiltinConditions.UNDERGROUND

	companion object {
		val CODEC: MapCodec<UndergroundCondition> = RecordCodecBuilder.mapCodec {
			it.group(
				Codec.BOOL.optionalFieldOf("value", true).forGetter(UndergroundCondition::value),
				Codec.INT.optionalFieldOf("min_depth", 8).forGetter(UndergroundCondition::minDepth)
			).apply(it, ::UndergroundCondition)
		}
	}
}
