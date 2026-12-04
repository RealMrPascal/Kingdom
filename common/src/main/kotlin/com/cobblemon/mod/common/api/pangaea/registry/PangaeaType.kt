/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.registry

import com.mojang.serialization.MapCodec

/**
 * The shared contract of every data driven piece of Pangaea that is picked by a `type` id in JSON: worldgen
 * modifiers, terrain operations, masks, falloff curves and blend modes. Each value knows the codec it was
 * registered with in a [PangaeaTypeRegistry], so it can be written back out, and can report a problem that its
 * codec alone cannot express, such as two fields that exclude each other.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
interface PangaeaType<T> {
	fun codec(): MapCodec<out T>

	fun validate(): String? = null
}
