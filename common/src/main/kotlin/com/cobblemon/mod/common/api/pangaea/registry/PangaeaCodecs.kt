/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.registry

import com.cobblemon.mod.common.Cobblemon
import com.mojang.datafixers.util.Pair
import com.mojang.serialization.*
import net.minecraft.resources.ResourceLocation
import java.util.stream.Stream

/**
 * Small codec helpers shared by Pangaea's JSON formats: type ids that default to the Cobblemon namespace, so data
 * packs can write `"circle"` instead of `"cobblemon:circle"`, and renamed keys that keep older JSON loading.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
object PangaeaCodecs {
	@JvmField
	val ID: Codec<ResourceLocation> = Codec.STRING.comapFlatMap(
		{ ResourceLocation.read(if (':' in it) it else "${Cobblemon.MODID}:$it") },
		ResourceLocation::toString
	)

	/** Decodes [key] from [alias] when only the alias is present, for keys that were renamed. Always encodes [key]. */
	fun <A> MapCodec<A>.withKeyAlias(key: String, alias: String): MapCodec<A> {
		val codec = this
		return object : MapCodec<A>() {
			override fun <T> keys(ops: DynamicOps<T>): Stream<T> = codec.keys(ops)

			override fun <T> encode(input: A, ops: DynamicOps<T>, prefix: RecordBuilder<T>): RecordBuilder<T> =
				codec.encode(input, ops, prefix)

			override fun <T> decode(ops: DynamicOps<T>, input: MapLike<T>): DataResult<A> {
				if (input.get(key) != null || input.get(alias) == null) return codec.decode(ops, input)
				fun rename(name: String?) = if (name == key) alias else name
				return codec.decode(ops, object : MapLike<T> {
					override fun get(name: T): T? = ops.getStringValue(name).result().orElse(null)
						?.let { input.get(rename(it)!!) } ?: input.get(name)

					override fun get(name: String): T? = input.get(rename(name)!!)

					override fun entries(): Stream<Pair<T, T>> = input.entries().map { entry ->
						if (ops.getStringValue(entry.first).result()
								.orElse(null) == alias
						) Pair.of(ops.createString(key), entry.second)
						else entry
					}
				})
			}

			override fun toString() = "$codec[$alias -> $key]"
		}
	}
}
