/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.modifier

import com.cobblemon.mod.common.mixin.pangaea.NoiseGeneratorSettingsAccessor
import com.cobblemon.mod.common.world.pangaea.density.BiomeWeightFunction
import com.cobblemon.mod.common.world.pangaea.density.ClimateMask
import net.minecraft.core.HolderGetter
import net.minecraft.core.Registry
import net.minecraft.resources.RegistryOps
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.levelgen.DensityFunction
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings
import net.minecraft.world.level.levelgen.NoiseRouter

/**
 * Everything a [WorldgenModifier] needs while it is applied: which file and biome it came from, the biome's
 * [ClimateMask], the noise settings it rewrites and registry lookups for noises and density functions. The [salt]
 * is unique per modifier entry, so randomness of two modifiers never lines up, but stays the same between loads.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
class ModifierContext(
	val source: ResourceLocation,
	val biome: ResourceLocation,
	val mask: ClimateMask,
	val settings: NoiseGeneratorSettings,
	private val lookup: RegistryOps.RegistryInfoLookup,
	val salt: Long = 0L
) {
	fun <T> getter(key: ResourceKey<out Registry<out T>>): HolderGetter<T> = lookup.lookup(key).orElseThrow().getter()

	var router: NoiseRouter
		get() = settings.noiseRouter()
		@Suppress("CAST_NEVER_SUCCEEDS")
		set(value) = (settings as NoiseGeneratorSettingsAccessor).setNoiseRouter(value)

	fun climate(): DensityFunction = BiomeWeightFunction.of(mask, router)

	fun reshapeDensity(transform: (DensityFunction) -> DensityFunction) {
		val r = router
		router = NoiseRouter(
			r.barrierNoise(), r.fluidLevelFloodednessNoise(), r.fluidLevelSpreadNoise(), r.lavaNoise(),
			r.temperature(), r.vegetation(), r.continents(), r.erosion(), r.depth(), r.ridges(),
			transform(r.initialDensityWithoutJaggedness()), transform(r.finalDensity()),
			r.veinToggle(), r.veinRidged(), r.veinGap()
		)
	}
}
