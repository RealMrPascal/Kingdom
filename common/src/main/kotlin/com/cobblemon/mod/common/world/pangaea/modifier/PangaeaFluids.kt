/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.modifier

import com.google.common.collect.MapMaker
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.levelgen.Aquifer
import net.minecraft.world.level.levelgen.DensityFunction
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings
import net.minecraft.world.level.levelgen.RandomState

/**
 * Holds the fluid layers of every noise settings object and wraps the aquifer's fluid picker of each chunk, so
 * air below a layer's level becomes that layer's fluid wherever the layer's weight is at least [FILL_THRESHOLD].
 * Weights are seeded once per world and evaluated once per column.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
object PangaeaFluids {
	private const val FILL_THRESHOLD = 0.5

	/**
	 * @param weight The unseeded weight of the fluid's modifier area, `0..1`.
	 */
	class Layer(val weight: DensityFunction, val level: Int, val state: BlockState)

	private val layers: MutableMap<NoiseGeneratorSettings, List<Layer>> = MapMaker().weakKeys().makeMap()
	private val seeded: MutableMap<RandomState, List<Pair<Layer, DensityFunction>>> =
		MapMaker().weakKeys().makeMap()

	fun add(settings: NoiseGeneratorSettings, layer: Layer) {
		layers.merge(settings, listOf(layer)) { a, b -> a + b }
	}

	@JvmStatic
	fun wrap(picker: Aquifer.FluidPicker, settings: NoiseGeneratorSettings, random: RandomState): Aquifer.FluidPicker {
		val base = layers[settings] ?: return picker
		val fluids = seeded.computeIfAbsent(random) { base.map { it to it.weight.mapAll(seeder(random)) } }
		var lastX = Int.MIN_VALUE
		var lastZ = Int.MIN_VALUE
		var filled: List<Layer> = emptyList()
		return Aquifer.FluidPicker { x, y, z ->
			val original = picker.computeFluid(x, y, z)
			if (!original.at(y).isAir) return@FluidPicker original
			if (x != lastX || z != lastZ) {
				lastX = x
				lastZ = z
				filled = fluids.filter { (layer, weight) ->
					weight.compute(DensityFunction.SinglePointContext(x, layer.level - 1, z)) >= FILL_THRESHOLD
				}.map { it.first }
			}
			filled.firstOrNull { y < it.level }?.let { Aquifer.FluidStatus(it.level, it.state) } ?: original
		}
	}

	private fun seeder(random: RandomState) = object : DensityFunction.Visitor {
		override fun apply(function: DensityFunction) = function
		override fun visitNoise(noise: DensityFunction.NoiseHolder) = DensityFunction.NoiseHolder(
			noise.noiseData(),
			random.getOrCreateNoise(noise.noiseData().unwrapKey().orElseThrow())
		)
	}
}
