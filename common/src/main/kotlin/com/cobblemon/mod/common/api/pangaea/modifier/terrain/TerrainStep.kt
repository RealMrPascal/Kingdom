/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.modifier.terrain

import com.cobblemon.mod.common.api.pangaea.PangaeaRegistries
import com.cobblemon.mod.common.api.pangaea.modifier.component.BlendMode
import com.cobblemon.mod.common.api.pangaea.registry.PangaeaCodecs.withKeyAlias
import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import java.util.*

/**
 * A [TerrainOperation] as written in JSON: picked by its `operation` id (or the older `mode` key), with an
 * optional `blend_mode` that replaces the operation's own way of combining with the terrain.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class TerrainStep(val operation: TerrainOperation, val blendMode: Optional<BlendMode>) {
	fun layers(context: TerrainContext): List<TerrainLayer> =
		operation.layers(context).map { layer -> blendMode.map { layer.copy(blend = it) }.orElse(layer) }

	companion object {
		@JvmField
		val MAP_CODEC: MapCodec<TerrainStep> = RecordCodecBuilder.mapCodec { instance ->
			instance.group(
				PangaeaRegistries.TERRAIN_OPERATIONS.dispatch("operation").withKeyAlias("operation", "mode")
					.forGetter { it.operation },
				PangaeaRegistries.BLEND_MODES.codec.optionalFieldOf("blend_mode").forGetter { it.blendMode }
			).apply(instance, ::TerrainStep)
		}

		@JvmField
		val CODEC: Codec<TerrainStep> = MAP_CODEC.codec()
	}
}
