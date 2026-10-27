/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.render.camera

import com.cobblemon.mod.common.api.riding.camera.RideCameraContext
import org.joml.Quaternionf

/**
 * Camera state for the ride the local player is on.
 * Tied to one vehicle so nothing leaks from one ride into the next.
 */
class RideCameraState {
    companion object {
        private const val NO_VEHICLE = -1
    }

    var vehicleId: Int = NO_VEHICLE
        private set

    // 0 to 1 progress of the roll going back to level once a roll ride turns off
    var returnTimer: Float = 0f
    // Camera roll at the start of that transition
    var rollAngleStart: Float = 0f
    // Smoothed rotation the disableRoll camera eases with
    var smoothRotation: Quaternionf? = null
    // False until the look has been rebuilt from the player's real look for this stretch of rolling
    var lookSeeded: Boolean = false
    // Degrees the first person hands are rolled this frame
    var handRoll: Float = 0f
    // Handed to the ride's camera hooks every frame
    val context = RideCameraContext()

    /** Starts fresh if [vehicleId] isn't the vehicle this state was built for. */
    fun bindTo(vehicleId: Int) {
        if (this.vehicleId == vehicleId) return
        reset()
        this.vehicleId = vehicleId
    }

    fun reset() {
        vehicleId = NO_VEHICLE
        returnTimer = 0f
        rollAngleStart = 0f
        smoothRotation = null
        lookSeeded = false
        handRoll = 0f
        context.reset()
    }
}
