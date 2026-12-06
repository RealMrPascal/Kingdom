/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.modifier

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonBiomes
import com.cobblemon.mod.common.api.pangaea.Pangaea
import com.cobblemon.mod.common.api.pangaea.PangaeaRegistries
import com.cobblemon.mod.common.api.pangaea.biome.BiomePlacement
import com.cobblemon.mod.common.world.pangaea.density.ClimateMask
import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.registries.Registries
import net.minecraft.resources.RegistryOps
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation

/**
 * One entry of a biome's `terrain` list or a `pangaea/modifier/worldgen` file: a [WorldgenModifier] together with the
 * fields every modifier shares, namely which noise settings (dimension) it changes and how wide its fade at the
 * biome's climate edge is. It resolves the target biome's climate boxes and noise settings and hands them to the
 * modifier, logging instead of failing the world load when something is missing.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class ModifierEntry(val modifier: WorldgenModifier, val noiseSettings: ResourceLocation, val blend: Float) {
	/**
	 * @param source The file the entry came from, for log messages and the salt.
	 * @param biome The Pangaea biome whose climate area the modifier is limited to.
	 * @param index The position of the entry in its list, so identical entries still get different randomness.
	 */
	fun apply(source: ResourceLocation, biome: ResourceLocation, index: Int, lookup: RegistryOps.RegistryInfoLookup) {
		val key = ResourceKey.create(Registries.NOISE_SETTINGS, noiseSettings)
		val settings = lookup.lookup(Registries.NOISE_SETTINGS).flatMap { it.getter().get(key) }.orElse(null)?.value()
			?: return Cobblemon.LOGGER.warn(
				"[{}] {}: unknown noise_settings {}",
				Pangaea.WORLDGEN_MODIFIERS,
				source,
				noiseSettings
			)
		val boxes = CobblemonBiomes.biomes[biome]?.placements?.map { it.point }.orEmpty()
		if (boxes.isEmpty()) {
			return Cobblemon.LOGGER.warn(
				"[{}] {}: {} is not a Pangaea biome with parameters",
				Pangaea.WORLDGEN_MODIFIERS,
				source,
				biome
			)
		}
		val salt = "$source|$biome|$index".hashCode().toLong()
		try {
			modifier.apply(ModifierContext(source, biome, ClimateMask(boxes, blend), settings, lookup, salt))
		} catch (e: Exception) {
			Cobblemon.LOGGER.error(
				"[{}] {}: could not apply modifier #{} to {}",
				Pangaea.WORLDGEN_MODIFIERS,
				source,
				index,
				biome,
				e
			)
		}
	}

	companion object {
		const val DEFAULT_BLEND = 0.05F

		@JvmField
		val CODEC: Codec<ModifierEntry> = RecordCodecBuilder.create { instance ->
			instance.group(
				PangaeaRegistries.MODIFIERS.dispatch().forGetter { it.modifier },
				ResourceLocation.CODEC.optionalFieldOf("noise_settings", BiomePlacement.OVERWORLD)
					.forGetter { it.noiseSettings },
				Codec.floatRange(0F, 2F).optionalFieldOf("blend", DEFAULT_BLEND).forGetter { it.blend }
			).apply(instance, ::ModifierEntry)
		}
	}
}
