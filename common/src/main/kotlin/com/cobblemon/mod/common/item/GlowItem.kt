/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.item

import com.cobblemon.mod.common.CobblemonSounds
import net.minecraft.sounds.SoundSource
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.SignApplicator
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.entity.SignBlockEntity
import net.minecraft.world.level.block.entity.SignText
import net.minecraft.world.level.block.entity.SignTextSlot

class GlowItem(block: Block, settings: Properties) : BlockItem(block, settings.useItemDescriptionPrefix()), SignApplicator {

    override fun tryApplyToSign(
        level: Level,
        sign: SignBlockEntity,
        slot: SignTextSlot,
        item: ItemStack,
        player: Player
    ): Boolean {
        if (sign.updateText({ signText: SignText? -> signText!!.withGlowingText(true) }, slot)) {
            level.playSound(
                null as Player?,
                sign.blockPos,
                CobblemonSounds.BRIGHT_POWDER_USE,
                SoundSource.BLOCKS,
                1.0f,
                1.0f
            )
            return true
        } else {
            return false
        }
    }

}