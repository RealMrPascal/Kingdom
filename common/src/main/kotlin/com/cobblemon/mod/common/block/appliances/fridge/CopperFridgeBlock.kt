/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.block.appliances.fridge

import com.cobblemon.mod.common.CobblemonBlockEntities
import com.cobblemon.mod.common.CobblemonSounds
import com.cobblemon.mod.common.block.appliances.WeatheringCopperAppliance
import com.cobblemon.mod.common.util.isServerSide
import com.cobblemon.mod.common.util.rotateShape
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.util.RandomSource
import net.minecraft.world.InteractionHand
import net.minecraft.world.ItemInteractionResult
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelAccessor
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.*
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING
import net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf
import net.minecraft.world.level.block.state.properties.EnumProperty
import net.minecraft.world.level.material.FluidState
import net.minecraft.world.level.material.Fluids
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.Shapes
import net.minecraft.world.phys.shapes.VoxelShape
//TODO: Oxidation/Waxing/Scraping not breaking the blocks
//TODO: All the Fridge appliance stuff
open class CopperFridgeBlock(settings: Properties) : BaseEntityBlock(settings), SimpleWaterloggedBlock {

    fun getBlockEntity(level: ServerLevel, pos: BlockPos) = level.getBlockEntity(getBottomPos(level, pos)) as CopperFridgeBlockEntity

    companion object {
        val CODEC: MapCodec<CopperFridgeBlock> = RecordCodecBuilder.mapCodec {
            it.group(propertiesCodec()).apply(it, ::CopperFridgeBlock) }
        val HALF: EnumProperty<DoubleBlockHalf> = BlockStateProperties.DOUBLE_BLOCK_HALF
        val POWERED = BooleanProperty.create("powered")
        val FACING = HorizontalDirectionalBlock.FACING

        val LOWER_HITBOX = Shapes.or(
            Shapes.box(0.0625, 0.0, 0.125, 0.9375, 0.0625, 0.9375),
            Shapes.box(0.0, 0.0625, 0.0625, 1.0, 1.0, 1.0))
        val UPPER_HITBOX = Shapes.or(
            Shapes.box(0.0, 0.0, 0.0625, 1.0, 1.0, 1.0),
            Shapes.box(0.25, 0.125, 0.0, 0.375, 0.3125, 0.0625),
            Shapes.box(0.625, 0.125, 0.0, 0.75, 0.3125, 0.0625))
        val UPPER_COLLISSIONBOX = Shapes.box(0.0, 0.0, 0.0625, 1.0, 1.0, 1.0)
        //The handles get ignored by entity collission, because it feels nicer, but still count as part of the hitbox
    }

    init {
        registerDefaultState(stateDefinition.any()
            .setValue(HORIZONTAL_FACING, Direction.NORTH)
            .setValue(HALF, DoubleBlockHalf.LOWER)
            .setValue(WATERLOGGED, false)
            .setValue(POWERED, false)
        )
    }

