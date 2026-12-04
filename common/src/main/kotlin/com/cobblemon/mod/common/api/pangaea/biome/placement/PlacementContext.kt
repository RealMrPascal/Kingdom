/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.biome.placement

import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.biome.Climate

/**
 * What a placement rule may look up while it compiles: the climate boxes a biome already has in a multi-noise
 * preset, which `inside` uses to place a variant of that biome.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
fun interface PlacementContext {
	fun biomeBoxes(preset: ResourceLocation, biome: ResourceLocation): List<Climate.ParameterPoint>
}