/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.audio.condition

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.util.Mth

/**
 * A reusable snapshot of who and where the local player is, which [AudioCondition]s read from.
 * Holds only the player, level and positions; each condition derives the rest itself.
 *
 * Not thread-safe: client thread only. Positions are mutable and reused, so copy them if you need to keep them.
 */
class AudioContext {
	private var _player: LocalPlayer? = null
	private var _level: ClientLevel? = null
	private val feet = BlockPos.MutableBlockPos()
	private val eye = BlockPos.MutableBlockPos()

	val player: LocalPlayer get() = checkNotNull(_player) { "AudioContext not updated" }

	val level: ClientLevel get() = checkNotNull(_level) { "AudioContext not updated" }

	fun update(player: LocalPlayer, level: ClientLevel) {
		_player = player
		_level = level
		feet.set(player.blockPosition())
		eye.set(player.blockX, Mth.floor(player.eyeY), player.blockZ)
	}

	fun clear() {
		_player = null
		_level = null
	}

	fun feetPos(): BlockPos = feet

	fun eyePos(): BlockPos = eye

	companion object {
		fun capture(): AudioContext? {
			val mc = Minecraft.getInstance()
			val player = mc.player ?: return null
			val level = mc.level ?: return null
			return AudioContext().also { it.update(player, level) }
		}
	}
}
