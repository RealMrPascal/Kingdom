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

object PresetMergers {
	@JvmField
	val OBJECT = PresetMerger { base, part ->
		if (part !is JsonObject) throw JsonParseException("Expected an object, got $part")
		val result = (base as? JsonObject)?.deepCopy() ?: JsonObject()
		part.entrySet().forEach { (k, v) -> result.add(k, v.deepCopy()) }
		result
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
		part.entrySet().forEach { (k, v) -> result.add(k, union(result[k], v, distinct = true)) }
		result
	}

	@JvmField
	val FEATURES = PresetMerger { base, part ->
		val a = steps(base)
		val b = steps(part)
		JsonArray().apply { a.indices.forEach { add(union(a[it], b[it], distinct = true)) } }
	}

	private val STEPS = GenerationStep.Decoration.entries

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

	private fun union(base: JsonElement?, part: JsonElement, distinct: Boolean): JsonElement {
		if (isTag(base) || isTag(part)) return part.deepCopy()
		val result = JsonArray()
		listOf(base, part).forEach { e ->
			val items = when (e) {
				null -> emptyList()
				is JsonArray -> e.toList()
				else -> listOf(e)
			}
			items.forEach { if (!distinct || !result.contains(it)) result.add(it.deepCopy()) }
		}
		return result
	}
}
