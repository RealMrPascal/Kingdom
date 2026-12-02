/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.neoforge.client.integration.appleskin

import com.cobblemon.mod.common.CobblemonItemComponents
import com.cobblemon.mod.common.client.CobblemonClient
import com.cobblemon.mod.common.item.PokePuffItem
import com.cobblemon.mod.common.item.interactive.PonigiriItem
import net.minecraft.world.food.FoodProperties
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.neoforge.common.NeoForge
import squeek.appleskin.api.event.FoodValuesEvent
import squeek.appleskin.api.event.HUDOverlayEvent
import java.util.Optional

object AppleSkinClientEventHandler {
    fun register() {
        NeoForge.EVENT_BUS.register(this)
    }

    @SubscribeEvent
    fun onHudLayerEvent(e: HUDOverlayEvent) {
        if (CobblemonClient.pokedexUsageContext.scanningGuiOpen) {
            e.isCanceled = true
        }
    }

    @SubscribeEvent
    fun onFoodValuesEvent(e: FoodValuesEvent) {
        if (e.itemStack.item is PokePuffItem) {
            val (nutrition, saturation) = (e.itemStack.item as PonigiriItem).getFoodValues(e.itemStack)
            e.defaultFoodProperties = FoodProperties(
                nutrition,
                saturation,
                false,
                (e.itemStack.item as PonigiriItem).getUseDuration(e.itemStack, e.player).toFloat(),
                Optional.empty(),
                listOf(),
            )
            if (e.itemStack.has(CobblemonItemComponents.FOOD)) {
                e.modifiedFoodProperties = FoodProperties(
                    nutrition,
                    saturation,
                    false,
                    (e.itemStack.item as PonigiriItem).getUseDuration(e.itemStack, e.player).toFloat(),
                    Optional.empty(),
                    listOf(),
                )
            }
        }
    }
}
