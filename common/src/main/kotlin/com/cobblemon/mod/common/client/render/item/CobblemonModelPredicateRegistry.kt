/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.render.item

import com.cobblemon.mod.common.CobblemonItemComponents
import com.cobblemon.mod.common.api.types.ElementalType
import com.cobblemon.mod.common.client.pot.CookingQuality
import com.cobblemon.mod.common.entity.fishing.PokeRodFishingBobberEntity
import com.cobblemon.mod.common.item.interactive.PokerodItem
import com.cobblemon.mod.common.util.cobblemonResource
import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty
import net.minecraft.client.renderer.item.properties.select.SelectItemModelProperty
import net.minecraft.resources.Identifier
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemDisplayContext
import net.minecraft.world.item.ItemStack

object CobblemonModelPredicateRegistry {
    object PonigiriOverlayProperty : SelectItemModelProperty<Identifier> {
        val TYPE = SelectItemModelProperty.Type.create(MapCodec.unit(this), Identifier.CODEC)

        override fun get(
            stack: ItemStack,
            world: ClientLevel?,
            entity: LivingEntity?,
            seed: Int,
            displayContext: ItemDisplayContext,
        ): Identifier? {
            val ingredientId = stack.get(CobblemonItemComponents.INGREDIENT)?.ingredientIds?.firstOrNull() ?: return null
            return if (ingredientId == cobblemonResource("rice")) null else ingredientId
        }

        override fun valueCodec() = Identifier.CODEC

        override fun type() = TYPE
    }

    object AprijuiceQualityProperty : SelectItemModelProperty<String> {
        val TYPE = SelectItemModelProperty.Type.create(MapCodec.unit(this), Codec.STRING)

        override fun get(
            stack: ItemStack,
            world: ClientLevel?,
            entity: LivingEntity?,
            seed: Int,
            displayContext: ItemDisplayContext,
        ): String? {
            val rideBoostsComponent = stack.get(CobblemonItemComponents.RIDE_BOOST) ?: return null
            if (rideBoostsComponent.boosts.isEmpty()) {
                return null
            }

            return when (rideBoostsComponent.getQuality()) {
                CookingQuality.MEDIUM -> "medium"
                CookingQuality.HIGH -> "high"
                CookingQuality.LOW -> null
            }
        }

        override fun valueCodec() = Codec.STRING

        override fun type() = TYPE
    }

    object ItemTMMoveType: SelectItemModelProperty<ElementalType>  {
        val VALUE_CODEC = ElementalType.BY_STRING_CODEC
        val TYPE = SelectItemModelProperty.Type.create<ItemTMMoveType, ElementalType>(MapCodec.unit { this }, VALUE_CODEC)

        override fun get(
            itemStack: ItemStack,
            level: ClientLevel?,
            owner: LivingEntity?,
            seed: Int,
            displayContext: ItemDisplayContext
        ): ElementalType? {
            val tmComponent = itemStack.get(CobblemonItemComponents.TM_MOVE)
            return tmComponent?.move?.elementalType
        }

        override fun valueCodec(): Codec<ElementalType> = VALUE_CODEC

        override fun type(): SelectItemModelProperty.Type<out SelectItemModelProperty<ElementalType>, ElementalType> = TYPE
    }
}
