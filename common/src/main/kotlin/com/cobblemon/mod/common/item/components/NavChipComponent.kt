/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.item.components

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import io.netty.buffer.ByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec

/** The location stored on a Nav Chip. */
data class NavChipComponent(
    val title: String,
    val x: Int,
    val z: Int,
    val color: Int,
    val dimension: String
) {
    companion object {
        val CODEC: Codec<NavChipComponent> = RecordCodecBuilder.create { builder ->
            builder.group(
                Codec.STRING.optionalFieldOf("title", "").forGetter { it.title },
                Codec.INT.fieldOf("x").forGetter { it.x },
                Codec.INT.fieldOf("z").forGetter { it.z },
                Codec.INT.optionalFieldOf("color", 0).forGetter { it.color },
                Codec.STRING.optionalFieldOf("dimension", "minecraft:overworld").forGetter { it.dimension }
            ).apply(builder, ::NavChipComponent)
        }

        val PACKET_CODEC: StreamCodec<ByteBuf, NavChipComponent> = ByteBufCodecs.fromCodec(CODEC)
    }
}
