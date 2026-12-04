/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.biome.placement

import com.cobblemon.mod.common.api.pangaea.biome.placement.ClimateBoxes.CONTINENTALNESS
import com.cobblemon.mod.common.api.pangaea.biome.placement.ClimateBoxes.HUMIDITY
import com.cobblemon.mod.common.api.pangaea.biome.placement.ClimateBoxes.TEMPERATURE
import com.cobblemon.mod.common.api.pangaea.biome.placement.ClimateBoxes.axes
import com.cobblemon.mod.common.api.pangaea.biome.placement.ClimateBoxes.box
import com.cobblemon.mod.common.api.pangaea.biome.placement.ClimateBoxes.span
import com.mojang.serialization.DataResult
import net.minecraft.world.level.biome.Climate

/**
 * The words data packs use to describe where a biome generates, such as `cold`, `coast` or `peaks`, and the
 * climate boxes each word stands for. Words are grouped in fields (`temperature`, `humidity`, `distance`,
 * `terrain`, `depth`); the words of an ordered field can be written as a range like `cold..warm`. The built-in
 * words follow the bands vanilla's overworld biome builder and terrain splines use (the outermost ones reaching to
 * the edge of the climate range, so excluding a word never leaves a sliver behind, and every terrain word lying on
 * land), and mods add their own with
 * [register], so the placement compiler never needs to know a word itself. It also works the other way round and
 * names the bands a climate value or box falls in, for the debug commands and for migrating raw parameters.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
object PlacementVocabulary {
	const val TEMPERATURE_FIELD = "temperature"
	const val HUMIDITY_FIELD = "humidity"
	const val DISTANCE_FIELD = "distance"
	const val TERRAIN_FIELD = "terrain"
	const val DEPTH_FIELD = "depth"
	const val RANGE = ".."

	private class Field(val axis: Int?) {
		val terms = linkedMapOf<String, List<Climate.ParameterPoint>>()
		val order = mutableListOf<String>()
	}

	private val fields = linkedMapOf<String, Field>()

	@JvmField
	val SPLIT_BANDS: List<Climate.Parameter> = listOf(-2F, -0.45F, -0.15F, 0.2F, 0.55F, 2F).zipWithNext(::span)

	private val VALLEY = listOf(span(-0.05F, 0.05F))
	private val LOW = listOf(span(-0.26666668F, -0.05F), span(0.05F, 0.26666668F))
	private val MID =
		listOf(span(-2F, -0.93333334F), span(-0.4F, -0.26666668F), span(0.26666668F, 0.4F), span(0.93333334F, 2F))
	private val HIGH = listOf(
		span(-0.93333334F, -0.7666667F),
		span(-0.56666666F, -0.4F),
		span(0.4F, 0.56666666F),
		span(0.7666667F, 0.93333334F)
	)
	private val PEAK = listOf(span(-0.7666667F, -0.56666666F), span(0.56666666F, 0.7666667F))
	private val NOT_VALLEY = buildList {
		addAll(this@PlacementVocabulary.LOW)
		addAll(this@PlacementVocabulary.MID)
		addAll(this@PlacementVocabulary.HIGH)
		addAll(this@PlacementVocabulary.PEAK)
	}

	fun field(name: String, axis: Int? = null) {
		fields.putIfAbsent(name, Field(axis))
	}

	fun register(field: String, name: String, boxes: List<Climate.ParameterPoint>, ordered: Boolean = false) {
		val f = fields[field] ?: throw IllegalArgumentException("Unknown placement field '$field'")
		if (f.terms.putIfAbsent(name, boxes) == null && ordered) f.order += name
	}

	fun fields(): Set<String> = fields.keys

	fun terms(field: String): Set<String> = fields[field]?.terms?.keys.orEmpty()

	fun resolve(field: String, token: String): DataResult<List<Climate.ParameterPoint>> {
		val f = fields[field] ?: return DataResult.error { "Unknown placement field '$field'" }
		if (RANGE in token) {
			val (from, to) = token.split(RANGE, limit = 2).map { it.trim() }
			val a = f.order.indexOf(from)
			val b = f.order.indexOf(to)
			if (a < 0 || b < 0) return DataResult.error { "Unknown $field range '$token', expected words from ${f.order}" }
			val words = f.order.subList(minOf(a, b), maxOf(a, b) + 1).map { f.terms.getValue(it).single() }
			val axis = f.axis ?: return DataResult.success(words)
			return DataResult.success(
				listOf(
					ClimateBoxes.axis(
						axis,
						Climate.Parameter(axes(words.first())[axis].min(), axes(words.last())[axis].max())
					)
				)
			)
		}
		f.terms[token]?.let { return DataResult.success(it) }
		val elsewhere = fields.entries.firstOrNull { token in it.value.terms }?.key
		return DataResult.error {
			"Unknown $field '$token'" + (elsewhere?.let { ", it is a '$it' word" }
				?: ", expected one of ${f.terms.keys}")
		}
	}

	fun termsAt(field: String, target: Climate.TargetPoint): List<String> =
		fields[field]?.terms?.filter { (_, boxes) -> boxes.any { ClimateBoxes.contains(it, target) } }?.keys?.toList()
			.orEmpty()

	fun describe(point: Climate.ParameterPoint): Map<String, String> {
		val values = axes(point)
		val described = linkedMapOf<String, String>()
		val named = mutableSetOf<Int>()
		for ((name, f) in fields) {
			val axis = f.axis ?: continue
			val value = values[axis]
			if (value == ClimateBoxes.ANY) continue
			val bands = f.order.map { f.terms.getValue(it).single().let { box -> axes(box)[axis] } }
			val from = bands.indexOfFirst { edge(it.min()) == edge(value.min()) }
			val to = bands.indexOfLast { edge(it.max()) == edge(value.max()) }
			if (from !in 0..to) continue
			described[name] = if (from == to) f.order[from] else "${f.order[from]}$RANGE${f.order[to]}"
			named += axis
		}
		AXIS_NAMES.forEachIndexed { axis, name ->
			val value = values[axis]
			if (axis in named || value == ClimateBoxes.ANY) return@forEachIndexed
			val min = Climate.unquantizeCoord(value.min())
			val max = Climate.unquantizeCoord(value.max())
			described[name] = if (min == max) "$min" else "[$min, $max]"
		}
		if (point.offset() != 0L) described["offset"] = "${Climate.unquantizeCoord(point.offset())}"
		return described
	}

	private fun edge(value: Long) = value.coerceIn(-Climate.quantizeCoord(1F), Climate.quantizeCoord(1F))

	@JvmField
	val AXIS_NAMES = listOf("temperature", "humidity", "continentalness", "erosion", "depth", "weirdness")

	init {
		field(TEMPERATURE_FIELD, TEMPERATURE)
		field(HUMIDITY_FIELD, HUMIDITY)
		field(DISTANCE_FIELD, CONTINENTALNESS)
		field(TERRAIN_FIELD)
		field(DEPTH_FIELD)

		fun band(field: String, axis: Int, names: List<String>, edges: List<Float>) =
			names.forEachIndexed { i, name ->
				register(field, name, listOf(ClimateBoxes.axis(axis, span(edges[i], edges[i + 1]))), ordered = true)
			}
		band(
			TEMPERATURE_FIELD,
			TEMPERATURE,
			listOf("frozen", "cold", "temperate", "warm", "hot"),
			listOf(-2F, -0.45F, -0.15F, 0.2F, 0.55F, 2F)
		)
		band(
			HUMIDITY_FIELD,
			HUMIDITY,
			listOf("arid", "dry", "neutral", "humid", "wet"),
			listOf(-2F, -0.35F, -0.1F, 0.1F, 0.3F, 2F)
		)
		band(
			DISTANCE_FIELD,
			CONTINENTALNESS,
			listOf("deep_ocean", "ocean", "coast", "near_inland", "mid_inland", "far_inland"),
			listOf(-1.05F, -0.455F, -0.19F, -0.11F, 0.03F, 0.3F, 2F)
		)
		register(DISTANCE_FIELD, "oceans", listOf(box(continentalness = span(-1.05F, -0.19F))))
		register(DISTANCE_FIELD, "inland", listOf(box(continentalness = span(-0.11F, 2F))))
		register(DISTANCE_FIELD, "land", listOf(box(continentalness = span(-0.19F, 2F))))
		register(DISTANCE_FIELD, "remote_islands", listOf(box(continentalness = span(-2F, -1.05F))))

		val inland = span(-0.11F, 2F)
		fun landform(
			name: String,
			erosion: Climate.Parameter,
			slices: List<Climate.Parameter>,
			distance: Climate.Parameter = span(-0.19F, 2F)
		) =
			register(
				TERRAIN_FIELD,
				name,
				slices.map { box(continentalness = distance, erosion = erosion, weirdness = it) })
		landform("peaks", span(-2F, -0.375F), PEAK, inland)
		landform("mountains", span(-2F, -0.375F), MID + HIGH, inland)
		landform("plateau", span(-0.78F, -0.2225F), MID + HIGH, span(0.03F, 2F))
		landform("hills", span(-0.375F, 0.05F), LOW + MID)
		landform("plains", span(0.05F, 0.45F), NOT_VALLEY)
		landform("lowlands", span(-0.375F, 2F), LOW)
		landform("windswept", span(0.45F, 0.55F), buildList {
			addAll(this@PlacementVocabulary.MID)
			addAll(this@PlacementVocabulary.HIGH)
			addAll(this@PlacementVocabulary.PEAK)
		}, inland)
		landform("swamp", span(0.55F, 2F), listOf(ClimateBoxes.ANY), inland)
		landform("valleys", ClimateBoxes.ANY, VALLEY)
		landform("river", span(-2F, 0.55F), VALLEY)
		landform("beach", span(-0.2225F, 0.55F), NOT_VALLEY, span(-0.19F, -0.11F))

		register(DEPTH_FIELD, "surface", listOf(box(depth = span(0F, 0F)), box(depth = span(1F, 1F))))
		register(DEPTH_FIELD, "surface_only", listOf(box(depth = span(0F, 0F))))
		register(DEPTH_FIELD, "underground", listOf(box(depth = span(0.2F, 0.9F))))
		register(DEPTH_FIELD, "deep_underground", listOf(box(depth = span(0.9F, 1.5F))))
	}
}
