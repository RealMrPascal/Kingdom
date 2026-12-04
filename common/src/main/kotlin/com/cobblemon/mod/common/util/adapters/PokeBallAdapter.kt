/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.util.adapters

import com.cobblemon.mod.common.api.pokeball.catching.CatchRateModifier
import com.cobblemon.mod.common.api.spawning.detail.PossibleHeldItem
import com.cobblemon.mod.common.pokeball.PokeBall
import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.mojang.serialization.Codec
import com.mojang.serialization.JsonOps
import net.minecraft.client.renderer.item.ItemProperties
import net.minecraft.core.component.DataComponentMap
import net.minecraft.resources.ResourceLocation
import java.awt.Color
import java.lang.reflect.Type
import kotlin.jvm.optionals.getOrNull

/**
 * A JSON deserializer for [PokeBall].
 *
 * @author Gito
 * @since October 28th, 2026
 */
object PokeBallAdapter : JsonDeserializer<PokeBall> {
    override fun deserialize(json: JsonElement, tp: Type, ctx: JsonDeserializationContext): PokeBall {
        json as JsonObject

        val beamColor: Color = when(json.has("beam_color")) {
            true -> Color.decode(json.get("beam_color").asString)
            false -> Color.RED
        }

        val properties: PokeBall.PokeBallProperties = when(json.has("item_properties")) {
            true -> ctx.deserialize(json.get("item_properties"), PokeBall.PokeBallProperties::class.java)
            false -> PokeBall.PokeBallProperties()
        }

        return PokeBall(
            catchRateModifier = ctx.deserialize(json.get("modifier"), CatchRateModifier::class.java),
            effects = listOf(),
            itemProperties = properties,
            waterDragValue = tryParse(json.get("water_drag"), Codec.FLOAT),
            model2d = tryParse(json.get("model_2d"), ResourceLocation.CODEC),
            model3d = tryParse(json.get("model_3d"), ResourceLocation.CODEC),
            throwPower = tryParse(json.get("throw_power"), Codec.FLOAT),
            ancient = if (json.has("ancient")) json.get("ancient").asBoolean else false,
            beamColor = beamColor,
        )
    }

    private fun <T> tryParse(json: JsonElement, codec: Codec<T>): T {
        return runCatching { JsonOps.INSTANCE.withDecoder(codec).apply(json).result().getOrNull()!!.first }.getOrThrow()
    }
}
