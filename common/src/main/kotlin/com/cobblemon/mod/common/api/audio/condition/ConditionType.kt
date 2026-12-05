/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.audio.condition

import com.cobblemon.mod.common.Cobblemon
import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.MapCodec
import net.minecraft.resources.ResourceLocation

/**
 * A registered kind of [AudioCondition].
 *
 * @property id The id written in JSON. Ids without a namespace resolve to `cobblemon`.
 * @property codec Codec for the condition's other fields.
 */
data class ConditionType<T : AudioCondition>(val id: ResourceLocation, val codec: MapCodec<T>) {
	companion object {
		private val REGISTRY = HashMap<ResourceLocation, ConditionType<*>>()

		fun <T : AudioCondition> register(id: ResourceLocation, codec: MapCodec<T>): ConditionType<T> {
			val type = ConditionType(id, codec)
			check(REGISTRY.putIfAbsent(id, type) == null) { "Duplicate audio condition type: $id" }
			return type
		}

		fun get(id: ResourceLocation): ConditionType<*>? = REGISTRY[id]

		val CODEC: Codec<ConditionType<*>> = Codec.STRING.comapFlatMap({ raw ->
			val id = ResourceLocation.tryParse(if (':' in raw) raw else "${Cobblemon.MODID}:$raw")
			val type = id?.let { REGISTRY[it] }
			if (type != null) DataResult.success(type) else DataResult.error { "Unknown audio condition type '$raw'" }
		}, { it.id.toString() })
	}
}
