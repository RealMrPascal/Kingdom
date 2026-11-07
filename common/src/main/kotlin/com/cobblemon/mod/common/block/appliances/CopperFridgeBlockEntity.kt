package com.cobblemon.mod.common.block.appliances

import com.cobblemon.mod.common.CobblemonBlockEntities
import com.cobblemon.mod.common.CobblemonNetwork.sendPacket
import com.cobblemon.mod.common.net.messages.client.effect.SpawnSnowstormParticlePacket
import com.cobblemon.mod.common.util.cobblemonResource
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.Container
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3
import net.minecraft.world.ticks.ContainerSingleItem

class CopperFridgeBlockEntity(val pos: BlockPos, val state: BlockState) : BlockEntity(
    CobblemonBlockEntities.COPPER_FRIDGE, pos, state
), ContainerSingleItem.BlockContainerSingleItem {

    private var item: ItemStack = Items.AIR.defaultInstance
    var timer: Int = -1

    fun processTick() {
        val serverLevel = level as? ServerLevel ?: return

        if (item.`is`(Items.ICE) && serverLevel.gameTime % 20L == 0L) {
            val facing = state.getValue(CopperFridgeBlock.FACING)
            val particlePosition = Vec3(
                pos.x + 0.5 + facing.stepX * 0.55,
                pos.y + 1.0,
                pos.z + 0.5 + facing.stepZ * 0.55
            )
            val packet = SpawnSnowstormParticlePacket(cobblemonResource("rotomfridge_doorready"), particlePosition)

            serverLevel.players()
                .filter { it.distanceToSqr(particlePosition.x, particlePosition.y, particlePosition.z) <= 32.0 * 32.0 }
                .forEach { it.sendPacket(packet) }
        }

        if (!serverLevel.getBlockState(pos).getValue(CopperFridgeBlock.POWERED)) return
        if (timer > 0) timer--
        if (timer == 0 && item.item == Items.WATER_BUCKET) {
            theItem = Items.ICE.defaultInstance
            timer = -1
        }
    }

    override fun getContainerBlockEntity() = this
    override fun getTheItem() = item

    override fun setTheItem(item: ItemStack) {
        this.item = item
        level?.updateNeighborsAt(pos, state.block)
    }

    override fun canTakeItem(target: Container, slot: Int, stack: ItemStack): Boolean {
        return stack.item == Items.ICE
    }

    companion object {
        internal val TICKER = BlockEntityTicker<CopperFridgeBlockEntity> { level, pos, state, entity ->
            if (!level.isClientSide) {
                entity.processTick()
            }
        }
    }
}