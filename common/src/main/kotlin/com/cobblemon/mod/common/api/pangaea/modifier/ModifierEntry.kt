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
import com.cobblemon.mod.common.CobblemonWorldgenModifiers
import com.cobblemon.mod.common.api.pangaea.Pangaea
import com.cobblemon.mod.common.api.pangaea.biome.BiomePlacement
import com.cobblemon.mod.common.world.pangaea.density.ClimateMask
import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.registries.Registries
import net.minecraft.resources.RegistryOps
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation

data class ModifierEntry(val modifier: WorldgenModifier, val noiseSettings: ResourceLocation, val blend: Float) {
	fun apply(source: ResourceLocation, biome: ResourceLocation, lookup: RegistryOps.RegistryInfoLookup) {
		val key = ResourceKey.create(Registries.NOISE_SETTINGS, noiseSettings)
		val settings = lookup.lookup(Registries.NOISE_SETTINGS).flatMap { it.getter().get(key) }.orElse(null)?.value()
			?: return Cobblemon.LOGGER.warn(
				"[{}] {}: unknown noise_settings {}",
				Pangaea.WORLDGEN_MODIFIERS,
				source,
				noiseSettings
			)
		val boxes = CobblemonBiomes.biomes[biome]?.placements?.map { it.point }.orEmpty()
		if (boxes.isEmpty()) return Cobblemon.LOGGER.warn(
			"[{}] {}: {} is not a Pangaea biome with parameters",
			Pangaea.WORLDGEN_MODIFIERS,
			source,
			biome
		)
		modifier.apply(ModifierContext(source, biome, ClimateMask(boxes, blend), settings, lookup))
	}

	companion object {
		@JvmField
		val CODEC: Codec<ModifierEntry> = RecordCodecBuilder.create { instance ->
			instance.group(
				CobblemonWorldgenModifiers.MAP_CODEC.forGetter { it.modifier },
				ResourceLocation.CODEC.optionalFieldOf("noise_settings", BiomePlacement.OVERWORLD)
					.forGetter { it.noiseSettings },
				Codec.floatRange(0F, 2F).optionalFieldOf("blend", 0.05F).forGetter { it.blend }
			).apply(instance, ::ModifierEntry)
		}
	}
}
