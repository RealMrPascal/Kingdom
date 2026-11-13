/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.block.appliances.fridge

import com.cobblemon.mod.common.block.appliances.WeatheringCopperAppliance
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.WeatheringCopper
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf

class WeatheringCopperFridgeBlock(override val weatherState: WeatheringCopper.WeatherState, properties: Properties) :
    CopperFridgeBlock(properties), WeatheringCopperAppliance {

    override fun randomTick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        if (state.getValue(HALF) == DoubleBlockHalf.LOWER) {
            this.changeOverTime(state, level, pos, random)
        }
    }

    override fun changeOverTime(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        val upperPos = pos.above()
        val upperState = level.getBlockState(upperPos)
        if (upperState.block != this || upperState.getValue(HALF) != DoubleBlockHalf.UPPER) {
            return
        }

        if (random.nextFloat() < 0.05688889F) {
            getNextState(state, level, pos, random).ifPresent { nextState ->
                val blockEntityTag = level.getBlockEntity(pos)?.saveWithFullMetadata(level.registryAccess())
                val nextLowerState = nextState.setValue(HALF, DoubleBlockHalf.LOWER)
                val nextUpperState = nextState
                    .setValue(HALF, DoubleBlockHalf.UPPER)
                    .setValue(FACING, upperState.getValue(FACING))
                    .setValue(BlockStateProperties.WATERLOGGED, upperState.getValue(BlockStateProperties.WATERLOGGED))
                    .setValue(POWERED, upperState.getValue(POWERED))

                level.setBlock(pos, nextLowerState, UPDATE_CLIENTS)
                level.setBlock(upperPos, nextUpperState, UPDATE_ALL)
                blockEntityTag?.let { tag ->
                    level.getBlockEntity(pos)?.let { blockEntity ->
                        blockEntity.loadWithComponents(tag, level.registryAccess())
                        blockEntity.setChanged()
                        val restoredState = level.getBlockState(pos)
                        level.sendBlockUpdated(pos, restoredState, restoredState, UPDATE_ALL)
                    }
                }
            }
        }
    }

    override fun isRandomlyTicking(state: BlockState): Boolean {
        return WeatheringCopper.getNext(state.block).isPresent
    }

    override fun getAge(): WeatheringCopper.WeatherState {
        return this.weatherState
    }
}
