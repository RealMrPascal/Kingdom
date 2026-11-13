/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.block.dispenser

import com.cobblemon.mod.common.block.SaccharineLeafBlock
import com.cobblemon.mod.common.block.SaccharineLogBlock
import com.cobblemon.mod.common.block.SaccharineLogSlatheredBlock
import com.cobblemon.mod.common.block.appliances.fridge.CopperFridgeBlock
import com.cobblemon.mod.common.mixin.accessor.DispenserBlockAccessor
import net.minecraft.core.dispenser.DispenseItemBehavior
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.item.Item
import net.minecraft.world.item.Items
import net.minecraft.world.item.alchemy.PotionContents
import net.minecraft.world.item.alchemy.Potions
import net.minecraft.world.level.block.DispenserBlock

object DispenserBehaviorRegistry {
    private val behaviors = mutableMapOf<Item, DispenseItemBehavior>()

    fun register(items: List<Item>, behaviorProvider: (Item) -> DispenseItemBehavior) {
        register(behaviorProvider, items = items)
    }

    fun register(vararg behaviorProviders: (Item) -> DispenseItemBehavior, items: List<Item>) {
        for (item in items) {
            val providedBehaviors = behaviorProviders.map { provider -> provider(item) }

            val existingLocal = behaviors[item]
            if (existingLocal is ChainedDispenseItemBehavior) {
                providedBehaviors.forEach { existingLocal.add(it) }
                continue
            }

            val currentRegistered = getCurrentRegisteredBehavior(item)
            if (currentRegistered is ChainedDispenseItemBehavior) {
                behaviors[item] = currentRegistered
                providedBehaviors.forEach { currentRegistered.add(it) }
                continue
            }

            val base = currentRegistered ?: DispenseItemBehavior.NOOP
            val chained = ChainedDispenseItemBehavior(base)
            providedBehaviors.forEach { chained.add(it) }

            behaviors[item] = chained
            DispenserBlock.registerBehavior(item, chained)
        }
    }

    private fun getCurrentRegisteredBehavior(item: Item): DispenseItemBehavior? {
        return try {
            val map = DispenserBlockAccessor.getItemBehaviors()
            map[item]
        } catch (t: Throwable) {
            DispenseItemBehavior.LOGGER.error("Failed to read existing dispenser behaviors via mixin accessor", t)
            null
        }
    }

    fun registerDispenserBehaviors() {
        register(
            { SaccharineLogSlatheredBlock.createBehavior() },
            items = listOf(
                PotionContents.createItemStack(
                    Items.POTION,
                    Potions.WATER
                ).item
            )
        )
        register(
            { SaccharineLogBlock.createBehavior() },
            items = listOf(Items.HONEY_BOTTLE)
        )
        register(
            { item -> SaccharineLeafBlock.createBehavior(item) },
            items = listOf(
                Items.HONEY_BOTTLE,
                PotionContents.createItemStack(
                    Items.POTION,
                    Potions.WATER
                ).item
            )
        )
        register(
            { dispenseWaterBucketIntoFridge() },
            items = listOf(Items.WATER_BUCKET)
        )
    }

    private fun dispenseWaterBucketIntoFridge(): DispenseItemBehavior =
        DispenseItemBehavior { source, stack ->
            val level = source.level
            val pos = source.pos.relative(source.state.getValue(DispenserBlock.FACING))
            val fridge = level.getBlockState(pos).block as? CopperFridgeBlock

            if (fridge == null) {
                stack
            } else {
                val fridgeEntity = fridge.getBlockEntity(level, pos)
                if (!fridgeEntity.theItem.isEmpty) {
                    stack
                } else {
                    fridgeEntity.theItem = Items.WATER_BUCKET.defaultInstance
                    fridgeEntity.timer = 100
                    level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0f, 1.0f)
                    Items.BUCKET.defaultInstance
                }
            }
        }
}