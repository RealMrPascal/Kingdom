/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.riding.camera

/**
 * One frame of mouse look in degrees, before the ride takes its share.
 * Angles are relative to the camera base.
 */
data class RideLookInput(
    /** Degrees the mouse moved the look sideways this frame */
    val yawDelta: Float,
    /** Degrees the mouse moved the look up or down this frame */
    val pitchDelta: Float,
    /** Look yaw before this frame's movement */
    val yaw: Float,
    /** Look pitch before this frame's movement */
    val pitch: Float
)
