package com.cobblemon.mod.common.block.typeplate

import com.cobblemon.mod.common.CobblemonBlocks
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.util.RandomSource
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.DirectionalBlock
import net.minecraft.world.level.block.entity.ConduitBlockEntity
import net.minecraft.world.level.block.state.BlockState

/**
 * Handles spawning Manaphy.
 */
class WaterPlateMechanic() : TypePlateMechanic {

    override fun onPlace(
        state: BlockState,
        level: Level,
        pos: BlockPos,
        oldState: BlockState,
        movedByPiston: Boolean,
        block: TypePlateBlock
    ) {
        if (level.isClientSide) return

        val conduitBlock = level.getBlockEntity(pos.above()) as? ConduitBlockEntity ?: return
        if (conduitBlock.isActive && state.getValue(DirectionalBlock.FACING) == Direction.UP) {
            level.setBlockAndUpdate(pos, state.setValue(TypePlateBlock.ACTIVATED, true))
            level.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS)
            // IF YOU'RE TWEAKING THE EFFECT, THE NUMBER HERE IS THE DELAY BETWEEN START AND END OF ACTION EFFECT
            level.scheduleTick(pos, block, 100)
        }
    }

    override fun tick(
        state: BlockState,
        level: ServerLevel,
        pos: BlockPos,
        random: RandomSource,
        block: TypePlateBlock
    ) {
        level.setBlockAndUpdate(pos.above(), CobblemonBlocks.FLAME_ORB.defaultBlockState())
        level.setBlockAndUpdate(pos, state.setValue(TypePlateBlock.ACTIVATED, false))
        level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS)
    }
}