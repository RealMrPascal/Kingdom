/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.block

import com.cobblemon.mod.common.CobblemonBlockEntities
import com.cobblemon.mod.common.api.multiblock.MultiblockBlock
import com.cobblemon.mod.common.api.multiblock.MultiblockEntity
import com.cobblemon.mod.common.block.entity.FossilMultiblockEntity
import com.cobblemon.mod.common.block.multiblock.FossilMultiblockBuilder
import com.mojang.serialization.MapCodec
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.util.StringRepresentable
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.ItemInteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.BaseEntityBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.HorizontalDirectionalBlock
import net.minecraft.world.level.block.Rotation
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.level.block.state.properties.EnumProperty
import net.minecraft.world.level.pathfinder.PathComputationType
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.Shapes
import net.minecraft.world.phys.shapes.VoxelShape

class MonitorBlock(settings: Properties) : MultiblockBlock(settings) {
    init {
        registerDefaultState(stateDefinition.any()
            .setValue(HORIZONTAL_FACING, Direction.NORTH)
            .setValue(SCREEN, MonitorScreen.OFF)
            .setValue(NATURAL, false)
        )

    }

    override fun createMultiBlockEntity(
        pos: BlockPos,
        state: BlockState
    ): FossilMultiblockEntity {
        return FossilMultiblockEntity(
            pos, state, FossilMultiblockBuilder(pos)
        )
    }

    override fun codec(): MapCodec<out BaseEntityBlock> {
        return CODEC
    }

    override fun getStateForPlacement(blockPlaceContext: BlockPlaceContext): BlockState {
        return defaultBlockState().setValue(HORIZONTAL_FACING, blockPlaceContext.horizontalDirection)
    }

    override fun useWithoutItem(
        state: BlockState,
        level: Level,
        pos: BlockPos,
        player: Player,
        hit: BlockHitResult
    ): InteractionResult {
        val entity = level.getBlockEntity(pos) as? FossilMultiblockEntity ?: return InteractionResult.PASS
        return entity.handleUseWithoutItem(state, level, pos, player)
    }

    override fun useItemOn(
        stack: ItemStack,
        state: BlockState,
        level: Level,
        pos: BlockPos,
        player: Player,
        hand: InteractionHand,
        hit: BlockHitResult
    ): ItemInteractionResult {
        val entity = level.getBlockEntity(pos) as? FossilMultiblockEntity
            ?: return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION
        val result = entity.handleUseItem(stack, state, level, pos, player, hand)
        if (result == ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION) {
            return if (entity.handleUseWithoutItem(state, level, pos, player).consumesAction()) {
                ItemInteractionResult.sidedSuccess(level.isClientSide)
            } else {
                ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
            }
        }
        return result
    }

    override fun onRemove(state: BlockState, level: Level, pos: BlockPos, newState: BlockState, movedByPiston: Boolean) {
        if (state.block != newState.block && !level.isClientSide && !movedByPiston) {
            val entity = level.getBlockEntity(pos) as? FossilMultiblockEntity
            entity?.dropDisk(level, pos, state)
        }
        super.onRemove(state, level, pos, newState, movedByPiston)
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(HORIZONTAL_FACING)
        builder.add(SCREEN)
        builder.add(NATURAL)
    }

    override fun hasAnalogOutputSignal(state: BlockState): Boolean {
        // TODO: return false if not attached to a multiblock structure
        return true
    }

    override fun getAnalogOutputSignal(state: BlockState, world: Level, pos: BlockPos): Int {
        val monitorEntity = world.getBlockEntity(pos) as? MultiblockEntity
        val multiBlockEntity = monitorEntity?.multiblockStructure
        if(multiBlockEntity != null) {
            return multiBlockEntity.getAnalogOutputSignal(state, world, pos)
        }
        return 0
    }

    override fun getShape(
        state: BlockState,
        blockGetter: BlockGetter,
        pos: BlockPos,
        collisionContext: CollisionContext
    ): VoxelShape {
        return when (state.getValue(HorizontalDirectionalBlock.FACING)) {
            Direction.WEST -> HITBOX_WEST
            Direction.EAST -> HITBOX_EAST
            Direction.SOUTH -> HITBOX_SOUTH
            else -> HITBOX_NORTH
        }
    }

