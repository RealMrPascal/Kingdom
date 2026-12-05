/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.audio.condition.builtin

import com.cobblemon.mod.common.api.audio.condition.AudioCondition
import com.cobblemon.mod.common.api.audio.condition.AudioContext
import com.cobblemon.mod.common.api.audio.condition.KeyMatcher
import com.mojang.serialization.MapCodec
import net.minecraft.core.registries.Registries
import net.minecraft.world.level.biome.Biome

/** Biome at the player's feet matches an id or `#tag`. */
data class BiomeCondition(val biomes: KeyMatcher<Biome>) : AudioCondition {
	override fun test(ctx: AudioContext) = biomes.matches(ctx.level.getBiome(ctx.feetPos()))
	override fun type() = BuiltinConditions.BIOME

	companion object {
		val CODEC: MapCodec<BiomeCondition> =
			KeyMatcher.codec(Registries.BIOME, true).fieldOf("biomes").xmap(::BiomeCondition, BiomeCondition::biomes)
	}
}
