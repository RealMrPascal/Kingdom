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
import com.cobblemon.mod.common.util.sendParticlesServer
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundSource
import net.minecraft.world.Container
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3
import net.minecraft.world.ticks.ContainerSingleItem
import kotlin.random.Random

class CopperFridgeBlockEntity(val pos: BlockPos, val state: BlockState) : BlockEntity(
    CobblemonBlockEntities.COPPER_FRIDGE, pos, state
), ContainerSingleItem.BlockContainerSingleItem {

    private var item: ItemStack = Items.AIR.defaultInstance
    var timer: Int = -1

    fun processTick() {
        val serverLevel = level as? ServerLevel ?: return

        if (item.`is`(Items.ICE)) {
            val facing = state.getValue(CopperFridgeBlock.FACING)
            val particlePosition = Vec3(
                pos.x + 0.5,
                pos.y + 1.5,
                pos.z + 0.5
            )
            val rotation = when (facing) {
                Direction.NORTH -> 180F
                Direction.EAST -> 90F
                Direction.SOUTH -> 0F
                Direction.WEST -> 270F
                else -> 0F
            }
//            val packet = SpawnSnowstormParticlePacket(cobblemonResource("rotomfridge_doorready"), particlePosition, rotation)

//            serverLevel.players()
//                .filter { it.distanceToSqr(particlePosition.x, particlePosition.y, particlePosition.z) <= 32.0 * 32.0 }
//                .forEach { it.sendPacket(packet) }
        } else if (item.`is`(Items.WATER_BUCKET) && serverLevel.gameTime % 15L == 0L) {
            val blockPos = if (serverLevel.getBlockState(pos.below()).`is`(Blocks.AIR)) pos
                else if (serverLevel.getBlockState(pos.below(2)).`is`(Blocks.AIR)) pos.below()
                else null

            blockPos?.let {
                val pos = Vec3(
                    blockPos.x + Random.nextDouble(0.1, 0.9),
                    blockPos.y - 0.1,
                    blockPos.z + Random.nextDouble(0.1, 0.9)
                )
                serverLevel.sendParticlesServer(ParticleTypes.DRIPPING_WATER, pos, 5, Vec3.ZERO, 1.0)
            }
        }

        if (!serverLevel.getBlockState(pos).getValue(CopperFridgeBlock.POWERED)) return
        if (timer > 0) timer--
        if (timer == 0 && item.item == Items.WATER_BUCKET) {
            theItem = Items.ICE.defaultInstance
            (level as? ServerLevel)?.playSound(null, pos, CobblemonSounds.FRIDGE_FROST, SoundSource.BLOCKS, 1.0f, 1.0f)
            timer = -1
        }
    }

    override fun getContainerBlockEntity() = this
    override fun getTheItem() = item

    override fun setTheItem(item: ItemStack) {
        this.item = item
        level?.updateNeighborsAt(pos, state.block)
        setChanged()
    }

    override fun canTakeItem(target: Container, slot: Int, stack: ItemStack): Boolean {
        return stack.item == Items.ICE
    }

    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        if (!theItem.isEmpty) {
            tag.put("Item", theItem.save(registries))
        }
        tag.putInt("Timer", timer)
    }

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        theItem = if (tag.contains("Item")) {
            ItemStack.parse(registries, tag.get("Item")).orElse(ItemStack.EMPTY)
        } else {
            ItemStack.EMPTY
        }
        timer = if (tag.contains("Timer")) tag.getInt("Timer") else -1
    }

    companion object {
        internal val TICKER = BlockEntityTicker<CopperFridgeBlockEntity> { level, pos, state, entity ->
            if (!level.isClientSide) {
                entity.processTick()
            }
        }
    }
}