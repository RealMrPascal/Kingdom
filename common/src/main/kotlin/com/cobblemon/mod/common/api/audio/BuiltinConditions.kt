/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.audio

import com.cobblemon.mod.common.util.cobblemonResource
import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import java.util.Optional
import net.minecraft.core.registries.Registries
import net.minecraft.util.StringRepresentable
import net.minecraft.world.level.Level
import net.minecraft.world.level.biome.Biome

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

    /** Forces registration of the built-in types. Safe to call more than once. */
    fun bootstrap() {}

    private fun <T : AudioCondition> register(name: String, codec: MapCodec<T>) = ConditionType.register(cobblemonResource(name), codec)
}

private fun boolValue(): MapCodec<Boolean> = Codec.BOOL.optionalFieldOf("value", true)

/** Biome at the player's feet matches an id or `#tag`. */
data class BiomeCondition(val biomes: KeyMatcher<Biome>) : AudioCondition {
    override fun test(ctx: AudioContext) = biomes.matches(ctx.biome())
    override fun type() = BuiltinConditions.BIOME
    companion object {
        val CODEC: MapCodec<BiomeCondition> = KeyMatcher.codec(Registries.BIOME, true).fieldOf("biomes").xmap(::BiomeCondition, BiomeCondition::biomes)
    }
}

/** Current dimension matches one of the ids. Tags are not supported for dimensions. */
data class DimensionCondition(val dimensions: KeyMatcher<Level>) : AudioCondition {
    override fun test(ctx: AudioContext) = dimensions.matches(ctx.dimension())
    override fun type() = BuiltinConditions.DIMENSION
    companion object {
        val CODEC: MapCodec<DimensionCondition> = KeyMatcher.codec(Registries.DIMENSION, false).fieldOf("dimensions").xmap(::DimensionCondition, DimensionCondition::dimensions)
    }
}

/**
 * Named parts of the day, as inclusive tick ranges of `dayTime % 24000`:
 * dawn 23000-999 (wraps), day 1000-11999, dusk 12000-12999, night 13000-22999.
 */
enum class TimePeriod(val min: Int, val max: Int) : StringRepresentable {
    DAWN(23000, 999), DAY(1000, 11999), DUSK(12000, 12999), NIGHT(13000, 22999);
    override fun getSerializedName() = name.lowercase()
    companion object { val CODEC: Codec<TimePeriod> = StringRepresentable.fromEnum(::values) }
}

