/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.render.block

import com.cobblemon.mod.common.CobblemonItems
import com.cobblemon.mod.common.api.tags.CobblemonItemTags
import com.cobblemon.mod.common.block.DisplayCaseBlock
import com.cobblemon.mod.common.block.entity.DisplayCaseBlockEntity
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState
import net.minecraft.client.renderer.feature.ModelFeatureRenderer
import net.minecraft.client.renderer.item.ItemModelResolver
import net.minecraft.client.renderer.item.ItemStackRenderState
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.BannerItem
import net.minecraft.world.item.BedItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemDisplayContext
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.CustomModelData
import net.minecraft.world.phys.Vec3
import com.cobblemon.mod.common.item.PokedexItem
import com.cobblemon.mod.common.item.PokeBallItem
import net.minecraft.world.level.Level

class DisplayCaseRenderer(ctx: BlockEntityRendererProvider.Context) : BlockEntityRenderer<DisplayCaseBlockEntity, BlockEntityRenderState> {
    private val itemModelResolver: ItemModelResolver = ctx.itemModelResolver()

    override fun createRenderState(): BlockEntityRenderState = DisplayCaseRenderState()

    override fun extractRenderState(
        blockEntity: DisplayCaseBlockEntity,
        renderState: BlockEntityRenderState,
        tickDelta: Float,
        cameraPos: Vec3,
        crumblingOverlay: ModelFeatureRenderer.CrumblingOverlay?
    ) {
        BlockEntityRenderState.extractBase(blockEntity, renderState, crumblingOverlay)
        if (renderState !is DisplayCaseRenderState) {
            return
        }

        renderState.itemState.clear()
        val level = blockEntity.level ?: return
        val stack = blockEntity.getStack().copy()
        if (stack.isEmpty) {
            return
        }

        renderState.positioningType = getPositioningType(stack, level)
        renderState.yRot = if (renderState.positioningType == PositioningType.MODEL) {
            blockEntity.blockState.getValue(DisplayCaseBlock.ITEM_DIRECTION).opposite.toYRot()
        } else {
            blockEntity.blockState.getValue(DisplayCaseBlock.ITEM_DIRECTION).toYRot()
        }
        itemModelResolver.updateForTopItem(renderState.itemState, stack, ItemDisplayContext.ON_SHELF, level, null, 0)
    }

    override fun submit(
        renderState: BlockEntityRenderState,
        poseStack: PoseStack,
        submitNodeCollector: SubmitNodeCollector,
        cameraRenderState: CameraRenderState
    ) {
        if (renderState !is DisplayCaseRenderState || renderState.itemState.isEmpty) {
            return
        }

        val posType = renderState.positioningType
        poseStack.pushPose()
        poseStack.translate(0.5F, 0.4F, 0.5F)
        poseStack.scale(posType.scaleX, posType.scaleY, posType.scaleZ)
        poseStack.translate(posType.transX, posType.transY, posType.transZ)
        poseStack.mulPose(Axis.YP.rotationDegrees(-renderState.yRot))
        poseStack.mulPose(Axis.YP.rotationDegrees(posType.rotY))
        renderState.itemState.submit(
            poseStack,
            submitNodeCollector,
            renderState.lightCoords,
            OverlayTexture.NO_OVERLAY,
            0
        )
        poseStack.popPose()
    }

    private fun getPositioningType(stack: ItemStack, world: Level): PositioningType {
        val previewState = ItemStackRenderState()
        itemModelResolver.updateForTopItem(previewState, stack, ItemDisplayContext.ON_SHELF, world, null, 0)
        return PositioningType.MODEL
    }

    enum class PositioningType(
        val scaleX: Float,
        val scaleY: Float,
        val scaleZ: Float,
        val transX: Float,
        val transY: Float,
        val transZ: Float,
        val rotY: Float = 0F
    ) {
        MODEL(0.375F, 0.375F, 0.375F, 0F, 0.25F, 0F)
    }
}

private class DisplayCaseRenderState : BlockEntityRenderState() {
    val itemState = ItemStackRenderState()
    var positioningType = DisplayCaseRenderer.PositioningType.MODEL
    var yRot = 0F
}
