/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonBiomePresets
import com.cobblemon.mod.common.CobblemonBiomes
import com.cobblemon.mod.common.api.data.DataRegistry
import com.cobblemon.mod.common.api.pangaea.biome.CobblemonBiome
import com.cobblemon.mod.common.api.pangaea.modifier.BiomeModifiers
import com.cobblemon.mod.common.api.reactive.SimpleObservable
import com.cobblemon.mod.common.util.cobblemonResource
import com.cobblemon.mod.common.world.pangaea.preset.BiomeJsonResolver
import com.google.gson.JsonElement
import com.google.gson.JsonParser
import com.mojang.serialization.Codec
import com.mojang.serialization.JsonOps
import net.minecraft.core.RegistryAccess
import net.minecraft.core.WritableRegistry
import net.minecraft.resources.RegistryOps
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.packs.PackType
import net.minecraft.server.packs.resources.ResourceManager
import net.minecraft.world.level.biome.Biome

object Pangaea : DataRegistry {
	override val id = cobblemonResource("biomes")
	override val type = PackType.SERVER_DATA
	override val observable = SimpleObservable<Pangaea>()

	const val BIOMES = "pangaea/biome"
	const val WORLDGEN_MODIFIERS = "pangaea/worldgen_modifier"

	@JvmStatic
	fun onBiomesLoaded(
		manager: ResourceManager,
		lookup: RegistryOps.RegistryInfoLookup,
		registry: WritableRegistry<Biome>
	) {
		CobblemonBiomes.register(registry, loadBiomes(manager, RegistryOps.create(JsonOps.INSTANCE, lookup)))
		observable.emit(this)
	}


	override fun reload(manager: ResourceManager) {
		if (Cobblemon.registryAccess == RegistryAccess.EMPTY) return
		CobblemonBiomes.biomes = loadBiomes(manager, RegistryOps.create(JsonOps.INSTANCE, Cobblemon.registryAccess))
		observable.emit(this)
	}

	override fun sync(player: ServerPlayer) = Unit

	@JvmStatic
	fun onWorldgenLoaded(manager: ResourceManager, lookup: RegistryOps.RegistryInfoLookup) {
		CobblemonBiomes.biomes.forEach { (id, biome) -> biome.terrain.forEach { it.apply(id, id, lookup) } }
		val resolver = BiomeJsonResolver(manager)
		load(manager, RegistryOps.create(JsonOps.INSTANCE, lookup), WORLDGEN_MODIFIERS, BiomeModifiers.CODEC) { json ->
			json.asJsonObject.apply {
				get("modifiers")?.let {
					add(
						"modifiers",
						resolver.expand(CobblemonBiomePresets.TERRAIN, it)
					)
				}
			}
		}
			.forEach { (id, file) -> file.modifiers.forEach { it.apply(id, file.biome, lookup) } }
	}

	private fun loadBiomes(
		manager: ResourceManager,
		ops: RegistryOps<JsonElement>
	): Map<ResourceLocation, CobblemonBiome> {
		val resolver = BiomeJsonResolver(manager)
		return load(manager, ops, BIOMES, CobblemonBiome.CODEC, resolver::resolve)
	}

	private fun <T> load(
		manager: ResourceManager,
		ops: RegistryOps<JsonElement>,
		path: String,
		codec: Codec<T>,
		transform: (JsonElement) -> JsonElement = { it }
	): Map<ResourceLocation, T> {
		val result = sortedMapOf<ResourceLocation, T>()
		for ((file, resource) in manager.listResources(path) { it.path.endsWith(".json") }) {
			val id = ResourceLocation.fromNamespaceAndPath(
				file.namespace,
				file.path.removePrefix("$path/").removeSuffix(".json")
			)
			try {
				val parsed = resource.openAsReader().use { codec.parse(ops, transform(JsonParser.parseReader(it))) }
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
