/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.preset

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
 * merged so far (except for keys that merge into the biome root, such as `climate`). Only referenced preset and
 * template files are read, each once per resolver, and templates are resolved once; cycles are reported as errors.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
class BiomeJsonResolver(private val manager: ResourceManager) {
	private val files = HashMap<String, JsonElement>()
	private val templates = HashMap<String, JsonObject>()

	fun resolve(json: JsonElement): JsonObject = resolve(json.asJsonObject, emptySet())

	private fun resolve(json: JsonObject, stack: Set<String>): JsonObject =
		apply(json[TEMPLATE]?.let { template(it, stack).deepCopy() } ?: JsonObject(), json, stack)

	/**
	 * Merges the keys of [json] onto a copy of [base] exactly like a biome's keys merge onto its template: preset keys
	 * with their merge rule, every other key replaced. Used by biome modifiers to change already resolved biomes.
	 */
	fun apply(base: JsonObject, json: JsonObject): JsonObject = apply(base.deepCopy(), json, emptySet())

	private fun apply(start: JsonObject, json: JsonObject, stack: Set<String>): JsonObject {
		var out = start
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

	private fun template(reference: JsonElement, stack: Set<String>): JsonObject {
		val key = key(TEMPLATE_PATH, reference)
		templates[key]?.let { return it }
		val resolved = resolve(load(TEMPLATE_PATH, reference, stack).asJsonObject, stack + key)
		templates[key] = resolved
		return resolved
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
		val key = key(path, reference)
		if (key in stack) throw JsonParseException("Cycle through $path $id: $stack")
		return files.getOrPut(key) { read(path, id) }
	}

	private fun key(path: String, reference: JsonElement) = "$path:${ResourceLocation.parse(reference.asString)}"

	private fun read(path: String, id: ResourceLocation): JsonElement {
		val file = ResourceLocation.fromNamespaceAndPath(id.namespace, "$path/${id.path}.json")
		val resource = manager.getResource(file).orElseThrow { JsonParseException("Unknown $path entry $id") }
		return try {
			resource.openAsReader().use(JsonParser::parseReader)
		} catch (e: Exception) {
			throw JsonParseException("Could not read $path entry $id: ${e.message}", e)
		}
	}

	companion object {
		const val TEMPLATE = "template"
		const val TEMPLATE_PATH = "pangaea/template"
		const val PRESET_PATH = "pangaea/preset"
	}
}
