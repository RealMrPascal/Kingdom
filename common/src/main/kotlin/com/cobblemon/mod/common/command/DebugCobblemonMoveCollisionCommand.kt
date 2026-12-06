/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.command

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonNetwork.sendPacket
import com.cobblemon.mod.common.api.permission.CobblemonPermissions
import com.cobblemon.mod.common.net.messages.client.debug.UpdateCollisionShapeRendererPacket
import com.cobblemon.mod.common.util.requiresWithPermission
import com.mojang.brigadier.Command
import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.arguments.BoolArgumentType
import com.mojang.brigadier.context.CommandContext
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.server.level.ServerPlayer

object DebugCobblemonMoveCollisionCommand {
    fun register(dispatcher : CommandDispatcher<CommandSourceStack>) {
        dispatcher.register(
            Commands.literal("debugcobblemonrendercollisions")
                .requiresWithPermission(CobblemonPermissions.DEBUG_COBBLEMON_COLLISIONS) { it.player != null }
                .then(
                    Commands.argument("active", BoolArgumentType.bool())
                        .requires { it.entity is ServerPlayer }
                        .executes { execute(it, it.source.playerOrException) })
                )

    }

    private fun execute(context: CommandContext<CommandSourceStack>, player: ServerPlayer) : Int {
        val isActive = BoolArgumentType.getBool(context, "active")
        if (isActive) {
            Cobblemon.serverPlayerDebuggingMoveCollisions.add(player.uuid)
            player.sendPacket(UpdateCollisionShapeRendererPacket(true))
        } else {
            Cobblemon.serverPlayerDebuggingMoveCollisions.remove(player.uuid)
            player.sendPacket(UpdateCollisionShapeRendererPacket(false))
        }
        return Command.SINGLE_SUCCESS
    }
}