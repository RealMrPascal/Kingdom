/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.audio

import com.cobblemon.mod.common.Cobblemon
import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.MapCodec
import net.minecraft.resources.ResourceLocation

/**
 * A client-side check against the local player's situation, used to filter situational audio playlists and entries.
 *
 * Implementations must be allocation-free in [test]: it runs on the client thread during music selection
 * and ambient ticking.
 */
interface AudioCondition {

    /** Returns true when this condition holds for [ctx]. */
    fun test(ctx: AudioContext): Boolean

    /** The registered type of this condition, used as the `"type"` field in JSON. */
    fun type(): ConditionType<*>

    companion object {
        /** Dispatch codec on the `"type"` field. Lazy so that conditions can nest other conditions. */
        val CODEC: Codec<AudioCondition> = Codec.lazyInitialized {
            ConditionType.CODEC.dispatch("type", AudioCondition::type) { it.codec }
        }

        /** Codec for a JSON array of conditions. */
        val LIST_CODEC: Codec<List<AudioCondition>> = CODEC.listOf()

        /** True when every condition passes (true for an empty list). Short-circuits. */
        fun all(conditions: List<AudioCondition>, ctx: AudioContext): Boolean {
            for (i in 0 until conditions.size) if (!conditions[i].test(ctx)) return false
            return true
        }

        /** True when at least one condition passes (false for an empty list). Short-circuits. */
        fun any(conditions: List<AudioCondition>, ctx: AudioContext): Boolean {
            for (i in 0 until conditions.size) if (conditions[i].test(ctx)) return true
            return false
        }
    }
}

/**
 * A registered kind of [AudioCondition].
 *
 * @property id The id written in JSON. Ids without a namespace resolve to `cobblemon`.
 * @property codec Codec for the condition's other fields.
 */
data class ConditionType<T : AudioCondition>(val id: ResourceLocation, val codec: MapCodec<T>) {
    companion object {
        private val REGISTRY = HashMap<ResourceLocation, ConditionType<*>>()

        /**
         * Registers a condition type. Must be called before resource packs load (mod init).
         *
         * @throws IllegalStateException if [id] is already registered.
         */
        fun <T : AudioCondition> register(id: ResourceLocation, codec: MapCodec<T>): ConditionType<T> {
            val type = ConditionType(id, codec)
            check(REGISTRY.putIfAbsent(id, type) == null) { "Duplicate audio condition type: $id" }
            return type
        }

        /** Looks up a registered type, or null. */
        fun get(id: ResourceLocation): ConditionType<*>? = REGISTRY[id]

        /** Codec reading a type id; a bare name such as `"biome"` means `cobblemon:biome`. */
        val CODEC: Codec<ConditionType<*>> = Codec.STRING.comapFlatMap({ raw ->
            val id = ResourceLocation.tryParse(if (':' in raw) raw else "${Cobblemon.MODID}:$raw")
            val type = id?.let { REGISTRY[it] }
            if (type != null) DataResult.success(type) else DataResult.error { "Unknown audio condition type '$raw'" }
        }, { it.id.toString() })
    }
}
