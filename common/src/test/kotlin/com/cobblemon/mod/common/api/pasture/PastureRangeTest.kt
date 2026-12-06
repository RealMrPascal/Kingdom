/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pasture

import com.cobblemon.mod.common.block.entity.PokemonPastureBlockEntity.Tethering
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.UUID

class PastureRangeTest {
    @Test
    fun `spec examples allow zero sides while requiring eight blocks on both axes`() {
        listOf(
            PastureRange(0, 8, 8, 0), PastureRange(4, 4, 4, 4), PastureRange(2, 8, 6, 0)
        ).forEach { assertTrue(it.isValid(64), it.toString()) }
        listOf(
            PastureRange(8, 7, 8, 0), PastureRange(64, 4, 64, 3)
        ).forEach { assertFalse(it.isValid(64), it.toString()) }
    }

    @Test
    fun `every side obeys the configured maximum and rejects negative or overflowing input`() {
        assertTrue(PastureRange(32, 32, 32, 32).isValid(32))
        assertTrue(PastureRange(64, 64, 64, 64).isValid(PastureRange.MAX_DISTANCE))
        assertFalse(PastureRange(65, 64, 64, 64).isValid(PastureRange.MAX_DISTANCE))
        listOf(
            PastureRange(33, 32, 32, 32), PastureRange(32, 33, 32, 32),
            PastureRange(32, 32, 33, 32), PastureRange(32, 32, 32, 33),
            PastureRange(-1, 8, 9, 0), PastureRange(Int.MAX_VALUE, 8, Int.MAX_VALUE, 0)
        ).forEach { assertFalse(it.isValid(32), it.toString()) }
    }

    @Test
    fun `an adjustment changes only the requested cardinal side`() {
        val range = PastureRange(4, 4, 4, 4)
        Direction.Plane.HORIZONTAL.forEach { direction ->
            val changed = range.adjusted(direction, 1)
            assertEquals(5, changed[direction])
            assertEquals(4, changed[direction.opposite])
            assertTrue(changed.isValid(32))
            assertFalse(range.adjusted(direction, -1).isValid(32))
        }
    }

    @Test
    fun `saved bounds round trip at negative world coordinates`() {
        val origin = BlockPos(-100, 70, -200)
        val range = PastureRange(2, 8, 6, 0)
        assertEquals(range, PastureRange.fromBounds(origin, range.minPos(origin), range.maxPos(origin)))
    }

    @Test
    fun `a zero length facing side still offers spawn blocks elsewhere in the minimum range`() {
        val range = PastureRange(0, 8, 8, 0)
        val candidates = range.nearbyBlocks(BlockPos.ZERO, BlockPos(0, 0, -4), 1.0).toList()
        assertEquals(BlockPos.ZERO, candidates.first())
        assertTrue(BlockPos(7, 0, 7) in candidates)
        assertTrue(candidates.all { it.x in 0..7 && it.z in 0..7 })
    }

    @Test
    fun `return search starts at the nearest block that fits the pokemon inside the edge`() {
        val range = PastureRange(4, 4, 4, 4)
        val candidates = range.nearbyBlocks(BlockPos.ZERO, BlockPos(99, 0, 1), 2.0).toList()
        assertEquals(BlockPos(2, 0, 1), candidates.first())
        assertTrue(candidates.all { it.x in -3..2 && it.z in -3..2 })
    }

    @Test
    fun `a pokemon wider than the entire range has no safe center`() {
        assertTrue(PastureRange(0, 8, 8, 0).nearbyBlocks(BlockPos.ZERO, BlockPos.ZERO, 9.0).none())
    }

    @Test
    fun `pasture bounds constrain horizontal movement without a ceiling`() {
        val tether = tether()
        assertTrue(tether.canRoamTo(BlockPos(0, -10000, 0)))
        assertTrue(tether.canRoamTo(BlockPos(0, 10000, 0)))
        assertFalse(tether.canRoamTo(-4.01, 0.0))
        assertFalse(tether.canRoamTo(4.0, 0.0))
        tether.maxRoamPos = BlockPos(8, 4, 4)
        assertTrue(tether.canRoamTo(7.5, 0.0))
    }

    @Test
    fun `fainting starts one day of recovery without restarting it each check`() {
        val tether = tether()
        tether.beginRecovery(100L, fainted = true)
        assertEquals(24100L, tether.respawnAt)
        assertTrue(tether.healingAfterFaint)
        tether.beginRecovery(140L, fainted = true)
        assertEquals(24100L, tether.respawnAt)
    }

    @Test
    fun `accidental disappearance has a shorter cooldown and fainting takes precedence`() {
        val tether = tether()
        tether.beginRecovery(100L, fainted = false)
        assertEquals(300L, tether.respawnAt)
        assertFalse(tether.healingAfterFaint)
        tether.beginRecovery(140L, fainted = true)
        assertEquals(24140L, tether.respawnAt)
        tether.beginRecovery(180L, fainted = false)
        assertEquals(24140L, tether.respawnAt)
        assertTrue(tether.healingAfterFaint)
    }

    private fun tether() = Tethering(
        BlockPos(-4, -4, -4), BlockPos(4, 4, 4), UUID.randomUUID(), "Owner",
        UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 1, BlockPos.ZERO
    )
}
