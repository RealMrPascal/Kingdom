/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.modifier

import com.cobblemon.mod.common.api.pangaea.PangaeaRegistries
import com.cobblemon.mod.common.api.pangaea.registry.PangaeaType

/**
 * One change to world generation inside a Pangaea biome, such as reshaping its terrain or filling it with a fluid.
 * A modifier is decoded from a biome's `terrain` list or a `pangaea/modifier/worldgen` file and applied once while the
 * world's noise settings load, by rewriting them through its [ModifierContext].
 *
 * New kinds are added by registering their codec in [PangaeaRegistries.MODIFIERS].
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
interface WorldgenModifier : PangaeaType<WorldgenModifier> {
	fun apply(context: ModifierContext)
}
