/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.placement

import com.cobblemon.mod.common.api.pangaea.biome.BiomePlacement
import com.cobblemon.mod.common.api.pangaea.biome.placement.ClimateBoxes
import com.cobblemon.mod.common.api.pangaea.biome.placement.HeightRange
import com.cobblemon.mod.common.api.pangaea.biome.placement.PlacementContext
import com.cobblemon.mod.common.api.pangaea.biome.placement.PlacementField
import com.cobblemon.mod.common.api.pangaea.biome.placement.PlacementRule
import com.cobblemon.mod.common.api.pangaea.biome.placement.PlacementVocabulary
import com.mojang.datafixers.util.Either
import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.biome.Climate
import java.util.Optional

/**
 * The `climate` placement rule: an area described with the words of the [PlacementVocabulary] and optional raw
 * ranges. Fields are combined with "and", the words inside a field with "or"; [exclude] cuts areas out and
 * [inside] limits the rule to where given vanilla biomes generate, which makes the biome a variant of them. It
 * compiles by intersecting the boxes of every field, so a description can become several vanilla boxes. A missing
 * [depth] means the surface (also continuing underground, like vanilla surface biomes), except inside [exclude],
 * and below the surface when [y] is given, since a height limit is meant for cave biomes.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class ClimatePlacement(
	override val preset: ResourceLocation = BiomePlacement.OVERWORLD,
	val temperature: PlacementField? = null,
	val humidity: PlacementField? = null,
	val distance: PlacementField? = null,
	val terrain: PlacementField? = null,
	val depth: PlacementField? = null,
	val continentalness: PlacementField? = null,
	val erosion: PlacementField? = null,
	val weirdness: PlacementField? = null,
	val exclude: List<ClimatePlacement> = emptyList(),
	val inside: List<ResourceLocation> = emptyList(),
	override val y: HeightRange = HeightRange.ANY,
	override val rarity: Float = 1F,
	override val priority: Int = 0,
	val offset: Float = 0F
) : PlacementRule {
	override fun codec() = MAP_CODEC

	override fun compile(context: PlacementContext): List<Climate.ParameterPoint> =
		area(context, depth ?: if (y == HeightRange.ANY) SURFACE else BELOW_SURFACE).mapNotNull(::clampUnderground)
			.map { ClimateBoxes.withOffset(it, Climate.quantizeCoord(offset)) }

	/**
	 * Vanilla's surface boxes only reach -1 … 1, so beyond that an underground box would be the nearest match even at
	 * the surface. Underground boxes stop at -1 … 1, where the surface is always closer to the surface biomes.
	 */
	private fun clampUnderground(box: Climate.ParameterPoint): Climate.ParameterPoint? {
		if (box.depth().min() <= 0L) return box
		val axes = ClimateBoxes.axes(box)
		return ClimateBoxes.intersect(
			box,
			ClimateBoxes.of(Array(axes.size) { if (it == ClimateBoxes.DEPTH) axes[it] else UNIT }, 0L)
		)
	}

	private fun area(context: PlacementContext, depth: PlacementField?): List<Climate.ParameterPoint> {
		var boxes = if (inside.isEmpty()) listOf(ClimateBoxes.EVERYWHERE)
		else inside.flatMap { context.biomeBoxes(preset, it) }.map { ClimateBoxes.withOffset(it, 0L) }
		for ((field, value) in fields(depth)) {
			if (value != null) boxes = ClimateBoxes.intersect(boxes, value.boxes(field.first, field.second))
		}
		for (cut in exclude) boxes = ClimateBoxes.subtract(boxes, cut.area(context, cut.depth))
		return boxes
	}

	private fun fields(depth: PlacementField?) = listOf(
		(PlacementVocabulary.TEMPERATURE_FIELD to ClimateBoxes.TEMPERATURE) to temperature,
		(PlacementVocabulary.HUMIDITY_FIELD to ClimateBoxes.HUMIDITY) to humidity,
		(PlacementVocabulary.DISTANCE_FIELD to null) to distance,
		(PlacementVocabulary.TERRAIN_FIELD to null) to terrain,
		(PlacementVocabulary.DEPTH_FIELD to ClimateBoxes.DEPTH) to depth,
		(null to ClimateBoxes.CONTINENTALNESS) to continentalness,
		(null to ClimateBoxes.EROSION) to erosion,
		(null to ClimateBoxes.WEIRDNESS) to weirdness
	)

	override fun validate(): String? = when {
		rarity <= 0F || rarity > 1F -> "rarity must be above 0 and at most 1, got $rarity"
		exclude.any { it.y != HeightRange.ANY } -> "exclude can't use y, limit the height on the placement itself"
		else -> null
	}

	companion object {
		private val SURFACE = PlacementField.Terms(listOf("surface"))
		private val BELOW_SURFACE = PlacementField.Terms(listOf("underground", "deep_underground"))
		private val UNIT = ClimateBoxes.span(-1F, 1F)

		@JvmField
		val RARITIES = linkedMapOf("common" to 1F, "uncommon" to 0.5F, "rare" to 0.25F, "very_rare" to 0.125F)

		private val RARITY: Codec<Float> = Codec.either(Codec.STRING, Codec.FLOAT).flatXmap(
			{ either ->
				either.map(
					{ name ->
						RARITIES[name]?.let { DataResult.success(it) }
							?: DataResult.error { "Unknown rarity '$name', expected one of ${RARITIES.keys} or a number" }
					},
					{ DataResult.success(it) }
				)
			},
			{ value -> DataResult.success(RARITIES.entries.firstOrNull { it.value == value }?.let { Either.left(it.key) } ?: Either.right(value)) }
		)

		private fun field(name: String, field: String?, axis: Int?, get: (ClimatePlacement) -> PlacementField?) =
			PlacementField.codec(field, axis).optionalFieldOf(name).forGetter<ClimatePlacement> { Optional.ofNullable(get(it)) }

		private val SELF: Codec<ClimatePlacement> = Codec.lazyInitialized { CODEC }

		@JvmField
		val MAP_CODEC: MapCodec<ClimatePlacement> = RecordCodecBuilder.mapCodec { instance ->
			instance.group(
				ResourceLocation.CODEC.optionalFieldOf("preset", BiomePlacement.OVERWORLD).forGetter { it.preset },
				field("temperature", PlacementVocabulary.TEMPERATURE_FIELD, ClimateBoxes.TEMPERATURE) { it.temperature },
				field("humidity", PlacementVocabulary.HUMIDITY_FIELD, ClimateBoxes.HUMIDITY) { it.humidity },
				field("distance", PlacementVocabulary.DISTANCE_FIELD, null) { it.distance },
				field("terrain", PlacementVocabulary.TERRAIN_FIELD, null) { it.terrain },
				field("depth", PlacementVocabulary.DEPTH_FIELD, ClimateBoxes.DEPTH) { it.depth },
				field("continentalness", null, ClimateBoxes.CONTINENTALNESS) { it.continentalness },
				field("erosion", null, ClimateBoxes.EROSION) { it.erosion },
				field("weirdness", null, ClimateBoxes.WEIRDNESS) { it.weirdness },
				Codec.withAlternative(SELF.listOf(), SELF) { listOf(it) }.optionalFieldOf("exclude", emptyList())
					.forGetter { it.exclude },
				Codec.withAlternative(ResourceLocation.CODEC.listOf(), ResourceLocation.CODEC) { listOf(it) }
					.optionalFieldOf("inside", emptyList()).forGetter { it.inside },
				HeightRange.CODEC.optionalFieldOf("y", HeightRange.ANY).forGetter { it.y },
				RARITY.optionalFieldOf("rarity", 1F).forGetter { it.rarity },
				Codec.INT.optionalFieldOf("priority", 0).forGetter { it.priority },
				Codec.floatRange(0F, 1F).optionalFieldOf("offset", 0F).forGetter { it.offset }
			).apply(instance) { preset, t, h, dist, terrain, depth, c, e, w, exclude, inside, y, rarity, priority, offset ->
				ClimatePlacement(
					preset, t.orElse(null), h.orElse(null), dist.orElse(null), terrain.orElse(null), depth.orElse(null),
					c.orElse(null), e.orElse(null), w.orElse(null), exclude, inside, y, rarity, priority, offset
				)
			}
		}

		@JvmField
		val CODEC: Codec<ClimatePlacement> = MAP_CODEC.codec().validate { rule ->
			rule.validate()?.let { problem -> DataResult.error { problem } } ?: DataResult.success(rule)
		}
	}
}
