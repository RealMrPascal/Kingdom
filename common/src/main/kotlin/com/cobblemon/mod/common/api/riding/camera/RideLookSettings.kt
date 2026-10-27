/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.riding.camera

/**
 * How far a rider can look around the camera base and how much of the base's turning the look follows.
 */
data class RideLookSettings(
    /** Degrees the look can pitch either side of the camera base */
    val maxPitch: Float = DEFAULT_MAX_PITCH,
    /** Degrees the look can yaw either side of the camera base */
    val maxYaw: Float = DEFAULT_MAX_YAW,
    /** 0 to 1 share of the base's turning the look follows. 1 turns with the base and 0 holds its direction in the world */
    val carry: Float = FULL_CARRY
) {
    companion object {
        // Just short of straight up or down so yaw never goes degenerate
        const val DEFAULT_MAX_PITCH = 89f
        // A bit past side on so you can look over your shoulder. Raise to let riders look further back
        const val DEFAULT_MAX_YAW = 105f
        const val FULL_CARRY = 1f

        @JvmField
        val DEFAULT = RideLookSettings()
    }
}
