/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.render.entity

import com.cobblemon.mod.common.api.fishing.PokeRods
import com.cobblemon.mod.common.api.pokeball.PokeBalls
import com.cobblemon.mod.common.entity.fishing.PokeRodFishingBobberEntity
import com.cobblemon.mod.common.item.interactive.PokerodItem
import com.cobblemon.mod.common.util.cobblemonResource
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import com.mojang.math.Axis
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.culling.Frustum
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.FishingHookRenderer
import net.minecraft.client.renderer.entity.state.EntityRenderState
import net.minecraft.client.renderer.item.ItemModelResolver
import net.minecraft.client.renderer.item.ItemStackRenderState
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.util.Mth
import net.minecraft.world.entity.HumanoidArm
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemDisplayContext
import net.minecraft.world.item.ItemStack
import net.minecraft.world.phys.Vec3
import java.awt.Color

class PokeBobberRenderState : EntityRenderState() {
    var lineOriginOffset: Vec3 = Vec3.ZERO
    var lineColor = -0x1000000
    var randomPitch = 0F
    var randomYaw = 0F
    var spinAngle = 0F
    var baitOffsetX = 0.0
    var baitOffsetY = 0.0
    val ballItemState = ItemStackRenderState()
    val baitItemState = ItemStackRenderState()
}

class PokeBobberEntityRenderer(context: EntityRendererProvider.Context) : EntityRenderer<PokeRodFishingBobberEntity, PokeBobberRenderState>(context) {
    companion object {
        private val TEXTURE = cobblemonResource("textures/item/fishing/bobber_hook.png")
        private val LAYER = RenderTypes.entityCutout(TEXTURE)
    }

    private val itemModelResolver: ItemModelResolver = context.itemModelResolver

    override fun createRenderState() = PokeBobberRenderState()

    override fun shouldRender(
        entity: PokeRodFishingBobberEntity,
        frustum: Frustum,
        camX: Double,
        camY: Double,
        camZ: Double,
        partialTicks: Float
    ): Boolean {
        return super.shouldRender(entity, frustum, camX, camY, camZ, partialTicks) && entity.playerOwner != null
    }

    override fun affectedByCulling(entity: PokeRodFishingBobberEntity) = false

    override fun extractRenderState(entity: PokeRodFishingBobberEntity, renderState: PokeBobberRenderState, partialTick: Float) {
        super.extractRenderState(entity, renderState, partialTick)

        renderState.ballItemState.clear()
        renderState.baitItemState.clear()

        if (entity.tickCount <= 1) {
            entity.randomYaw = (-180 + Math.random() * 360).toFloat()
            entity.randomPitch = (-40 + Math.random() * 80).toFloat()
        }

        if (entity.state == PokeRodFishingBobberEntity.State.BOBBING && !entity.onGround()) {
            entity.randomPitch = Mth.lerp(0.04F, entity.randomPitch, 0F)
        }

        if (!entity.onGround()) {
            val stopRotationAge = 220
            val ageFactor = if (entity.tickCount < stopRotationAge) {
                if (entity.inOpenWater) {
                    1 + entity.tickCount / 15.0
                } else {
                    1 + entity.tickCount / 100.0
                }
            } else {
                Double.POSITIVE_INFINITY
            }
            val adjustedAgeFactor = if (ageFactor > 0) ageFactor else 1.0
            if (entity.tickCount < stopRotationAge) {
                entity.lastSpinAngle = (((entity.tickCount + partialTick) * 20 / adjustedAgeFactor) % 360).toFloat()
            }
        }

        renderState.randomPitch = entity.randomPitch
        renderState.randomYaw = entity.randomYaw
        renderState.spinAngle = entity.lastSpinAngle

        val player = entity.playerOwner
        renderState.lineOriginOffset = Vec3.ZERO
        if (player != null) {
            val swing: Float = player.getSwingAnimation(partialTick)
            val swing2 = Mth.sin((Mth.sqrt(swing) * Math.PI.toFloat()).toDouble())
            val playerPos = this.getPlayerHandPos(player, swing2, partialTick)
            val hookPos = entity.getPosition(partialTick).add(0.0, 0.25, 0.0)
            renderState.lineOriginOffset = playerPos.subtract(hookPos)
        }

        val rodId = entity.pokeRodId ?: Identifier.tryParse(entity.entityData.get(PokeRodFishingBobberEntity.POKEROD_ID))
        val rod = rodId?.let(PokeRods::getPokeRod)
        val pokeBall = rod?.let { PokeBalls.getPokeBall(it.pokeBallId) } ?: PokeBalls.POKE_BALL
        val ballStack = pokeBall.item.defaultInstance.copy()
        itemModelResolver.updateForTopItem(renderState.ballItemState, ballStack, ItemDisplayContext.GROUND, entity.level(), player, 0)

        val baitStack = entity.entityData.get(PokeRodFishingBobberEntity.POKEBOBBER_BAIT).copy()
        val berryAdjust = adjustBerry(baitStack)
        renderState.baitOffsetX = berryAdjust.first
        renderState.baitOffsetY = berryAdjust.second
        if (!baitStack.isEmpty) {
            itemModelResolver.updateForTopItem(renderState.baitItemState, baitStack, ItemDisplayContext.GROUND, entity.level(), player, 1)
        }

        renderState.lineColor = try {
            Color.decode(rod?.lineColor ?: "000000").rgb
        } catch (_: NumberFormatException) {
            -0x1000000
        }
    }

