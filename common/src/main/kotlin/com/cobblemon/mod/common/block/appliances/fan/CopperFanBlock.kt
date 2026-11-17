/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.block.appliances.fan

import com.cobblemon.mod.common.CobblemonSounds
import com.cobblemon.mod.common.client.sound.BlockEntitySoundTracker
import com.cobblemon.mod.common.client.sound.instances.CancellableSoundInstance
import com.cobblemon.mod.common.util.rotateShape
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundSource
import net.minecraft.util.RandomSource
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelAccessor
import net.minecraft.world.level.block.*
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING
import net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.level.material.FluidState
import net.minecraft.world.level.material.Fluids
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.Shapes
import net.minecraft.world.phys.shapes.VoxelShape
//TODO: All the Fan appliance stuff
open class CopperFanBlock(settings: Properties) : HorizontalDirectionalBlock(settings), SimpleWaterloggedBlock {

    companion object {
        val CODEC: MapCodec<CopperFanBlock> = RecordCodecBuilder.mapCodec {
            it.group(propertiesCodec()).apply(it, ::CopperFanBlock) }
        val WALL = BooleanProperty.create("wall")
        val POWER = BlockStateProperties.POWER
        val PUSH = BooleanProperty.create("push")

        val FLOOR_HITBOX = Shapes.or(
            Shapes.box(0.0625, 0.125, 0.4375, 0.9375, 1.0, 0.5625),
            Shapes.box(0.375, 0.0, 0.375, 0.625, 0.125, 0.625))
        val WALL_HITBOX = Shapes.box(0.0625, 0.0625, 0.875, 0.9375, 0.9375, 1.0)
    }

    init {
        registerDefaultState(stateDefinition.any()
            .setValue(HORIZONTAL_FACING, Direction.NORTH)
            .setValue(WATERLOGGED, false)
            .setValue(WALL, false)
            .setValue(POWER, 0)
            .setValue(PUSH, true) //If True, fan pushes entities, If False, fan is cosmetic only
        )
    }

    override fun useWithoutItem(
        state: BlockState,
        level: Level,
        pos: BlockPos,
        player: Player,
        hitResult: BlockHitResult
    ): InteractionResult {
        if (!level.isClientSide) {
            level.setBlockAndUpdate(pos, state.setValue(PUSH, !state.getValue(PUSH)))
            if (state.getValue(PUSH)) {
                level.playSound(null, pos, CobblemonSounds.FAN_START, SoundSource.BLOCKS)
            } else {
                level.playSound(null, pos, CobblemonSounds.FAN_STOP, SoundSource.BLOCKS)
            }
        }
        return InteractionResult.SUCCESS
    }

    override fun codec(): MapCodec<CopperFanBlock> = CODEC

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(HORIZONTAL_FACING, WATERLOGGED, WALL, POWER, PUSH)
    }

    override fun getFluidState(blockState: BlockState): FluidState? = if (blockState.getValue(WATERLOGGED)) Fluids.WATER.getSource(false) else super.getFluidState(blockState)

    override fun updateShape(state: BlockState, direction: Direction, neighborState: BlockState, world: LevelAccessor, pos: BlockPos, neighborPos: BlockPos): BlockState {
        if (state.getValue(WATERLOGGED)) {
            world.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(world))
        }
        return if (state.getValue(HORIZONTAL_FACING).opposite == direction && !state.canSurvive(world, pos)) Blocks.AIR.defaultBlockState()
        else super.updateShape(state, direction, neighborState, world, pos, neighborPos)
    }

    override fun getCollisionShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape {
        val direction = state.getValue(HORIZONTAL_FACING)
        return if (state.getValue(WALL)) {
            rotateShape(Direction.NORTH, direction, WALL_HITBOX)
        } else {
            rotateShape(Direction.NORTH, direction, FLOOR_HITBOX)
        }
    }

    override fun neighborChanged(
        state: BlockState,
        level: Level,
        pos: BlockPos,
        neighborBlock: Block,
        neighborPos: BlockPos,
        movedByPiston: Boolean
    ) {
        val power = level.getBestNeighborSignal(pos)
        if (power != state.getValue(POWER)) {
            level.setBlock(pos, state.setValue(POWER, power), UPDATE_CLIENTS)
            if (power > 0) {
                level.scheduleTick(pos, this, 1)
            }
        }
    }

    override fun tick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        val facing = state.getValue(HORIZONTAL_FACING)
        val power = state.getValue(POWER)

        if (power == 0) {
            if (BlockEntitySoundTracker.isActive(pos, CobblemonSounds.FAN_BLOW.location)) {
                BlockEntitySoundTracker.stop(pos, CobblemonSounds.FAN_BLOW.location)
            }
            return
        }

        val sound = CancellableSoundInstance(
            sound = CobblemonSounds.FAN_BLOW,
            pos = pos,
            repeat = true
        )

        if (!BlockEntitySoundTracker.isActive(pos, CobblemonSounds.FAN_BLOW.location)) {
                BlockEntitySoundTracker.play(pos, sound)
        }

        if (state.getValue(PUSH)) {
            val area = AABB(pos.relative(facing)).expandTowards(
                facing.stepX.toDouble() * (power - 1),
                0.0,
                facing.stepZ.toDouble() * (power - 1)
            )
            val entities = level.getEntities(null, area)
            val pushForce = 0.05
            entities.forEach { entity ->
                val motion = entity.deltaMovement
                entity.setDeltaMovement(
                    motion.x + facing.stepX * pushForce,
                    motion.y,
                    motion.z + facing.stepZ * pushForce
                )
                entity.hurtMarked = true
            }
        }

        level.scheduleTick(pos, this, 1)
    }

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape {
        return getCollisionShape(state, level, pos, context)
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState? {
        val fluidState = context.level.getFluidState(context.clickedPos)
        val face = context.clickedFace
        val wall = face.axis != Direction.Axis.Y
        val power = context.level.getBestNeighborSignal(context.clickedPos)
        val state = super.getStateForPlacement(context)
            ?.setValue(HORIZONTAL_FACING, if (wall) face else context.horizontalDirection.opposite)
            ?.setValue(WATERLOGGED, fluidState.type === Fluids.WATER)
            ?.setValue(WALL, wall)
            ?.setValue(POWER, power)
            ?: return null

        context.level.scheduleTick(context.clickedPos, this, 1) // Tick to check if there's power
        return state.takeIf { it.canSurvive(context.level, context.clickedPos) }
    }

    override fun onRemove(
        state: BlockState,
        level: Level,
        pos: BlockPos,
        newState: BlockState,
        movedByPiston: Boolean
    ) {
        if (BlockEntitySoundTracker.isActive(pos, CobblemonSounds.FAN_BLOW.location)) {
            BlockEntitySoundTracker.stop(pos, CobblemonSounds.FAN_BLOW.location)
        }
    }
}