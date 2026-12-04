/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.modifier.terrain

import com.cobblemon.mod.common.api.pangaea.PangaeaRegistries
import com.cobblemon.mod.common.api.pangaea.registry.PangaeaType

/**
 * What the `cobblemon:terrain` modifier does to the ground, such as raising it to a height or cutting it into
 * terraces. An operation only describes the change at full strength as [TerrainLayer]s; where and how strongly it
 * applies is decided by the modifier's shared area settings, so every operation gets masks, falloff, strength,
 * height bounds and variation for free.
 *
 * New operations are added by registering their codec in
 * [PangaeaRegistries.TERRAIN_OPERATIONS].
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
interface TerrainOperation : PangaeaType<TerrainOperation> {
	fun layers(context: TerrainContext): List<TerrainLayer>
}
