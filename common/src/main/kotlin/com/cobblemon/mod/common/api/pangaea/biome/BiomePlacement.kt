/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.biome

import com.cobblemon.mod.common.api.pangaea.biome.placement.HeightRange
import com.cobblemon.mod.common.api.pangaea.biome.placement.PlacementContext
import com.cobblemon.mod.common.api.pangaea.biome.placement.PlacementRule
import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.biome.Climate

/**
 * One climate box of a Pangaea biome: the multi-noise [preset] (dimension) it is added to and the climate
 * range it claims there. Omitted axes cover the whole range, except depth, which defaults to the surface. It is
 * both the `raw` placement rule (every `parameters` box) and the compiled result of every other rule, which is
 * what the biome source finally receives.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class BiomePlacement(
	override val preset: ResourceLocation,
	val point: Climate.ParameterPoint,
	override val y: HeightRange = HeightRange.ANY
) : PlacementRule {
	override val shared get() = false

	override fun codec() = MAP_CODEC

	override fun compile(context: PlacementContext) = listOf(point)

	companion object {
		@JvmField
		val OVERWORLD: ResourceLocation = ResourceLocation.withDefaultNamespace("overworld")
		private val ANY = Climate.Parameter.span(-2F, 2F)
		private val SURFACE = Climate.Parameter.point(0F)

		private fun parameter(
			name: String,
			default: Climate.Parameter,
			get: (Climate.ParameterPoint) -> Climate.Parameter
		) =
			Climate.Parameter.CODEC.optionalFieldOf(name, default).forGetter<BiomePlacement> { get(it.point) }

		@JvmField
		val MAP_CODEC: MapCodec<BiomePlacement> = RecordCodecBuilder.mapCodec { instance ->
			instance.group(
				ResourceLocation.CODEC.optionalFieldOf("preset", OVERWORLD).forGetter { it.preset },
				parameter("temperature", ANY) { it.temperature() },
				parameter("humidity", ANY) { it.humidity() },
				parameter("continentalness", ANY) { it.continentalness() },
				parameter("erosion", ANY) { it.erosion() },
				parameter("depth", SURFACE) { it.depth() },
				parameter("weirdness", ANY) { it.weirdness() },
				Codec.floatRange(0F, 1F).optionalFieldOf("offset", 0F)
					.forGetter { Climate.unquantizeCoord(it.point.offset()) },
				HeightRange.CODEC.optionalFieldOf("y", HeightRange.ANY).forGetter { it.y }
			).apply(instance) { preset, temperature, humidity, continentalness, erosion, depth, weirdness, offset, y ->
				BiomePlacement(
					preset,
					Climate.ParameterPoint(
						temperature,
						humidity,
						continentalness,
						erosion,
						depth,
						weirdness,
						Climate.quantizeCoord(offset)
					),
					y
				)
			}
		}

		@JvmField
		val CODEC: Codec<BiomePlacement> = MAP_CODEC.codec()
	}
}
