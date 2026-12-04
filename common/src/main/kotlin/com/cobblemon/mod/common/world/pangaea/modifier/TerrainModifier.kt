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
import com.cobblemon.mod.common.api.pangaea.modifier.component.ModifierArea
import com.cobblemon.mod.common.api.pangaea.modifier.terrain.TerrainContext
import com.cobblemon.mod.common.api.pangaea.modifier.terrain.TerrainStep
import com.cobblemon.mod.common.world.pangaea.density.TerrainFunction
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder

/**
 * The `cobblemon:terrain` modifier: reshapes the ground of a biome with one terrain operation (which may be a
 * sequence), limited and faded by the shared area settings. It wraps both terrain densities of the noise settings
 * in a [TerrainFunction], so the change shows up in the generated blocks as well as in the game's surface height
 * estimates used for structures and aquifers.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class TerrainModifier(val step: TerrainStep, val area: ModifierArea) : WorldgenModifier {
	override fun codec() = CODEC

	override fun apply(context: ModifierContext) {
		val layers = step.layers(TerrainContext(context, area.variation))
		val weight = area.weight(context)
		context.reshapeDensity { TerrainFunction(it, weight, layers) }
	}

	companion object {
		@JvmField
		val CODEC: MapCodec<TerrainModifier> = RecordCodecBuilder.mapCodec { instance ->
			instance.group(
				TerrainStep.MAP_CODEC.forGetter { it.step },
				ModifierArea.MAP_CODEC.forGetter { it.area }
			).apply(instance, ::TerrainModifier)
		}
	}
}