    override fun submit(
        renderState: PokeBobberRenderState,
        poseStack: PoseStack,
        submitNodeCollector: SubmitNodeCollector,
        cameraRenderState: CameraRenderState
    ) {
        poseStack.pushPose()
        poseStack.pushPose()
        poseStack.rotate(Axis.XN.rotationDegrees(renderState.randomPitch))
        poseStack.rotate(Axis.YN.rotationDegrees(renderState.randomYaw))
        poseStack.rotate(Axis.YN.rotationDegrees(renderState.spinAngle))
        poseStack.scale(0.7F, 0.7F, 0.7F)

        poseStack.pushPose()
        poseStack.translate(0.0F, -0.025F, 0.0F)
        submitNodeCollector.submitCustomGeometry(poseStack, LAYER) { pose, consumer ->
            renderHook(consumer, pose, renderState.lightCoords)
        }
        poseStack.popPose()

        if (!renderState.ballItemState.isEmpty) {
            renderState.ballItemState.submit(
                poseStack,
                submitNodeCollector,
                renderState.lightCoords,
                OverlayTexture.NO_OVERLAY,
                0
            )
        }

        if (!renderState.baitItemState.isEmpty) {
            poseStack.pushPose()
            poseStack.scale(0.8F, 0.8F, 0.8F)
            poseStack.translate(0.20 + renderState.baitOffsetX, -0.5 + renderState.baitOffsetY, 0.0)
            renderState.baitItemState.submit(
                poseStack,
                submitNodeCollector,
                renderState.lightCoords,
                OverlayTexture.NO_OVERLAY,
                0
            )
            poseStack.popPose()
        }

        poseStack.popPose()
        poseStack.translate(0.0F, -0.1F, 0.0F)
        val deltaX = renderState.lineOriginOffset.x.toFloat()
        val deltaY = renderState.lineOriginOffset.y.toFloat()
        val deltaZ = renderState.lineOriginOffset.z.toFloat()
        val lineWidth = Minecraft.getInstance().window.appropriateLineWidth
        submitNodeCollector.submitCustomGeometry(poseStack, RenderTypes.lines()) { pose, consumer ->
            for (segment in 0 until 16) {
                val start = fraction(segment, 16)
                val end = fraction(segment + 1, 16)
                stringVertex(renderState.lineColor, deltaX, deltaY, deltaZ, consumer, pose, start, end, lineWidth)
                stringVertex(renderState.lineColor, deltaX, deltaY, deltaZ, consumer, pose, end, start, lineWidth)
            }
        }

        poseStack.popPose()
        super.submit(renderState, poseStack, submitNodeCollector, cameraRenderState)
    }

