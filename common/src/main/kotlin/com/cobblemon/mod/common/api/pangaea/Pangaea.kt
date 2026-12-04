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
import com.cobblemon.mod.common.world.pangaea.modifier.RegistryPatcher
import com.cobblemon.mod.common.world.pangaea.placement.PlacementResolver
import com.cobblemon.mod.common.world.pangaea.preset.BiomeJsonResolver
import com.google.gson.JsonElement
import com.google.gson.JsonParser
import com.mojang.serialization.Codec
import com.mojang.serialization.JsonOps
import net.minecraft.core.Registry
import net.minecraft.core.RegistryAccess
import net.minecraft.core.WritableRegistry
import net.minecraft.core.registries.Registries
import net.minecraft.resources.RegistryOps
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.packs.PackType
import net.minecraft.server.packs.resources.ResourceManager
import net.minecraft.world.level.biome.Biome

/**
 * The entry point of Pangaea, Cobblemon's data driven biome system. It loads the `pangaea/biome` files into
 * registered biomes while the biome registry loads, and applies their `terrain` and every `pangaea/modifier/worldgen`
 * file once the noise settings and density functions exist. While each data pack registry loads, the other
 * `pangaea/modifier/<kind>` files patch its entries' JSON before vanilla decodes them (see [RegistryPatcher]).
 * Errors are logged per file, so one broken file never stops the others from loading.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
object Pangaea : DataRegistry {
	override val id = cobblemonResource("biomes")
	override val type = PackType.SERVER_DATA
	override val observable = SimpleObservable<Pangaea>()

	const val BIOMES = "pangaea/biome"
	const val WORLDGEN_MODIFIERS = "${RegistryPatcher.ROOT}/worldgen"
	const val PLACEMENT = "pangaea/placement"
	private const val MODIFIERS = "modifiers"

	private var patcher: RegistryPatcher? = null

	@JvmStatic
	fun onRegistryLoading(manager: ResourceManager, registry: ResourceKey<out Registry<*>>) {
		patcher = try {
			RegistryPatcher.load(manager, registry)
		} catch (e: Exception) {
			Cobblemon.LOGGER.error(
				"[{}] Could not load the modifiers of {}",
				RegistryPatcher.ROOT,
				registry.location(),
				e
			)
			null
		}
	}

	@JvmStatic
	fun onRegistryLoaded() {
		patcher = null
	}

	@JvmStatic
	fun isModified(key: ResourceKey<*>) = patcher?.has(key.location()) == true

	@JvmStatic
	fun modify(key: ResourceKey<*>, json: JsonElement): JsonElement = patcher?.patch(key.location(), json) ?: json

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
		loadBiomes(manager, RegistryOps.create(JsonOps.INSTANCE, Cobblemon.registryAccess))
	}

	override fun sync(player: ServerPlayer) = Unit

	@JvmStatic
	fun onWorldgenLoaded(manager: ResourceManager, lookup: RegistryOps.RegistryInfoLookup) {
		CobblemonBiomes.biomes.forEach { (id, biome) ->
			biome.terrain.forEachIndexed { i, entry ->
				entry.apply(
					id,
					id,
					i,
					lookup
				)
			}
		}
		val resolver = BiomeJsonResolver(manager)
		load(
			manager,
			RegistryOps.create(JsonOps.INSTANCE, lookup),
			WORLDGEN_MODIFIERS,
			BiomeModifiers.CODEC
		) { _, json ->
			json.asJsonObject.apply {
				get(MODIFIERS)?.let { add(MODIFIERS, resolver.expand(CobblemonBiomePresets.TERRAIN, it)) }
			}
		}
			.forEach { (id, file) ->
				file.modifiers.forEachIndexed { i, entry ->
					entry.apply(
						id,
						file.biome,
						i,
						lookup
					)
				}
			}
	}


	private fun loadBiomes(
		manager: ResourceManager,
		ops: RegistryOps<JsonElement>
	): Map<ResourceLocation, CobblemonBiome> {
		val resolver = BiomeJsonResolver(manager)
		return load(manager, ops, BIOMES, CobblemonBiome.CODEC) { id, json ->
			resolver.resolve(json).let { modify(ResourceKey.create(Registries.BIOME, id), it).asJsonObject }
				.also { biome ->
					val unknown = CobblemonBiome.unknownKeys(biome.keySet())
					if (unknown.isNotEmpty()) Cobblemon.LOGGER.warn(
						"[{}] {}: ignoring unknown key(s) {}",
						BIOMES,
						id,
						unknown
					)
				}
		}.also(::place)
	}

	private fun place(biomes: Map<ResourceLocation, CobblemonBiome>) {
		val result = PlacementResolver.resolve(biomes.mapValues { it.value.rules })
		biomes.forEach { (id, biome) -> biome.placements = result.placements[id].orEmpty() }
		result.warnings.forEach { Cobblemon.LOGGER.warn("[{}] {}", PLACEMENT, it) }
		Cobblemon.LOGGER.info(
			"[{}] Climate boxes per biome: {}",
			PLACEMENT,
			result.placements.mapValues { it.value.size })
	}

	private fun <T> load(
		manager: ResourceManager,
		ops: RegistryOps<JsonElement>,
		path: String,
		codec: Codec<T>,
		transform: (ResourceLocation, JsonElement) -> JsonElement = { _, json -> json }
	): Map<ResourceLocation, T> {
		val result = sortedMapOf<ResourceLocation, T>()
		for ((file, resource) in manager.listResources(path) { it.path.endsWith(".json") }) {
			val id = ResourceLocation.fromNamespaceAndPath(
				file.namespace,
				file.path.removePrefix("$path/").removeSuffix(".json")
			)
			try {
				val parsed = resource.openAsReader().use { codec.parse(ops, transform(id, JsonParser.parseReader(it))) }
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
