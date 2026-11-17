/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.render.block

import com.cobblemon.mod.common.CobblemonBlocks
import com.cobblemon.mod.common.block.appliances.oven.CopperOvenBlock
import com.cobblemon.mod.common.block.appliances.oven.CopperOvenBlockEntity
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider
import net.minecraft.core.Direction
import net.minecraft.world.item.ItemDisplayContext
import net.minecraft.world.level.block.HorizontalDirectionalBlock
import net.minecraft.world.phys.Vec3

class CopperOvenBlockEntityRenderer(ctx: BlockEntityRendererProvider.Context) : BlockEntityRenderer<CopperOvenBlockEntity> {

    override fun render(
        blockEntity: CopperOvenBlockEntity,
        partialTick: Float,
        matrices: PoseStack,
        bufferSource: MultiBufferSource,
        packedLight: Int,
        packedOverlay: Int
    ) {
        val blockState = if (blockEntity.level != null) blockEntity.blockState
            else CobblemonBlocks.COPPER_OVEN.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH)

        // Items are only visible when open, so why bother rendering otherwise
        if (blockState.getValue(CopperOvenBlock.COOKING) != CopperOvenBlock.CookingState.OPEN) return

        val seasonings = blockEntity.items.subList(CopperOvenBlockEntity.SEASONING_SLOTS.first, CopperOvenBlockEntity.SEASONING_SLOTS.last + 1)
        val direction = blockState.getValue(HorizontalDirectionalBlock.FACING)
        val yRot = direction.toYRot() + if (direction == Direction.WEST || direction == Direction.EAST) 0F else 180F
        val facingRadians = Math.toRadians(yRot.toDouble())
        val sinFacing = kotlin.math.sin(facingRadians)
        val cosFacing = kotlin.math.cos(facingRadians)
        fun rotateOffset(x: Double, z: Double) = Vec3(
            x * cosFacing + z * sinFacing,
            0.0,
            z * cosFacing - x * sinFacing
        )
        val seasoning1Offset = rotateOffset(0.1, 0.2)
        val seasoning2Offset = rotateOffset(-0.1, 0.2)
        val seasoning3Offset = rotateOffset(0.0, 0.0)

        // Seasoning 1
        matrices.pushPose()
        matrices.translate(0.5 + seasoning1Offset.x, 0.13, 0.5 + seasoning1Offset.z)
        matrices.scale(0.15f, 0.15f, 0.15f)
        matrices.mulPose(Axis.YP.rotationDegrees(yRot))
        matrices.mulPose(Axis.XP.rotationDegrees(-90f))
        matrices.mulPose(Axis.ZP.rotationDegrees(225f))
        Minecraft.getInstance().itemRenderer.renderStatic(
            seasonings[0],
            ItemDisplayContext.NONE,
            packedLight,
            packedOverlay,
            matrices,
            bufferSource,
            blockEntity.level,
            0
        )
        matrices.popPose()

        // Seasoning 2
        matrices.pushPose()
        matrices.translate(0.5 + seasoning2Offset.x, 0.13, 0.5 + seasoning2Offset.z)
        matrices.scale(0.15f, 0.15f, 0.15f)
        matrices.mulPose(Axis.YP.rotationDegrees(yRot))
        matrices.mulPose(Axis.XP.rotationDegrees(-90f))
        matrices.mulPose(Axis.ZP.rotationDegrees(135f))
        Minecraft.getInstance().itemRenderer.renderStatic(
            seasonings[1],
            ItemDisplayContext.NONE,
            packedLight,
            packedOverlay,
            matrices,
            bufferSource,
            blockEntity.level,
            0
        )
        matrices.popPose()

        // Seasoning 3
        matrices.pushPose()
        matrices.translate(0.5 + seasoning3Offset.x, 0.13, 0.5 + seasoning3Offset.z)
        matrices.scale(0.15f, 0.15f, 0.15f)
        matrices.mulPose(Axis.YP.rotationDegrees(yRot))
        matrices.mulPose(Axis.XP.rotationDegrees(-90f))
        matrices.mulPose(Axis.ZP.rotationDegrees(180f))
        Minecraft.getInstance().itemRenderer.renderStatic(
            seasonings[2],
            ItemDisplayContext.NONE,
            packedLight,
            packedOverlay,
            matrices,
            bufferSource,
            blockEntity.level,
            0
        )
        matrices.popPose()

//        blockEntity.items.subList(CopperOvenBlockEntity.SEASONING_SLOTS.first, CopperOvenBlockEntity.SEASONING_SLOTS.last + 1).forEachIndexed { index, stack ->
//            matrices.pushPose()
//
//            val direction = blockState.getValue(HorizontalDirectionalBlock.FACING)
//            val dirOffset = when (direction) {
//                Direction.NORTH -> Vec3(0.0, 0.0, 0.1)
//                Direction.SOUTH -> Vec3(0.0, 0.0, -0.1)
//                Direction.EAST -> Vec3(-0.1, 0.0, 0.0)
//                Direction.WEST -> Vec3(0.1, 0.0, 0.0)
//                else -> Vec3.ZERO
//            }
//            val yRot = direction.toYRot() + if(direction == Direction.WEST || direction == Direction.EAST) 0F else 180F
//
//            matrices.translate(0.5 + dirOffset.x,0.15 + (index * 0.03), 0.5 + dirOffset.z)
//            matrices.mulPose(Axis.YP.rotationDegrees(yRot))
//            matrices.mulPose(Axis.ZP.rotationDegrees(180F))
//            matrices.mulPose(Axis.XP.rotationDegrees(90F))
//            matrices.scale(0.2F, 0.4F, 0.4F)
//
//            Minecraft.getInstance().itemRenderer.renderStatic(
//                stack,
//                ItemDisplayContext.NONE,
//                packedLight,
//                packedOverlay,
//                matrices,
//                bufferSource,
//                blockEntity.level,
//                0
//            )
//
//            matrices.popPose()
//        }
    }

}