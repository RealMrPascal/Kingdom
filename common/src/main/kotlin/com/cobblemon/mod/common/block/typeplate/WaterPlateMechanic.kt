package com.cobblemon.mod.common.block.typeplate

import com.cobblemon.mod.common.CobblemonBlocks
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.util.RandomSource
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.entity.ConduitBlockEntity
import net.minecraft.world.level.block.state.BlockState

/**
 * Handles spawning Manaphy.
 */
class WaterPlateMechanic() : TypePlateMechanic {

    private fun isInsideActiveConduit(level: Level, pos: BlockPos): BlockPos? {
        for (x in -1..1) {
            for (y in -1..1) {
                for (z in -1..1) {
                    println("$x $y $z")
                    if (x * x + y * y + z * z > 256) continue
                    val blockEntity = level.getBlockEntity(pos.offset(x, y, z))
                    if (blockEntity is ConduitBlockEntity && blockEntity.isActive) {
                        return pos.offset(x, y, z)
                    }
                }
            }
        }
        return null
    }

    override fun onPlace(
        state: BlockState,
        level: Level,
        pos: BlockPos,
        oldState: BlockState,
        movedByPiston: Boolean,
        block: TypePlateBlock
    ) {
        if (level.isClientSide) return

        val activated = level.getBlockState(pos).getValue(TypePlateBlock.ACTIVATED)
        val conduitScan = isInsideActiveConduit(level, pos)
        if (conduitScan != null && !activated) {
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
        val conduitScan = isInsideActiveConduit(level, pos)
        if (conduitScan != null) {
            level.setBlockAndUpdate(conduitScan, CobblemonBlocks.FLAME_ORB.defaultBlockState())
            level.setBlockAndUpdate(pos, state.setValue(TypePlateBlock.ACTIVATED, false))
            level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS)
        }
    }
}