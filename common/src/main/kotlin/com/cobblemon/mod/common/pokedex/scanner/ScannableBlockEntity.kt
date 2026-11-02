package com.cobblemon.mod.common.pokedex.scanner

interface ScannableBlockEntity {
    fun resolveBlockScan(): BlockScanData
}