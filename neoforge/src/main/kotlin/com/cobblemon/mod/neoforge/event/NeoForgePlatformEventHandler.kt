/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.neoforge.event

import com.cobblemon.mod.common.platform.events.ChangeDimensionEvent
import com.cobblemon.mod.common.platform.events.PlatformEvents
import com.cobblemon.mod.common.platform.events.ServerEvent
import com.cobblemon.mod.common.platform.events.ServerPlayerEvent
import com.cobblemon.mod.common.platform.events.ServerPlayerTickEvent
import com.cobblemon.mod.common.platform.events.ServerTickEvent
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent
import net.neoforged.neoforge.event.server.ServerStartedEvent
import net.neoforged.neoforge.event.server.ServerStoppedEvent
import net.neoforged.neoforge.event.server.ServerStoppingEvent
import net.neoforged.neoforge.event.tick.EntityTickEvent

object NeoForgePlatformEventHandler {

    fun register() {
        NeoForge.EVENT_BUS.register(this)
    }

    @SubscribeEvent
    fun serverStarting(e: ServerAboutToStartEvent) {
        PlatformEvents.SERVER_STARTING.post(ServerEvent.Starting(e.server))
    }

    @SubscribeEvent
    fun serverStarted(e: ServerStartedEvent) {
        PlatformEvents.SERVER_STARTED.post(ServerEvent.Started(e.server))
    }

    @SubscribeEvent
    fun serverStopping(e: ServerStoppingEvent) {
        PlatformEvents.SERVER_STOPPING.post(ServerEvent.Stopping(e.server))
    }

    @SubscribeEvent
    fun serverStopped(e: ServerStoppedEvent) {
        PlatformEvents.SERVER_STOPPED.post(ServerEvent.Stopped(e.server))
    }

    @SubscribeEvent
    fun prePlayerTick(e: EntityTickEvent.Pre) {
        if (e.entity is ServerPlayer) {
            PlatformEvents.SERVER_PLAYER_TICK_PRE.post(ServerPlayerTickEvent.Pre(e.entity as ServerPlayer))
        }
    }

    @SubscribeEvent
    fun postPlayerTick(e: EntityTickEvent.Post) {
        if (e.entity is ServerPlayer) {
            PlatformEvents.SERVER_PLAYER_TICK_POST.post(ServerPlayerTickEvent.Post(e.entity as ServerPlayer))
        }
    }

    @SubscribeEvent
    fun preServerTick(e: net.neoforged.neoforge.event.tick.ServerTickEvent.Pre) {
        PlatformEvents.SERVER_TICK_PRE.post(ServerTickEvent.Pre(e.server))
    }

    @SubscribeEvent
    fun postServerTick(e: net.neoforged.neoforge.event.tick.ServerTickEvent.Post) {
        PlatformEvents.SERVER_TICK_POST.post(ServerTickEvent.Post(e.server))
    }

    @SubscribeEvent
    fun onLogin(e: PlayerEvent.PlayerLoggedInEvent) {
        val player = e.entity as? ServerPlayer ?: return
        PlatformEvents.SERVER_PLAYER_LOGIN.post(ServerPlayerEvent.Login(player))
    }

    @SubscribeEvent
    fun onLogout(e: PlayerEvent.PlayerLoggedOutEvent) {
        val player = e.entity as? ServerPlayer ?: return
        PlatformEvents.SERVER_PLAYER_LOGOUT.post(ServerPlayerEvent.Logout(player))
    }

    @SubscribeEvent
    fun onEntityLeave(e: EntityLeaveLevelEvent) {
        if (e.level is ServerLevel) {
            PlatformEvents.SERVER_ENTITY_UNLOAD.post(e.entity)
        }
    }

    @SubscribeEvent
    fun onDeath(e: LivingDeathEvent) {
        if (e.entity as? ServerPlayer != null) {
            PlatformEvents.PLAYER_DEATH.postThen(
                event = ServerPlayerEvent.Death(e.entity as ServerPlayer),
                ifSucceeded = {},
                ifCanceled = { e.isCanceled = true }
            )
        }
    }

    @SubscribeEvent
    fun onRespawn(e: PlayerEvent.PlayerRespawnEvent) {
        val player = e.entity as? ServerPlayer ?: return
        PlatformEvents.PLAYER_RESPAWN.post(ServerPlayerEvent.Respawn(player))
    }

    @SubscribeEvent
    fun onRightClickBlock(e: PlayerInteractEvent.RightClickBlock) {
        val player = e.entity as? ServerPlayer ?: return
        val hand = e.hand
        val pos = e.pos
        val face = e.face
        PlatformEvents.RIGHT_CLICK_BLOCK.postThen(
            event = ServerPlayerEvent.RightClickBlock(player, pos, hand, face),
            ifSucceeded = {},
            ifCanceled = { e.isCanceled = true }
        )
    }

    @SubscribeEvent
    fun onRightClickEntity(e: PlayerInteractEvent.EntityInteract) {
        val player = e.entity as? ServerPlayer ?: return
        val hand = e.hand
        val item = player.getItemInHand(hand)
        val entity = e.target
        PlatformEvents.RIGHT_CLICK_ENTITY.postThen(
            event = ServerPlayerEvent.RightClickEntity(player, item, hand, entity),
            ifSucceeded = {},
            ifCanceled = { e.isCanceled = true }
        )
    }

    @SubscribeEvent
    fun onChangeDimension(e: PlayerEvent.PlayerChangedDimensionEvent) {
        val player = e.entity
        if (player is ServerPlayer) {
            val server = player.server
            PlatformEvents.CHANGE_DIMENSION.post(ChangeDimensionEvent(player, server.getLevel(e.from), server.getLevel(e.to)))
        }
    }
}