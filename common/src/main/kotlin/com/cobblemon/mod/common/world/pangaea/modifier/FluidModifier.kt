/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.modifier

import com.cobblemon.mod.common.api.pangaea.modifier.ModifierContext
import com.cobblemon.mod.common.api.pangaea.modifier.WorldgenModifier
import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks

/**
 * The `cobblemon:fluid` modifier: fills air below [level] with [block] inside the biome's climate area, so
 * lowered terrain turns into a lake or lava pool at a chosen level instead of the dimension's sea level.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class FluidModifier(val block: Block, val level: Int) : WorldgenModifier {
	override fun codec() = CODEC

	override fun apply(context: ModifierContext) =
		PangaeaFluids.add(context.settings, PangaeaFluids.Layer(context.mask, level, block.defaultBlockState()))

	companion object {
		@JvmField
		val CODEC: MapCodec<FluidModifier> = RecordCodecBuilder.mapCodec { instance ->
			instance.group(
				BuiltInRegistries.BLOCK.byNameCodec().optionalFieldOf("block", Blocks.WATER).forGetter { it.block },
				Codec.INT.fieldOf("level").forGetter { it.level }
			).apply(instance, ::FluidModifier)
		}
	}
}
