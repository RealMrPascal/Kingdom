/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.riding.camera

import com.cobblemon.mod.common.api.orientation.OrientationController.Companion.FORWARDS
import com.cobblemon.mod.common.api.orientation.OrientationController.Companion.UP
import net.minecraft.util.Mth
import org.joml.Matrix3f
import org.joml.Quaternionf
import org.joml.Vector3f
import kotlin.math.atan2

/**
 * What a ride gets to build its camera base from each frame.
 * One lives per ride on the client so [data] can keep a ride's own camera state between frames.
 */
class RideCameraContext {
    companion object {
        // Ride up this close to the view direction has no readable roll
        private const val MIN_FLAT_LENGTH_SQ = 1.0E-6f

        /** Rotation whose forward is [forward] and up is [up]. Both unit length and perpendicular */
        @JvmStatic
        fun frameOf(forward: Vector3f, up: Vector3f): Quaternionf {
            val right = Vector3f(forward).cross(up)
            return Quaternionf().setFromNormalized(Matrix3f(right, up, Vector3f(forward).negate()))
        }
    }

    /** Ride orientation exactly as the driver sets it */
    val rawOrientation = Quaternionf()
    /** Spring smoothed ride orientation the model and seats are drawn with */
    val renderOrientation = Quaternionf()
    /** True when the local player is the one steering */
    var isDriving = false
        private set
    /** Base the camera used last frame, null on the first frame of a ride */
    var previousBase: Quaternionf? = null
        private set
    /** Seconds since the last frame, 0 while paused */
    var frameSeconds = 0f
        private set
    var partialTicks = 0f
        private set
    /** Free slot for a ride to keep its own camera state in. Cleared when the ride changes */
    var data: Any? = null
    /** Final camera view this frame, base with the look on top */
    val view = Quaternionf()

    /** Drivers hang straight off the ride. Passengers get the smoothed one since raw packets make it jerky */
    fun defaultBase(): Quaternionf = Quaternionf(if (isDriving) rawOrientation else renderOrientation)

    internal fun update(raw: Quaternionf, render: Quaternionf, isDriving: Boolean, frameSeconds: Float, partialTicks: Float) {
        rawOrientation.set(raw)
        renderOrientation.set(render)
        this.isDriving = isDriving
        this.frameSeconds = frameSeconds
        this.partialTicks = partialTicks
    }

    /** Degrees the ride's model is rolled from the camera around the view direction */
    fun rideRollAroundView(): Float {
        val forward = FORWARDS.rotate(view, Vector3f())
        val cameraUp = UP.rotate(view, Vector3f())
        val rideUp = UP.rotate(renderOrientation, Vector3f())
        rideUp.sub(Vector3f(forward).mul(rideUp.dot(forward)))
        if (rideUp.lengthSquared() < MIN_FLAT_LENGTH_SQ) return 0f
        return atan2(Vector3f(cameraUp).cross(rideUp).dot(forward), cameraUp.dot(rideUp)) * Mth.RAD_TO_DEG
    }

    internal fun updateView(view: Quaternionf) {
        this.view.set(view)
    }

    internal fun finishFrame(base: Quaternionf) {
        previousBase = (previousBase ?: Quaternionf()).set(base)
    }

    internal fun reset() {
        view.identity()
        rawOrientation.identity()
        renderOrientation.identity()
        isDriving = false
        previousBase = null
        frameSeconds = 0f
        partialTicks = 0f
        data = null
    }
}
