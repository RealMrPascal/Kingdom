/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.mixin.client;

import com.cobblemon.mod.common.client.render.item.CobblemonModelPredicateRegistry;
import net.minecraft.client.renderer.item.properties.select.SelectItemModelProperties;
import net.minecraft.client.renderer.item.properties.select.SelectItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SelectItemModelProperties.class)
public class SelectItemModelPropertiesMixin {
    @Shadow
    @Final
    private static ExtraCodecs.LateBoundIdMapper<Identifier, SelectItemModelProperty.Type<?, ?>> ID_MAPPER;

    @Inject(method = "bootstrap", at = @At("TAIL"))
    private static void addCobblemonProperties(CallbackInfo ci) {
        ID_MAPPER.put(Identifier.fromNamespaceAndPath("cobblemon", "tm_move_type"), CobblemonModelPredicateRegistry.ItemTMMoveType.INSTANCE.getTYPE());
        ID_MAPPER.put(Identifier.fromNamespaceAndPath("cobblemon", "ponigiri_overlay"), CobblemonModelPredicateRegistry.PonigiriOverlayProperty.INSTANCE.getTYPE());
        ID_MAPPER.put(Identifier.fromNamespaceAndPath("cobblemon", "aprijuice_quality"), CobblemonModelPredicateRegistry.AprijuiceQualityProperty.INSTANCE.getTYPE());
    }
}
