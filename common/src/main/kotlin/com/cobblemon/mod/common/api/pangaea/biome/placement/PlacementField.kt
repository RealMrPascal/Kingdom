/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.biome.placement

import com.mojang.datafixers.util.Either
import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import net.minecraft.world.level.biome.Climate

/**
 * The value of one field of a placement rule, as written in JSON: either words of the [PlacementVocabulary]
 * (`"cold"`, `["coast", "near_inland"]`, `"cold..warm"`), combined with "or", or a raw climate range (`0.3` or
 * `[0.1, 0.4]`) on the field's axis. It keeps the form it was written in, so it encodes back the same way.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
sealed interface PlacementField {
	fun boxes(field: String?, axis: Int?): List<Climate.ParameterPoint>

	data class Terms(val names: List<String>) : PlacementField {
		override fun boxes(field: String?, axis: Int?) =
			names.flatMap { PlacementVocabulary.resolve(field!!, it).getOrThrow() }
	}

	data class Range(val range: Climate.Parameter) : PlacementField {
		override fun boxes(field: String?, axis: Int?) = listOf(ClimateBoxes.axis(axis!!, range))
	}

	companion object {
		/**
		 * The codec of a field that accepts words of the vocabulary [field] (if not `null`) and raw ranges on [axis]
		 * (if not `null`).
		 */
		fun codec(field: String?, axis: Int?): Codec<PlacementField> {
			val range: Codec<PlacementField> = Climate.Parameter.CODEC.xmap(::Range) { (it as Range).range }
			if (field == null) return range
			val terms: Codec<PlacementField> = Codec.either(Codec.STRING, Codec.STRING.listOf())
				.xmap(
					{ either -> either.map({ listOf(it) }, { it }) },
					{ if (it.size == 1) Either.left(it.first()) else Either.right(it) }
				)
				.flatXmap({ names ->
					names.firstNotNullOfOrNull { PlacementVocabulary.resolve(field, it).error().orElse(null) }
						?.let { problem -> DataResult.error { problem.message() } }
						?: DataResult.success(Terms(names))
				}, { DataResult.success((it as Terms).names) })
			if (axis == null) return terms
			return Codec.either(terms, range).xmap(
				{ either -> either.map({ it }, { it }) },
				{ if (it is Terms) Either.left(it) else Either.right(it) }
			)
		}
	}
}
