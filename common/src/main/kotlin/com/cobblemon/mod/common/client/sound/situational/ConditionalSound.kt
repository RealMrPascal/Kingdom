/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.sound.situational

import com.cobblemon.mod.common.api.audio.AudioCondition
import com.cobblemon.mod.common.api.audio.AudioContext
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.resources.sounds.Sound
import net.minecraft.client.sounds.SoundEngine
import net.minecraft.client.sounds.WeighedSoundEvents
import net.minecraft.client.sounds.Weighted
import net.minecraft.util.RandomSource

/**
 * Internal: an entry added to a vanilla [WeighedSoundEvents]. Its weight is 0 while its conditions fail, so vanilla's
 * own weighted pick (WeighedSoundEvents#getSound) simply skips it. Client thread only.
 */
class ConditionalSound(
    private val gate: List<AudioCondition>,
    private val conditions: List<AudioCondition>,
    private val weight: Int,
    private val delegate: WeighedSoundEvents
) : Weighted<Sound> {
    private val unconditional = gate.isEmpty() && conditions.isEmpty()
    private var version = -1
    private var matched = false

    override fun getWeight(): Int = if (matches()) weight else 0

    override fun getSound(random: RandomSource): Sound = delegate.getSound(random)

    // The delegate is a registry entry itself, so vanilla already preloads it.
    override fun preloadIfRequired(engine: SoundEngine) {}

    private fun matches(): Boolean {
        if (unconditional) return true
        val ctx = SituationalContext.current() ?: return false
        // getWeight runs several times per pick; evaluate once per tick so the pick is consistent.
        if (version != SituationalContext.version) {
            version = SituationalContext.version
            matched = AudioCondition.all(gate, ctx) && AudioCondition.all(conditions, ctx)
        }
        return matched
    }
}

/** Internal: one shared [AudioContext], refreshed at most once per game tick. */
object SituationalContext {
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
