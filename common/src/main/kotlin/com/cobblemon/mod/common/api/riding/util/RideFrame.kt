/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.riding.util

import com.cobblemon.mod.common.util.math.geometry.toRadians
import net.minecraft.util.Mth
import net.minecraft.world.phys.Vec3

/**
 * Turns ride velocities between world space and a ride's yaw local space,
 * where x is strafe, y is up and z is forward along the ride's yaw.
 */
object RideFrame {
    /** Yaw local to world. Same maths PokemonEntity.travel always used so rides come out identical. */
    @JvmStatic
    fun yawToWorld(local: Vec3, yawDegrees: Float): Vec3 {
        val sin = Mth.sin(yawDegrees.toRadians()).toDouble()
        val cos = Mth.cos(yawDegrees.toRadians()).toDouble()
        return Vec3(local.x * cos - local.z * sin, local.y, local.z * cos + local.x * sin)
    }

    /** World to yaw local. Exact inverse of [yawToWorld]. */
    @JvmStatic
    fun worldToYaw(world: Vec3, yawDegrees: Float): Vec3 {
        val sin = Mth.sin(yawDegrees.toRadians()).toDouble()
        val cos = Mth.cos(yawDegrees.toRadians()).toDouble()
        return Vec3(world.x * cos + world.z * sin, world.y, world.z * cos - world.x * sin)
    }
}
