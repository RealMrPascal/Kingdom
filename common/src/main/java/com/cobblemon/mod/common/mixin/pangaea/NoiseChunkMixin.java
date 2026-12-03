/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.mixin.pangaea;

import com.cobblemon.mod.common.world.pangaea.modifier.PangaeaFluids;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(NoiseChunk.class)
public class NoiseChunkMixin {
	@ModifyArg(
			method = "<init>",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/Aquifer;create(Lnet/minecraft/world/level/levelgen/NoiseChunk;Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/world/level/levelgen/NoiseRouter;Lnet/minecraft/world/level/levelgen/PositionalRandomFactory;IILnet/minecraft/world/level/levelgen/Aquifer$FluidPicker;)Lnet/minecraft/world/level/levelgen/Aquifer;"),
			index = 6
	)
	private Aquifer.FluidPicker cobblemon$wrapFluidPicker(
			Aquifer.FluidPicker picker,
			@Local(argsOnly = true) RandomState random,
			@Local(argsOnly = true) NoiseGeneratorSettings settings
	) {
		return PangaeaFluids.wrap(picker, settings, random);
	}

	@ModifyArg(
			method = "<init>",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/Aquifer;createDisabled(Lnet/minecraft/world/level/levelgen/Aquifer$FluidPicker;)Lnet/minecraft/world/level/levelgen/Aquifer;")
	)
	private Aquifer.FluidPicker cobblemon$wrapDisabledFluidPicker(
			Aquifer.FluidPicker picker,
			@Local(argsOnly = true) RandomState random,
			@Local(argsOnly = true) NoiseGeneratorSettings settings
	) {
		return PangaeaFluids.wrap(picker, settings, random);
	}
}
