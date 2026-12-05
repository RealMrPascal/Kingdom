/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.audio.condition

import com.cobblemon.mod.common.api.audio.AudioCodecs
import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import net.minecraft.core.Holder
import net.minecraft.core.Registry
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.tags.TagKey

/**
 * Matches registry entries by id or tag. Parsed from a string or list of strings, where a `#` prefix means a tag.
 * Ids and tags are resolved once when decoded, so matching does no parsing or registry lookups.
 */
class KeyMatcher<T> private constructor(
	val keys: Set<ResourceKey<T>>,
	val tags: List<TagKey<T>>
) {
	fun matches(holder: Holder<T>): Boolean {
		if (holder is Holder.Reference<T> && holder.key() in keys) return true
		for (i in tags.indices) if (holder.`is`(tags[i])) return true
		return false
	}

	fun matches(key: ResourceKey<T>): Boolean = key in keys

	companion object {
		fun <T> codec(registry: ResourceKey<out Registry<T>>, allowTags: Boolean): Codec<KeyMatcher<T>> =
			AudioCodecs.STRING_OR_LIST.flatXmap({ strings -> parse(registry, allowTags, strings) }, { m ->
				DataResult.success(m.keys.map { it.location().toString() } + m.tags.map { "#${it.location}" })
			})

		private fun <T> parse(
			registry: ResourceKey<out Registry<T>>,
			allowTags: Boolean,
			strings: List<String>
		): DataResult<KeyMatcher<T>> {
			val keys = HashSet<ResourceKey<T>>()
			val tags = ArrayList<TagKey<T>>()
			for (s in strings) {
				val isTag = s.startsWith("#")
				if (isTag && !allowTags) return DataResult.error { "Tags are not supported here: '$s'" }
				val id = ResourceLocation.read(if (isTag) s.substring(1) else s).result().orElse(null)
					?: return DataResult.error { "Invalid id '$s'" }
				if (isTag) tags += TagKey.create(registry, id) else keys += ResourceKey.create(registry, id)
			}
			return DataResult.success(KeyMatcher(keys, tags))
		}
	}
}
