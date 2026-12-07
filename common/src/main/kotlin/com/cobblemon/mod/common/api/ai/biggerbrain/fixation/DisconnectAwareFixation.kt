package com.cobblemon.mod.common.api.ai.biggerbrain.fixation

import net.minecraft.server.level.ServerPlayer

/**
 * A fixation that needs to run code when a player disconnects or its entity unloads.
 */
interface DisconnectAwareFixation {
    fun onPlayerDisconnect(player: ServerPlayer) {}
    fun onEntityUnload() {}
}