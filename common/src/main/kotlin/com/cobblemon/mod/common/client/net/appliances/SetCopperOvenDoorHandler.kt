package com.cobblemon.mod.common.client.net.appliances

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.net.ServerNetworkPacketHandler
import com.cobblemon.mod.common.block.appliances.oven.CopperOvenBlockEntity
import com.cobblemon.mod.common.block.appliances.oven.CopperOvenMenu
import com.cobblemon.mod.common.net.messages.client.appliances.SetCopperOvenDoorPacket
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer

object SetCopperOvenDoorHandler : ServerNetworkPacketHandler<SetCopperOvenDoorPacket> {
    override fun handle(packet: SetCopperOvenDoorPacket, server: MinecraftServer, player: ServerPlayer) {
        val menu = player.containerMenu as? CopperOvenMenu
        if (menu == null) {
            Cobblemon.LOGGER.debug("Player {} interacted with invalid menu {}", player, player.containerMenu)
            return
        }

        val oven = menu.container as? CopperOvenBlockEntity ?: return
        if (!menu.stillValid(player)) return
        oven.setDoorOpen(packet.open)
    }
}
