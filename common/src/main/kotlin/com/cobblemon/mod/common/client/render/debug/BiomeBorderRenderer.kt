/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.render.debug

import com.cobblemon.mod.common.platform.events.PlatformEvents
import com.cobblemon.mod.common.platform.events.RenderEvent
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.core.Holder
import net.minecraft.core.QuartPos
import net.minecraft.util.Mth
import net.minecraft.world.level.biome.Biome

// TODO: Very Ugly implementation
object BiomeBorderRenderer {
	var enabled = false

	private const val RADIUS = 12
	private const val HALF_HEIGHT = 4
	private const val SIDE_OFFSET = 0.03F

	init {
		PlatformEvents.RENDER.subscribe { event ->
			if (!enabled || event.stage != RenderEvent.Stage.TRANSLUCENT) return@subscribe
			val camera = event.camera.position
			val buffers = Minecraft.getInstance().renderBuffers().bufferSource()
			render(event.poseStack, buffers, camera.x, camera.y, camera.z)
			buffers.endBatch(RenderType.lines())
		}
	}

	private fun render(poseStack: PoseStack, buffers: MultiBufferSource, camX: Double, camY: Double, camZ: Double) {
		val minecraft = Minecraft.getInstance()
		val level = minecraft.level ?: return
		val camera = minecraft.gameRenderer.mainCamera.blockPosition
		val cx = QuartPos.fromBlock(camera.x)
		val cy = QuartPos.fromBlock(camera.y)
		val cz = QuartPos.fromBlock(camera.z)
		val y0 = (QuartPos.toBlock(cy - HALF_HEIGHT) - camY).toFloat()
		val y1 = (QuartPos.toBlock(cy + HALF_HEIGHT + 1) - camY).toFloat()
		val lines = buffers.getBuffer(RenderType.lines())
		val pose = poseStack.last()

		for (qx in cx - RADIUS..cx + RADIUS) {
			for (qz in cz - RADIUS..cz + RADIUS) {
				val here = level.getNoiseBiome(qx, cy, qz)
				val bx = (QuartPos.toBlock(qx) - camX).toFloat()
				val bz = (QuartPos.toBlock(qz) - camZ).toFloat()

				val east = level.getNoiseBiome(qx + 1, cy, qz)
				if (!same(here, east)) {
					val x = bx + 4
					wall(lines, pose, x - SIDE_OFFSET, bz, x - SIDE_OFFSET, bz + 4, y0, y1, color(here))
					wall(lines, pose, x + SIDE_OFFSET, bz, x + SIDE_OFFSET, bz + 4, y0, y1, color(east))
				}
				val south = level.getNoiseBiome(qx, cy, qz + 1)
				if (!same(here, south)) {
					val z = bz + 4
					wall(lines, pose, bx, z - SIDE_OFFSET, bx + 4, z - SIDE_OFFSET, y0, y1, color(here))
					wall(lines, pose, bx, z + SIDE_OFFSET, bx + 4, z + SIDE_OFFSET, y0, y1, color(south))
				}
			}
		}
	}

	private fun same(a: Holder<Biome>, b: Holder<Biome>) = a.unwrapKey() == b.unwrapKey()

	private fun color(biome: Holder<Biome>): Int {
		val hash = biome.unwrapKey().map { it.location().hashCode() }.orElse(0)
		if (hash != null) {
			return Mth.hsvToRgb((hash and 0xFFFF) / 65536F, 0.8F, 1F)
		}
		return 0
	}

	private fun wall(
		lines: VertexConsumer,
		pose: PoseStack.Pose,
		x0: Float,
		z0: Float,
		x1: Float,
		z1: Float,
		y0: Float,
		y1: Float,
		rgb: Int
	) {
		line(lines, pose, x0, y0, z0, x0, y1, z0, rgb)
		line(lines, pose, x1, y0, z1, x1, y1, z1, rgb)
		var y = y0
		while (y <= y1 + 0.001F) {
			line(lines, pose, x0, y, z0, x1, y, z1, rgb)
			y += 4F
		}
	}

	private fun line(
		lines: VertexConsumer,
		pose: PoseStack.Pose,
		x0: Float,
		y0: Float,
		z0: Float,
		x1: Float,
		y1: Float,
		z1: Float,
		rgb: Int
	) {
		val nx = x1 - x0
		val ny = y1 - y0
		val nz = z1 - z0
		val length = Mth.sqrt(nx * nx + ny * ny + nz * nz)
		lines.addVertex(pose, x0, y0, z0).setColor(rgb or (0xFF shl 24))
			.setNormal(pose, nx / length, ny / length, nz / length)
		lines.addVertex(pose, x1, y1, z1).setColor(rgb or (0xFF shl 24))
			.setNormal(pose, nx / length, ny / length, nz / length)
	}
}
