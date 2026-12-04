/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.biome.placement

import net.minecraft.world.level.biome.Climate

/**
 * The box algebra of Pangaea's biome placement: builds climate boxes with "any" as the default for every axis and
 * intersects and subtracts them on the quantized values vanilla uses, so the placement compiler can turn "and",
 * "or" and "not" into plain [Climate.ParameterPoint]s without any rounding.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
object ClimateBoxes {
	@JvmField
	val ANY: Climate.Parameter = Climate.Parameter.span(-2F, 2F)

	@JvmField
	val EVERYWHERE: Climate.ParameterPoint = box()

	const val TEMPERATURE = 0
	const val HUMIDITY = 1
	const val CONTINENTALNESS = 2
	const val EROSION = 3
	const val DEPTH = 4
	const val WEIRDNESS = 5

	fun span(min: Float, max: Float): Climate.Parameter = Climate.Parameter.span(min, max)

	fun box(
		temperature: Climate.Parameter = ANY,
		humidity: Climate.Parameter = ANY,
		continentalness: Climate.Parameter = ANY,
		erosion: Climate.Parameter = ANY,
		depth: Climate.Parameter = ANY,
		weirdness: Climate.Parameter = ANY
	) = Climate.ParameterPoint(temperature, humidity, continentalness, erosion, depth, weirdness, 0L)

	fun axes(point: Climate.ParameterPoint): Array<Climate.Parameter> = arrayOf(
		point.temperature(),
		point.humidity(),
		point.continentalness(),
		point.erosion(),
		point.depth(),
		point.weirdness()
	)

	fun of(axes: Array<Climate.Parameter>, offset: Long) =
		Climate.ParameterPoint(axes[0], axes[1], axes[2], axes[3], axes[4], axes[5], offset)

	fun with(point: Climate.ParameterPoint, axis: Int, value: Climate.Parameter) =
		of(axes(point).also { it[axis] = value }, point.offset())

	fun withOffset(point: Climate.ParameterPoint, offset: Long) = of(axes(point), offset)

	fun axis(axis: Int, value: Climate.Parameter) = with(EVERYWHERE, axis, value)

	fun overlaps(a: Climate.ParameterPoint, b: Climate.ParameterPoint): Boolean {
		val x = axes(a)
		val y = axes(b)
		return x.indices.all { overlaps(x[it], y[it]) }
	}

	fun overlaps(a: Climate.Parameter, b: Climate.Parameter): Boolean {
		val lo = maxOf(a.min(), b.min())
		val hi = minOf(a.max(), b.max())
		return lo < hi || (lo == hi && (a.min() == a.max() || b.min() == b.max()))
	}

	fun intersect(a: Climate.ParameterPoint, b: Climate.ParameterPoint): Climate.ParameterPoint? {
		if (!overlaps(a, b)) return null
		val x = axes(a)
		val y = axes(b)
		return of(
			Array(x.size) { Climate.Parameter(maxOf(x[it].min(), y[it].min()), minOf(x[it].max(), y[it].max())) },
			maxOf(a.offset(), b.offset())
		)
	}

	fun intersect(a: List<Climate.ParameterPoint>, b: List<Climate.ParameterPoint>): List<Climate.ParameterPoint> =
		a.flatMap { x -> b.mapNotNull { y -> intersect(x, y) } }

	fun subtract(a: Climate.ParameterPoint, b: Climate.ParameterPoint): List<Climate.ParameterPoint> {
		if (!overlaps(a, b)) return listOf(a)
		val rest = axes(a)
		val cut = axes(b)
		val pieces = mutableListOf<Climate.ParameterPoint>()
		for (i in rest.indices) {
			val r = rest[i]
			val c = cut[i]
			if (r.min() < c.min()) pieces += of(
				rest.copyOf().also { it[i] = Climate.Parameter(r.min(), c.min()) },
				a.offset()
			)
			if (c.max() < r.max()) pieces += of(
				rest.copyOf().also { it[i] = Climate.Parameter(c.max(), r.max()) },
				a.offset()
			)
			rest[i] = Climate.Parameter(maxOf(r.min(), c.min()), minOf(r.max(), c.max()))
		}
		return pieces
	}

	fun subtract(a: List<Climate.ParameterPoint>, b: List<Climate.ParameterPoint>): List<Climate.ParameterPoint> =
		b.fold(a) { boxes, cut -> boxes.flatMap { subtract(it, cut) } }

	fun contains(box: Climate.ParameterPoint, target: Climate.TargetPoint): Boolean {
		val values = longArrayOf(
			target.temperature(), target.humidity(), target.continentalness(),
			target.erosion(), target.depth(), target.weirdness()
		)
		val x = axes(box)
		return x.indices.all { values[it] in x[it].min()..x[it].max() }
	}
}
