/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.item

import com.cobblemon.mod.common.CobblemonItemComponents
import com.cobblemon.mod.common.api.text.gray
import com.cobblemon.mod.common.pokeradar.Navpoint
import com.cobblemon.mod.common.util.lang
import net.minecraft.network.chat.Component
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag

/** Blank, written and encrypted Nav Chips. Equipped by right-clicking them onto a Poké Radar in the inventory. */
class NavChipItem(val encrypted: Boolean) : CobblemonItem(Properties().stacksTo(1)) {

    override fun appendHoverText(stack: ItemStack, context: TooltipContext, tooltip: MutableList<Component>, type: TooltipFlag) {
        val chip = stack.get(CobblemonItemComponents.NAV_CHIP)
        when {
            chip == null -> tooltip.add(lang("item.nav_chip.blank").gray())
            encrypted -> tooltip.add(lang("item.nav_chip.title", Navpoint.HIDDEN_TITLE).gray())
            else -> {
                tooltip.add(lang("item.nav_chip.title", chip.title).gray())
                tooltip.add(lang("item.nav_chip.coordinates", chip.x, chip.z).gray())
                tooltip.add(lang("item.nav_chip.color", Component.translatable("color.minecraft.${DyeColor.byId(chip.color).getName()}")).gray())
            }
        }
    }
}
