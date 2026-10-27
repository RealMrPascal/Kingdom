/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.riding.behaviour

import com.cobblemon.mod.common.api.orientation.OrientationController
import net.minecraft.util.SmoothDouble
import net.minecraft.world.phys.Vec3

/**
 * One frame of steering for a rolling ride on the client that's driving it.
 * The mouse values are the share the ride took in consumeLook, already through the riding
 * sensitivity, invert and swap options and still in mouse units.
 */
class RideSteerInput(
    /** The ride's own orientation controller */
    val controller: OrientationController,
    val mouseYaw: Double,
    val mousePitch: Double,
    val mouseXSmoother: SmoothDouble,
    val mouseYSmoother: SmoothDouble,
    /** Vanilla's mouse sensitivity curve, cubed */
    val sensitivity: Double,
    /** Seconds since the last frame */
    val deltaTime: Double,
    private val yawSmoother: SmoothDouble,
    private val pitchSmoother: SmoothDouble,
    private val rollSmoother: SmoothDouble
) {
    companion object {
        // Share of each push the smoothers get. Lower makes smoothed turning softer
        const val SMOOTHED_SHARE = 0.5
    }

    /** Turns the ride by local yaw, pitch and roll degrees right away. */
    fun rotate(rotation: Vec3) {
        controller.rotate(rotation.x.toFloat(), rotation.y.toFloat(), rotation.z.toFloat())
    }

    /** Turns the ride by local yaw, pitch and roll degrees eased through vanilla's mouse smoother so it spreads over a few frames. */
    fun rotateSmoothed(rotation: Vec3) {
        controller.rotate(
            yawSmoother.getNewDeltaValue(rotation.x * SMOOTHED_SHARE, deltaTime).toFloat(),
            pitchSmoother.getNewDeltaValue(rotation.y * SMOOTHED_SHARE, deltaTime).toFloat(),
            rollSmoother.getNewDeltaValue(rotation.z * SMOOTHED_SHARE, deltaTime).toFloat()
        )
    }
}
