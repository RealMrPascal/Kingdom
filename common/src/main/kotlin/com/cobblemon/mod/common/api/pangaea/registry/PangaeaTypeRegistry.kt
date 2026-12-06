/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.registry

import com.cobblemon.mod.common.Cobblemon
import com.google.common.collect.HashBiMap
import com.mojang.datafixers.util.Pair
import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.DynamicOps
import com.mojang.serialization.MapCodec
import net.minecraft.resources.ResourceLocation

/**
 * Maps type ids to the codecs of one family of [PangaeaType]s and builds the codecs that pick an implementation
 * from JSON, so a new kind of modifier, operation, mask, falloff or blend mode is added by registering it here
 * instead of editing a `when`. Decoded values are checked with [PangaeaType.validate], and a bare string such as
 * `"smoothstep"` is accepted as shorthand for a type whose fields all have defaults.
 *
 * Built-in types are registered lazily through the bootstrap callback the first time the registry is used, so
 * codecs of built-in types may reference registries during class initialisation without an initialisation cycle.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
class PangaeaTypeRegistry<T : PangaeaType<T>>(private val name: String, private val bootstrap: () -> Unit = {}) {
	private val types = HashBiMap.create<ResourceLocation, MapCodec<out T>>()

	val ids: Set<ResourceLocation>
		get() {
			bootstrap()
			return types.keys
		}

	fun <C : T> register(id: ResourceLocation, codec: MapCodec<C>): MapCodec<C> {
		if (types.containsKey(id) || types.containsValue(codec)) {
			Cobblemon.LOGGER.warn("[pangaea] {} type {} is already registered, keeping the first one", name, id)
		} else {
			types[id] = codec
		}
		return codec
	}

	private val typeCodec: Codec<MapCodec<out T>> = PangaeaCodecs.ID.flatXmap(
		{ id ->
			bootstrap()
			types[id]?.let { DataResult.success(it) }
				?: DataResult.error {
					"Unknown $name type '$id', expected one of ${
						types.keys.map { it.toString() }.sorted()
					}"
				}
		},
		{ codec ->
			bootstrap()
			types.inverse()[codec]?.let { DataResult.success(it) }
				?: DataResult.error { "Unregistered $name type $codec" }
		}
	)

	fun dispatch(key: String = "type"): MapCodec<T> =
		typeCodec.dispatchMap<T>(key, { it.codec() }, { it }).validate(::check)

	val codec: Codec<T> = object : Codec<T> {
		private val full by lazy { dispatch().codec() }

		@Suppress("UNCHECKED_CAST")
		override fun <O> decode(ops: DynamicOps<O>, input: O): DataResult<Pair<T, O>> {
			if (ops.getStringValue(input).isError) return full.decode(ops, input)
			return typeCodec.parse(ops, input)
				.flatMap { (it.codec() as Codec<T>).parse(ops, ops.emptyMap()) }
				.flatMap(::check)
				.map { Pair.of(it, input) }
		}

		override fun <O> encode(input: T, ops: DynamicOps<O>, prefix: O): DataResult<O> =
			full.encode(input, ops, prefix)

		override fun toString() = "PangaeaType[$name]"
	}

	private fun check(value: T): DataResult<T> =
		value.validate()?.let { problem -> DataResult.error { "Invalid $name: $problem" } } ?: DataResult.success(value)
}
