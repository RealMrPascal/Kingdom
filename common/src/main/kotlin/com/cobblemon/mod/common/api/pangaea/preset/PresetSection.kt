/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.preset

/**
 * Describes one preset key of the biome JSON: the [key] data packs write, the preset [folder] its ids point
 * into, the biome field it is merged into ([target], `null` for the biome root) and how parts merge.
 * [listValued] marks keys whose own format is a list, so an inline list stays one value.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
data class PresetSection(
	val key: String,
	val folder: String,
	val target: String?,
	val merger: PresetMerger,
	val listValued: Boolean = false
)

