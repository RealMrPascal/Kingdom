/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.tms

import com.cobblemon.mod.common.api.data.ServerJsonDataRegistry
import com.cobblemon.mod.common.api.moves.MoveTemplate
import com.cobblemon.mod.common.api.moves.adapters.MoveTemplateAdapter
import com.cobblemon.mod.common.api.reactive.SimpleObservable
import com.cobblemon.mod.common.net.messages.client.tms.TechnicalMachineRegistrySyncPacket
import com.cobblemon.mod.common.util.adapters.TMObtainMethodAdapter
import com.cobblemon.mod.common.util.adapters.IdentifierAdapter
import com.cobblemon.mod.common.util.cobblemonResource
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import net.minecraft.core.HolderLookup
import java.io.BufferedReader
import java.util.concurrent.ExecutionException
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.packs.PackType

object TechnicalMachines : ServerJsonDataRegistry<TechnicalMachine> {

    override fun setupParser(registry: HolderLookup.Provider): Gson {
        return GsonBuilder()
            .registerTypeAdapter(Identifier::class.java, IdentifierAdapter)
            .registerTypeAdapter(ObtainMethod::class.java, TMObtainMethodAdapter)
            .registerTypeAdapter(MoveTemplate::class.java, MoveTemplateAdapter)
            .create()
    }

    override val typeToken = TypeToken.get(TechnicalMachine::class.java)
    override val resourcePath = "tms"
    override val id = cobblemonResource("technical_machines")
    override val type = PackType.SERVER_DATA
    override val observable = SimpleObservable<TechnicalMachines>()

    val tmMap = mutableMapOf<Identifier, TechnicalMachine>()
    val moveToTM = mutableMapOf<MoveTemplate, TechnicalMachine>()

    /**
     * Overridden to deserialize a DTO first and convert it to a runtime
     * [TechnicalMachine], since Gson cannot deserialize Minecraft Ingredients
     * directly.
     */
    override fun parse(reader: BufferedReader, identifier: Identifier, gson: Gson, registry: HolderLookup.Provider): TechnicalMachine {
        try {
            val technicalMachineDto = gson.fromJson(reader, TechnicalMachineDTO::class.java)
            val technicalMachine = technicalMachineDto.toTechnicalMachine(registry)
            return technicalMachine
        } catch (exception: Exception) {
            throw ExecutionException(
                "Error loading Technical Machine JSON: $identifier",
                exception
            )
        }
    }

    override fun reload(data: Map<Identifier, TechnicalMachine>, registry: HolderLookup.Provider) {
        data.forEach { (id, tm) ->
            tmMap[id] = tm
            tm.id = id
            moveToTM[tm.moveName] = tm
        }
    }

    fun getByIdentifier(identifier: Identifier) = tmMap[identifier]
    fun getAllIdentifiers() = tmMap.keys.toSet()
    override fun sync(player: ServerPlayer) {
        TechnicalMachineRegistrySyncPacket(tmMap.values.toList()).sendToPlayer(player)
    }
}
