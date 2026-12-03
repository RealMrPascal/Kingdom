/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.preset

data class PresetSection(
	val key: String,
	val folder: String,
	val target: String?,
	val merger: PresetMerger,
	val listValued: Boolean = false
)

