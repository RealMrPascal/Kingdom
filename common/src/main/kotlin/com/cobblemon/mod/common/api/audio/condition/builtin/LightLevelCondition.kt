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
import com.mojang.serialization.DataResult
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.util.StringRepresentable
import net.minecraft.world.level.LightLayer

/** Light at the player's eyes is within an inclusive range. */
data class LightLevelCondition(val min: Int, val max: Int, val source: LightSource) : AudioCondition {
	override fun test(ctx: AudioContext) = source.read(ctx) in min..max
	override fun type() = BuiltinConditions.LIGHT_LEVEL

	companion object {
		private val LIGHT = Codec.intRange(0, 15)
		val CODEC: MapCodec<LightLevelCondition> = RecordCodecBuilder.mapCodec<LightLevelCondition> {
			it.group(
				LIGHT.optionalFieldOf("min", 0).forGetter(LightLevelCondition::min),
				LIGHT.optionalFieldOf("max", 15).forGetter(LightLevelCondition::max),
				LightSource.CODEC.optionalFieldOf("source", LightSource.COMBINED).forGetter(LightLevelCondition::source)
			).apply(it, ::LightLevelCondition)
		}
			.validate { if (it.min <= it.max) DataResult.success(it) else DataResult.error { "light_level: min must be <= max" } }
	}
}

enum class LightSource : StringRepresentable {
	BLOCK {
		override fun read(ctx: AudioContext) = ctx.level.getBrightness(LightLayer.BLOCK, ctx.eyePos())
	},

	SKY {
		override fun read(ctx: AudioContext) = ctx.level.getBrightness(LightLayer.SKY, ctx.eyePos())
	},

	COMBINED {
		override fun read(ctx: AudioContext) = ctx.level.getMaxLocalRawBrightness(ctx.eyePos())
	};

	abstract fun read(ctx: AudioContext): Int
	override fun getSerializedName() = name.lowercase()

	companion object {
		val CODEC: Codec<LightSource> = StringRepresentable.fromEnum(::values)
	}
}
