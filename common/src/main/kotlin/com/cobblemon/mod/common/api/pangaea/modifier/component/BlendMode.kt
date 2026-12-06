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
 * How the value an operation produces is combined with the value that was there before, for example keeping the
 * higher of the two terrain densities when raising. The combined value is then faded in by the modifier's weight,
 * so a blend mode only decides the result at full strength.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
interface BlendMode : PangaeaType<BlendMode> {
	/**
	 * @param original The value before the operation.
	 * @param value The value the operation produced.
	 * @return The combined value at full strength.
	 */
	fun blend(original: Double, value: Double): Double
}
