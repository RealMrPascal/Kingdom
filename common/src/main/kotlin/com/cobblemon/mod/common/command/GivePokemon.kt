/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.command

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.permission.CobblemonPermissions
import com.cobblemon.mod.common.api.text.red
import com.cobblemon.mod.common.command.argument.PokemonPropertiesArgumentType
import com.cobblemon.mod.common.util.*
import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands.argument
import net.minecraft.commands.Commands.literal
import net.minecraft.commands.arguments.EntityArgument
import net.minecraft.server.level.ServerPlayer

object GivePokemon {

	private const val NAME = "givepokemon"
	private const val TARGETS = "targets"
	private const val PROPERTIES = "properties"
	private val NO_SPECIES_EXCEPTION = SimpleCommandExceptionType(commandLang("${NAME}.nospecies").red())

	fun register(dispatcher: CommandDispatcher<CommandSourceStack>) {
		dispatcher.mergeInto(
			literal("pokemon").then(
				literal("give")
					.permission(CobblemonPermissions.GIVE_POKEMON)
					.then(argument(TARGETS, EntityArgument.players())
						.then(
							argument(PROPERTIES, PokemonPropertiesArgumentType.propertiesWithSpecies())
								.executes { context ->
									val targets = EntityArgument.getPlayers(context, TARGETS)
									CobblemonPermissions.GIVE_POKEMON.check(context.source, targets)
									give(context, targets)
								}
						)
				)
			)
		)
	}

	private fun give(context: CommandContext<CommandSourceStack>, targets: Collection<ServerPlayer>): Int {
		val properties = PokemonPropertiesArgumentType.getPokemonProperties(context, PROPERTIES)
		if (properties.species == null) {
			throw NO_SPECIES_EXCEPTION.create()
		}
		for (player in targets) {
			try {
				val pokemon = properties.create()
				Cobblemon.storage.getParty(player).add(pokemon)
				context.source.sendSuccess(
					{ commandLang("${NAME}.give", pokemon.species.translatedName, player.name) },
					true
				)
			} catch (e: Exception) {
				e.printStackTrace()
			}
		}
		return targets.size
	}
}
