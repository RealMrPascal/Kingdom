/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.biome

import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.biome.Biome
import net.minecraft.world.level.biome.Climate

data class CobblemonBiome(val biome: Biome, val placements: List<BiomePlacement>) {
	companion object {
		@JvmField
		val CODEC: Codec<CobblemonBiome> = RecordCodecBuilder.create { instance ->
			instance.group(
				MapCodec.assumeMapUnsafe(Biome.DIRECT_CODEC).forGetter { it.biome },
				Codec.withAlternative(BiomePlacement.CODEC.listOf(), BiomePlacement.CODEC) { listOf(it) }
					.optionalFieldOf("parameters", emptyList()).forGetter { it.placements }
			).apply(instance, ::CobblemonBiome)
		}
	}
}

data class BiomePlacement(val preset: ResourceLocation, val point: Climate.ParameterPoint) {
	companion object {
		@JvmField
		val OVERWORLD: ResourceLocation = ResourceLocation.withDefaultNamespace("overworld")
		private val ANY = Climate.Parameter.span(-2F, 2F)
		private val SURFACE = Climate.Parameter.point(0F)

		private fun parameter(name: String, default: Climate.Parameter, get: (Climate.ParameterPoint) -> Climate.Parameter) =
			Climate.Parameter.CODEC.optionalFieldOf(name, default).forGetter<BiomePlacement> { get(it.point) }

		@JvmField
		val CODEC: Codec<BiomePlacement> = RecordCodecBuilder.create { instance ->
			instance.group(
				ResourceLocation.CODEC.optionalFieldOf("preset", OVERWORLD).forGetter { it.preset },
				parameter("temperature", ANY) { it.temperature() },
				parameter("humidity", ANY) { it.humidity() },
				parameter("continentalness", ANY) { it.continentalness() },
				parameter("erosion", ANY) { it.erosion() },
				parameter("depth", SURFACE) { it.depth() },
				parameter("weirdness", ANY) { it.weirdness() },
				Codec.floatRange(0F, 1F).optionalFieldOf("offset", 0F).forGetter { Climate.unquantizeCoord(it.point.offset()) }
			).apply(instance) { preset, t, h, c, e, d, w, offset ->
				BiomePlacement(preset, Climate.ParameterPoint(t, h, c, e, d, w, Climate.quantizeCoord(offset)))
			}
		}
	}
}
