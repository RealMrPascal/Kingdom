package com.cobblemon.mod.common.block.appliances.mower

import com.cobblemon.mod.common.CobblemonBlockEntities
import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState

class CopperMowerBlockEntity(val pos: BlockPos, val state: BlockState) : BlockEntity(
    CobblemonBlockEntities.COPPER_MOWER,
    pos, state
) {
}