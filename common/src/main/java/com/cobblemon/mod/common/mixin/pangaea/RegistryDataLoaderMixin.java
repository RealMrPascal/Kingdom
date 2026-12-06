/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.mixin.pangaea;

import com.cobblemon.mod.common.api.pangaea.Pangaea;
import com.google.gson.JsonElement;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.serialization.Decoder;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.Optional;

/**
 * Hooks Pangaea into datapack registry loading.
 *
 * <p>Around {@code loadContentsFromManager} (the server side load from data packs, never the client's load from
 * the network) it loads the {@code pangaea/modifier} patches of the registry, lets them change each entry's JSON
 * before it is decoded, and marks changed entries as not coming from a known pack, so clients get the changed data
 * instead of reading their own unchanged copy.</p>
 *
 * <p>At the tail, vanilla biome JSON has already been decoded, but registries are not frozen yet, making it the
 * safest point to add biome entries. On {@link Registries#BIOME} it registers Cobblemon biomes. On
 * {@link Registries#DENSITY_FUNCTION}, the last worldgen registry the terrain modifiers need (after noise settings
 * and noises), it applies them.</p>
 *
 * @author MeAlam
 * @since April 9th 2026
 */
@Mixin(RegistryDataLoader.class)
public class RegistryDataLoaderMixin {
	@Inject(method = "loadContentsFromManager", at = @At("HEAD"))
	private static <E> void cobblemon$loadModifiers(
			ResourceManager resourceManager,
			RegistryOps.RegistryInfoLookup registryInfoLookup,
			WritableRegistry<E> registry,
			Decoder<E> codec,
			Map<ResourceKey<?>, Exception> loadingErrors,
			CallbackInfo ci
	) {
		Pangaea.onRegistryLoading(resourceManager, registry.key());
	}

	@ModifyVariable(method = "loadElementFromResource", at = @At("HEAD"), argsOnly = true)
	private static RegistrationInfo cobblemon$forgetKnownPack(RegistrationInfo info, @Local(argsOnly = true) ResourceKey<?> key) {
		return Pangaea.isModified(key) ? new RegistrationInfo(Optional.empty(), info.lifecycle()) : info;
	}

	@ModifyExpressionValue(
			method = "loadElementFromResource",
			at = @At(value = "INVOKE", target = "Lcom/google/gson/JsonParser;parseReader(Ljava/io/Reader;)Lcom/google/gson/JsonElement;")
	)
	private static JsonElement cobblemon$modify(JsonElement json, @Local(argsOnly = true) ResourceKey<?> key) {
		return Pangaea.modify(key, json);
	}

	@Inject(method = "loadContentsFromManager", at = @At("TAIL"))
	private static <E> void cobblemon$registerBiomes(
			ResourceManager resourceManager,
			RegistryOps.RegistryInfoLookup registryInfoLookup,
			WritableRegistry<E> registry,
			Decoder<E> codec,
			Map<ResourceKey<?>, Exception> loadingErrors,
			CallbackInfo ci
	) {
		try {
			if (registry.key().equals(Registries.DENSITY_FUNCTION)) {
				Pangaea.onWorldgenLoaded(resourceManager, registryInfoLookup);
			} else if (registry.key().equals(Registries.BIOME)) {
				@SuppressWarnings("unchecked")
				WritableRegistry<Biome> biomeRegistry = (WritableRegistry<Biome>) registry;
				Pangaea.onBiomesLoaded(resourceManager, registryInfoLookup, biomeRegistry);
			}
		} finally {
			Pangaea.onRegistryLoaded();
		}
	}
}
