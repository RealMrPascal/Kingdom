/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common

import com.cobblemon.mod.common.api.pangaea.biome.BiomePlacement
import com.cobblemon.mod.common.world.pangaea.placement.ClimatePlacement
import com.cobblemon.mod.common.api.pangaea.PangaeaRegistries
import com.cobblemon.mod.common.api.pangaea.modifier.WorldgenModifier
import com.cobblemon.mod.common.util.cobblemonResource
import com.cobblemon.mod.common.world.pangaea.modifier.FluidModifier
import com.cobblemon.mod.common.world.pangaea.modifier.TerrainModifier
import com.cobblemon.mod.common.world.pangaea.modifier.component.*
import com.cobblemon.mod.common.world.pangaea.modifier.terrain.*
import com.mojang.serialization.MapCodec
import net.minecraft.resources.ResourceLocation

/**
 * Registers Cobblemon's built-in Pangaea types into [PangaeaRegistries]. It runs the first time a Pangaea registry is used.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
object CobblemonWorldgenModifiers {
	@JvmStatic
	fun <T : WorldgenModifier> register(id: ResourceLocation, codec: MapCodec<T>): MapCodec<T> =
		PangaeaRegistries.MODIFIERS.register(id, codec)

	val TERRAIN = register(cobblemonResource("terrain"), TerrainModifier.CODEC)
	val FLUID = register(cobblemonResource("fluid"), FluidModifier.CODEC)

	init {
		with(PangaeaRegistries.TERRAIN_OPERATIONS) {
			register(cobblemonResource("raise"), TargetOperation.RAISE)
			register(cobblemonResource("lower"), TargetOperation.LOWER)
			register(cobblemonResource("set"), TargetOperation.SET)
			register(cobblemonResource("flatten"), TargetOperation.FLATTEN)
			register(cobblemonResource("clamp"), ClampOperation.CODEC)
			register(cobblemonResource("terrace"), TerraceOperation.CODEC)
			register(cobblemonResource("roughness"), RoughnessOperation.CODEC)
			register(cobblemonResource("sequence"), SequenceOperation.CODEC)
		}
		with(PangaeaRegistries.MASKS) {
			register(cobblemonResource("circle"), CircleMask.CODEC)
			register(cobblemonResource("ellipse"), EllipseMask.CODEC)
			register(cobblemonResource("rectangle"), RectangleMask.CODEC)
			register(cobblemonResource("noise"), NoiseMask.CODEC)
			register(cobblemonResource("density_function"), DensityFunctionMask.CODEC)
			register(cobblemonResource("scatter"), ScatterMask.CODEC)
		}
		with(PangaeaRegistries.FALLOFFS) {
			register(cobblemonResource("linear"), SimpleFalloff.LINEAR.codec())
			register(cobblemonResource("smoothstep"), SimpleFalloff.SMOOTHSTEP.codec())
			register(cobblemonResource("smootherstep"), SimpleFalloff.SMOOTHERSTEP.codec())
			register(cobblemonResource("ease_in"), SimpleFalloff.EASE_IN.codec())
			register(cobblemonResource("ease_out"), SimpleFalloff.EASE_OUT.codec())
			register(cobblemonResource("exponential"), ExponentialFalloff.CODEC)
			register(cobblemonResource("curve"), CurveFalloff.CODEC)
		}
		with(PangaeaRegistries.PLACEMENT_RULES) {
			register(cobblemonResource("climate"), ClimatePlacement.MAP_CODEC)
			register(cobblemonResource("raw"), BiomePlacement.MAP_CODEC)
		}
		with(PangaeaRegistries.BLEND_MODES) {
			register(cobblemonResource("add"), SimpleBlendMode.ADD.codec())
			register(cobblemonResource("multiply"), SimpleBlendMode.MULTIPLY.codec())
			register(cobblemonResource("min"), SimpleBlendMode.MIN.codec())
			register(cobblemonResource("max"), SimpleBlendMode.MAX.codec())
			register(cobblemonResource("lerp"), SimpleBlendMode.LERP.codec())
		}
	}

	@JvmStatic
	fun bootstrap() = Unit
}
