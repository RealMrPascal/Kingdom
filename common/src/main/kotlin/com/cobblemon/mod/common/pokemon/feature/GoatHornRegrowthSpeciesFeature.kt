/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.pokemon.feature

import com.cobblemon.mod.common.CobblemonMechanics
import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.api.pokemon.aspect.AspectProvider
import com.cobblemon.mod.common.api.pokemon.feature.SpeciesFeature
import com.cobblemon.mod.common.api.pokemon.feature.SpeciesFeatureProvider
import com.cobblemon.mod.common.api.pokemon.feature.TickingSpeciesFeature
import com.cobblemon.mod.common.api.properties.CustomPokemonProperty
import com.cobblemon.mod.common.api.properties.CustomPokemonPropertyType
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.util.DataKeys
import com.cobblemon.mod.common.util.isInt
import com.cobblemon.mod.common.util.jitterDropItem
import com.google.gson.JsonObject
import net.minecraft.core.Holder
import net.minecraft.core.HolderSet
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.tags.InstrumentTags
import net.minecraft.util.RandomSource
import net.minecraft.world.entity.animal.goat.Goat
import net.minecraft.world.item.Instrument
import net.minecraft.world.item.InstrumentItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

class GoatHornRegrowthSpeciesFeature(regrowthSeconds: Int = 0) : SpeciesFeature, CustomPokemonProperty, TickingSpeciesFeature {
    override val name: String = NAME

    var leftRegrowthSeconds = regrowthSeconds
    var rightRegrowthSeconds = 0
    var regrowthSeconds: Int
        get() = maxOf(leftRegrowthSeconds, rightRegrowthSeconds)
        set(value) {
            leftRegrowthSeconds = value
            rightRegrowthSeconds = 0
        }

    override fun saveToNBT(pokemonNBT: CompoundTag): CompoundTag {
        if (regrowthSeconds > 0) {
            pokemonNBT.putInt(DataKeys.GOAT_HORN_REGROWTH_SECONDS, regrowthSeconds)
        }
        if (leftRegrowthSeconds > 0 || rightRegrowthSeconds > 0) {
            pokemonNBT.putInt(DataKeys.GOAT_LEFT_HORN_REGROWTH_SECONDS, leftRegrowthSeconds)
            pokemonNBT.putInt(DataKeys.GOAT_RIGHT_HORN_REGROWTH_SECONDS, rightRegrowthSeconds)
        }
        return pokemonNBT
    }

    override fun loadFromNBT(pokemonNBT: CompoundTag): SpeciesFeature {
        if (
            pokemonNBT.contains(DataKeys.GOAT_LEFT_HORN_REGROWTH_SECONDS) ||
            pokemonNBT.contains(DataKeys.GOAT_RIGHT_HORN_REGROWTH_SECONDS)
        ) {
            leftRegrowthSeconds = pokemonNBT.getInt(DataKeys.GOAT_LEFT_HORN_REGROWTH_SECONDS)
            rightRegrowthSeconds = pokemonNBT.getInt(DataKeys.GOAT_RIGHT_HORN_REGROWTH_SECONDS)
        } else {
            regrowthSeconds = pokemonNBT.getInt(DataKeys.GOAT_HORN_REGROWTH_SECONDS)
        }
        return this
    }

    override fun saveToJSON(pokemonJSON: JsonObject): JsonObject {
        if (regrowthSeconds > 0) {
            pokemonJSON.addProperty(DataKeys.GOAT_HORN_REGROWTH_SECONDS, regrowthSeconds)
        }
        if (leftRegrowthSeconds > 0 || rightRegrowthSeconds > 0) {
            pokemonJSON.addProperty(DataKeys.GOAT_LEFT_HORN_REGROWTH_SECONDS, leftRegrowthSeconds)
            pokemonJSON.addProperty(DataKeys.GOAT_RIGHT_HORN_REGROWTH_SECONDS, rightRegrowthSeconds)
        }
        return pokemonJSON
    }

    override fun loadFromJSON(pokemonJSON: JsonObject): SpeciesFeature {
        if (
            pokemonJSON.has(DataKeys.GOAT_LEFT_HORN_REGROWTH_SECONDS) ||
            pokemonJSON.has(DataKeys.GOAT_RIGHT_HORN_REGROWTH_SECONDS)
        ) {
            leftRegrowthSeconds = pokemonJSON.get(DataKeys.GOAT_LEFT_HORN_REGROWTH_SECONDS)?.asInt ?: 0
            rightRegrowthSeconds = pokemonJSON.get(DataKeys.GOAT_RIGHT_HORN_REGROWTH_SECONDS)?.asInt ?: 0
        } else if (pokemonJSON.has(DataKeys.GOAT_HORN_REGROWTH_SECONDS)) {
            regrowthSeconds = pokemonJSON.get(DataKeys.GOAT_HORN_REGROWTH_SECONDS).asInt
        }
        return this
    }

    override fun asString() = "$name=$regrowthSeconds"

    override fun apply(pokemon: Pokemon) {
        pokemon.features.removeIf { it.name == NAME }
        pokemon.features.add(this)
        pokemon.updateAspects()
    }

    override fun matches(pokemon: Pokemon): Boolean {
        val other = pokemon.getFeature<GoatHornRegrowthSpeciesFeature>(NAME) ?: return false
        return other.leftRegrowthSeconds == leftRegrowthSeconds &&
            other.rightRegrowthSeconds == rightRegrowthSeconds
    }

    private fun createHorn(entity: PokemonEntity): ItemStack {
        val randomSource = RandomSource.create(entity.uuid.hashCode().toLong())
        val tagKey = InstrumentTags.REGULAR_GOAT_HORNS
        val holderSet: HolderSet<Instrument> = BuiltInRegistries.INSTRUMENT.getOrCreateTag(tagKey)
        return InstrumentItem.create(Items.GOAT_HORN, holderSet.getRandomElement(randomSource).get())
    }

