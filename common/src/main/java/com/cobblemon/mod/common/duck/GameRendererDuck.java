/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.duck;

import net.minecraft.client.Camera;

public interface GameRendererDuck {
    /** Vertical field of view in degrees this frame is drawn with, the same one vanilla builds its projection from */
    double cobblemon$getFov(Camera camera, float partialTick);
}
