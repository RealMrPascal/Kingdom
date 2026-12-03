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
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.world.level.biome.Biome

data class CobblemonBiome(val biome: Biome, val placements: List<BiomePlacement>, val terrain: List<ModifierEntry>) {
	companion object {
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
