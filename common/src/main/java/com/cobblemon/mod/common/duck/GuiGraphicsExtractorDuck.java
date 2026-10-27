package com.cobblemon.mod.common.duck;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

public interface GuiGraphicsExtractorDuck {
    GuiGraphicsExtractor.ScissorStack getScissorStack();
    void entityWithCustomLight(final EntityRenderState renderState, final float scale,
                                      final Vector3f translation, final Quaternionf rotation,
                                      final @Nullable Quaternionf overrideCameraAngle,
                                      final int x0, final int y0, final int x1, final int y1);
}
