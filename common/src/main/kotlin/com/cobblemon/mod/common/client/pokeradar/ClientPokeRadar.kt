/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.pokeradar

import com.cobblemon.mod.common.CobblemonSounds
import com.cobblemon.mod.common.pokeradar.PokeRadarConstants
import com.cobblemon.mod.common.pokeradar.PokeRadarState
import com.cobblemon.mod.common.pokeradar.RadarEntry
import com.cobblemon.mod.common.pokeradar.TrackingQuery
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.sounds.SoundEvent
import net.minecraft.util.Mth
import net.minecraft.world.phys.Vec3
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

object ClientPokeRadar {
	var state = PokeRadarState()
	private var cooldownEnd = 0L

	val results = mutableMapOf<Boolean, List<RadarEntry>>()
	var fishing = false
	var lureLevel = 0
	var sortAscending = false

	var draft: TrackingQuery? = null

	var trackingActive = false
		private set
	var targetFound = false
		private set
	private var targetIsNavpoint = false
	private var targetPos: Vec3? = null

	val cooldownSeconds
		get() = ((cooldownEnd - System.currentTimeMillis()) / 1000.0).let { Mth.ceil(it) }.coerceAtLeast(0)

	fun onSync(newState: PokeRadarState) {
		state = newState
		cooldownEnd = System.currentTimeMillis() + newState.cooldown
		trackingActive = newState.tracking
		if (!trackingActive) {
			targetFound = false
			targetPos = null
		}
	}

	fun onTrackingState(active: Boolean, found: Boolean, navpoint: Boolean, pos: Vec3) {
		if (found && !targetFound) playTrackingSound(CobblemonSounds.POKE_RADAR_LOCK_ON)
		if (targetFound && !found) playTrackingSound(CobblemonSounds.POKE_RADAR_POWER_DOWN)
		trackingActive = active
		state.tracking = active
		targetFound = found
		targetIsNavpoint = navpoint
		targetPos = pos.takeIf { found }
	}

	fun playUiSound(sound: SoundEvent) = Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(sound, 1F))

	private fun playTrackingSound(sound: SoundEvent) {
		if (!state.muted) playUiSound(sound)
	}

	// TODO: Placeholder Art
	fun spriteState(): Int {
		if (!trackingActive || !targetFound) return 0
		val pos = targetPos ?: return 0
		val player = Minecraft.getInstance().player ?: return 0
		val dx = pos.x - player.x
		val dz = pos.z - player.z
		val targetYaw = Math.toDegrees(atan2(-dx, dz))
		val relative = Mth.wrapDegrees(targetYaw - player.yRot)
		val side = if (relative > 0) 1 else 0
		val distance = if (targetIsNavpoint) sqrt(dx * dx + dz * dz) else pos.distanceTo(player.position())
		val direction = PokeRadarConstants.stepState(abs(relative), PokeRadarConstants.DIRECTION_STEPS)
		val distanceState = PokeRadarConstants.stepState(
			distance,
			if (targetIsNavpoint) PokeRadarConstants.NAVPOINT_DISTANCE_STEPS else PokeRadarConstants.POKEMON_DISTANCE_STEPS
		)
		return 1 + side * 16 + direction * 4 + distanceState
	}

	fun reset() {
		state = PokeRadarState()
		results.clear()
		draft = null
		cooldownEnd = 0
		trackingActive = false
		targetFound = false
		targetPos = null
	}
}
