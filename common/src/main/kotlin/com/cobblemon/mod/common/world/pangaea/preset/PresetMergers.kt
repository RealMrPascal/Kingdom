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
 * holds, for example features merge per generation step and spawners per mob category.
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
		JsonArray().apply { a.indices.forEach { add(union(a[it], b[it], distinct = true)) } }
	}

	private const val REMOVE = "remove"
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
		null -> STEPS.map { JsonArray() }
		is JsonArray -> {
			if (element.size() > STEPS.size) throw JsonParseException("At most ${STEPS.size} feature steps, got ${element.size()}")
			STEPS.indices.map { if (it < element.size()) element[it] else JsonArray() }
		}

		is JsonObject -> {
			element.keySet().firstOrNull { key -> STEPS.none { it.serializedName == key } }
				?.let { throw JsonParseException("Unknown feature step '$it', expected one of ${STEPS.map { s -> s.serializedName }}") }
			STEPS.map { element[it.serializedName] ?: JsonArray() }
		}

		else -> throw JsonParseException("Expected a list or object of features, got $element")
	}

	private fun isTag(element: JsonElement?) = element?.isJsonPrimitive == true && element.asString.startsWith("#")

	private fun removal(element: JsonElement): List<String>? {
		if (element !is JsonObject || element.size() != 1 || !element.has(REMOVE)) return null
		val ids = element[REMOVE]
		return if (ids is JsonArray) ids.map { it.asString } else listOf(ids.asString)
	}

	private fun matches(element: JsonElement, id: String) =
		(element.isJsonPrimitive && element.asString == id) || (element is JsonObject && element[TYPE]?.takeIf { it.isJsonPrimitive }?.asString == id)

	private fun union(base: JsonElement?, part: JsonElement, distinct: Boolean): JsonElement {
		if (isTag(base) || isTag(part)) return part.deepCopy()
		val result = mutableListOf<JsonElement>()
		listOf(base, part).forEach { e ->
			val items = when (e) {
				null -> emptyList()
				is JsonArray -> e.toList()
				else -> listOf(e)
			}
			items.forEach { item ->
				val removed = removal(item)
				if (removed != null) result.removeIf { existing -> removed.any { matches(existing, it) } }
				else if (!distinct || item !in result) result.add(item.deepCopy())
			}
		}
		return JsonArray().apply { result.forEach(::add) }
	}
}