    fun onRam(pokemonEntity: PokemonEntity) {
        val loseLeftHorn = when {
            leftRegrowthSeconds <= 0 && rightRegrowthSeconds <= 0 -> listOf(true, false).random()
            leftRegrowthSeconds <= 0 -> true
            rightRegrowthSeconds <= 0 -> false
            else -> return
        }
        val itemEntity = pokemonEntity.spawnAtLocation(createHorn(pokemonEntity)) ?: return
        if (loseLeftHorn) {
            leftRegrowthSeconds = CobblemonMechanics.goatHorns.regrowthSeconds
        } else {
            rightRegrowthSeconds = CobblemonMechanics.goatHorns.regrowthSeconds
        }
        pokemonEntity.level().playSound(null, pokemonEntity.blockPosition(), SoundEvents.GOAT_HORN_BREAK, SoundSource.NEUTRAL)
        pokemonEntity.pokemon.updateAspects()
        pokemonEntity.pokemon.markFeatureDirty(this)
        pokemonEntity.jitterDropItem(itemEntity)
    }

    override fun onSecondPassed(world: ServerLevel, pokemon: Pokemon, entity: PokemonEntity?) {
        if (regrowthSeconds <= 0) return
        if (CobblemonMechanics.goatHorns.onlyRegrowWhenSentOut && entity == null) return
        if (entity == null && pokemon.entity != null) return

        if (leftRegrowthSeconds > 0) leftRegrowthSeconds--
        if (rightRegrowthSeconds > 0) rightRegrowthSeconds--
        pokemon.updateAspects()
        pokemon.markFeatureDirty(this)
    }

    companion object {
        const val NAME = "goat_horn_regrowth"
    }
}

object GoatHornRegrowthSpeciesFeatureProvider : SpeciesFeatureProvider<GoatHornRegrowthSpeciesFeature>, CustomPokemonPropertyType<GoatHornRegrowthSpeciesFeature>, AspectProvider {
    override val keys: Iterable<String> = setOf(GoatHornRegrowthSpeciesFeature.NAME)
    override val needsKey: Boolean = true

    fun getFromPokemon(pokemon: Pokemon): GoatHornRegrowthSpeciesFeature? {
        val mechanic = CobblemonMechanics.goatHorns
        if (pokemon.species.resourceIdentifier.toString() !in mechanic.includedPokemon) {
            return null
        }
        return pokemon.getFeature(GoatHornRegrowthSpeciesFeature.NAME)
    }

    override fun invoke(pokemon: Pokemon): GoatHornRegrowthSpeciesFeature? {
        val mechanic = CobblemonMechanics.goatHorns
        if (pokemon.species.resourceIdentifier.toString() !in mechanic.includedPokemon) {
            return null
        }
        return pokemon.getFeature(GoatHornRegrowthSpeciesFeature.NAME) ?: GoatHornRegrowthSpeciesFeature()
    }

    override fun invoke(nbt: CompoundTag): GoatHornRegrowthSpeciesFeature? {
        return if (
            nbt.contains(DataKeys.GOAT_HORN_REGROWTH_SECONDS) ||
            nbt.contains(DataKeys.GOAT_LEFT_HORN_REGROWTH_SECONDS) ||
            nbt.contains(DataKeys.GOAT_RIGHT_HORN_REGROWTH_SECONDS)
        ) {
            GoatHornRegrowthSpeciesFeature().also { it.loadFromNBT(nbt) }
        } else null
    }

    override fun invoke(json: JsonObject): GoatHornRegrowthSpeciesFeature? {
        return if (
            json.has(DataKeys.GOAT_HORN_REGROWTH_SECONDS) ||
            json.has(DataKeys.GOAT_LEFT_HORN_REGROWTH_SECONDS) ||
            json.has(DataKeys.GOAT_RIGHT_HORN_REGROWTH_SECONDS)
        ) {
            GoatHornRegrowthSpeciesFeature().also { it.loadFromJSON(json) }
        } else null
    }

    override fun fromString(value: String?): GoatHornRegrowthSpeciesFeature? {
        val mechanic = CobblemonMechanics.goatHorns
        return if (value == null) {
            GoatHornRegrowthSpeciesFeature(regrowthSeconds = mechanic.regrowthSeconds)
        } else if (value.isInt()) {
            GoatHornRegrowthSpeciesFeature(regrowthSeconds = value.toInt())
        } else {
            null
        }
    }

    override fun examples() = listOf(CobblemonMechanics.goatHorns.regrowthSeconds.toString())

    override fun provide(pokemon: Pokemon): Set<String> {
        return pokemon.getFeature<GoatHornRegrowthSpeciesFeature>(GoatHornRegrowthSpeciesFeature.NAME)
            ?.getAspects()
            ?: emptySet()
    }

    override fun provide(properties: PokemonProperties): Set<String> {
        return properties.customProperties.filterIsInstance<GoatHornRegrowthSpeciesFeature>()
            .firstOrNull()
            ?.getAspects()
            ?: emptySet()
    }
}

private fun GoatHornRegrowthSpeciesFeature.getAspects(): Set<String> {
    val mechanic = CobblemonMechanics.goatHorns
    return buildSet {
        if (leftRegrowthSeconds > 0) {
            add("lost-left-horn")
            addAll(mechanic.getAspects(leftRegrowthSeconds, false))
        }
        if (rightRegrowthSeconds > 0) {
            add("lost-right-horn")
            addAll(mechanic.getAspects(rightRegrowthSeconds, true))
        }
    }
}
