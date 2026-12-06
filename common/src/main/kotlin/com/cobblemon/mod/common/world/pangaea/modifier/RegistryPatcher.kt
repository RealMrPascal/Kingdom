/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.modifier

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonBiomePresets
import com.cobblemon.mod.common.api.pangaea.preset.PresetSection
import com.cobblemon.mod.common.world.pangaea.preset.BiomeJsonResolver
import com.cobblemon.mod.common.world.pangaea.preset.PresetMergers
import com.google.gson.*
import net.minecraft.core.Registry
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.packs.resources.ResourceManager
import net.minecraft.tags.TagLoader
import java.util.*

/**
 * The changes that `pangaea/modifier/<kind>` files make to the entries of one data pack registry while it loads.
 * An entry's JSON is patched right before vanilla decodes it, so the game, other mods and clients see the change as
 * if the original file had it. Targets (ids, `#tags` and `*`) are resolved once per registry load into a map from
 * entry id to its patches, so an entry no modifier targets costs one map lookup.
 *
 * Biomes are changed through one folder per biome key (`feature`, `carver`, `creature`, ...), merged with the same
 * rules as presets. Every other registry is changed through the folder named after its path without `worldgen/`
 * (`structure`, `noise_settings`, `placed_feature`, `dimension_type`, ...), merged field by field.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
class RegistryPatcher private constructor(
	private val patches: Map<ResourceLocation, List<Patch>>,
	private val everywhere: List<Patch>
) {
	private class Patch(val order: Int, val source: ResourceLocation, val apply: (JsonObject) -> JsonObject)

	fun has(id: ResourceLocation) = everywhere.isNotEmpty() || id in patches

	fun patch(id: ResourceLocation, json: JsonElement): JsonElement {
		val list =
			patches[id].orEmpty().let { if (everywhere.isEmpty()) it else (it + everywhere).sortedBy(Patch::order) }
		if (list.isEmpty()) return json
		if (json !is JsonObject) {
			Cobblemon.LOGGER.error("[{}] {} is not a JSON object and can't be modified", ROOT, id)
			return json
		}
		return list.fold(json) { acc, patch ->
			try {
				patch.apply(acc)
			} catch (e: Exception) {
				Cobblemon.LOGGER.error("[{}] {}: could not modify {}: {}", ROOT, patch.source, id, e.message)
				acc
			}
		}
	}

	companion object {
		const val ROOT = "pangaea/modifier"
		const val BIOMES = "biomes"
		const val TARGETS = "targets"
		const val PATCH = "patch"
		private const val EVERYTHING = "*"

		val BIOME_SECTIONS: List<PresetSection> = with(CobblemonBiomePresets) {
			listOf(FEATURES, CARVERS, EFFECTS, COLORS, AMBIENCE, SPAWNERS, SPAWN_COSTS, CLIMATE)
		}

		fun folder(registry: ResourceKey<out Registry<*>>) =
			"$ROOT/${registry.location().path.removePrefix("worldgen/")}"

		fun load(manager: ResourceManager, registry: ResourceKey<out Registry<*>>): RegistryPatcher? {
			val tags by lazy {
				TagLoader<ResourceLocation>({ Optional.of(it) }, Registries.tagsDirPath(registry)).loadAndBuild(manager)
			}
			val patches = HashMap<ResourceLocation, MutableList<Patch>>()
			val everywhere = mutableListOf<Patch>()
			var order = 0
			fun add(entry: Entry, apply: (JsonObject) -> JsonObject) {
				val patch = Patch(order++, entry.source, apply)
				val refs = (entry.targets as? JsonArray)?.map { it.asString } ?: listOf(entry.targets.asString)
				for (ref in refs) when {
					ref == EVERYTHING -> everywhere += patch
					ref.startsWith("#") -> tags[ResourceLocation.parse(ref.drop(1))]?.forEach {
						patches.getOrPut(
							it,
							::mutableListOf
						) += patch
					}
						?: Cobblemon.LOGGER.warn("[{}] {}: unknown tag {}", ROOT, entry.source, ref)

					else -> patches.getOrPut(ResourceLocation.parse(ref), ::mutableListOf) += patch
				}
			}

			if (registry == Registries.BIOME) {
				val resolver = BiomeJsonResolver(manager)
				for (section in BIOME_SECTIONS) {
					for (entry in read(manager, "$ROOT/${section.folder}", BIOMES, section.key)) {
						add(entry) { resolver.apply(it, JsonObject().apply { add(section.key, entry.value) }) }
					}
				}
			} else {
				for (entry in read(manager, folder(registry), TARGETS, PATCH)) {
					val patch = entry.value as? JsonObject ?: continue
					add(entry) { PresetMergers.OBJECT.merge(it, patch) as JsonObject }
				}
			}
			return if (patches.isEmpty() && everywhere.isEmpty()) null else RegistryPatcher(patches, everywhere)
		}

		private class Entry(val source: ResourceLocation, val targets: JsonElement, val value: JsonElement)

		private fun read(manager: ResourceManager, path: String, targetKey: String, valueKey: String): List<Entry> {
			val result = mutableListOf<Entry>()
			for ((file, resource) in manager.listResources(path) { it.path.endsWith(".json") }.toSortedMap()) {
				val id = ResourceLocation.fromNamespaceAndPath(
					file.namespace,
					file.path.removePrefix("$path/").removeSuffix(".json")
				)
				try {
					val json = resource.openAsReader().use(JsonParser::parseReader)
					result += (json as? JsonArray ?: JsonArray().apply { add(json) }).map { element ->
						val entry =
							element as? JsonObject ?: throw JsonParseException("expected an object, got $element")
						(entry.keySet() - setOf(targetKey, valueKey)).takeIf { it.isNotEmpty() }
							?.let { Cobblemon.LOGGER.warn("[{}] {}: ignoring unknown key(s) {}", path, id, it) }
						Entry(
							id,
							entry[targetKey]
								?: throw JsonParseException("missing '$targetKey' (an id, #tag, list of them or \"*\")"),
							entry[valueKey] ?: throw JsonParseException("missing '$valueKey'")
						)
					}
				} catch (e: Exception) {
					Cobblemon.LOGGER.error("[{}] Invalid {}: {}", path, id, e.message)
				}
			}
			if (result.isNotEmpty()) Cobblemon.LOGGER.info("[{}] Loaded {} modifier entries", path, result.size)
			return result
		}
	}
}
