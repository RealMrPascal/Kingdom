/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea

import com.cobblemon.mod.common.api.pangaea.biome.BiomePlacement
import com.cobblemon.mod.common.api.pangaea.biome.placement.HeightRange
import com.mojang.datafixers.util.Pair
import net.minecraft.world.level.biome.Climate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BiomeSelectorTest {
	private val any = Climate.Parameter.span(-2F, 2F)
	private val everywhere = Climate.ParameterPoint(any, any, any, any, any, any, 0L)
	private val target = Climate.target(0F, 0F, 0F, 0F, 0F, 0F)

	private fun selector(vararg ours: Pair<BiomePlacement, String>) =
		BiomeSelector(listOf(Pair.of(everywhere, "vanilla")), ours.toList())

	@Test
	fun `height limited biome only wins inside its range`() {
		val selector = selector(Pair.of(BiomePlacement(BiomePlacement.OVERWORLD, everywhere, HeightRange(max = 0)), "cave"))
		assertEquals("cave", selector.select(target, -32))
		assertEquals("cave", selector.select(target, 0))
		assertEquals("vanilla", selector.select(target, 4))
		assertEquals("vanilla", selector.select(target, null))
	}

	@Test
	fun `unlimited biome wins at any height and when the height is unknown`() {
		val selector = selector(Pair.of(BiomePlacement(BiomePlacement.OVERWORLD, everywhere), "ours"))
		assertEquals("ours", selector.select(target, 100))
		assertEquals("ours", selector.select(target, null))
	}
}
