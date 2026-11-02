package com.cobblemon.mod.common.pokedex.scanner

import net.minecraft.network.chat.MutableComponent

data class BlockScanData(
    val frames: MutableSet<Frame> = mutableSetOf()
)

data class Frame(
    val slot: Int,
    val text: MutableComponent,
    val scale: Float? = null
)