/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.audio.condition.builtin

import com.cobblemon.mod.common.api.audio.condition.AudioCondition
import com.cobblemon.mod.common.api.audio.condition.ConditionType
import com.cobblemon.mod.common.util.cobblemonResource
import com.mojang.serialization.MapCodec

/** The built-in [AudioCondition] types. Ids are in the `cobblemon` namespace, so JSON can write just `"biome"`. */
object BuiltinConditions {
	val BIOME = register("biome", BiomeCondition.CODEC)
	val DIMENSION = register("dimension", DimensionCondition.CODEC)
	val TIME_OF_DAY = register("time_of_day", TimeOfDayCondition.CODEC)
	val SKY_ACCESS = register("sky_access", SkyAccessCondition.CODEC)
	val UNDERGROUND = register("underground", UndergroundCondition.CODEC)
	val LIGHT_LEVEL = register("light_level", LightLevelCondition.CODEC)
	val Y_LEVEL = register("y_level", YLevelCondition.CODEC)
	val WEATHER = register("weather", WeatherCondition.CODEC)
	val UNDERWATER = register("underwater", UnderwaterCondition.CODEC)
	val ALL_OF = register("all_of", AllOfCondition.CODEC)
	val ANY_OF = register("any_of", AnyOfCondition.CODEC)
	val NOT = register("not", NotCondition.CODEC)

	fun bootstrap() {}

	private fun <T : AudioCondition> register(name: String, codec: MapCodec<T>) =
		ConditionType.register(cobblemonResource(name), codec)
}
