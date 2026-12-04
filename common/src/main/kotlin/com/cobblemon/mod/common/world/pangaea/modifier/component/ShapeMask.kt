/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.modifier.component

import com.cobblemon.mod.common.api.pangaea.modifier.ModifierContext
import com.cobblemon.mod.common.api.pangaea.modifier.component.Mask
import com.cobblemon.mod.common.world.pangaea.density.CombineFunction
import net.minecraft.world.level.levelgen.DensityFunction
import kotlin.math.cos
import kotlin.math.sin

/**
 * The common part of masks that are a fixed shape in the world around a centre block: sampling at each column,
 * shifting the position by the variation's domain warp so the outline is irregular, and turning the offset into the
 * shape's local, optionally rotated, coordinates.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
abstract class ShapeMask : Mask {
	abstract val x: Double
	abstract val z: Double
	open val rotation: Float get() = 0F

	abstract fun ramp(u: Double, v: Double): Double

	override fun create(context: ModifierContext, warp: Mask.Warp?): DensityFunction {
		val angle = Math.toRadians(rotation.toDouble())
		val cos = cos(angle)
		val sin = sin(angle)
		val inputs = warp?.let { listOf(it.x, it.z) }.orEmpty()
		val warped = warp != null
		return CombineFunction(inputs, -MAX_DISTANCE, 1.0) { position, offsets ->
			val dx = position.blockX() + (if (warped) offsets[0] else 0.0) - x
			val dz = position.blockZ() + (if (warped) offsets[1] else 0.0) - z
			ramp(dx * cos + dz * sin, -dx * sin + dz * cos).coerceAtLeast(-MAX_DISTANCE)
		}
	}

	companion object {
		private const val MAX_DISTANCE = 1_000_000.0
	}
}