    override fun codec(): MapCodec<CopperFridgeBlock> = CODEC

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(HORIZONTAL_FACING, HALF, WATERLOGGED, POWERED)
    }

    override fun getFluidState(blockState: BlockState): FluidState? = if (blockState.getValue(WATERLOGGED)) Fluids.WATER.getSource(false) else super.getFluidState(blockState)

    override fun updateShape(state: BlockState, direction: Direction, neighborState: BlockState, world: LevelAccessor, pos: BlockPos, neighborPos: BlockPos): BlockState {
        if (state.getValue(WATERLOGGED)) {
            world.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(world))
        }

        val isFridge = neighborState.block is CopperFridgeBlock
        val half = state.getValue(HALF)
        if (!isFridge && half == DoubleBlockHalf.UPPER && neighborPos == pos.below()) {
            return Blocks.AIR.defaultBlockState()
        } else if (!isFridge && half == DoubleBlockHalf.LOWER && neighborPos == pos.above()) {
            return Blocks.AIR.defaultBlockState()
        }
        return state
    }

    override fun getCollisionShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape {
        val direction = state.getValue(HORIZONTAL_FACING)
        return if (state.getValue(HALF) == DoubleBlockHalf.LOWER) {
            rotateShape(Direction.NORTH, direction, LOWER_HITBOX)
        } else {
            rotateShape(Direction.NORTH, direction, UPPER_COLLISSIONBOX)
        }
    }

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape {
        val direction = state.getValue(HORIZONTAL_FACING)
        return if (state.getValue(HALF) == DoubleBlockHalf.LOWER) {
            rotateShape(Direction.NORTH, direction, LOWER_HITBOX)
        } else {
            rotateShape(Direction.NORTH, direction, UPPER_HITBOX)
        }
    }

    override fun setPlacedBy(world: Level, pos: BlockPos, state: BlockState, placer: LivingEntity?, itemStack: ItemStack) {
        world.setBlock(pos.above(),
            state
                .setValue(HALF, DoubleBlockHalf.UPPER)
                .setValue(WATERLOGGED, world.getFluidState((pos.above())).type == Fluids.WATER)
            , 3)
        world.blockUpdated(pos, Blocks.AIR)
        state.updateNeighbourShapes(world, pos, 3)
    }

    override fun getStateForPlacement(blockPlaceContext: BlockPlaceContext): BlockState? {
        val abovePosition = blockPlaceContext.clickedPos.above()
        val world = blockPlaceContext.level
        if (world.getBlockState(abovePosition).canBeReplaced(blockPlaceContext) && !world.isOutsideBuildHeight(abovePosition)) {
            return defaultBlockState()
                .setValue(FACING, blockPlaceContext.horizontalDirection.opposite)
                .setValue(HALF, DoubleBlockHalf.LOWER)
                .setValue(WATERLOGGED, blockPlaceContext.level.getFluidState(blockPlaceContext.clickedPos).type == Fluids.WATER)
        }
        return null
    }

    override fun getRenderShape(state: BlockState) = RenderShape.MODEL

    override fun canSurvive(state: BlockState, world: LevelReader, pos: BlockPos): Boolean {
        val blockPos = pos.below()
        val blockState = world.getBlockState(blockPos)
        return if (state.getValue(HALF) == DoubleBlockHalf.LOWER) blockState.isFaceSturdy(world, blockPos, Direction.UP) else blockState.`is`(this)
    }

    override fun playerWillDestroy(world: Level, pos: BlockPos, state: BlockState, player: Player): BlockState {
        if (!world.isClientSide && player.isCreative) {
            var blockPos: BlockPos = BlockPos.ZERO
            var blockState: BlockState = state
            val half = state.getValue(HALF)
            if (half == DoubleBlockHalf.UPPER && world.getBlockState(pos.below().also { blockPos = it }).also { blockState = it }.`is`(state.block) && blockState.getValue(
                    HALF
                ) == DoubleBlockHalf.LOWER) {
                val blockState2 = if (blockState.fluidState.`is`(Fluids.WATER)) Blocks.WATER.defaultBlockState() else Blocks.AIR.defaultBlockState()
                world.setBlock(blockPos, blockState2, UPDATE_ALL or UPDATE_SUPPRESS_DROPS)
                world.levelEvent(player, LevelEvent.PARTICLES_DESTROY_BLOCK, blockPos, getId(blockState))
            }
        }
        return super.playerWillDestroy(world, pos, state, player)
    }

    override fun hasAnalogOutputSignal(state: BlockState) = true

    override fun useItemOn(
        stack: ItemStack,
        state: BlockState,
        level: Level,
        pos: BlockPos,
        player: Player,
        hand: InteractionHand,
        hitResult: BlockHitResult
    ): ItemInteractionResult {
        if (level.isServerSide()) {
            val handStack = player.getItemInHand(hand)
            val stack = getBlockEntity(level as ServerLevel, pos).theItem

            when (stack.item) {
                Items.AIR -> {
                    if (handStack.`is`(Items.WATER_BUCKET)) {
                        if (!player.isCreative) player.setItemInHand(hand, Items.BUCKET.defaultInstance)
                        getBlockEntity(level, pos).timer = 100
                        getBlockEntity(level, pos).theItem = Items.WATER_BUCKET.defaultInstance
                        level.playSound(null, pos, CobblemonSounds.FRIDGE_INPUT, SoundSource.BLOCKS, 1.0f, 1.0f)
                        return ItemInteractionResult.SUCCESS
                    } else {
                        return ItemInteractionResult.FAIL
                    }
                }

                Items.WATER_BUCKET -> {
                    if (handStack.`is`(Items.BUCKET)) {
                        player.setItemInHand(hand, Items.WATER_BUCKET.defaultInstance)
                        getBlockEntity(level, pos).theItem = Items.AIR.defaultInstance
                        getBlockEntity(level, pos).timer = 0
                        level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0f, 1.0f)
                        return ItemInteractionResult.SUCCESS
                    } else {
                        return ItemInteractionResult.FAIL
                    }
                }

                else -> { // In vanilla only applies to ice, but idk what if map creators wanna put some bullshit in there
                    val facing = state.getValue(HORIZONTAL_FACING)
                    val spawnPos = getBottomPos(level, pos)
                    val itemEntity =
                        ItemEntity(level, spawnPos.x + 0.5, spawnPos.y + 0.5, spawnPos.z + 0.5, stack)
                    itemEntity.deltaMovement = Vec3(facing.stepX.toDouble(), 0.0, facing.stepZ.toDouble()).scale(0.2)
                    level.addFreshEntity(itemEntity)
                    level.playSound(null, pos, CobblemonSounds.FRIDGE_OUTPUT, SoundSource.BLOCKS, 1.0f, 1.0f)
                    getBlockEntity(level, pos).theItem = Items.AIR.defaultInstance
                    return ItemInteractionResult.SUCCESS
                }
            }
        } else {
            return if (stack.`is`(Items.WATER_BUCKET)) ItemInteractionResult.SUCCESS
            else ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
        }
    }

    override fun getAnalogOutputSignal(state: BlockState, level: Level, pos: BlockPos): Int {
        if (level.isClientSide) return 0
        return when (getBlockEntity(level as ServerLevel, pos).theItem.item) {
            Items.WATER_BUCKET -> 1
            Items.ICE -> 2
            else -> 0
        }
    }

    override fun tick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        (level.getBlockEntity(pos) as CopperFridgeBlockEntity).processTick()
        super.tick(state, level, pos, random)
    }

    override fun newBlockEntity(pos: BlockPos, state: BlockState) = if (state.getValue(HALF) == DoubleBlockHalf.LOWER) CopperFridgeBlockEntity(pos, state) else null

    override fun neighborChanged(
        state: BlockState,
        level: Level,
        pos: BlockPos,
        neighborBlock: Block,
        neighborPos: BlockPos,
        movedByPiston: Boolean
    ) {
        if (!level.isClientSide) {
            val otherPos = if (state.getValue(HALF) == DoubleBlockHalf.LOWER) pos.above() else pos.below()
            val powered = level.hasNeighborSignal(pos) || level.hasNeighborSignal(otherPos)

            if (state.getValue(POWERED) != powered) {
                level.setBlock(pos, state.setValue(POWERED, powered), 3)
            }

            val otherState = level.getBlockState(otherPos)
            if (otherState.`is`(this) && otherState.getValue(POWERED) != powered) {
                level.setBlock(otherPos, otherState.setValue(POWERED, powered), 3)
            }
        }
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston)
    }

    override fun <T : BlockEntity> getTicker(
        level: Level,
        state: BlockState,
        blockEntityType: BlockEntityType<T>
    ): BlockEntityTicker<T>? {
        return if (level.isClientSide)
            null
        else
            createTickerHelper(blockEntityType, CobblemonBlockEntities.COPPER_FRIDGE, CopperFridgeBlockEntity.TICKER::tick)
    }

    fun getBottomPos(level: Level, pos: BlockPos) = if (level.getBlockState(pos).getValue(HALF) == DoubleBlockHalf.UPPER) pos.below() else pos

    override fun onRemove(
        state: BlockState,
        level: Level,
        pos: BlockPos,
        newState: BlockState,
        movedByPiston: Boolean
    ) {
        val replacementBlock = newState.block as? CopperFridgeBlock
        if (state.block != replacementBlock && replacementBlock != null) {
            val otherPos = if (state.getValue(HALF) == DoubleBlockHalf.LOWER) pos.above() else pos.below()
            val otherState = level.getBlockState(otherPos)
            if (otherState.block == state.block && otherState.getValue(HALF) != state.getValue(HALF)) {
                level.setBlock(otherPos, replacementBlock.withPropertiesOf(otherState), UPDATE_ALL)
            }
        }
        WeatheringCopperAppliance.handleOnRemove(state, level, pos, newState, movedByPiston)
    }
}