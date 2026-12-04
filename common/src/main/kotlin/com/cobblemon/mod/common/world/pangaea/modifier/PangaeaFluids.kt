/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.modifier

import com.google.common.collect.MapMaker
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.levelgen.Aquifer
import net.minecraft.world.level.levelgen.DensityFunction
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings
import net.minecraft.world.level.levelgen.RandomState
import java.util.function.LongFunction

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
	class Layer(val weight: DensityFunction, val level: Int, val state: BlockState) {
		val status = Aquifer.FluidStatus(level, state)
	}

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
		val columns = Long2ObjectOpenHashMap<List<Layer>>()
		return Aquifer.FluidPicker { x, y, z ->
			val original = picker.computeFluid(x, y, z)
			if (!original.at(y).isAir) return@FluidPicker original
			val filled = columns.computeIfAbsent(ChunkPos.asLong(x, z), LongFunction {
				fluids.mapNotNull { (layer, weight) ->
					layer.takeIf { weight.compute(DensityFunction.SinglePointContext(x, it.level - 1, z)) >= FILL_THRESHOLD }
				}
			})
			filled.firstOrNull { y < it.level }?.status ?: original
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
