/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.render.item.properties

import com.cobblemon.mod.common.CobblemonItemComponents
import com.cobblemon.mod.common.api.types.ElementalType
import com.cobblemon.mod.common.item.components.TMMoveComponent
import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.item.properties.select.SelectItemModelProperty
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.ItemDisplayContext
import net.minecraft.world.item.ItemStack

class ItemTMMoveType: SelectItemModelProperty<ElementalType>  {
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

    companion object {
        val VALUE_CODEC = ElementalType.BY_STRING_CODEC
        val TYPE = SelectItemModelProperty.Type.create<ItemTMMoveType, ElementalType>(MapCodec.unit { ItemTMMoveType() }, VALUE_CODEC)
    }
}