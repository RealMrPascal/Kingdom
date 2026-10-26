/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.mixin.client;

import com.cobblemon.mod.common.client.render.item.CobblemonItemTintSources;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.color.item.ItemTintSources;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemTintSources.class)
public class ItemTintSourcesMixin {
    @Shadow
    @Final
    private static ExtraCodecs.LateBoundIdMapper<Identifier, MapCodec<? extends ItemTintSource>> ID_MAPPER;

    @Inject(method = "bootstrap", at = @At("TAIL"))
    private static void addCobblemonProperties(CallbackInfo ci) {
        ID_MAPPER.put(Identifier.fromNamespaceAndPath("cobblemon", "food_colour_mix"), CobblemonItemTintSources.FoodColourMixTintSource.INSTANCE.getMAP_CODEC());
        ID_MAPPER.put(Identifier.fromNamespaceAndPath("cobblemon", "food_colour_entry"), CobblemonItemTintSources.FoodColourEntryTintSource.Companion.getMAP_CODEC());
        ID_MAPPER.put(Identifier.fromNamespaceAndPath("cobblemon", "ride_boost_mix"), CobblemonItemTintSources.RideBoostMixTintSource.INSTANCE.getMAP_CODEC());
    }
}