    override fun <T: BlockEntity?> getTicker(level: Level, state: BlockState, type: BlockEntityType<T>): BlockEntityTicker<T>? {
        return if (type == CobblemonBlockEntities.FOSSIL_MULTIBLOCK) {
            FossilMultiblockEntity.TICKER as BlockEntityTicker<T>
        } else {
            null
        }
    }

    @Deprecated("Deprecated in Java")
    override fun rotate(state: BlockState, rotation: Rotation): BlockState {
        return state.setValue(HORIZONTAL_FACING, rotation.rotate(state.getValue(HORIZONTAL_FACING)))
    }

    @Deprecated("Deprecated in Java")
    override fun isPathfindable(state: BlockState, type: PathComputationType): Boolean {
        return false
    }

    companion object {
        val CODEC = simpleCodec(::MonitorBlock)

        //0 is off
        val SCREEN = EnumProperty.create("screen", MonitorScreen::class.java)
        val NATURAL = BooleanProperty.create("natural")
        val HITBOX_SOUTH = Shapes.or(
            Shapes.box(0.0625, 0.0, 0.0625, 0.9375, 0.375, 0.9375),
            Shapes.box(0.0625, 0.875, 0.0625, 0.9375, 1.0, 0.9375),
            Shapes.box(0.8125, 0.375, 0.0625, 0.9375, 0.875, 0.9375),
            Shapes.box(0.1875, 0.375, 0.125, 0.8125, 0.875, 0.9375),
            Shapes.box(0.0625, 0.375, 0.0625, 0.1875, 0.875, 0.9375)
        )
        val HITBOX_NORTH = Shapes.or(
            Shapes.box(0.0625, 0.0, 0.0625, 0.9375, 0.375, 0.9375),
            Shapes.box(0.0625, 0.875, 0.0625, 0.9375, 1.0, 0.9375),
            Shapes.box(0.0625, 0.375, 0.0625, 0.1875, 0.875, 0.9375),
            Shapes.box(0.1875, 0.375, 0.0625, 0.8125, 0.875, 0.875),
            Shapes.box(0.8125, 0.375, 0.0625, 0.9375, 0.875, 0.9375)
        )
        val HITBOX_EAST = Shapes.or(
            Shapes.box(0.0625, 0.0, 0.0625, 0.9375, 0.375, 0.9375),
            Shapes.box(0.0625, 0.875, 0.0625, 0.9375, 1.0, 0.9375),
            Shapes.box(0.0625, 0.375, 0.0625, 0.9375, 0.875, 0.1875),
            Shapes.box(0.125, 0.375, 0.1875, 0.9375, 0.875, 0.8125),
            Shapes.box(0.0625, 0.375, 0.8125, 0.9375, 0.875, 0.9375)
        )
        val HITBOX_WEST = Shapes.or(
            Shapes.box(0.0625, 0.0, 0.0625, 0.9375, 0.375, 0.9375),
            Shapes.box(0.0625, 0.875, 0.0625, 0.9375, 1.0, 0.9375),
            Shapes.box(0.0625, 0.375, 0.8125, 0.9375, 0.875, 0.9375),
            Shapes.box(0.0625, 0.375, 0.1875, 0.875, 0.875, 0.8125),
            Shapes.box(0.0625, 0.375, 0.0625, 0.9375, 0.875, 0.1875)
        )
    }
    enum class MonitorScreen : StringRepresentable {
        OFF,
        BLUE_PROGRESS_1,
        BLUE_PROGRESS_2,
        BLUE_PROGRESS_3,
        BLUE_PROGRESS_4,
        BLUE_PROGRESS_5,
        BLUE_PROGRESS_6,
        BLUE_PROGRESS_7,
        BLUE_PROGRESS_8,
        BLUE_PROGRESS_9,
        GREEN_PROGRESS_9,
        TM_NORMAL,
        TM_FIRE,
        TM_WATER,
        TM_GRASS,
        TM_ELECTRIC,
        TM_ICE,
        TM_FIGHTING,
        TM_POISON,
        TM_GROUND,
        TM_FLYING,
        TM_PSYCHIC,
        TM_BUG,
        TM_ROCK,
        TM_GHOST,
        TM_DRAGON,
        TM_DARK,
        TM_STEEL,
        TM_FAIRY,
        MUSIC,
        PORYGON_GRID,
        PORYGON_GLITCHING;


        override fun getSerializedName(): String = this.name.lowercase()
    }
}
