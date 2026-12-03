/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.pokeradar

object PokeRadarConstants {
	const val TRACK_RANGE = 128.0
	const val ENCRYPTED_REVEAL_RANGE = 64.0
	const val NAVPOINT_REACHED_RANGE = 3.0
	const val MAX_TRACKED_SPECIES = 6
	const val MAX_NAVPOINTS = 256
	val POKEMON_DISTANCE_STEPS = doubleArrayOf(64.0, 24.0, 8.0)
	val NAVPOINT_DISTANCE_STEPS = doubleArrayOf(128.0, 48.0, 16.0)
	val DIRECTION_STEPS = doubleArrayOf(90.0, 45.0, 15.0)

	fun stepState(value: Double, steps: DoubleArray) = steps.count { value < it }

	fun chainMultiplier(chain: Int) = when {
		chain >= 100 -> 40F
		chain >= 50 -> 10F
		chain >= 25 -> 2F
		else -> 1F
	}
}