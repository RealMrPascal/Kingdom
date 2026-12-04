/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.preset

import com.cobblemon.mod.common.api.pangaea.preset.PresetMerger
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import net.minecraft.world.level.levelgen.GenerationStep

/**
 * The built-in merge rules of preset keys, following one rule set: objects merge key by key and recursively into
 * nested objects (a `null` value deletes a key, a nested object with a different `type` replaces the old one),
 * lists append, and `{ "remove": ... }` inside a list deletes earlier entries. Each rule is shaped by what the key
 * holds, for example features merge per generation step and spawners per mob category. `{ "add": ... }` inside a list
 * appends its entries even when an earlier part already has them, so a preset can build on another and still list
 * an entry twice.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
object PresetMergers {
	@JvmField
	val OBJECT = PresetMerger { base, part ->
		if (part !is JsonObject) throw JsonParseException("Expected an object, got $part")
		deepMerge(base as? JsonObject ?: JsonObject(), part)
	}

	@JvmField
	val LIST = PresetMerger { base, part -> union(base, part, distinct = false) }

	@JvmField
	val PLACEMENTS = PresetMerger { base, part ->
		val boxes = when (base) {
			null -> JsonArray()
			is JsonArray -> base.deepCopy()
			else -> JsonArray().apply { add(base.deepCopy()) }
		}
		when (part) {
			is JsonArray -> boxes.addAll(part.deepCopy())
			is JsonObject -> if (boxes.isEmpty) boxes.add(part.deepCopy()) else boxes.forEach { box ->
				if (box !is JsonObject) throw JsonParseException("Expected a parameters object, got $box")
				part.entrySet().forEach { (k, v) -> box.add(k, v.deepCopy()) }
			}

			else -> throw JsonParseException("Expected a parameters object or list, got $part")
		}
		boxes
	}

	@JvmField
	val MAP_OF_LISTS = PresetMerger { base, part ->
		if (part !is JsonObject) throw JsonParseException("Expected an object, got $part")
		val result = (base as? JsonObject)?.deepCopy() ?: JsonObject()
		part.entrySet().forEach { (k, v) ->
			if (v.isJsonNull) result.remove(k) else result.add(
				k,
				union(result[k], v, distinct = true)
			)
		}
		result
	}

	@JvmField
	val FEATURES = PresetMerger { base, part ->
		val a = steps(base)
		val b = steps(part)
		JsonArray().apply { (0 until maxOf(a.size, b.size)).forEach { add(union(a.getOrNull(it), b.getOrNull(it) ?: JsonArray(), distinct = true)) } }
	}

	private const val REMOVE = "remove"
	private const val ADD = "add"
	private const val TYPE = "type"
	private val STEPS = GenerationStep.Decoration.entries

	private fun deepMerge(base: JsonObject, part: JsonObject): JsonObject {
		val result = base.deepCopy()
		for ((key, value) in part.entrySet()) {
			val old = result[key]
			when {
				value.isJsonNull -> result.remove(key)
				value is JsonObject && old is JsonObject && (!value.has(TYPE) || value[TYPE] == old[TYPE]) -> result.add(
					key,
					deepMerge(old, value)
				)

				else -> result.add(key, value.deepCopy())
			}
		}
		return result
	}

	private fun steps(element: JsonElement?): List<JsonElement> = when (element) {
		null -> emptyList()
		is JsonArray -> {
			if (element.size() > STEPS.size) throw JsonParseException("At most ${STEPS.size} feature steps, got ${element.size()}")
			element.toList()
		}

		is JsonObject -> {
			element.keySet().firstOrNull { key -> STEPS.none { it.serializedName == key } }
				?.let { throw JsonParseException("Unknown feature step '$it', expected one of ${STEPS.map { s -> s.serializedName }}") }
			val last = STEPS.indexOfLast { element.has(it.serializedName) }
			(0..last).map { element[STEPS[it].serializedName] ?: JsonArray() }
		}

		else -> throw JsonParseException("Expected a list or object of features, got $element")
	}

	private fun isTag(element: JsonElement?) = element?.isJsonPrimitive == true && element.asString.startsWith("#")

	private fun addition(element: JsonElement): JsonElement? =
		if (element is JsonObject && element.size() == 1) element[ADD] else null

	private fun removal(element: JsonElement): List<String>? {
		if (element !is JsonObject || element.size() != 1 || !element.has(REMOVE)) return null
		val ids = element[REMOVE]
		return if (ids is JsonArray) ids.map { it.asString } else listOf(ids.asString)
	}

	private fun matches(element: JsonElement, id: String) =
		(element.isJsonPrimitive && element.asString == id) || (element is JsonObject && element[TYPE]?.takeIf { it.isJsonPrimitive }?.asString == id)

	/**
	 * Appends [part] to [base]. With [distinct], entries that an earlier part already added are skipped, while
	 * duplicates within [part] itself are kept (vanilla's jungle lists chickens twice to double their weight).
	 */
	private fun union(base: JsonElement?, part: JsonElement, distinct: Boolean): JsonElement {
		if (isTag(base) || isTag(part)) return part.deepCopy()
		if (base == null && part.isJsonPrimitive) return part.deepCopy()
		val result = items(base).mapTo(mutableListOf()) { it.deepCopy() }
		val earlier = if (distinct) HashSet(result) else emptySet()
		items(part).forEach { item ->
			val removed = removal(item)
			val added = addition(item)
			when {
				removed != null -> result.removeIf { existing -> removed.any { matches(existing, it) } }
				added != null -> items(added).forEach { result.add(it.deepCopy()) }
				item !in earlier -> result.add(item.deepCopy())
			}
		}
		return JsonArray().apply { result.forEach(::add) }
	}

	private fun items(element: JsonElement?): List<JsonElement> = when (element) {
		null -> emptyList()
		is JsonArray -> element.toList()
		else -> listOf(element)
	}
}
