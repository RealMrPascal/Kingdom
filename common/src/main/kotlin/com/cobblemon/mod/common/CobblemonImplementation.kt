/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common

import com.cobblemon.mod.common.api.net.NetworkPacket
import com.mojang.brigadier.arguments.ArgumentType
import kotlin.reflect.KClass
import net.minecraft.commands.synchronization.ArgumentTypeInfo
import net.minecraft.core.HolderLookup
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.packs.PackType
import net.minecraft.server.packs.resources.PreparableReloadListener
import net.minecraft.world.inventory.MenuType
import net.minecraft.world.level.GameRules
import net.minecraft.world.level.ItemLike

interface CobblemonImplementation {
    val modAPI: ModAPI

    /**
     *
     */
    val networkManager: NetworkManager

    /**
     * TODO
     *
     * @return
     */
    fun environment(): Environment

    /**
     * TODO
     *
     * @param id
     * @return
     */
    fun isModInstalled(id: String): Boolean

    /**
     * TODO
     *
     */
    fun registerPermissionValidator()

    /**
     * TODO
     *
     */
    fun registerSoundEvents()

    fun registerDataComponents()

    fun registerEntityDataSerializers()

    /**
     * TODO
     *
     */
    fun registerItems()

    /**
     * TODO
     *
     */
    fun registerBlocks()

    /**
     * TODO
     *
     */
    fun registerEntityTypes()

    /**
     * TODO
     *
     */
    fun registerEntityAttributes()

    /**
     * TODO
     *
     */
    fun registerBlockEntityTypes()

    fun registerPoiTypes()
    /**
     * TODO
     *
     */
    fun registerVillagers()

    fun registerRecipeSerializers()
    fun registerRecipeTypes()


    /**
     * TODO
     *
     */
    fun registerWorldGenFeatures()

    fun registerParticles()

    fun registerMenu()

    fun registerEntitySubPredicates()

    /**
     * TODO
     */
    fun registerMobEffects()



    /**
     * TODO
     *
     * @param A
     * @param T
     * @param identifier
     * @param argumentClass
     * @param serializer
     */
    fun <A : ArgumentType<*>, T : ArgumentTypeInfo.Template<A>> registerCommandArgument(identifier: ResourceLocation, argumentClass: KClass<A>, serializer: ArgumentTypeInfo<A, T>)

    /**
     * TODO
     *
     * @param T
     * @param name
     * @param category
     * @param type
     * @return
     */
    fun <T : GameRules.Value<T>> registerGameRule(name: String, category: GameRules.Category, type: GameRules.Type<T>): GameRules.Key<T>

    /**
     * TODO
     *
     * @param T
     * @param criteria
     * @return
     */
    fun registerCriteria()

    /**
     * TODO
     *
     * @param identifier
     * @param reloaderFactory
     * @param type
     * @param dependencies
     */
    fun registerResourceReloader(
        identifier: ResourceLocation,
        type: PackType,
        dependencies: Collection<ResourceLocation>,
        reloaderFactory: (HolderLookup.Provider) -> PreparableReloadListener
    )
    /**
     * TODO
     *
     * @return
     */
    fun server(): MinecraftServer?

    /**
     * Registers an item to the [ComposterBlock].
     *
     * @param item The [ItemLike] being registered.
     * @param chance The chance % of increasing the composter level, 0 to 1 expected.
     */
    fun registerCompostable(item: ItemLike, chance: Float)
}

enum class ResourcePackActivationBehaviour {

    /**
     * The resource pack will start disabled.
     */
    NORMAL,

    /**
     * The resource pack will start enabled.
     */
    DEFAULT_ENABLED,

    /**
     * The resource pack will always be enabled.
     * The user can reorder it but cannot remove it.
     */
    ALWAYS_ENABLED;

}

enum class ModAPI {
    FABRIC,
    FORGE,
    NEOFORGE
}

interface NetworkManager {
    fun sendPacketToPlayer(player: ServerPlayer, packet: NetworkPacket<*>)

    fun sendToServer(packet: NetworkPacket<*>)
}

enum class Environment {
    CLIENT,
    SERVER
}