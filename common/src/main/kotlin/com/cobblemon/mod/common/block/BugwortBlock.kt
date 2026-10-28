/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.block

import com.cobblemon.mod.common.block.entity.BerryBlockEntity
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.tags.BlockTags
import net.minecraft.util.RandomSource
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.BonemealSource
import net.minecraft.world.level.block.BonemealableBlock
import net.minecraft.world.level.block.CropBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.level.block.state.properties.IntegerProperty
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape

@Suppress("OVERRIDE_DEPRECATION")
class BugwortBlock(settings: Properties) : CropBlock(settings), BonemealableBlock {

    init {
        registerDefaultState(stateDefinition.any()
                .setValue(AGE, 0)
                .setValue(IS_WILD, false))
    }

    override fun getAgeProperty(): IntegerProperty = AGE

    override fun getMaxAge(): Int = MATURE_AGE

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(this.ageProperty)
        builder.add(IS_WILD)
    }

    override fun getShape(state: BlockState, world: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape = AGE_TO_SHAPE[this.getAge(state)]

    override fun randomTick(state: BlockState, world: ServerLevel, pos: BlockPos, random: RandomSource) {
        // This is specified as growing fast like sugar cane
        // They have 15 age stages until they grow upwards, this is an attempt at a chance based but likely event
        if (this.isMaxAge(state) || random.nextInt(4) != 0) {
            return
        }
        this.growCrops(world, pos, state)
    }

    // These 3 are still around for the sake of compatibility, vanilla won't trigger it but some mods might
    // We implement applyGrowth & getGrowthAmount for them
    override fun isValidBonemealTarget(
        world: LevelReader,
        pos: BlockPos,
        state: BlockState,
        source: BonemealSource
    ): Boolean = state.getValue(BugwortBlock.AGE) < BugwortBlock.MATURE_AGE

    override fun isBonemealSuccess(
        world: Level,
        random: RandomSource,
        pos: BlockPos,
        state: BlockState,
        source: BonemealSource
    ): Boolean = true

    override fun performBonemeal(
        world: ServerLevel,
        random: RandomSource,
        pos: BlockPos,
        state: BlockState,
        source: BonemealSource
    ) {
        world.setBlock(pos, state.setValue(AGE, state.getValue(AGE) + 1), 2)
    }

    override fun canSurvive(state: BlockState, world: LevelReader, pos: BlockPos): Boolean {
        val floor = world.getBlockState(pos.below())
        return (world.getRawBrightness(pos, 0) >= 8 || world.canSeeSky(pos)) && ((this.isWild(state) && (floor.`is`(BlockTags.DIRT) || floor.`is`(Blocks.FARMLAND)) || this.mayPlaceOn(floor, world, pos)))
    }

    fun isWild(state: BlockState): Boolean = state.getValue(IS_WILD)
    override fun mayPlaceOn(state: BlockState, world: BlockGetter, pos: BlockPos): Boolean {
        val blockPos = pos!!.below()
        val down = pos.below()
        val floor = world.getBlockState(down)
        return floor.`is`(BlockTags.DIRT) || floor.`is`(Blocks.FARMLAND)
    }

    override fun getBonemealAgeIncrease(world: Level): Int = 1

    companion object {

        const val MATURE_AGE = 3
        val AGE: IntegerProperty = BlockStateProperties.AGE_3
        val IS_WILD: BooleanProperty = BooleanProperty.create("is_wild")
        val AGE_TO_SHAPE = arrayOf(
                box(0.0, 0.0, 0.0, 16.0, 2.0, 16.0),
                box(0.0, 0.0, 0.0, 16.0, 5.0, 16.0),
                box(0.0, 0.0, 0.0, 16.0, 8.0, 16.0),
                box(0.0, 0.0, 0.0, 16.0, 11.0, 16.0)
        )

    }
}
