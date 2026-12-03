/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.pokeradar

data class TrackingQuery(
	var mode: TrackingMode = TrackingMode.GENERAL,
	var general: MutableSet<GeneralAttribute> = mutableSetOf(),
	var species: MutableList<String> = mutableListOf(),
	var shiny: Boolean = false,
	var alpha: Boolean = false,
	var maxIv: Boolean = false,
	var ability: String? = null,
	var nature: String? = null,
	var genders: MutableSet<String> = mutableSetOf(),
	var sizes: MutableSet<String> = mutableSetOf(),
	var navpointId: String? = null
) {
	fun copyDeep() = copy(
		general = general.toMutableSet(),
		species = species.toMutableList(),
		genders = genders.toMutableSet(),
		sizes = sizes.toMutableSet()
	)
}