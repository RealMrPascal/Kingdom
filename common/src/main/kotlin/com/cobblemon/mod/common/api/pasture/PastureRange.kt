/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pasture

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.RegistryFriendlyByteBuf
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

data class PastureRange(val north: Int, val east: Int, val south: Int, val west: Int) {
    fun isValid(maximum: Int): Boolean =
        listOf(north, east, south, west).all { it in 0..maximum } &&
            north.toLong() + south >= 8 && east.toLong() + west >= 8

    operator fun get(direction: Direction): Int = when (direction) {
        Direction.NORTH -> north
        Direction.EAST -> east
        Direction.SOUTH -> south
        Direction.WEST -> west
        else -> error("Pasture range directions must be horizontal")
    }

    fun adjusted(direction: Direction, amount: Int): PastureRange = when (direction) {
        Direction.NORTH -> copy(north = north + amount)
        Direction.EAST -> copy(east = east + amount)
        Direction.SOUTH -> copy(south = south + amount)
        Direction.WEST -> copy(west = west + amount)
        else -> this
    }

    fun minPos(origin: BlockPos) = origin.offset(-west, 0, -north)
    fun maxPos(origin: BlockPos) = origin.offset(east, 0, south)

    fun nearbyBlocks(origin: BlockPos, preferred: BlockPos, width: Double): Sequence<BlockPos> = sequence {
        val halfWidth = width / 2.0
        val minX = ceil(origin.x - west + halfWidth - 0.5).toInt()
        val maxX = floor(origin.x + east - halfWidth - 0.5).toInt()
        val minZ = ceil(origin.z - north + halfWidth - 0.5).toInt()
        val maxZ = floor(origin.z + south - halfWidth - 0.5).toInt()
        if (minX > maxX || minZ > maxZ) return@sequence

        val centerX = preferred.x.coerceIn(minX, maxX)
        val centerZ = preferred.z.coerceIn(minZ, maxZ)
        for (distance in 0..16) {
            for (dx in -distance..distance) {
                val x = centerX + dx
                if (x !in minX..maxX) continue
                val dz = distance - abs(dx)
                val z = centerZ + dz
                if (z in minZ..maxZ) yield(BlockPos(x, origin.y, z))
                if (dz != 0 && centerZ - dz in minZ..maxZ) yield(BlockPos(x, origin.y, centerZ - dz))
            }
        }
    }

    fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeVarInt(north)
        buffer.writeVarInt(east)
        buffer.writeVarInt(south)
        buffer.writeVarInt(west)
    }

    companion object {
        const val MAX_DISTANCE = 64

        fun fromBounds(origin: BlockPos, min: BlockPos, max: BlockPos) = PastureRange(
            origin.z - min.z, max.x - origin.x, max.z - origin.z, origin.x - min.x
        )

        fun decode(buffer: RegistryFriendlyByteBuf) = PastureRange(
            buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt()
        )
    }
}
