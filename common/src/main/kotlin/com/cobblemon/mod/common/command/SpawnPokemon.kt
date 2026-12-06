/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.command

import com.cobblemon.mod.common.api.permission.CobblemonPermissions
import com.cobblemon.mod.common.api.text.red
import com.cobblemon.mod.common.command.argument.PokemonPropertiesArgumentType
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.util.commandLang
import com.cobblemon.mod.common.util.mergeInto
import com.cobblemon.mod.common.util.permission
import com.cobblemon.mod.common.util.toBlockPos
import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.exceptions.CommandSyntaxException
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands.argument
import net.minecraft.commands.Commands.literal
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.MobSpawnType
import net.minecraft.world.phys.Vec3
import net.minecraft.world.level.Level

object SpawnPokemon {

    private const val NAME = "spawnpokemon"
    private const val PROPERTIES = "properties"
    private val NO_SPECIES_EXCEPTION = SimpleCommandExceptionType(commandLang("${NAME}.nospecies").red())
    // ToDo maybe dedicated lang down the line but the errors shouldn't really happen unless people are really messing up
    private val INVALID_POS_EXCEPTION = SimpleCommandExceptionType(Component.literal("Invalid position").red())
    private val FAILED_SPAWN_EXCEPTION = SimpleCommandExceptionType(Component.literal("Unable to spawn at the given position").red())

    fun register(dispatcher : CommandDispatcher<CommandSourceStack>) {
        dispatcher.mergeInto(literal("pokemon")
            .then(literal("summon")
                .permission(CobblemonPermissions.SPAWN_POKEMON)
                .then(argument(PROPERTIES, PokemonPropertiesArgumentType.propertiesWithSpecies())
                    .executes { context -> execute(context, context.source.position) }
                )
            )
        )
    }

    private fun execute(context: CommandContext<CommandSourceStack>, pos: Vec3): Int {
        val world = context.source.level
        val blockPos = pos.toBlockPos()
        if (!Level.isInSpawnableBounds(blockPos)) {
            throw INVALID_POS_EXCEPTION.create()
        }
        val properties = PokemonPropertiesArgumentType.getPokemonProperties(context, PROPERTIES)
        if (properties.species == null) {
            throw NO_SPECIES_EXCEPTION.create()
        }
        try {
            val pokemonEntity = properties.createEntity(world)
            pokemonEntity.moveTo(pos.x, pos.y, pos.z, pokemonEntity.yRot, pokemonEntity.xRot)
            pokemonEntity.entityData.set(PokemonEntity.SPAWN_DIRECTION, pokemonEntity.random.nextFloat() * 360F)
            pokemonEntity.finalizeSpawn(world, world.getCurrentDifficultyAt(blockPos), MobSpawnType.COMMAND, null)
            if (!world.addFreshEntity(pokemonEntity)) {
                throw FAILED_SPAWN_EXCEPTION.create()
            }
            return 1
        } catch (e: Exception) {
            e.printStackTrace()
            throw FAILED_SPAWN_EXCEPTION.create()
        }
    }
}