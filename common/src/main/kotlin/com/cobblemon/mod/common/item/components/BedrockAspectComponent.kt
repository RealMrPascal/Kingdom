/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.item.components

import com.cobblemon.mod.common.CobblemonItemComponents
import com.cobblemon.mod.common.util.adapters.RegistryAccessResolver
import com.mojang.serialization.Codec
import io.netty.buffer.ByteBuf
import net.minecraft.core.registries.Registries
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.util.StringRepresentable
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import java.util.Locale.getDefault
import kotlin.jvm.optionals.getOrNull

class BedrockAspectComponent(val aspect: String) {
    enum class Type: StringRepresentable {
        HELD,
        COSMETIC;

        override fun toString(): String = name.lowercase(getDefault())
        override fun getSerializedName(): String = name.lowercase(getDefault())
    }

    companion object {
        val CODEC: Codec<BedrockAspectComponent> = Codec.STRING.xmap(
            { aspect -> BedrockAspectComponent(aspect) },
            { component -> component.aspect }
        )

        val PACKET_CODEC: StreamCodec<ByteBuf, BedrockAspectComponent> = ByteBufCodecs.fromCodec(CODEC)

        fun getAspect(stack: ItemStack, type: Type): String {
            val identifier = RegistryAccessResolver.getAccess()
                .registry(Registries.ITEM)
                .getOrNull()
                ?.getResourceKey(stack.item)
                ?.getOrNull()
                ?.location()
                ?.toString()
                ?: "minecraft:dirt"

            val item = identifier.replace("\\W".toRegex(), "-")

            return when (stack.has(CobblemonItemComponents.ASPECT)) {
                true -> {
                    val aspect = stack[CobblemonItemComponents.ASPECT]!!.aspect.replace("\\W".toRegex(), "-")
                    "${type}_${item}-${aspect}"
                }
                false -> "${type}_$item"
            }
        }

        fun setAspect(stack: ItemStack, aspect: String) = stack.also {
            it.set(CobblemonItemComponents.ASPECT, BedrockAspectComponent(aspect))
        }

        fun createStack(item: Item, aspect: String): ItemStack = item.defaultInstance.also {
            setAspect(it, aspect)
        }
    }
}
