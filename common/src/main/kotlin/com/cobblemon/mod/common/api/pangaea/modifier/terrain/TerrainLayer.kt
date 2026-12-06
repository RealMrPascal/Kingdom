/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.modifier.terrain

import com.cobblemon.mod.common.api.pangaea.modifier.component.BlendMode
import net.minecraft.world.level.levelgen.DensityFunction

/**
 * One step of a terrain change: a [target] density combined with the current terrain density by [blend], then
 * faded in by the modifier's weight times [amount]. Positive density is solid ground, so for example raising is a
 * target plane at the wanted height combined with `max`.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class TerrainLayer(val target: DensityFunction, val blend: BlendMode, val amount: Double = 1.0)
