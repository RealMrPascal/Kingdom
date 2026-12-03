/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common

import com.cobblemon.mod.common.api.pangaea.modifier.WorldgenModifier
import com.cobblemon.mod.common.util.cobblemonResource
import com.cobblemon.mod.common.world.pangaea.modifier.FluidModifier
import com.cobblemon.mod.common.world.pangaea.modifier.TerrainModifier
import com.google.common.collect.HashBiMap
import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.MapCodec
import net.minecraft.resources.ResourceLocation

object CobblemonWorldgenModifiers {
	private val TYPES = HashBiMap.create<ResourceLocation, MapCodec<out WorldgenModifier>>()

	@JvmStatic
	fun <T : WorldgenModifier> register(id: ResourceLocation, codec: MapCodec<T>): MapCodec<T> {
		TYPES.putIfAbsent(id, codec)
		return codec
	}

	private val TYPE_CODEC: Codec<MapCodec<out WorldgenModifier>> = ResourceLocation.CODEC.flatXmap(
		{ id ->
			TYPES[id]?.let { DataResult.success(it) }
				?: DataResult.error { "Unknown worldgen modifier type $id, known: ${TYPES.keys}" }
		},
		{ codec ->
			TYPES.inverse()[codec]?.let { DataResult.success(it) }
				?: DataResult.error { "Unregistered worldgen modifier type" }
		}
	)

	@JvmField
	val MAP_CODEC: MapCodec<WorldgenModifier> = TYPE_CODEC.dispatchMap(WorldgenModifier::codec) { it }

	val TERRAIN = register(cobblemonResource("terrain"), TerrainModifier.CODEC)
	val FLUID = register(cobblemonResource("fluid"), FluidModifier.CODEC)
}
