/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://www.mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.gui.pc

import com.cobblemon.mod.common.api.storage.pc.PCPosition
import com.cobblemon.mod.common.pokemon.Pokemon

class PCMultiSelection private constructor(val entries: List<Entry>, private val keepsShape: Boolean) {
    data class Entry(val source: PCPosition, val pokemon: Pokemon, val column: Int, val row: Int)

    val origin: PCPosition = entries.first().let { PCPosition(it.source.box, it.source.slot - it.row * COLUMNS - it.column) }

    operator fun contains(pokemon: Pokemon) = entries.any { it.pokemon == pokemon }

    fun targets(destination: PCPosition): List<PCPosition>? {
        val destinationColumn = destination.slot % COLUMNS
        return entries.map { entry ->
            val slot = destination.slot + entry.row * COLUMNS + entry.column
            if (slot >= COLUMNS * ROWS || (keepsShape && destinationColumn + entry.column >= COLUMNS)) return null
            PCPosition(destination.box, slot)
        }
    }

    fun plus(position: PCPosition, pokemon: Pokemon) = of(entries.map { it.source to it.pokemon } + (position to pokemon))

    fun minus(pokemon: Pokemon) = of(entries.filter { it.pokemon != pokemon }.map { it.source to it.pokemon })

    companion object {
        const val COLUMNS = 6
        const val ROWS = 5

        fun of(slots: List<Pair<PCPosition, Pokemon>>): PCMultiSelection? {
            if (slots.isEmpty()) return null
            if (slots.all { it.first.box == slots.first().first.box }) {
                val minColumn = slots.minOf { it.first.slot % COLUMNS }
                val minRow = slots.minOf { it.first.slot / COLUMNS }
                val entries = slots.map { (position, pokemon) ->
                    Entry(position, pokemon, position.slot % COLUMNS - minColumn, position.slot / COLUMNS - minRow)
                }
                return PCMultiSelection(entries, keepsShape = true)
            }
            val entries = slots.sortedWith(compareBy({ it.first.box }, { it.first.slot }))
                .mapIndexed { index, (position, pokemon) -> Entry(position, pokemon, index % COLUMNS, index / COLUMNS) }
            return PCMultiSelection(entries, keepsShape = false)
        }
    }
}
