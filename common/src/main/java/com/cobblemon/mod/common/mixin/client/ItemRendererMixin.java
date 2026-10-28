/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.mixin.client;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.CobblemonItemComponents;
import com.cobblemon.mod.common.CobblemonItems;
import com.cobblemon.mod.common.ModAPI;
import com.cobblemon.mod.common.item.PokeBallItem;
import com.cobblemon.mod.common.item.PokedexItem;
import com.cobblemon.mod.common.item.WearableItem;
import com.cobblemon.mod.common.item.components.PokeBallComponent;
import com.cobblemon.mod.common.item.components.TMMoveComponent;
import com.cobblemon.mod.common.pokeball.PokeBall;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ItemModelShaper;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/*
    I think it would be nice to maybe use the existing mixin we have for custom item rendering [BuiltinModelItemRendererMixin]
    Obviously that would require changes. Potentially each item renderer defines what modes it overrides for?
 */
@Mixin(ItemRenderer.class)
public abstract class ItemRendererMixin {
    // ignore the hint saying implmentation is never null, if something crashes then it is null and causes red herrings
    @Unique private final String MODEL_PATH = (Cobblemon.implementation != null && Cobblemon.implementation.getModAPI() == ModAPI.FABRIC) ? "fabric_resource" : "standalone";

    @Shadow @Final private ItemModelShaper itemModelShaper;

    @Shadow public abstract void render(ItemStack stack, ItemDisplayContext renderMode, boolean leftHanded, PoseStack matrices, MultiBufferSource vertexConsumers, int light, int overlay, BakedModel model);

    @Inject(
        method = "render(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/client/resources/model/BakedModel;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void cobblemon$overrideItemModel(ItemStack stack, ItemDisplayContext renderMode, boolean leftHanded, PoseStack matrices, MultiBufferSource multiBufferSource, int light, int overlay, BakedModel model, CallbackInfo ci) {
        boolean shouldBe2d =
                renderMode == ItemDisplayContext.GUI
                || renderMode == ItemDisplayContext.FIXED
                || stack.getItem() == CobblemonItems.TECHNICAL_MACHINE;

        boolean shouldBe3d =
                renderMode == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || renderMode == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                || renderMode == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || renderMode == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                || renderMode == ItemDisplayContext.GROUND
                || renderMode == ItemDisplayContext.HEAD;

        ResourceLocation resourceLocation = null;
        if (stack.getItem() instanceof PokeBallItem) {
            if (shouldBe2d || renderMode == ItemDisplayContext.NONE) {
                resourceLocation = PokeBallComponent.getPokeBall(stack).getModel2d();
            }
            if (shouldBe3d) {
                resourceLocation = PokeBallComponent.getPokeBall(stack).getModel3d();
            }
        }

        if (shouldBe2d) {
            if (stack.getItem() instanceof PokedexItem pokedexItem) resourceLocation = pokedexItem.getType().getItemSpritePath();
            if (stack.getItem() == CobblemonItems.TECHNICAL_MACHINE) {
                TMMoveComponent component = stack.get(CobblemonItemComponents.TM_MOVE);
                if (component != null) {
                    resourceLocation = new ResourceLocation(Cobblemon.MODID, "tm/" + component.getMove().getElementalType().showdownId() + "_tm");
                }
            }
        }
        if (renderMode != ItemDisplayContext.HEAD && stack.getItem() instanceof WearableItem wearableItem) resourceLocation = wearableItem.getModel2d();

        if (resourceLocation != null) {
            BakedModel replacementModel = this.itemModelShaper.getModelManager().getModel(new ModelResourceLocation(resourceLocation, "inventory"));
            if (!cobblemon$isSameModel(model, replacementModel)) {
                if (stack.getItem() instanceof PokeBallItem) {
                    ci.cancel();
                }
                ci.cancel();
                render(stack, renderMode, leftHanded, matrices, multiBufferSource, light, overlay, replacementModel);
            }
        }
    }

    @Inject(method = "getModel", at = @At("HEAD"), cancellable = true)
    private void cobblemon$getItemModel(ItemStack stack, Level world, LivingEntity entity, int seed, CallbackInfoReturnable<BakedModel> cir) {
        ResourceLocation resourceLocation = null;
        switch (stack.getItem()) {
            case PokeBallItem ignored -> resourceLocation = PokeBallComponent.getPokeBall(stack).getModel3d();
            case PokedexItem pokedexItem -> {
                boolean isScanModel = entity instanceof Player && entity.getUseItem() == stack && entity.isUsingItem();
                boolean canOpenScreen = entity != null && ((entity.getOffhandItem() == stack && !(entity.getMainHandItem().getItem() instanceof PokedexItem)) || entity.getMainHandItem() == stack);
                resourceLocation = pokedexItem.getType().getItemModelPath(isScanModel ? "scanning" : (canOpenScreen ? null : "off"));
            }
            case WearableItem wearableItem -> resourceLocation = wearableItem.getModel3d();
            default -> {
            }
        }

        if (resourceLocation != null) {
            String modelPath = (stack.getItem() instanceof PokeBallItem && stack.has(CobblemonItemComponents.POKE_BALL)) ? "inventory" : MODEL_PATH;
            BakedModel model = this.itemModelShaper.getModelManager().getModel(new ModelResourceLocation(resourceLocation, modelPath));
            ClientLevel clientWorld = world instanceof ClientLevel ? (ClientLevel) world : null;
            BakedModel overriddenModel = model.getOverrides().resolve(model, stack, clientWorld, entity, seed);
            cir.setReturnValue(overriddenModel == null ? this.itemModelShaper.getModelManager().getMissingModel() : overriddenModel);
        }
    }

    // this method aims to cover an issue with modernfixes and it's "dynamic resource" causing the usual .equals check to always fail, resulting in a StackOverflow
    // this falls back to comparing the model contents (e.g. location of the texture, width and height)
    @Unique
    private static boolean cobblemon$isSameModel(BakedModel original, BakedModel replacement) {
        return original.equals(replacement) || (
            original.getParticleIcon().contents().name().equals(replacement.getParticleIcon().contents().name())
            && original.getParticleIcon().contents().width() == replacement.getParticleIcon().contents().width()
            && original.getParticleIcon().contents().height() == replacement.getParticleIcon().contents().height()
        );
    }

}
