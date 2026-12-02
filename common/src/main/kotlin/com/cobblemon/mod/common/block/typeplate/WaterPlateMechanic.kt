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
 *
 * @author whatsy
 * @since December 2nd, 2026
 */
class WaterPlateMechanic : TypePlateMechanic {

    override fun onPlace(
        state: BlockState,
        level: Level,
        pos: BlockPos,
        oldState: BlockState,
        movedByPiston: Boolean,
        block: TypePlateBlock
    ) {
        if (level.isClientSide) return

        // TODO action effect
    }
}