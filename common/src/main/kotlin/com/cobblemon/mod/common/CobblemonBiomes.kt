/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common

import com.cobblemon.mod.common.api.pangaea.biome.BiomePlacement
import com.cobblemon.mod.common.api.pangaea.biome.CobblemonBiome
import com.cobblemon.mod.common.platform.PlatformRegistry
import com.mojang.datafixers.util.Pair
import net.minecraft.core.RegistrationInfo
import net.minecraft.core.Registry
import net.minecraft.core.WritableRegistry
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.biome.Biome

/**
 * The Pangaea biomes of the current world and their registration into the biome registry. Biome sources ask it
 * for the climate placements of their preset through [placements].
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
object CobblemonBiomes : PlatformRegistry<Registry<Biome>, ResourceKey<Registry<Biome>>, Biome>() {
	override var registry: Registry<Biome>? = null
	override val resourceKey: ResourceKey<Registry<Biome>> = Registries.BIOME

	@JvmStatic
	@Volatile
	var biomes: Map<ResourceLocation, CobblemonBiome> = emptyMap()
		internal set

	@JvmStatic
	fun placements(preset: ResourceLocation): List<Pair<BiomePlacement, ResourceLocation>> =
		biomes.flatMap { (id, biome) -> biome.placements.filter { it.preset == preset }.map { Pair.of(it, id) } }

	@JvmStatic
	fun register(registry: WritableRegistry<Biome>, data: Map<ResourceLocation, CobblemonBiome>) {
		this.registry = registry
		biomes = data
		queue.clear()
		data.forEach { (identifier, cobblemonBiome) ->
			val key = ResourceKey.create(Registries.BIOME, identifier)
			if (registry.containsKey(key)) {
				Cobblemon.LOGGER.error(
					"[BIOME] Skipping {}: a biome with that id is already registered.",
					identifier
				)
				return@forEach
			}
			create(identifier, cobblemonBiome.biome)
			registry.register(key, cobblemonBiome.biome, RegistrationInfo.BUILT_IN)
		}
	}
}
