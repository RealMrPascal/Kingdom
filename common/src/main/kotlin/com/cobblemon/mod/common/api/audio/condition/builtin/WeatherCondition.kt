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
import net.minecraft.util.StringRepresentable
import net.minecraft.world.level.Level

/** Current level weather (not biome-aware: it also "rains" in deserts). */
data class WeatherCondition(val weather: Weather) : AudioCondition {
	override fun test(ctx: AudioContext) = weather.matches(ctx.level)
	override fun type() = BuiltinConditions.WEATHER

	companion object {
		val CODEC: MapCodec<WeatherCondition> =
			Weather.CODEC.fieldOf("weather").xmap(::WeatherCondition, WeatherCondition::weather)
	}
}

enum class Weather : StringRepresentable {
	CLEAR {
		override fun matches(level: Level) = !level.isRaining
	},
	RAIN {
		override fun matches(level: Level) = level.isRaining
	},
	THUNDER {
		override fun matches(level: Level) = level.isThundering
	};

	abstract fun matches(level: Level): Boolean
	override fun getSerializedName() = name.lowercase()

	companion object {
		val CODEC: Codec<Weather> = StringRepresentable.fromEnum(::values)
	}
}
