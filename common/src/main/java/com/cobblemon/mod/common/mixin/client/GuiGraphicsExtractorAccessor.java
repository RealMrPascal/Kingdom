/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.mixin.client;

import com.cobblemon.mod.common.duck.GuiGraphicsExtractorDuck;
import com.mojang.blaze3d.platform.cursor.CursorType;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.pip.GuiEntityRenderState;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(GuiGraphicsExtractor.class)
public class GuiGraphicsExtractorAccessor implements GuiGraphicsExtractorDuck {
    @Final
    @Shadow
    private GuiRenderState guiRenderState;

    @Final
    @Shadow
    private GuiGraphicsExtractor.ScissorStack scissorStack;

    @Override
    public GuiGraphicsExtractor.ScissorStack getScissorStack() {
        return this.scissorStack;
    }

    @Override // copy of .entity() without overwriting the lightcoords
    public void entityWithCustomLight(final EntityRenderState renderState, final float scale,
                                      final Vector3f translation, final Quaternionf rotation,
                                      final @Nullable Quaternionf overrideCameraAngle,
                                      final int x0, final int y0, final int x1, final int y1) {
        this.guiRenderState.addPicturesInPictureState(new GuiEntityRenderState(renderState, translation, rotation,
                overrideCameraAngle, x0, y0, x1, y1, scale, this.scissorStack.peek()));
    }
}
