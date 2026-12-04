/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.biome.placement

import com.cobblemon.mod.common.api.pangaea.PangaeaRegistries
import com.cobblemon.mod.common.api.pangaea.registry.PangaeaType
import com.cobblemon.mod.common.world.pangaea.placement.ClimatePlacement
import com.mojang.datafixers.util.Pair
import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.DynamicOps
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.biome.Climate

/**
 * One entry of a biome's `placement` (or `parameters`) list: a description of an area of one multi-noise [preset]
 * that compiles into vanilla climate boxes. New ways to describe an area are added by registering a type in
 * [PangaeaRegistries.PLACEMENT_RULES]; an entry without a `type` is a `climate` rule. The [priority] and [rarity]
 * are read by the placement resolver, which shares the boxes of competing biomes after every rule is compiled;
 * rules that are not [shared] keep their boxes exactly as compiled. [y] limits the block heights the boxes apply at.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
interface PlacementRule : PangaeaType<PlacementRule> {
	val preset: ResourceLocation
	val priority: Int get() = 0
	val rarity: Float get() = 1F
	val shared: Boolean get() = true
	val y: HeightRange get() = HeightRange.ANY

	fun compile(context: PlacementContext): List<Climate.ParameterPoint>

	companion object {
		@JvmField
		val CODEC: Codec<PlacementRule> = object : Codec<PlacementRule> {
			override fun <T> decode(ops: DynamicOps<T>, input: T): DataResult<Pair<PlacementRule, T>> {
				val typed = ops.getMap(input).result().map { it.get("type") != null }.orElse(true)
				return if (typed) PangaeaRegistries.PLACEMENT_RULES.codec.decode(ops, input)
				else ClimatePlacement.CODEC.decode(ops, input).map { it.mapFirst { rule -> rule } }
			}

			override fun <T> encode(input: PlacementRule, ops: DynamicOps<T>, prefix: T): DataResult<T> =
				PangaeaRegistries.PLACEMENT_RULES.codec.encode(input, ops, prefix)

			override fun toString() = "PlacementRule"
		}
	}
}

