/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.modifier

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.resources.ResourceLocation

/**
 * A `pangaea/worldgen_modifier` file: modifiers applied to an existing Pangaea [biome] from outside its own
 * file, for example to change another data pack's biome.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class BiomeModifiers(val biome: ResourceLocation, val modifiers: List<ModifierEntry>) {
	companion object {
		@JvmField
		val CODEC: Codec<BiomeModifiers> = RecordCodecBuilder.create { instance ->
			instance.group(
				ResourceLocation.CODEC.fieldOf("biome").forGetter { it.biome },
				ModifierEntry.CODEC.listOf().fieldOf("modifiers").forGetter { it.modifiers }
			).apply(instance, ::BiomeModifiers)
		}
	}
}
