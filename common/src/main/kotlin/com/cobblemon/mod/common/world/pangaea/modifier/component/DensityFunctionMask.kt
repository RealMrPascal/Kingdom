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
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.world.level.levelgen.DensityFunction

/**
 * A fully custom mask from any density function, inline or by the id of a `worldgen/density_function` file:
 * values of `1` and above apply fully, `0` and below not at all.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class DensityFunctionMask(val function: DensityFunction) : Mask {
	override fun codec() = CODEC
	override fun create(context: ModifierContext, warp: Mask.Warp?): DensityFunction = function

	companion object {
		@JvmField
		val CODEC: MapCodec<DensityFunctionMask> = RecordCodecBuilder.mapCodec { instance ->
			instance.group(
				DensityFunction.HOLDER_HELPER_CODEC.fieldOf("function").forGetter { it.function }
			).apply(instance, ::DensityFunctionMask)
		}
	}
}
