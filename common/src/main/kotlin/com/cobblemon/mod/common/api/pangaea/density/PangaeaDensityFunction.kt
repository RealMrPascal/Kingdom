/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.density

import com.mojang.serialization.MapCodec
import net.minecraft.util.KeyDispatchDataCodec
import net.minecraft.world.level.levelgen.DensityFunction

abstract class PangaeaDensityFunction : DensityFunction {
	override fun fillArray(array: DoubleArray, provider: DensityFunction.ContextProvider) =
		provider.fillAllDirectly(array, this)

	override fun codec(): KeyDispatchDataCodec<out DensityFunction> = CODEC

	companion object {
		private val CODEC =
			KeyDispatchDataCodec.of(MapCodec.unit<PangaeaDensityFunction> { error("Pangaea density functions are runtime only") })
	}
}
