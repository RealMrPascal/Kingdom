/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.audio

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.core.Holder
import net.minecraft.resources.ResourceKey
import net.minecraft.util.Mth
import net.minecraft.world.level.Level
import net.minecraft.world.level.LightLayer
import net.minecraft.world.level.biome.Biome
import net.minecraft.world.level.levelgen.Heightmap

/**
 * A reusable, mutable snapshot of the local player's situation that [AudioCondition]s are tested against.
 *
 * Values are computed lazily on first access and cached until the next [update]. Instances are not thread-safe
 * and must only be used on the client thread. Positions returned here are mutable and reused: copy them if you
 * need to keep them.
 */
class AudioContext {
    private var _player: LocalPlayer? = null
    private var _level: ClientLevel? = null
    private val feet = BlockPos.MutableBlockPos()
    private val eye = BlockPos.MutableBlockPos()

    private var computed = 0
    private var biome: Holder<Biome>? = null
    private var timeOfDay = 0
    private var skyAccess = false
    private var depth = 0
    private var blockLight = 0
    private var skyLight = 0
    private var combinedLight = 0

    /** The local player. Only valid after [update]. */
    val player: LocalPlayer get() = checkNotNull(_player) { "AudioContext not updated" }

    /** The client level. Only valid after [update]. */
    val level: ClientLevel get() = checkNotNull(_level) { "AudioContext not updated" }

    /** Re-targets this context and clears all cached values. */
    fun update(player: LocalPlayer, level: ClientLevel) {
        _player = player
        _level = level
        feet.set(player.blockPosition())
        eye.set(player.blockX, Mth.floor(player.eyeY), player.blockZ)
        computed = 0
        biome = null
    }

    /** Drops references to the player and level (e.g. when leaving a world). */
    fun clear() {
        _player = null
        _level = null
        biome = null
        computed = 0
    }

    /** Block position of the player's feet. */
    fun feetPos(): BlockPos = feet

    /** Block position of the player's eyes. */
    fun eyePos(): BlockPos = eye

    /** Biome at the player's feet. */
    fun biome(): Holder<Biome> = biome ?: level.getBiome(feet).also { biome = it }

    /** Current dimension key. */
    fun dimension(): ResourceKey<Level> = level.dimension()

    /** Time of day in ticks, 0 to 23999 (0 = sunrise-ish, 6000 = noon, 18000 = midnight). */
    fun timeOfDay(): Int {
        if (computed and TIME == 0) { timeOfDay = Math.floorMod(level.dayTime, 24000L).toInt(); computed = computed or TIME }
        return timeOfDay
    }

    /** Whether the sky is visible straight up from the player's eyes. */
    fun hasSkyAccess(): Boolean {
        if (computed and SKY == 0) { skyAccess = level.canSeeSky(eye); computed = computed or SKY }
        return skyAccess
    }

    /** Blocks between the world surface (WORLD_SURFACE heightmap, synced to clients) and the player's eyes. Negative above ground. */
    fun depthBelowSurface(): Int {
        if (computed and DEPTH == 0) { depth = level.getHeight(Heightmap.Types.WORLD_SURFACE, eye.x, eye.z) - eye.y; computed = computed or DEPTH }
        return depth
    }

    /** Block light (torches etc.) at the player's eyes, 0 to 15. */
    fun blockLight(): Int {
        if (computed and BLOCK_LIGHT == 0) { blockLight = level.getBrightness(LightLayer.BLOCK, eye); computed = computed or BLOCK_LIGHT }
        return blockLight
    }

    /** Raw sky light at the player's eyes, 0 to 15, ignoring time of day. */
    fun skyLight(): Int {
        if (computed and SKY_LIGHT == 0) { skyLight = level.getBrightness(LightLayer.SKY, eye); computed = computed or SKY_LIGHT }
        return skyLight
    }

    /** Max of block light and sky light darkened by time of day/weather, 0 to 15. */
    fun combinedLight(): Int {
        if (computed and COMBINED_LIGHT == 0) { combinedLight = level.getMaxLocalRawBrightness(eye); computed = computed or COMBINED_LIGHT }
        return combinedLight
    }

    /** Whether it is raining (true while thundering too). */
    fun isRaining(): Boolean = level.isRaining

    /** Whether it is thundering. */
    fun isThundering(): Boolean = level.isThundering

    /** Whether the player's eyes are under water. */
    fun isUnderWater(): Boolean = player.isUnderWater

    companion object {
        private const val TIME = 1
        private const val SKY = 2
        private const val DEPTH = 4
        private const val BLOCK_LIGHT = 8
        private const val SKY_LIGHT = 16
        private const val COMBINED_LIGHT = 32

        /** Creates a fresh context for the local player, or null when not in a world. Allocates; not for hot paths. */
        fun capture(): AudioContext? {
            val mc = Minecraft.getInstance()
            val player = mc.player ?: return null
            val level = mc.level ?: return null
            return AudioContext().also { it.update(player, level) }
        }
    }
}
