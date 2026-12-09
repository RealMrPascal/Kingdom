/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.data

import com.cobblemon.mod.common.api.codec.CodecMapped
import com.cobblemon.mod.common.api.codec.MappedCodec
import com.cobblemon.mod.common.util.readString
import com.cobblemon.mod.common.util.writeString
import com.mojang.serialization.Codec
import net.minecraft.network.RegistryFriendlyByteBuf
import java.util.concurrent.ConcurrentHashMap

/**
 * A utility class to help give Codec support for map adapted class hierarchies.
 *
 * @author Hiroku
 * @since January 21st, 2023
 */
abstract class ArbitrarilyMappedSerializableCompanion<T : CodecMapped, K>(
    val keyFromString: (String) -> K,
    val stringFromKey: (K) -> String,
    val keyFromValue: (T) -> K
) {
    private val subtypes = ConcurrentHashMap<K, RegisteredSubtype<out T>>()
    private var initializingSubtypes = false
    @Volatile
    private var subtypesInitialized = false

    val codec: MappedCodec<T, K> = MappedCodec(
        codecRetriever = {
            ensureSubtypesInitialized()
            subtypes[it]!!.codec
        },
        keyFromString = keyFromString
    )

    protected open fun registerSubtypes() {}

    private fun ensureSubtypesInitialized() {
        if (!subtypesInitialized) {
            synchronized(this) {
                if (!subtypesInitialized && !initializingSubtypes) {
                    initializingSubtypes = true
                    try {
                        registerSubtypes()
                        subtypesInitialized = true
                    } finally {
                        initializingSubtypes = false
                    }
                }
            }
        }
    }

    fun <E : T> registerSubtype(key: K, clazz: Class<E>, codec: Codec<E>) {
        ensureSubtypesInitialized()
        subtypes[key] = RegisteredSubtype(clazz, codec)
    }

    fun writeToBuffer(buffer: RegistryFriendlyByteBuf, value: T) {
        val typeString = stringFromKey(keyFromValue(value))
        buffer.writeString(typeString)
        value.writeToBuffer(buffer)
    }

    fun readFromBuffer(buffer: RegistryFriendlyByteBuf): T {
        ensureSubtypesInitialized()
        val typeString = buffer.readString()
        val clazz = subtypes[keyFromString(typeString)]?.clazz ?: throw IllegalArgumentException("Unrecognized subtype: $typeString")
        val value = clazz.getDeclaredConstructor().newInstance()
        value.readFromBuffer(buffer)
        return value
    }
}

class RegisteredSubtype<T>(val clazz: Class<out T>, val codec: Codec<out T>)