/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.modifier.terrain

import com.cobblemon.mod.common.api.pangaea.modifier.component.BlendMode
import com.cobblemon.mod.common.api.pangaea.modifier.terrain.TerrainContext
import com.cobblemon.mod.common.api.pangaea.modifier.terrain.TerrainLayer
import com.cobblemon.mod.common.api.pangaea.modifier.terrain.TerrainOperation
import com.cobblemon.mod.common.world.pangaea.modifier.component.SimpleBlendMode
import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import java.util.Optional
import net.minecraft.world.level.levelgen.DensityFunction

/**
 * The operations that move the ground towards a target surface: `raise` only adds ground up to it, `lower` only
 * removes ground down to it, `set` replaces the ground with it and `flatten` pulls the ground halfway towards it.
 * The target is a flat [height], varied by the modifier's variation depth (or [roughness]), or any density
 * function as [shape].
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
class TargetOperation(
	val kind: Kind,
	val height: Optional<Int>,
	val shape: Optional<DensityFunction>,
	val roughness: Optional<Float>,
	val amount: Float
) : TerrainOperation {

	enum class Kind(val blend: BlendMode, val defaultAmount: Float) {
		RAISE(SimpleBlendMode.MAX, 1F),
		LOWER(SimpleBlendMode.MIN, 1F),
		SET(SimpleBlendMode.LERP, 1F),
		FLATTEN(SimpleBlendMode.LERP, 0.5F)
	}

	override fun codec() = CODECS.getValue(kind)

	override fun validate(): String? = when {
		height.isPresent == shape.isPresent -> "needs exactly one of 'height' or 'shape'"
		roughness.isPresent && shape.isPresent -> "'roughness' only works together with 'height'"
		else -> null
	}

	override fun layers(context: TerrainContext): List<TerrainLayer> {
		val target = shape.orElseGet { context.plane(height.get().toDouble(), roughness.orElse(context.variation.depth)) }
		return listOf(TerrainLayer(target, kind.blend, amount.toDouble()))
	}

	companion object {
		private val CODECS: Map<Kind, MapCodec<TargetOperation>> = Kind.entries.associateWith { kind ->
			RecordCodecBuilder.mapCodec { instance ->
				instance.group(
					Codec.INT.optionalFieldOf("height").forGetter { it.height },
					DensityFunction.HOLDER_HELPER_CODEC.optionalFieldOf("shape").forGetter { it.shape },
					Codec.floatRange(0F, 256F).optionalFieldOf("roughness").forGetter { it.roughness },
					Codec.floatRange(0F, 1F).optionalFieldOf("amount", kind.defaultAmount).forGetter { it.amount }
				).apply(instance) { height, shape, roughness, amount -> TargetOperation(kind, height, shape, roughness, amount) }
			}
		}

		@JvmField
		val RAISE = CODECS.getValue(Kind.RAISE)

		@JvmField
		val LOWER = CODECS.getValue(Kind.LOWER)

		@JvmField
		val SET = CODECS.getValue(Kind.SET)

		@JvmField
		val FLATTEN = CODECS.getValue(Kind.FLATTEN)
	}
}
