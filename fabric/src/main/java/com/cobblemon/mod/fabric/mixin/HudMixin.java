/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.fabric.mixin;

import com.cobblemon.mod.common.client.CobblemonClient;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin to give us a hook to extractRenderState the PartyOverlay below the Chat
 *
 * @author Qu
 * @since 2022-02-22
 */
@Mixin(Hud.class)
public class HudMixin {
    @Inject(method = "extractCameraOverlays", at = @At("HEAD"))
    private void beforeChatHook(GuiGraphicsExtractor context, DeltaTracker tickCounter, CallbackInfo ci) {
        CobblemonClient.INSTANCE.beforeChatRender(context, tickCounter);
    }

    @WrapMethod(
        method = "isHidden"
    )
    private boolean cobblemon$hideGuiWhileScanningPokedex(Operation<Boolean> original) {
        if (original.call()) {
            return true;
        }

        return CobblemonClient.INSTANCE.getPokedexUsageContext().getScanningGuiOpen()
            && Minecraft.getInstance().options.getCameraType().isFirstPerson();
    }
}
