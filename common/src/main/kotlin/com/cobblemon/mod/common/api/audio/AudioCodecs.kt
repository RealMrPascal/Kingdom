/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.audio

import com.mojang.datafixers.util.Either
import com.mojang.serialization.Codec

object AudioCodecs {
	val STRING_OR_LIST: Codec<List<String>> = Codec.either(Codec.STRING.listOf(), Codec.STRING)
		.xmap({ e -> e.map({ it }, { listOf(it) }) }, { Either.left(it) })
}
