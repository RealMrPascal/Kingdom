/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.riding.camera

import org.joml.Quaternionf

/**
 * What a ride gets to build its camera base from each frame.
 * One lives per ride on the client so [data] can keep a ride's own camera state between frames.
 */
class RideCameraContext {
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

    /** Drivers hang straight off the ride. Passengers get the smoothed one since raw packets make it jerky */
    fun defaultBase(): Quaternionf = Quaternionf(if (isDriving) rawOrientation else renderOrientation)

    internal fun update(raw: Quaternionf, render: Quaternionf, isDriving: Boolean, frameSeconds: Float, partialTicks: Float) {
        rawOrientation.set(raw)
        renderOrientation.set(render)
        this.isDriving = isDriving
        this.frameSeconds = frameSeconds
        this.partialTicks = partialTicks
    }

    internal fun finishFrame(base: Quaternionf) {
        previousBase = (previousBase ?: Quaternionf()).set(base)
    }

    internal fun reset() {
        rawOrientation.identity()
        renderOrientation.identity()
        isDriving = false
        previousBase = null
        frameSeconds = 0f
        partialTicks = 0f
        data = null
    }
}
