/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.preset

import com.google.gson.JsonElement

/**
 * The rule that combines the parts of one preset key, such as a template's features and a biome's own, into
 * the value that ends up in the biome. [base] is `null` for the first part.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
fun interface PresetMerger {
	fun merge(base: JsonElement?, part: JsonElement): JsonElement
}