/** Time of day is within an inclusive tick range; `min > max` wraps past midnight (e.g. 22000 to 2000). */
data class TimeOfDayCondition(val period: TimePeriod?, val min: Int, val max: Int) : AudioCondition {
    override fun test(ctx: AudioContext): Boolean {
        val t = ctx.timeOfDay()
        return if (min <= max) t in min..max else t >= min || t <= max
    }
    override fun type() = BuiltinConditions.TIME_OF_DAY
    companion object {
        private val TICK = Codec.intRange(0, 23999)
        val CODEC: MapCodec<TimeOfDayCondition> = RecordCodecBuilder.mapCodec<Triple<Optional<TimePeriod>, Optional<Int>, Optional<Int>>> {
            it.group(
                TimePeriod.CODEC.optionalFieldOf("period").forGetter { t -> t.first },
                TICK.optionalFieldOf("min").forGetter { t -> t.second },
                TICK.optionalFieldOf("max").forGetter { t -> t.third }
            ).apply(it, ::Triple)
        }.flatXmap({ (period, min, max) ->
            when {
                period.isPresent && (min.isPresent || max.isPresent) -> DataResult.error { "time_of_day: use either 'period' or 'min'+'max', not both" }
                period.isPresent -> DataResult.success(TimeOfDayCondition(period.get(), period.get().min, period.get().max))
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

/** Sky is (or is not) visible straight up from the player's eyes. */
data class SkyAccessCondition(val value: Boolean) : AudioCondition {
    override fun test(ctx: AudioContext) = ctx.hasSkyAccess() == value
    override fun type() = BuiltinConditions.SKY_ACCESS
    companion object { val CODEC: MapCodec<SkyAccessCondition> = boolValue().xmap(::SkyAccessCondition, SkyAccessCondition::value) }
}

/** Underground means no sky access AND at least [minDepth] blocks below the surface, so tree cover does not count. */
data class UndergroundCondition(val value: Boolean, val minDepth: Int) : AudioCondition {
    override fun test(ctx: AudioContext) = (!ctx.hasSkyAccess() && ctx.depthBelowSurface() >= minDepth) == value
    override fun type() = BuiltinConditions.UNDERGROUND
    companion object {
        val CODEC: MapCodec<UndergroundCondition> = RecordCodecBuilder.mapCodec {
            it.group(
                boolValue().forGetter(UndergroundCondition::value),
                Codec.INT.optionalFieldOf("min_depth", 8).forGetter(UndergroundCondition::minDepth)
            ).apply(it, ::UndergroundCondition)
        }
    }
}

/** Which light value [LightLevelCondition] reads. */
enum class LightSource : StringRepresentable {
    BLOCK, SKY, COMBINED;
    override fun getSerializedName() = name.lowercase()
    companion object { val CODEC: Codec<LightSource> = StringRepresentable.fromEnum(::values) }
}

/** Light at the player's eyes is within an inclusive range. */
data class LightLevelCondition(val min: Int, val max: Int, val source: LightSource) : AudioCondition {
    override fun test(ctx: AudioContext): Boolean {
        val light = when (source) {
            LightSource.BLOCK -> ctx.blockLight()
            LightSource.SKY -> ctx.skyLight()
            LightSource.COMBINED -> ctx.combinedLight()
        }
        return light in min..max
    }
    override fun type() = BuiltinConditions.LIGHT_LEVEL
    companion object {
        private val LIGHT = Codec.intRange(0, 15)
        val CODEC: MapCodec<LightLevelCondition> = RecordCodecBuilder.mapCodec<LightLevelCondition> {
            it.group(
                LIGHT.optionalFieldOf("min", 0).forGetter(LightLevelCondition::min),
                LIGHT.optionalFieldOf("max", 15).forGetter(LightLevelCondition::max),
                LightSource.CODEC.optionalFieldOf("source", LightSource.COMBINED).forGetter(LightLevelCondition::source)
            ).apply(it, ::LightLevelCondition)
        }.validate { if (it.min <= it.max) DataResult.success(it) else DataResult.error { "light_level: min must be <= max" } }
    }
}

/** Player's feet Y is within an inclusive range; either bound may be omitted. */
data class YLevelCondition(val min: Int, val max: Int) : AudioCondition {
    override fun test(ctx: AudioContext) = ctx.feetPos().y in min..max
    override fun type() = BuiltinConditions.Y_LEVEL
    companion object {
        val CODEC: MapCodec<YLevelCondition> = RecordCodecBuilder.mapCodec<YLevelCondition> {
            it.group(
                Codec.INT.optionalFieldOf("min", Int.MIN_VALUE).forGetter(YLevelCondition::min),
                Codec.INT.optionalFieldOf("max", Int.MAX_VALUE).forGetter(YLevelCondition::max)
            ).apply(it, ::YLevelCondition)
        }.validate { if (it.min <= it.max) DataResult.success(it) else DataResult.error { "y_level: min must be <= max" } }
    }
}

/** Weather states for [WeatherCondition]. RAIN also matches while thundering. */
enum class Weather : StringRepresentable {
    CLEAR, RAIN, THUNDER;
    override fun getSerializedName() = name.lowercase()
    companion object { val CODEC: Codec<Weather> = StringRepresentable.fromEnum(::values) }
}

/** Current level weather (not biome-aware: it also "rains" in deserts). */
data class WeatherCondition(val weather: Weather) : AudioCondition {
    override fun test(ctx: AudioContext) = when (weather) {
        Weather.CLEAR -> !ctx.isRaining()
        Weather.RAIN -> ctx.isRaining()
        Weather.THUNDER -> ctx.isThundering()
    }
    override fun type() = BuiltinConditions.WEATHER
    companion object { val CODEC: MapCodec<WeatherCondition> = Weather.CODEC.fieldOf("weather").xmap(::WeatherCondition, WeatherCondition::weather) }
}

/** Player's eyes are (or are not) under water. */
data class UnderwaterCondition(val value: Boolean) : AudioCondition {
    override fun test(ctx: AudioContext) = ctx.isUnderWater() == value
    override fun type() = BuiltinConditions.UNDERWATER
    companion object { val CODEC: MapCodec<UnderwaterCondition> = boolValue().xmap(::UnderwaterCondition, UnderwaterCondition::value) }
}

/** Every nested condition passes. */
data class AllOfCondition(val conditions: List<AudioCondition>) : AudioCondition {
    override fun test(ctx: AudioContext) = AudioCondition.all(conditions, ctx)
    override fun type() = BuiltinConditions.ALL_OF
    companion object { val CODEC: MapCodec<AllOfCondition> = AudioCondition.LIST_CODEC.fieldOf("conditions").xmap(::AllOfCondition, AllOfCondition::conditions) }
}

/** At least one nested condition passes. */
data class AnyOfCondition(val conditions: List<AudioCondition>) : AudioCondition {
    override fun test(ctx: AudioContext) = AudioCondition.any(conditions, ctx)
    override fun type() = BuiltinConditions.ANY_OF
    companion object { val CODEC: MapCodec<AnyOfCondition> = AudioCondition.LIST_CODEC.fieldOf("conditions").xmap(::AnyOfCondition, AnyOfCondition::conditions) }
}

/** The nested condition fails. */
data class NotCondition(val condition: AudioCondition) : AudioCondition {
    override fun test(ctx: AudioContext) = !condition.test(ctx)
    override fun type() = BuiltinConditions.NOT
    companion object { val CODEC: MapCodec<NotCondition> = AudioCondition.CODEC.fieldOf("condition").xmap(::NotCondition, NotCondition::condition) }
}
