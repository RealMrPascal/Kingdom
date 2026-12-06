/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea.modifier.component

import com.cobblemon.mod.common.api.pangaea.registry.PangaeaType

/**
 * The curve that turns how far a point is inside a modifier's area (`0` at the edge, `1` at the centre or deeper
 * than the fade width) into how strongly the modifier applies there. The curve decides whether the edge of a
 * terrain change is a soft slope, a steep rim or something in between.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
interface Falloff : PangaeaType<Falloff> {
	/**
	 * @param t How far inside the area the point is, already clamped to `0..1`.
	 * @return How strongly the modifier applies, in `0..1`.
	 */
	fun apply(t: Double): Double
}
