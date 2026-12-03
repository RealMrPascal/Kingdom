/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonBiomes
import com.cobblemon.mod.common.api.data.DataRegistry
import com.cobblemon.mod.common.api.pangaea.biome.CobblemonBiome
import com.cobblemon.mod.common.api.pangaea.modifier.WorldgenModifier
import com.cobblemon.mod.common.api.reactive.SimpleObservable
import com.cobblemon.mod.common.util.cobblemonResource
import com.google.gson.JsonElement
import com.google.gson.JsonParser
import com.mojang.datafixers.util.Pair
import com.mojang.serialization.Codec
import com.mojang.serialization.JsonOps
import net.minecraft.core.RegistryAccess
import net.minecraft.core.WritableRegistry
import net.minecraft.core.registries.Registries
import net.minecraft.resources.RegistryOps
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.packs.PackType
import net.minecraft.server.packs.resources.ResourceManager
import net.minecraft.world.level.biome.Biome
import net.minecraft.world.level.biome.Climate

object Pangaea : DataRegistry {
	override val id = cobblemonResource("biomes")
	override val type = PackType.SERVER_DATA
	override val observable = SimpleObservable<Pangaea>()

	const val BIOMES = "biomes"
	const val WORLDGEN_MODIFIERS = "worldgen_modifiers"

	@JvmStatic
	@Volatile
	var biomes: Map<ResourceLocation, CobblemonBiome> = emptyMap()
		internal set

	@JvmStatic
	fun onBiomesLoaded(
		manager: ResourceManager,
		lookup: RegistryOps.RegistryInfoLookup,
		registry: WritableRegistry<Biome>
	) {
		biomes = load(manager, RegistryOps.create(JsonOps.INSTANCE, lookup), BIOMES, CobblemonBiome.CODEC)
		CobblemonBiomes.register(registry, biomes)
		observable.emit(this)
	}


	override fun reload(manager: ResourceManager) {
		if (Cobblemon.registryAccess == RegistryAccess.EMPTY) return
		biomes =
			load(manager, RegistryOps.create(JsonOps.INSTANCE, Cobblemon.registryAccess), BIOMES, CobblemonBiome.CODEC)
		observable.emit(this)
	}

	override fun sync(player: ServerPlayer) = Unit

	@JvmStatic
	fun onWorldgenLoaded(manager: ResourceManager, lookup: RegistryOps.RegistryInfoLookup) {
		val modifiers =
			load(manager, RegistryOps.create(JsonOps.INSTANCE, lookup), WORLDGEN_MODIFIERS, WorldgenModifier.CODEC)
		val settings = lookup.lookup(Registries.NOISE_SETTINGS).orElse(null)?.getter() ?: return
		val noises = lookup.lookup(Registries.NOISE).orElse(null)?.getter() ?: return
		modifiers.forEach { (id, modifier) -> modifier.apply(id, settings, noises) }
	}

	@JvmStatic
	fun placements(preset: ResourceLocation): List<Pair<Climate.ParameterPoint, ResourceLocation>> =
		biomes.flatMap { (id, biome) -> biome.placements.filter { it.preset == preset }.map { Pair.of(it.point, id) } }

	private fun <T> load(
		manager: ResourceManager,
		ops: RegistryOps<JsonElement>,
		path: String,
		codec: Codec<T>
	): Map<ResourceLocation, T> {
		val result = sortedMapOf<ResourceLocation, T>()
		for ((file, resource) in manager.listResources(path) { it.path.endsWith(".json") }) {
			val id = ResourceLocation.fromNamespaceAndPath(
				file.namespace,
				file.path.removePrefix("$path/").removeSuffix(".json")
			)
			try {
				val parsed = resource.openAsReader().use { codec.parse(ops, JsonParser.parseReader(it)) }
				parsed.result().ifPresentOrElse({ result[id] = it }) {
					Cobblemon.LOGGER.error(
						"[{}] Invalid {}: {}",
						path,
						id,
						parsed.error().map { it.message() }.orElse("unknown error")
					)
				}
			} catch (e: Exception) {
				Cobblemon.LOGGER.error("[{}] Failed to read {}", path, id, e)
			}
		}
		Cobblemon.LOGGER.info("[{}] Loaded {}: {}", path, result.size, result.keys)
		return result
	}
}
