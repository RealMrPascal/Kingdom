/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.duck;

import net.minecraft.core.HolderGetter;
import net.minecraft.world.level.biome.Biome;

/**
 * Duck for a multi-noise parameter list that remembers the biome lookup it was built from, so Pangaea biomes are
 * added from the same registry as the vanilla biomes of that list.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
public interface BiomeLookupDuck {
	HolderGetter<Biome> cobblemon$getBiomes();
}