    private fun getPlayerHandPos(player: Player, swing: Float, partialTicks: Float): Vec3 {
        val invert = if (FishingHookRenderer.getHoldingArm(player) === HumanoidArm.RIGHT) 1 else -1
        return if (entityRenderDispatcher.options.cameraType.isFirstPerson && player == Minecraft.getInstance().player) {
            val fov = entityRenderDispatcher.options.fov().get()
            val viewBobbingScale = 960.0 / fov
            val viewVec = entityRenderDispatcher.camera!!
                .getNearPlane(fov.toFloat())
                .getPointOnPlane(invert * 0.525F, -0.1F)
                .scale(viewBobbingScale)
                .yRot(swing * 0.5f)
                .xRot(-swing * 0.7f)
            player.getEyePosition(partialTicks).add(viewVec)
        } else {
            val ownerYRot = Mth.lerp(partialTicks, player.yBodyRotO, player.yBodyRot) * (Math.PI / 180.0).toFloat()
            val sin = Mth.sin(ownerYRot.toDouble()).toDouble()
            val cos = Mth.cos(ownerYRot.toDouble()).toDouble()
            val playerScale: Float = player.scale
            val rightOffset = invert * 0.35 * playerScale
            val forwardOffset = 0.8 * playerScale
            val yOffset = if (player.isCrouching) -0.1875f else 0.0f
            player.getEyePosition(partialTicks)
                .add(
                    -cos * rightOffset - sin * forwardOffset,
                    yOffset - 0.45 * playerScale,
                    -sin * rightOffset + cos * forwardOffset
                )
        }
    }

    private fun adjustBerry(berryBait: ItemStack): Pair<Double, Double> {
        return when (BuiltInRegistries.ITEM.getKey(berryBait.item).toString()) {
            "wacan_berry" -> Pair(0.03, 0.0)
            "cheri_berry" -> Pair(0.03, 0.0)
            else -> Pair(0.0, 0.0)
        }
    }

    private fun renderHook(buffer: VertexConsumer, pose: PoseStack.Pose, light: Int) {
        val scale = 0.75F
        val shiftHook = 0.045F

        vertex(buffer, pose, light, (1.0F - 0.0F) * scale + 0.125F + shiftHook, 0.0F * scale + 0.125F, 0, 1)
        vertex(buffer, pose, light, (1.0F - 1.0F) * scale + 0.125F + shiftHook, 0.0F * scale + 0.125F, 1, 1)
        vertex(buffer, pose, light, (1.0F - 1.0F) * scale + 0.125F + shiftHook, 1.0F * scale + 0.125F, 1, 0)
        vertex(buffer, pose, light, (1.0F - 0.0F) * scale + 0.125F + shiftHook, 1.0F * scale + 0.125F, 0, 0)

        vertex(buffer, pose, light, (1.0F - 0.0F) * scale + 0.125F + shiftHook, 1.0F * scale + 0.125F, 0, 0)
        vertex(buffer, pose, light, (1.0F - 1.0F) * scale + 0.125F + shiftHook, 1.0F * scale + 0.125F, 1, 0)
        vertex(buffer, pose, light, (1.0F - 1.0F) * scale + 0.125F + shiftHook, 0.0F * scale + 0.125F, 1, 1)
        vertex(buffer, pose, light, (1.0F - 0.0F) * scale + 0.125F + shiftHook, 0.0F * scale + 0.125F, 0, 1)
    }

    private fun vertex(buffer: VertexConsumer, pose: PoseStack.Pose, light: Int, x: Float, y: Float, u: Int, v: Int) {
        buffer
            .addVertex(pose, x - 0.5F, y - 0.5F, 0.0F)
            .setColor(-1)
            .setUv(u.toFloat(), v.toFloat())
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light)
            .setNormal(pose, 0.0F, 1.0F, 0.0F)
    }

    private fun stringVertex(
        color: Int,
        xa: Float,
        ya: Float,
        za: Float,
        stringBuffer: VertexConsumer,
        stringPose: PoseStack.Pose,
        aa: Float,
        nexta: Float,
        width: Float
    ) {
        val x = xa * aa
        val y = ya * (aa * aa + aa) * 0.5f + 0.25f
        val z = za * aa
        var nx = xa * nexta - x
        var ny = ya * (nexta * nexta + nexta) * 0.5f + 0.25f - y
        var nz = za * nexta - z
        val length = Mth.sqrt(nx * nx + ny * ny + nz * nz)
        nx /= length
        ny /= length
        nz /= length
        stringBuffer.addVertex(stringPose, x, y, z).setColor(color).setNormal(stringPose, nx, ny, nz)
            .setLineWidth(width)
    }

    private fun fraction(i: Int, steps: Int): Float {
        return i.toFloat() / steps
    }
}
