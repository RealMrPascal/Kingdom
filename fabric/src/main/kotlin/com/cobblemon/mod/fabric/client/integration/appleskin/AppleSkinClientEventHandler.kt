/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.fabric.client.integration.appleskin

import com.cobblemon.mod.common.CobblemonItemComponents
import com.cobblemon.mod.common.client.CobblemonClient
import com.cobblemon.mod.common.item.interactive.PonigiriItem
import net.minecraft.world.food.FoodProperties
import squeek.appleskin.api.AppleSkinApi
import squeek.appleskin.api.event.FoodValuesEvent
import squeek.appleskin.api.event.HUDOverlayEvent
import java.util.Optional

class AppleSkinClientEventHandler: AppleSkinApi {
    override fun registerEvents() {
        HUDOverlayEvent.Exhaustion.EVENT.register(::checkIsScanning)
        HUDOverlayEvent.Saturation.EVENT.register(::checkIsScanning)
        HUDOverlayEvent.HealthRestored.EVENT.register(::checkIsScanning)
        HUDOverlayEvent.HungerRestored.EVENT.register(::checkIsScanning)
        FoodValuesEvent.EVENT.register(::deriveFoodValues)
    }

    private fun checkIsScanning(e: HUDOverlayEvent) {
        if (CobblemonClient.pokedexUsageContext.scanningGuiOpen) {
            e.isCanceled = true
        }
    }

    private fun deriveFoodValues(e: FoodValuesEvent) {
        if (e.itemStack.item is PonigiriItem) {
            val (nutrition, saturation) = (e.itemStack.item as PonigiriItem).getFoodValues(e.itemStack)
            e.defaultFoodComponent = FoodProperties(
                nutrition,
                saturation,
                false,
                (e.itemStack.item as PonigiriItem).getUseDuration(e.itemStack, e.player).toFloat(),
                Optional.empty(),
                listOf(),
            )
            if (e.itemStack.has(CobblemonItemComponents.FOOD)) {
                e.modifiedFoodComponent = FoodProperties(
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
