/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.render.layer

import com.cobblemon.mod.common.client.render.player.RecallArmAnimationTracker
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import net.minecraft.client.Minecraft
import net.minecraft.client.model.player.PlayerModel
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.entity.RenderLayerParent
import net.minecraft.client.renderer.entity.layers.RenderLayer
import net.minecraft.client.renderer.entity.state.AvatarRenderState
import net.minecraft.world.entity.HumanoidArm
import net.minecraft.world.phys.Vec3
import org.joml.Vector3f

class PlayerRecallBallRenderer(
    renderLayerParent: RenderLayerParent<AvatarRenderState, PlayerModel>
) :
    RenderLayer<AvatarRenderState, PlayerModel>(renderLayerParent) {

    override fun submit(
        poseStack: PoseStack,
        submitNodeCollector: SubmitNodeCollector,
        lightCoords: Int,
        state: AvatarRenderState,
        yRot: Float,
        xRot: Float
    ) {
        val anim = RecallArmAnimationTracker.get(state.id) ?: return
        val mc = Minecraft.getInstance()

        poseStack.pushPose()
        parentModel.translateToHand(state, HumanoidArm.RIGHT, poseStack)
        poseStack.mulPose(Axis.XP.rotationDegrees(-90F))
        poseStack.mulPose(Axis.YP.rotationDegrees(180F))
        poseStack.translate(0.0625, 0.125, -0.625)
        poseStack.scale(0.54F, -0.54F, -0.54F)
        poseStack.translate(0.0, 0.5, 0.0)
        poseStack.mulPose(Axis.YP.rotationDegrees(180F))

        RecallArmAnimationTracker.renderBall(anim, poseStack, submitNodeCollector, lightCoords, 0.0F)

        anim.ballState.locatorStates["beam"]?.let { beam ->
            poseStack.pushPose()
            poseStack.mulPose(beam.matrix)
            val offset = poseStack.last().pose().transformPosition(Vector3f(0F, 0.18F, -0.3F))
            poseStack.popPose()
            anim.beamOrigin = mc.gameRenderer.mainCamera.position().add(Vec3(offset))
        }
        poseStack.popPose()
    }
}
