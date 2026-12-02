/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.pokeradar

import com.google.gson.Gson

data class PokeRadarState(
	var lastPage: PokeRadarPage = PokeRadarPage.RADAR,
	var muted: Boolean = false,
	var chainSpecies: String? = null,
	var chainCount: Int = 0,
	var navpoints: MutableList<Navpoint> = mutableListOf(),
	var query: TrackingQuery? = null,
	var tracking: Boolean = false,
	var cooldown: Long = 0
) {
	fun toJson(): String = GSON.toJson(this)

	companion object {
		val GSON = Gson()
		fun fromJson(json: String): PokeRadarState = GSON.fromJson(json, PokeRadarState::class.java) ?: PokeRadarState()
	}
}

