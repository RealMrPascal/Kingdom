/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.block.appliances

import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.world.Container
import net.minecraft.world.Containers
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.EntityBlock
import net.minecraft.world.level.block.WeatheringCopper
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.Property


interface WeatheringCopperAppliance : WeatheringCopper {
    val weatherState: WeatheringCopper.WeatherState

    companion object {
        private const val OXIDATION_CHANCE = 0.05688889F

        /**
         * Waxing/unwaxing causes container data to be lost. Run this in onRemove() to fix.
         */
        fun handleOnRemove(
            oldState: BlockState,
            level: Level,
            pos: BlockPos,
            newState: BlockState,
            movedByPiston: Boolean
        ) {
            val oldBlockEntityType = level.getBlockEntity(pos)?.type
            val newBlockEntityType = (newState.block as? EntityBlock)?.newBlockEntity(pos, newState)?.type
            if (!oldState.`is`(newState.block) && oldState.hasBlockEntity() && oldBlockEntityType != newBlockEntityType) {
                val blockEntity = level.getBlockEntity(pos) as? Container
                if (blockEntity != null) {
                    Containers.dropContents(level, pos, blockEntity)
                    level.updateNeighbourForOutputSignal(pos, oldState.block)
                }

                level.removeBlockEntity(pos)
            }
        }
    }

    override fun getAge() = this.weatherState

    override fun changeOverTime(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        if (random.nextFloat() >= OXIDATION_CHANCE) return

        getNextState(state, level, pos, random).ifPresent { nextState ->
            val currentState = level.getBlockState(pos)
            val blockEntityTag = level.getBlockEntity(pos)?.saveWithFullMetadata(level.registryAccess())
            var transferredState = nextState
            currentState.values.keys.forEach { property ->
                if (transferredState.hasProperty(property)) {
                    transferredState = copyProperty(currentState, transferredState, property)
                }
            }
            level.setBlock(pos, transferredState, 3)
            if (blockEntityTag != null) {
                level.getBlockEntity(pos)?.let { blockEntity ->
                    blockEntity.loadWithComponents(blockEntityTag, level.registryAccess())
                    blockEntity.setChanged()
                    val restoredState = level.getBlockState(pos)
                    level.sendBlockUpdated(pos, restoredState, restoredState, 3)
                }
            }
        }
    }

    private fun <T : Comparable<T>> copyProperty(
        source: BlockState,
        target: BlockState,
        property: Property<T>
    ): BlockState {
        return target.setValue(property, source.getValue(property))
    }

}