/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.preset

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonBiomePresets
import com.cobblemon.mod.common.api.pangaea.preset.PresetMerger
import com.cobblemon.mod.common.api.pangaea.preset.PresetSection
import com.google.gson.*
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.packs.resources.ResourceManager

/**
 * Turns a Pangaea biome JSON into a plain vanilla biome JSON: it resolves the `template` chain first, then expands
 * every preset key (ids, inline values and lists of both) and merges the parts in order onto the template's value
 * with that key's [PresetMerger], and finally copies the remaining keys over as-is. A `null` part resets the value
 * merged so far (except for keys that merge into the biome root, such as `climate`). Preset files are read once per resolver and cycles between them are reported as errors.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
class BiomeJsonResolver(private val manager: ResourceManager) {
	private val files = HashMap<String, Map<ResourceLocation, JsonElement>>()

	fun resolve(json: JsonElement): JsonObject = resolve(json.asJsonObject, emptySet())

	private fun resolve(json: JsonObject, stack: Set<String>): JsonObject {
		var out =
			json[TEMPLATE]?.let { resolve(load(TEMPLATE_PATH, it, stack).asJsonObject, stack + key(TEMPLATE_PATH, it)) }
				?: JsonObject()
		for (section in CobblemonBiomePresets.all) {
			val value = json[section.key] ?: continue
			val base = if (section.target == null) out else out[section.target]
			val merged = expand(section, value, base, stack)
			when {
				section.target == null -> out = merged?.asJsonObject ?: out
				merged == null -> out.remove(section.target)
				else -> out.add(section.target, merged)
			}
		}
		for ((key, value) in json.entrySet()) {
			if (key != TEMPLATE && CobblemonBiomePresets[key] == null) out.add(key, value.deepCopy())
		}
		return out
	}

	fun expand(section: PresetSection, value: JsonElement, base: JsonElement? = null): JsonElement? =
		expand(section, value, base, emptySet())

	private fun expand(
		section: PresetSection,
		value: JsonElement,
		base: JsonElement?,
		stack: Set<String>
	): JsonElement? =
		parts(section, value, stack).fold(base) { acc, part ->
			when {
				!part.isJsonNull -> section.merger.merge(acc, part)
				section.target == null -> acc
				else -> null
			}
		}

	private fun parts(section: PresetSection, value: JsonElement, stack: Set<String>): List<JsonElement> {
		val split = value is JsonArray &&
				(!section.listValued || value.any { it.isJsonNull || (it.isJsonPrimitive && it.asJsonPrimitive.isString) })
		val elements = if (split) value.asJsonArray.toList() else listOf(value)
		return elements.flatMap {
			if (it.isJsonPrimitive && it.asJsonPrimitive.isString) {
				val path = "$PRESET_PATH/${section.folder}"
				parts(section, load(path, it, stack), stack + key(path, it))
			} else listOf(it)
		}
	}

	private fun load(path: String, reference: JsonElement, stack: Set<String>): JsonElement {
		val id = ResourceLocation.parse(reference.asString)
		if (key(path, reference) in stack) throw JsonParseException("Cycle through $path $id: $stack")
		return files.getOrPut(path) { read(path) }[id] ?: throw JsonParseException("Unknown $path entry $id")
	}

	private fun key(path: String, reference: JsonElement) = "$path:${ResourceLocation.parse(reference.asString)}"

	private fun read(path: String): Map<ResourceLocation, JsonElement> =
		manager.listResources(path) { it.path.endsWith(".json") }.mapNotNull { (file, resource) ->
			val id = ResourceLocation.fromNamespaceAndPath(
				file.namespace,
				file.path.removePrefix("$path/").removeSuffix(".json")
			)
			try {
				id to resource.openAsReader().use(JsonParser::parseReader)
			} catch (e: Exception) {
				Cobblemon.LOGGER.error("[{}] Failed to read {}", path, id, e)
				null
			}
		}.toMap()

	companion object {
		const val TEMPLATE = "template"
		const val TEMPLATE_PATH = "pangaea/template"
		const val PRESET_PATH = "pangaea/preset"
	}
}
