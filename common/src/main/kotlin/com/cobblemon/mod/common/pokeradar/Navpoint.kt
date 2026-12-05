/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.pokeradar

import net.minecraft.world.item.DyeColor
import java.util.*

data class Navpoint(
	var id: String = UUID.randomUUID().toString(),
	var title: String = DEFAULT_TITLE,
	var x: Int = 0,
	var z: Int = 0,
	var color: Int = DyeColor.WHITE.id,
	var dimension: String = "minecraft:overworld",
	var encrypted: Boolean = false,
	var discovered: Boolean = false,
	var created: Long = 0
) {
	val locked get() = encrypted && !discovered

	fun dyeColor(): DyeColor = DyeColor.byId(color)

	companion object {
		const val DEFAULT_TITLE = "New Location"
		const val MAX_TITLE_LENGTH = 32
		const val HIDDEN_TITLE = "?????"
	}
}