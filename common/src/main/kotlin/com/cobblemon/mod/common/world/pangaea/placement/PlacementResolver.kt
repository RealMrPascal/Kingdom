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
import com.cobblemon.mod.common.api.pangaea.biome.placement.PlacementContext
import com.cobblemon.mod.common.api.pangaea.biome.placement.PlacementRule
import com.cobblemon.mod.common.api.pangaea.biome.placement.PlacementVocabulary
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.biome.Climate
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList
import kotlin.math.roundToLong

/**
 * The last step of the placement pipeline: compiles every placement rule of every Pangaea biome into climate boxes
 * and decides how biomes that want the same area share it, before the boxes reach the biome source. Per preset,
 * rules are handled by priority (highest first), then biome id and rule order, so the result only depends on the
 * loaded data. Each shared rule claims a part of every vanilla temperature band its boxes cover, as large as its
 * rarity; when a rule and the rules of the same priority it competes with want more than is left, their parts
 * shrink proportionally. Raw
 * `parameters` boxes are never changed. Everything surprising, such as a rule that describes no area, shrunk
 * shares or a rule that is completely taken by others, is returned as a readable warning.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
object PlacementResolver {
	class Result(val placements: Map<ResourceLocation, List<BiomePlacement>>, val warnings: List<String>)

	private class Claim(
		val biome: ResourceLocation,
		val index: Int,
		val rule: PlacementRule,
		val boxes: List<Climate.ParameterPoint>
	) {
		var start = 0F
		var end = 1F
		override fun toString() = "$biome placement #${index + 1}"
	}

	private const val EPSILON = 1e-4F

	@JvmField
	val VANILLA = PlacementContext { preset, biome ->
		val boxes = vanillaBoxes[preset]
			?: throw IllegalArgumentException("$preset is not a vanilla multi-noise preset, so 'inside' can't be used there")
		boxes[biome] ?: throw IllegalArgumentException("$biome does not generate in $preset")
	}

	private val vanillaBoxes by lazy {
		MultiNoiseBiomeSourceParameterList.knownPresets().entries.associate { (preset, list) ->
			preset.id() to list.values().groupBy({ it.second.location() }, { it.first })
		}
	}

	fun resolve(rules: Map<ResourceLocation, List<PlacementRule>>, context: PlacementContext = VANILLA): Result {
		val warnings = mutableListOf<String>()
		val claims = mutableListOf<Claim>()
		for ((biome, list) in rules.toSortedMap()) list.forEachIndexed { i, rule ->
			val boxes = try {
				rule.compile(context)
			} catch (e: Exception) {
				warnings += "$biome: placement #${i + 1} could not be compiled: ${e.message}"
				return@forEachIndexed
			}
			if (boxes.isEmpty()) warnings += "$biome: placement #${i + 1} describes no area, its words contradict each other (for example a far inland beach)"
			else claims += Claim(biome, i, rule, boxes)
		}
		claims.groupBy { it.rule.preset }.values.forEach { pack(it, warnings) }

		val placements = sortedMapOf<ResourceLocation, MutableList<BiomePlacement>>()
		for (claim in claims) {
			if (claim.end - claim.start <= EPSILON) continue
			placements.getOrPut(claim.biome) { mutableListOf() } += split(claim).map {
				BiomePlacement(
					claim.rule.preset,
					it,
					claim.rule.y
				)
			}
		}
		rules.keys.filter { rules[it]!!.isNotEmpty() && it !in placements }.sorted()
			.forEach { warnings += "$it: has placement rules but no area left, it never generates" }
		return Result(placements, warnings)
	}

	private fun competes(a: Claim, b: Claim) =
		a.biome != b.biome && a.rule.y.overlaps(b.rule.y) && a.boxes.any { x -> b.boxes.any { y -> ClimateBoxes.overlaps(x, y) } }

	private fun pack(claims: List<Claim>, warnings: MutableList<String>) {
		val fixed = claims.filter { !it.rule.shared }
		for (a in fixed) for (b in claims) {
			if ((b.rule.shared || a.biome < b.biome) && competes(
					a,
					b
				)
			) warnings += "$a (raw parameters) and $b claim the same climate area; " +
					"which one generates there depends on the order biomes are loaded in"
		}

		val placed = mutableListOf<Claim>()
		val shared = claims.filter { it.rule.shared }
			.sortedWith(compareByDescending<Claim> { it.rule.priority }.thenBy { it.biome }.thenBy { it.index })
		for (level in shared.groupBy { it.rule.priority }.values) {
			val scale = level.associateWith { claim ->
				val rivals = level.filter { it !== claim && competes(it, claim) }
				val taken = placed.filter { competes(it, claim) }.sumOf { (it.end - it.start).toDouble() }.toFloat()
				val free = (1F - taken).coerceAtLeast(0F)
				val total = claim.rule.rarity + rivals.sumOf { it.rule.rarity.toDouble() }.toFloat()
				val factor = if (total > free + EPSILON) free / total else 1F
				if (factor < 1F && rivals.isNotEmpty()) warnings += "$claim competes with ${rivals.joinToString()} at priority " +
						"${claim.rule.priority}; it gets ${percent(factor)} of the share it asked for"
				factor
			}
			for (claim in level) {
				val want = claim.rule.rarity * scale.getValue(claim)
				val rivals = placed.filter { competes(it, claim) }
				val gaps = gaps(rivals.map { it.start to it.end })
				val fit = gaps.firstOrNull { it.second - it.first >= want - EPSILON }
				val best = fit ?: gaps.maxByOrNull { it.second - it.first }
				if (best == null || best.second - best.first <= EPSILON) {
					warnings += "$claim is completely taken by ${rivals.joinToString()}, it never generates there"
					claim.start = 0F
					claim.end = 0F
				} else {
					claim.start = best.first
					claim.end = if (fit != null) best.first + want else best.second
					if (fit == null) warnings += "$claim only got ${percent((claim.end - claim.start) / want)} of its share, ${rivals.joinToString()} took the rest"
				}
				placed += claim
			}
		}
	}

	private fun gaps(busy: List<Pair<Float, Float>>): List<Pair<Float, Float>> {
		val gaps = mutableListOf<Pair<Float, Float>>()
		var at = 0F
		for ((start, end) in busy.sortedBy { it.first }) {
			if (start > at + EPSILON) gaps += at to start
			at = maxOf(at, end)
		}
		if (at < 1F - EPSILON) gaps += at to 1F
		return gaps
	}

	private fun split(claim: Claim): List<Climate.ParameterPoint> {
		if (claim.start <= EPSILON && claim.end >= 1F - EPSILON) return claim.boxes
		val one = Climate.quantizeCoord(1F)
		return claim.boxes.flatMap { box ->
			PlacementVocabulary.SPLIT_BANDS.mapNotNull { band ->
				val lo = maxOf(box.temperature().min(), band.min())
				val hi = minOf(box.temperature().max(), band.max())
				if (hi <= lo) return@mapNotNull null
				val from = lo.coerceIn(-one, one)
				val to = hi.coerceIn(-one, one)
				val a = if (claim.start <= EPSILON) lo else from + ((to - from) * claim.start.toDouble()).roundToLong()
				val b = if (claim.end >= 1F - EPSILON) hi else from + ((to - from) * claim.end.toDouble()).roundToLong()
				if (b <= a) null else ClimateBoxes.with(box, ClimateBoxes.TEMPERATURE, Climate.Parameter(a, b))
			}
		}
	}

	private fun percent(value: Float) = "${(value * 100).roundToLong()}%"
}
