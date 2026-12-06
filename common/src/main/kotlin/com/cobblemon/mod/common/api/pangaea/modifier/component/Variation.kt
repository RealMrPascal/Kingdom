/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.modifier.component

import com.mojang.datafixers.util.Either
import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder

/**
 * The natural-looking randomness of a modifier: how much noise roughens the edge of its area ([edge], in parts of
 * the fade width), how many blocks the edges of the biome area and of masks are pushed around ([warp]), and how many blocks a
 * target height varies up and down inside the area ([depth]). It is on by default with values that hide the
 * perfect shapes of climate boxes and circles; `false` in JSON turns it off completely.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class Variation(val edge: Float, val warp: Float, val depth: Float, val noise: NoiseSource) {
	companion object {
		@JvmField
		val DEFAULT = Variation(0.35F, 12F, 3F, NoiseSource.DEFAULT)

		@JvmField
		val NONE = Variation(0F, 0F, 0F, NoiseSource.DEFAULT)

		private val OBJECT_CODEC: Codec<Variation> = RecordCodecBuilder.create { instance ->
			instance.group(
				Codec.floatRange(0F, 1F).optionalFieldOf("edge", DEFAULT.edge).forGetter { it.edge },
				Codec.floatRange(0F, 256F).optionalFieldOf("warp", DEFAULT.warp).forGetter { it.warp },
				Codec.floatRange(0F, 256F).optionalFieldOf("depth", DEFAULT.depth).forGetter { it.depth },
				NoiseSource.mapCodec(DEFAULT.noise.scale).forGetter { it.noise }
			).apply(instance, ::Variation)
		}

		@JvmField
		val CODEC: Codec<Variation> = Codec.either(Codec.BOOL, OBJECT_CODEC).xmap(
			{ either -> either.map({ if (it) DEFAULT else NONE }, { it }) },
			{ if (it == NONE) Either.left(false) else Either.right(it) }
		)
	}
}
