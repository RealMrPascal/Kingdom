/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.biome

import com.cobblemon.mod.common.api.pangaea.modifier.ModifierEntry
import com.mojang.serialization.Codec
import com.mojang.serialization.JsonOps
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.world.level.biome.Biome

/**
 * A biome loaded from a `pangaea/biome` file after its templates and presets are resolved: the vanilla [biome]
 * that gets registered, the climate [placements] that decide where it generates, and the [terrain] modifiers
 * applied inside it.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class CobblemonBiome(val biome: Biome, val placements: List<BiomePlacement>, val terrain: List<ModifierEntry>) {
	companion object {
		private val KNOWN_KEYS: Set<String> by lazy {
			val vanilla =
				(Biome.DIRECT_CODEC as? MapCodec.MapCodecCodec<*>)?.codec()?.keys(JsonOps.INSTANCE)?.map { it.asString }
					?.toList()
			vanilla.orEmpty().toSet() + setOf("parameters", "terrain")
		}

		/** The keys of a resolved biome that neither vanilla nor Pangaea reads, usually typos. Empty if unknown. */
		fun unknownKeys(keys: Set<String>): Set<String> = if (KNOWN_KEYS.size <= 2) emptySet() else keys - KNOWN_KEYS

		@JvmField
		val CODEC: Codec<CobblemonBiome> = RecordCodecBuilder.create { instance ->
			instance.group(
				MapCodec.assumeMapUnsafe(Biome.DIRECT_CODEC).forGetter { it.biome },
				Codec.withAlternative(BiomePlacement.CODEC.listOf(), BiomePlacement.CODEC) { listOf(it) }
					.optionalFieldOf("parameters", emptyList()).forGetter { it.placements },
				ModifierEntry.CODEC.listOf().optionalFieldOf("terrain", emptyList()).forGetter { it.terrain }
			).apply(instance, ::CobblemonBiome)
		}
	}
}
