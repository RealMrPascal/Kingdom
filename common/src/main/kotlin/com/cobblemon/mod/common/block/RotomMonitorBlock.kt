/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.block

import com.cobblemon.mod.common.CobblemonBlocks
import com.cobblemon.mod.common.CobblemonSounds
import com.cobblemon.mod.common.block.DamagedMonitorBlock.Companion.HITBOX_EAST
import com.cobblemon.mod.common.block.DamagedMonitorBlock.Companion.HITBOX_NORTH
import com.cobblemon.mod.common.block.DamagedMonitorBlock.Companion.HITBOX_SOUTH
import com.cobblemon.mod.common.block.DamagedMonitorBlock.Companion.HITBOX_WEST
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.HorizontalDirectionalBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape

class RotomMonitorBlock(settings: Properties) : Block(settings), PokemonDisguiseBlock {

    companion object {
        val OVERLAY: BooleanProperty = BooleanProperty.create("overlay")
    }

    init {
        registerDefaultState(stateDefinition.any()
            .setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH)
            .setValue(MonitorBlock.SCREEN, MonitorBlock.MonitorScreen.OFF)
            .setValue(OVERLAY, true)
        )
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState? {
        return defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, context.horizontalDirection)
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block?, BlockState?>) {
        builder.add(HorizontalDirectionalBlock.FACING)
        builder.add(MonitorBlock.SCREEN)
        builder.add(OVERLAY)
    }

    override fun attack(state: BlockState, level: Level, pos: BlockPos, player: Player) {
        if (!level.isClientSide && !player.isCreative) {
            spawnPokemon(level, pos, state, player as ServerPlayer)
        }
        return super.attack(state, level, pos, player)
    }

    override fun getShape(
        state: BlockState,
        level: BlockGetter,
        pos: BlockPos,
        context: CollisionContext
    ): VoxelShape {
        return when (state.getValue(HorizontalDirectionalBlock.FACING)) {
            Direction.WEST -> HITBOX_WEST
            Direction.EAST -> HITBOX_EAST
            Direction.SOUTH -> HITBOX_SOUTH
            else -> HITBOX_NORTH
        }
    }

    override fun useWithoutItem(
        state: BlockState,
        level: Level,
        pos: BlockPos,
        player: Player,
        hitResult: BlockHitResult
    ): InteractionResult {
        return if (player is ServerPlayer) {
            spawnPokemon(level, pos, state, player)
        } else {
            InteractionResult.SUCCESS
        }
    }

    override fun getLevelRange(state: BlockState) = 35..60
    override fun getPokemonArgs(state: BlockState) = "rotom"
    override fun getSpawnSound(state: BlockState) = CobblemonSounds.ROTOM_SPAWN
    override fun getOffset(state: BlockState): Vec3 {
        val normal = state.getValue(HORIZONTAL_FACING).opposite.normal
        return Vec3(normal.x.toDouble(), 0.5, normal.z.toDouble())
    }

    override fun getReplacementBlock(originalState: BlockState): BlockState =
        CobblemonBlocks.MONITOR.defaultBlockState()
            .setValue(HorizontalDirectionalBlock.FACING, originalState.getValue(HorizontalDirectionalBlock.FACING))
            .setValue(MonitorBlock.NATURAL, true)

    override fun getPokemonFacing(state: BlockState): Direction = state.getValue(HORIZONTAL_FACING).opposite
}