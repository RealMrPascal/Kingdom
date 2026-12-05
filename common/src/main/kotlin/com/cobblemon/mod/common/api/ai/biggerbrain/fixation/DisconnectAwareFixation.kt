package com.cobblemon.mod.common.api.ai.biggerbrain.fixation

import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import kotlin.math.abs

/**
 * A fixation that needs to run code when the world is closed.
 */
interface DisconnectAwareFixation {
    fun onPlayerDisconnect(player: ServerPlayer)

    fun isLastPlayerSimulating(player: ServerPlayer, entity: Entity): Boolean {
        val level = entity.level() as? ServerLevel ?: return false
        if (player.level() !== level) return false

        val simulationDistance = player.server.playerList.simulationDistance
        return isSimulating(player, entity, simulationDistance) && level.players().none { it.uuid != player.uuid && isSimulating(it, entity, simulationDistance) }
    }

    private fun isSimulating(player: ServerPlayer, entity: Entity, simulationDistance: Int): Boolean {
        val playerChunk = player.chunkPosition()
        val entityChunk = entity.chunkPosition()
        return abs(playerChunk.x - entityChunk.x) <= simulationDistance && abs(playerChunk.z - entityChunk.z) <= simulationDistance
    }
}