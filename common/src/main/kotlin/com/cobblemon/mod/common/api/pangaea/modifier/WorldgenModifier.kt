/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.modifier

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.pangaea.Pangaea
import com.cobblemon.mod.common.api.pangaea.biome.BiomePlacement
import com.cobblemon.mod.common.mixin.pangaea.NoiseGeneratorSettingsAccessor
import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.HolderGetter
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.StringRepresentable
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.levelgen.DensityFunction
import net.minecraft.world.level.levelgen.DensityFunctions
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings
import net.minecraft.world.level.levelgen.NoiseRouter
import net.minecraft.world.level.levelgen.Noises
import net.minecraft.world.level.levelgen.synth.NormalNoise
import java.util.Optional

/**
 * A file in `data/<ns>/worldgen_modifiers/`: reshapes the terrain inside one Cobblemon biome and/or fills it with a fluid.
 *
 * ```json
 * {
 *   "biome": "cobblemon:example_island",
 *   "blend": 0.05,
 *   "terrain": { "mode": "raise", "height": 80, "roughness": 4 },
 *   "fluid": { "block": "minecraft:water", "level": 70 }
 * }
 * ```
 */
data class WorldgenModifier(
	val biome: ResourceLocation,
	val noiseSettings: ResourceLocation,
	val blend: Float,
	val terrain: Optional<Terrain>,
	val fluid: Optional<Fluid>
) {
	data class Terrain(val mode: Mode, val height: Int, val roughness: Float)

	data class Fluid(val block: Block, val level: Int)

	enum class Mode(private val serialized: String, val apply: (terrain: Double, target: Double) -> Double) : StringRepresentable {
		RAISE("raise", ::maxOf),
		LOWER("lower", ::minOf),
		SET("set", { _, target -> target });

		override fun getSerializedName() = serialized
	}

	fun apply(id: ResourceLocation, settingsGetter: HolderGetter<NoiseGeneratorSettings>, noises: HolderGetter<NormalNoise.NoiseParameters>) {
		val settings = settingsGetter.get(ResourceKey.create(Registries.NOISE_SETTINGS, noiseSettings)).orElse(null)?.value()
			?: return Cobblemon.LOGGER.warn("[worldgen_modifiers] {}: unknown noise_settings {}", id, noiseSettings)
		val boxes = Pangaea.biomes[biome]?.placements?.map { it.point }.orEmpty()
		if (boxes.isEmpty()) return Cobblemon.LOGGER.warn("[worldgen_modifiers] {}: {} is not a Cobblemon biome with parameters", id, biome)
		val mask = ClimateMask(boxes, blend)

		@Suppress("CAST_NEVER_SUCCEEDS")
		if (terrain.isPresent) (settings as NoiseGeneratorSettingsAccessor).setNoiseRouter(reshape(settings.noiseRouter(), mask, noises))
		fluid.ifPresent { PangaeaFluids.add(settings, PangaeaFluids.Layer(mask, it.level, it.block.defaultBlockState())) }
	}

	fun reshape(router: NoiseRouter, mask: ClimateMask, noises: HolderGetter<NormalNoise.NoiseParameters>): NoiseRouter {
		val terrain = terrain.orElse(null) ?: return router
		val weight = DensityFunctions.interpolated(BiomeWeightFunction.of(mask, router))
		val roughness = DensityFunctions.noise(noises.getOrThrow(Noises.SURFACE), 2.0, 0.0)
		fun reshape(base: DensityFunction) = TerrainFunction(base, weight, roughness, terrain)
		return NoiseRouter(
			router.barrierNoise(), router.fluidLevelFloodednessNoise(), router.fluidLevelSpreadNoise(), router.lavaNoise(),
			router.temperature(), router.vegetation(), router.continents(), router.erosion(), router.depth(), router.ridges(),
			reshape(router.initialDensityWithoutJaggedness()), reshape(router.finalDensity()),
			router.veinToggle(), router.veinRidged(), router.veinGap()
		)
	}

	companion object {
		private val TERRAIN: Codec<Terrain> = RecordCodecBuilder.create { instance ->
			instance.group(
				StringRepresentable.fromEnum(Mode::values).fieldOf("mode").forGetter { it.mode },
				Codec.INT.fieldOf("height").forGetter { it.height },
				Codec.FLOAT.optionalFieldOf("roughness", 0F).forGetter { it.roughness }
			).apply(instance, ::Terrain)
		}

		private val FLUID: Codec<Fluid> = RecordCodecBuilder.create { instance ->
			instance.group(
				BuiltInRegistries.BLOCK.byNameCodec().optionalFieldOf("block", Blocks.WATER).forGetter { it.block },
				Codec.INT.fieldOf("level").forGetter { it.level }
			).apply(instance, ::Fluid)
		}

		@JvmField
		val CODEC: Codec<WorldgenModifier> = RecordCodecBuilder.create { instance ->
			instance.group(
				ResourceLocation.CODEC.fieldOf("biome").forGetter { it.biome },
				ResourceLocation.CODEC.optionalFieldOf("noise_settings", BiomePlacement.OVERWORLD).forGetter { it.noiseSettings },
				Codec.floatRange(0F, 2F).optionalFieldOf("blend", 0.05F).forGetter { it.blend },
				TERRAIN.optionalFieldOf("terrain").forGetter { it.terrain },
				FLUID.optionalFieldOf("fluid").forGetter { it.fluid }
			).apply(instance, ::WorldgenModifier)
		}
	}
}
