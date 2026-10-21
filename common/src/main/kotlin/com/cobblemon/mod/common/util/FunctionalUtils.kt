/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.util

import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration

private data class Entry<R>(val value: R, val expiresAt: Instant?)

/**
 * When given a function, this returns a copy of the function that will
 * cache the output of the function for a given input.
 *
 * By using the ttl parameter, you may specify how long the output should
 * be cached for, otherwise if left null it will last indefinitely.
 *
 * @author landonjw
 */
fun <T, R> ((T) -> R).memoize(ttl: Duration? = null): (T) -> R {
    val cache = ConcurrentHashMap<T, Entry<R>>()
    var nextSweepAt = Instant.MIN

    return fn@{ input ->
        val now = Instant.now()
        // Just in case this ever scales up to a point where it has a significant performance hit on a hotpath, we'll limit it to the TTL.
        if (ttl != null && now.isAfter(nextSweepAt)) {
            cache.entries.removeIf { now.isAfter(it.value.expiresAt) }
            nextSweepAt = now.plusSeconds(ttl.inWholeSeconds)
        }
        val entry = cache[input]
        if (entry != null) {
            val isExpired = ttl != null && now.isAfter(entry.expiresAt)
            if (!isExpired) {
                return@fn entry.value
            }
        }

        val result = this(input)
        val expiry = if (ttl == null) null else now.plusSeconds(ttl.inWholeSeconds)
        cache[input] = Entry(value = result, expiresAt = expiry)
        return@fn result
    }
}