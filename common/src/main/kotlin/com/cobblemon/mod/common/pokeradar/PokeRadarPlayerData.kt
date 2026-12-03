/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.pokeradar

import com.cobblemon.mod.common.api.storage.player.PlayerDataExtension
import com.google.gson.JsonObject

class PokeRadarPlayerData(var state: PokeRadarState = PokeRadarState()) : PlayerDataExtension {
	override fun name() = NAME

	override fun serialize(): JsonObject = (PokeRadarState.GSON.toJsonTree(state) as JsonObject).also {
		it.addProperty(PlayerDataExtension.NAME_KEY, NAME)
	}

	override fun deserialize(json: JsonObject): PlayerDataExtension =
		PokeRadarPlayerData(PokeRadarState.GSON.fromJson(json, PokeRadarState::class.java) ?: PokeRadarState())

	companion object {
		const val NAME = "poke_radar"
	}
}