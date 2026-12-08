/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.ai.biggerbrain.fixation

import net.minecraft.server.level.ServerPlayer

/**
 * A fixation that needs to run code when a player disconnects or its entity unloads.
 */
interface DisconnectAwareFixation {
    fun onPlayerDisconnect(player: ServerPlayer) {}
    fun onEntityUnload() {}
}