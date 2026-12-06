/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.modifier.component

import com.cobblemon.mod.common.api.pangaea.modifier.ModifierContext
import com.cobblemon.mod.common.api.pangaea.modifier.component.Mask
import com.cobblemon.mod.common.api.pangaea.modifier.component.NoiseSource
import com.cobblemon.mod.common.world.pangaea.density.CombineFunction
import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.world.level.levelgen.DensityFunction

/**
 * Scattered patches wherever a noise rises above [threshold], reaching full strength [fade] higher. Useful for
 * dotting a biome with ponds or hills without placing each one by hand.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class NoiseMask(val noise: NoiseSource, val threshold: Float, val fade: Float) : Mask {
	override fun codec() = CODEC

	override fun create(context: ModifierContext, warp: Mask.Warp?): DensityFunction =
		CombineFunction(listOf(noise.create(context, context.salt + SALT)), -2.0 / fade, 2.0 / fade) { _, values ->
			(values[0] - threshold) / fade
		}

	companion object {
		private const val SALT = 5L

		@JvmField
		val CODEC: MapCodec<NoiseMask> = RecordCodecBuilder.mapCodec { instance ->
			instance.group(
				NoiseSource.mapCodec(64F).forGetter { it.noise },
				Codec.floatRange(-1F, 1F).optionalFieldOf("threshold", 0F).forGetter { it.threshold },
				Codec.floatRange(0.01F, 2F).optionalFieldOf("fade", 0.2F).forGetter { it.fade }
			).apply(instance, ::NoiseMask)
		}
	}
}
