/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.sound.conditional

import com.cobblemon.mod.common.api.audio.condition.AudioContext
import com.cobblemon.mod.common.client.sound.conditional.ConditionalSoundContext.ctx
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel

/** One shared [AudioContext], refreshed at most once per game tick. */
object ConditionalSoundContext {
	private val ctx = AudioContext()
	private var level: ClientLevel? = null
	private var time = 0L

	/** Bumped whenever [ctx] is refreshed. */
	var version = 0
		private set

	fun current(): AudioContext? {
		val mc = Minecraft.getInstance() ?: return null
		val player = mc.player
		val level = mc.level
		if (player == null || level == null) {
			if (this.level != null) {
				this.level = null
				ctx.clear()
			}
			return null
		}
		if (level !== this.level || level.gameTime != time) {
			this.level = level
			time = level.gameTime
			ctx.update(player, level)
			version++
		}
		return ctx
	}
}
