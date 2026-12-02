package com.cobblemon.mod.common.block.typeplate

import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState

/**
 * Represents a mechanic tied to a specific type plate. Used to keep [TypePlateBlock] from turning into spaghetti.
 * Methods are automatically called from the base class.
 * Add new mechanics to [TypePlateBlock.typeToMechanicMap]
 * Add more methods as necessary.
 */
interface TypePlateMechanic {
    fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, movedByPiston: Boolean, block: TypePlateBlock) {}
    fun tick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource, block: TypePlateBlock) {}
}