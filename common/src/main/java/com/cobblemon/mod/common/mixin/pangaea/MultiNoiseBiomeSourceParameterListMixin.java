/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.mixin.pangaea;

import com.cobblemon.mod.common.duck.BiomeLookupDuck;
import net.minecraft.core.HolderGetter;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the biome lookup a parameter list was decoded with. It belongs to the world being loaded, unlike any global
 * registry access, which may still be empty or belong to the previous world when the biome source is first used.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
@Mixin(MultiNoiseBiomeSourceParameterList.class)
public class MultiNoiseBiomeSourceParameterListMixin implements BiomeLookupDuck {
	@Unique
	private HolderGetter<Biome> cobblemon$biomes;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void cobblemon$keepBiomes(MultiNoiseBiomeSourceParameterList.Preset preset, HolderGetter<Biome> biomes, CallbackInfo ci) {
		this.cobblemon$biomes = biomes;
	}

	@Override
	public HolderGetter<Biome> cobblemon$getBiomes() {
		return this.cobblemon$biomes;
	}
}
