/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pokemon.requirement

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.api.pokemon.evolution.ContextEvolution
import com.cobblemon.mod.common.api.pokemon.evolution.Evolution
import com.cobblemon.mod.common.pokemon.Pokemon
import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.Dynamic
import com.mojang.serialization.JsonOps
import net.minecraft.resources.ResourceLocation
import java.util.WeakHashMap

/**
 * Represents a universal requirement suitable for various checks on pokemon..
 * Requirements are constant and will never change regardless of the backing action.
 * For dynamic requirements see [ContextEvolution].
 *
 * See [Evolution.requirements] & [Evolution.test] & [com.cobblemon.mod.common.api.interaction.PokemonInteractions.findInteraction] for usages.
 *
 * @author Licious
 * @since March 19th, 2022
 */
fun interface Requirement {

    /**
     * Checks if the given [Pokemon] satisfies the requirement.
     *
     * @param pokemon The [Pokemon] being queried.
     * @return If the requirement was satisfied.
     */
    fun check(pokemon: Pokemon): Boolean

    val pokedexIcon: ResourceLocation? get() = pokedexIconOverrides[this]
    val pokedexTooltip: String? get() = pokedexTooltipOverrides[this]

    companion object {
        val pokedexIconOverrides = WeakHashMap<Requirement, ResourceLocation>()
        val pokedexTooltipOverrides = WeakHashMap<Requirement, String>()

        val CODEC: Codec<Requirement> = Codec.PASSTHROUGH.comapFlatMap(
            { dynamic ->
                try {
                    val json = dynamic.convert(JsonOps.INSTANCE).value
                    DataResult.success(
                        PokemonSpecies.gson.fromJson(json, Requirement::class.java)
                    )
                } catch (e: Exception) {
                    DataResult.error {
                        "Failed to decode Requirement: ${e.message}"
                    }
                }
            },
            { requirement ->
                Dynamic(
                    JsonOps.INSTANCE,
                    PokemonSpecies.gson.toJsonTree(requirement, Requirement::class.java)
                )
            }
        )
    }
}