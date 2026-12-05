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
import java.util.*

/** Time of day (0 to 23999) is within an inclusive tick range; `min > max` wraps past midnight (e.g. 22000 to 2000). */
data class TimeOfDayCondition(val period: TimePeriod?, val min: Int, val max: Int) : AudioCondition {
	override fun test(ctx: AudioContext): Boolean {
		val t = Math.floorMod(ctx.level.dayTime, 24000L).toInt()
		return if (min <= max) t in min..max else t !in (max + 1)..<min
	}

	override fun type() = BuiltinConditions.TIME_OF_DAY

	companion object {
		private val TICK = Codec.intRange(0, 23999)
		val CODEC: MapCodec<TimeOfDayCondition> =
			RecordCodecBuilder.mapCodec<Triple<Optional<TimePeriod>, Optional<Int>, Optional<Int>>> {
				it.group(
					TimePeriod.CODEC.optionalFieldOf("period").forGetter { t -> t.first },
					TICK.optionalFieldOf("min").forGetter { t -> t.second },
					TICK.optionalFieldOf("max").forGetter { t -> t.third }
				).apply(it, ::Triple)
			}.flatXmap({ (period, min, max) ->
				when {
					period.isPresent && (min.isPresent || max.isPresent) -> DataResult.error { "time_of_day: use either 'period' or 'min'+'max', not both" }
					period.isPresent -> DataResult.success(
						TimeOfDayCondition(
							period.get(),
							period.get().min,
							period.get().max
						)
					)

					min.isPresent && max.isPresent -> DataResult.success(TimeOfDayCondition(null, min.get(), max.get()))
					else -> DataResult.error { "time_of_day: needs 'period' or both 'min' and 'max'" }
				}
			}, { c ->
				DataResult.success(
					if (c.period != null) Triple(Optional.of(c.period), Optional.empty(), Optional.empty())
					else Triple(Optional.empty(), Optional.of(c.min), Optional.of(c.max))
				)
			})
	}
}

enum class TimePeriod(val min: Int, val max: Int) : StringRepresentable {
	DAWN(23000, 999), DAY(1000, 11999), DUSK(12000, 12999), NIGHT(13000, 22999);

	override fun getSerializedName() = name.lowercase()

	companion object {
		val CODEC: Codec<TimePeriod> = StringRepresentable.fromEnum(::values)
	}
}
