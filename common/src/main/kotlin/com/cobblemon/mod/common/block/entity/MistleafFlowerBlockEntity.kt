/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.block.entity

import com.cobblemon.mod.common.CobblemonBlockEntities
import com.cobblemon.mod.common.CobblemonBlocks
import com.cobblemon.mod.common.block.decor.MistleafFlowerBlock
import net.minecraft.core.BlockPos
import net.minecraft.world.attribute.EnvironmentAttributes
import net.minecraft.world.level.Level
import net.minecraft.world.level.MoonPhase
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState

class MistleafFlowerBlockEntity(pos: BlockPos, state: BlockState): BlockEntity(CobblemonBlockEntities.MISTLEAF_FLOWER, pos, state) {
    companion object {
        fun serverTick(level: Level, pos: BlockPos, state: BlockState, mistleafFlowerBlockEntity: MistleafFlowerBlockEntity) {
            if (level.isClientSide) return
            if (state.block !is MistleafFlowerBlock) return

            val glowing = state.getValue(MistleafFlowerBlock.GLOWING)

            val wantedState = when (state.`is`(CobblemonBlocks.MISTLEAF)) {
                //The light level and comparator output increases on odds from New to Full, and decreases on the evens from Full to New
                ((level.overworldClockTime.toInt().mod(24000) in 12542..23459) && level.environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE, pos) == MoonPhase.NEW_MOON) -> 1
                ((level.overworldClockTime.toInt().mod(24000) in 12542..23459) && level.environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE, pos) == MoonPhase.WAXING_CRESCENT) -> 3
                ((level.overworldClockTime.toInt().mod(24000) in 12542..23459) && level.environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE, pos) == MoonPhase.FIRST_QUARTER) -> 5
                ((level.overworldClockTime.toInt().mod(24000) in 12542..23459) && level.environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE, pos) == MoonPhase.WAXING_GIBBOUS) -> 7
                ((level.overworldClockTime.toInt().mod(24000) in 12542..23459) && level.environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE, pos) == MoonPhase.FULL_MOON) -> 8
                ((level.overworldClockTime.toInt().mod(24000) in 12542..23459) && level.environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE, pos) == MoonPhase.WANING_GIBBOUS) -> 6
                ((level.overworldClockTime.toInt().mod(24000) in 12542..23459) && level.environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE, pos) == MoonPhase.THIRD_QUARTER) -> 4
                ((level.overworldClockTime.toInt().mod(24000) in 12542..23459) && level.environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE, pos) == MoonPhase.WANING_CRESCENT) -> 2
                else -> 0 //Daytime, and likely dimensions with no concept of day/night cycle or moon phase
            }

            if (glowing != wantedState) {
                level.setBlock(pos, state.setValue(MistleafFlowerBlock.GLOWING, wantedState), Block.UPDATE_ALL)
            }
        }
    }
}