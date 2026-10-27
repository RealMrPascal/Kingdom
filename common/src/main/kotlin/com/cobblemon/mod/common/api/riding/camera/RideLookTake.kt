/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.riding.camera

/**
 * The part of a frame's mouse look a ride takes to steer with, in degrees.
 * Whatever isn't taken moves the rider's look instead.
 */
data class RideLookTake(
    val yaw: Float,
    val pitch: Float,
    /** Ease the look back to centre on this axis */
    val recenterYaw: Boolean,
    val recenterPitch: Boolean
) {
    companion object {
        /** Ride takes nothing and the look stays where it's put */
        @JvmField
        val NONE = RideLookTake(0f, 0f, recenterYaw = false, recenterPitch = false)

        /** Ride steers with all of it and the look drifts back to centre. How rolling rides have always worked */
        @JvmStatic
        fun all(input: RideLookInput) = RideLookTake(input.yawDelta, input.pitchDelta, recenterYaw = true, recenterPitch = true)
    }
}
