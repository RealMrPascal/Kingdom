/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.item

import com.cobblemon.mod.common.api.text.gray
import com.cobblemon.mod.common.client.gui.pokeradar.PokeRadarGUI
import com.cobblemon.mod.common.client.pokeradar.PokeRadarType
import com.cobblemon.mod.common.pokeradar.PokeRadarManager
import com.cobblemon.mod.common.util.lang
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResultHolder
import net.minecraft.world.entity.SlotAccess
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.ClickAction
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.ItemUtils
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.ItemContainerContents
import net.minecraft.world.level.Level

class PokeRadarItem(val type: PokeRadarType) : CobblemonItem(Properties().stacksTo(1)) {

	companion object {
		fun getChip(radar: ItemStack): ItemStack =
			radar.get(DataComponents.CONTAINER)?.nonEmptyItemsCopy()?.firstOrNull() ?: ItemStack.EMPTY

		fun setChip(radar: ItemStack, chip: ItemStack) {
			if (chip.isEmpty) radar.remove(DataComponents.CONTAINER)
			else radar.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(listOf(chip.copyWithCount(1))))
		}

		fun heldRadar(player: Player): ItemStack? =
			InteractionHand.entries.map(player::getItemInHand).firstOrNull { it.item is PokeRadarItem }
	}

	override fun use(level: Level, player: Player, usedHand: InteractionHand): InteractionResultHolder<ItemStack> {
		if (level.isClientSide) {
			PokeRadarGUI.open(type)
		}
		return InteractionResultHolder.sidedSuccess(player.getItemInHand(usedHand), level.isClientSide)
	}

	override fun overrideOtherStackedOnMe(
		radar: ItemStack,
		cursor: ItemStack,
		slot: Slot,
		clickAction: ClickAction,
		player: Player,
		slotAccess: SlotAccess
	): Boolean {
		if (clickAction != ClickAction.SECONDARY || !slot.allowModification(player)) return false
		val equipped = getChip(radar)

		if (cursor.isEmpty) {
			if (equipped.isEmpty) return false
			setChip(radar, ItemStack.EMPTY)
			slotAccess.set(equipped)
			player.playSound(SoundEvents.ITEM_FRAME_REMOVE_ITEM, 0.8F, 1F)
			return true
		}

		if (cursor.item !is NavChipItem) return false
		setChip(radar, cursor)
		cursor.shrink(1)
		if (!equipped.isEmpty) slotAccess.set(equipped)
		player.playSound(SoundEvents.ITEM_FRAME_ADD_ITEM, 0.8F, 1F)
		if (player is ServerPlayer) {
			PokeRadarManager.importChip(player, getChip(radar))
		}
		return true
	}

	override fun onDestroyed(itemEntity: ItemEntity) {
		ItemUtils.onContainerDestroyed(itemEntity, listOf(getChip(itemEntity.item)).filterNot { it.isEmpty })
	}

	override fun appendHoverText(
		stack: ItemStack,
		context: TooltipContext,
		tooltip: MutableList<Component>,
		type: TooltipFlag
	) {
		val chip = getChip(stack)
		tooltip.add(
			if (chip.isEmpty) lang("item.poke_radar.no_chip").gray()
			else lang("item.poke_radar.chip", chip.hoverName).gray()
		)
	}
}
