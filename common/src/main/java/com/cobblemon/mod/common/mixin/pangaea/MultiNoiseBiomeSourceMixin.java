/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.mixin.pangaea;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.CobblemonBiomes;
import com.cobblemon.mod.common.api.pangaea.biome.BiomePlacement;
import com.cobblemon.mod.common.world.pangaea.BiomeSelector;
import com.cobblemon.mod.common.duck.BiomeLookupDuck;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.datafixers.util.Either;
import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.QuartPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adds Cobblemon biomes to multi-noise biome sources built from a preset: their climate entries join the preset's
 * parameter list (so features and structures know them), and they win ties against vanilla biomes.
 *
 * <p>Priority {@code 850}, before Biolith ({@code 900}), so its biome removal and replacement still apply on top.</p>
 *
 * @author MeAlam
 * @since April 9th 2026
 */
@Mixin(value = MultiNoiseBiomeSource.class, priority = 850)
public abstract class MultiNoiseBiomeSourceMixin extends BiomeSource {
	@Unique
	private volatile Climate.ParameterList<Holder<Biome>> cobblemon$parameters;

	@Unique
	private volatile BiomeSelector<Holder<Biome>> cobblemon$selector;

	@Shadow
	private Climate.ParameterList<Holder<Biome>> parameters() {
		throw new AssertionError();
	}

	@Unique
	private static ResourceLocation cobblemon$presetId(Object source) {
		if (source instanceof Holder<?> holder) return holder.unwrapKey().map(ResourceKey::location).orElse(null);
		if (source instanceof RegistryAccess.RegistryEntry<?> entry) return entry.key().location();
		return null;
	}

	@WrapOperation(
			method = "parameters",
			at = @At(
					value = "INVOKE",
					target = "Lcom/mojang/datafixers/util/Either;map(Ljava/util/function/Function;Ljava/util/function/Function;)Ljava/lang/Object;",
					remap = false
			),
			require = 1
	)
	private Object cobblemon$addBiomes(
			Either<Climate.ParameterList<Holder<Biome>>, Holder<MultiNoiseBiomeSourceParameterList>> instance,
			Function<Climate.ParameterList<Holder<Biome>>, Climate.ParameterList<Holder<Biome>>> leftMap,
			Function<Holder<MultiNoiseBiomeSourceParameterList>, Climate.ParameterList<Holder<Biome>>> rightMap,
			Operation<Object> original) {
		if (cobblemon$parameters != null) return cobblemon$parameters;
		synchronized (this) {
			if (cobblemon$parameters != null) return cobblemon$parameters;
			@SuppressWarnings("unchecked")
			Climate.ParameterList<Holder<Biome>> vanilla = (Climate.ParameterList<Holder<Biome>>) original.call(instance, leftMap, rightMap);

			Holder<MultiNoiseBiomeSourceParameterList> list = instance.right().orElse(null);
			ResourceLocation preset = cobblemon$presetId(list);
			List<Pair<BiomePlacement, ResourceLocation>> placements = preset == null ? List.of() : CobblemonBiomes.placements(preset);
			if (placements.isEmpty()) return cobblemon$parameters = vanilla;

			HolderGetter<Biome> biomes = ((BiomeLookupDuck) list.value()).cobblemon$getBiomes();

			List<Pair<BiomePlacement, Holder<Biome>>> added = new ArrayList<>();
			for (Pair<BiomePlacement, ResourceLocation> placement : placements) {
				Optional<? extends Holder<Biome>> biome;
				try {
					biome = biomes.get(ResourceKey.create(Registries.BIOME, placement.getSecond()));
				} catch (IllegalStateException e) {
					biome = Optional.empty();
				}
				if (biome.isPresent()) added.add(Pair.of(placement.getFirst(), biome.get()));
				else Cobblemon.LOGGER.warn("[biomes] {} is not registered, not adding it to {}", placement.getSecond(), preset);
			}
			if (added.isEmpty()) return cobblemon$parameters = vanilla;

			List<Pair<Climate.ParameterPoint, Holder<Biome>>> all = new ArrayList<>(vanilla.values());
			for (Pair<BiomePlacement, Holder<Biome>> entry : added) all.add(Pair.of(entry.getFirst().getPoint(), entry.getSecond()));
			cobblemon$selector = new BiomeSelector<>(vanilla.values(), added);
			Cobblemon.LOGGER.info("[biomes] Added {} climate entries to {}", added.size(), preset);
			return cobblemon$parameters = new Climate.ParameterList<>(all);
		}
	}

	/**
	 * Vanilla's {@code getNoiseBiome(x, y, z, sampler)} samples the climate and calls the target point overload,
	 * which doesn't know the height. Wrapping that call keeps the height without a thread local per sample, and the
	 * method still returns normally, so injections at its return (Biolith) still apply.
	 */
	@WrapOperation(
			method = "getNoiseBiome(IIILnet/minecraft/world/level/biome/Climate$Sampler;)Lnet/minecraft/core/Holder;",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/MultiNoiseBiomeSource;getNoiseBiome(Lnet/minecraft/world/level/biome/Climate$TargetPoint;)Lnet/minecraft/core/Holder;")
	)
	private Holder<Biome> cobblemon$selectBiomeAt(
			MultiNoiseBiomeSource instance,
			Climate.TargetPoint target,
			Operation<Holder<Biome>> original,
			@Local(argsOnly = true, ordinal = 1) int quartY
	) {
		BiomeSelector<Holder<Biome>> selector = cobblemon$selector();
		return selector == null ? original.call(instance, target) : selector.select(target, QuartPos.toBlock(quartY));
	}

	@Inject(method = "getNoiseBiome(Lnet/minecraft/world/level/biome/Climate$TargetPoint;)Lnet/minecraft/core/Holder;", at = @At("HEAD"), cancellable = true)
	private void cobblemon$selectBiome(Climate.TargetPoint target, CallbackInfoReturnable<Holder<Biome>> cir) {
		BiomeSelector<Holder<Biome>> selector = cobblemon$selector();
		if (selector != null) cir.setReturnValue(selector.select(target, null));
	}

	@Unique
	private BiomeSelector<Holder<Biome>> cobblemon$selector() {
		if (cobblemon$parameters == null) parameters();
		return cobblemon$selector;
	}
}
