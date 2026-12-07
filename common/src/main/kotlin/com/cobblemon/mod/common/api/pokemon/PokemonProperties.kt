/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pokemon

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.Cobblemon.config
import com.cobblemon.mod.common.CobblemonMovesetBuilders
import com.cobblemon.mod.common.api.abilities.Abilities
import com.cobblemon.mod.common.api.abilities.Ability
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.pokemon.ShinyChanceCalculationEvent
import com.cobblemon.mod.common.api.moves.Moves
import com.cobblemon.mod.common.api.pokeball.PokeBalls
import com.cobblemon.mod.common.api.pokemon.aspect.AspectProvider
import com.cobblemon.mod.common.api.pokemon.stats.Stat
import com.cobblemon.mod.common.api.pokemon.stats.Stats
import com.cobblemon.mod.common.api.pokemon.status.Statuses
import com.cobblemon.mod.common.api.properties.CustomPokemonProperty
import com.cobblemon.mod.common.api.types.ElementalTypes
import com.cobblemon.mod.common.api.types.tera.TeraTypes
import com.cobblemon.mod.common.api.types.tera.elemental.ElementalTypeTeraType
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.pokemon.EVs
import com.cobblemon.mod.common.pokemon.FormData
import com.cobblemon.mod.common.pokemon.Gender
import com.cobblemon.mod.common.pokemon.IVs
import com.cobblemon.mod.common.pokemon.OriginalTrainerType
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.pokemon.RenderablePokemon
import com.cobblemon.mod.common.pokemon.stat.CobblemonStatProvider
import com.cobblemon.mod.common.pokemon.status.PersistentStatus
import com.cobblemon.mod.common.util.DataKeys
import com.cobblemon.mod.common.util.adapters.RegistryAccessResolver
import com.cobblemon.mod.common.util.asIdentifierDefaultingNamespace
import com.cobblemon.mod.common.util.isDouble
import com.cobblemon.mod.common.util.isFloat
import com.cobblemon.mod.common.util.isUuid
import com.cobblemon.mod.common.util.server
import com.cobblemon.mod.common.util.simplify
import com.cobblemon.mod.common.util.splitMap
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.mojang.brigadier.StringReader
import com.mojang.serialization.Codec
import com.mojang.serialization.JsonOps
import java.util.UUID
import kotlin.math.min
import kotlin.random.Random
import net.minecraft.ResourceLocationException
import net.minecraft.advancements.critereon.ItemPredicate
import net.minecraft.commands.arguments.item.ItemInput
import net.minecraft.commands.arguments.item.ItemParser
import net.minecraft.core.HolderLookup
import net.minecraft.core.component.DataComponentPredicate
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.NbtOps
import net.minecraft.nbt.StringTag
import net.minecraft.nbt.Tag
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import kotlin.jvm.optionals.getOrNull

/**
 * A grouping of typical, selectable properties for a Pokémon. This is serializable
 * on its own and can be used to apply properties to a [Pokemon] or [PokemonEntity],
 * as well as check that a [Pokemon] or [PokemonEntity] matches all the defined
 * properties.
 *
 * Custom property types can be registered using [CustomPokemonProperty.register].
 *
 * Parsing a [PokemonProperties] from text is done using [PokemonProperties.parse]
 *
 * @author Hiroku
 * @since November 23rd, 2021
 */
open class PokemonProperties {
    companion object {

        @JvmStatic
        val CODEC: Codec<PokemonProperties> = Codec.STRING.xmap(
            { parse(it) },
            { it.asString() }
        )

        @JvmStatic
        val CUSTOM_PROPERTIES_CODEC: Codec<MutableList<CustomPokemonProperty>> = Codec.list(Codec.STRING)
            .xmap(
                { string -> parse(string.joinToString(" ")).customProperties },
                { customProperties -> customProperties.map { it.asString() } }
            )

        @JvmOverloads
        fun parse(string: String, delimiter: String = " ", assigner: String = "="): PokemonProperties {
            val props = PokemonProperties()
            props.originalString = string
            val keyPairs = string.splitMap(delimiter, assigner)
            props.customProperties = CustomPokemonProperty.properties.flatMap { property ->
                val matchedKeyPairs = keyPairs.filter { it.first.lowercase() in property.keys }
                if (matchedKeyPairs.isEmpty()) {
                    if (!property.needsKey) {
                        var savedProperty: CustomPokemonProperty? = null
                        val keyPair = keyPairs.find { keyPair ->
                            savedProperty = property.fromString(keyPair.second)
                            return@find savedProperty != null
                        }
                        if (keyPair != null) {
                            keyPairs.remove(keyPair)
                        }
                        return@flatMap savedProperty?.let { listOf(it) } ?: emptyList()
                    } else {
                        return@flatMap emptyList()
                    }
                } else {
                    val properties = mutableListOf<CustomPokemonProperty>()
                    for ((customKey, customValue) in matchedKeyPairs) {
                        val property = property.fromString(customValue)
                        keyPairs.remove(customKey to customValue)
                        if (property != null) {
                            properties.add(property)
                        }
                    }
                    return@flatMap properties
                }
            }.toMutableList()
            props.gender = Gender.entries.toList().parsePropertyOfCollection(keyPairs, listOf("gender"), labelsOptional = true) { it.name.lowercase() }
            props.level = parseIntProperty(keyPairs, listOf("level", "lvl", "l"))?.coerceIn(1, Cobblemon.config.maxPokemonLevel)
            props.shiny = parseBooleanProperty(keyPairs, listOf("shiny", "s"))
            props.isAlpha = parseBooleanProperty(keyPairs, listOf("alpha", "is_alpha"))
            props.species = parseSpeciesIdentifier(keyPairs)
            props.form = parseForm(keyPairs)
            props.friendship = parseIntProperty(keyPairs, listOf("friendship"))?.coerceIn(0, Cobblemon.config.maxPokemonFriendship)
            props.fullness = parseIntProperty(keyPairs, listOf("fullness"))
            props.pokeball = parseIdentifierOfRegistry(keyPairs, listOf("pokeball")) { identifier -> PokeBalls.getPokeBall(identifier)?.name?.toString() }
            props.nature = parseIdentifierOfRegistry(keyPairs, listOf("nature")) { identifier -> Natures.getNature(identifier)?.name?.toString() }
            props.ability = parseStringOfRegistry(keyPairs, listOf("ability")) { Abilities.get(it)?.name }
            props.status = parseStringOfRegistry(keyPairs, listOf("status")) { (Statuses.getStatus(it) ?: Statuses.getStatus(it.asIdentifierDefaultingNamespace()))?.showdownName }
            props.nickname = parseText(keyPairs, listOf("nickname", "nick"))
            props.type = parseStringOfRegistry(keyPairs, listOf("type", "elemental_type")) { ElementalTypes.get(it)?.showdownId }
            props.teraType = parseIdentifierOfRegistry(keyPairs, listOf("tera_type", "tera")) { TeraTypes.get(it)?.id?.simplify() }
            props.dmaxLevel = parseIntProperty(keyPairs, listOf("dmax_level", "dmax"))?.coerceIn(0, Cobblemon.config.maxDynamaxLevel)
            props.gmaxFactor = parseBooleanProperty(keyPairs, listOf("gmax_factor", "gmax"))
            props.tradeable = parseBooleanProperty(keyPairs, listOf("tradeable", "tradable"))
            props.originalTrainerType = OriginalTrainerType.entries.toList().parsePropertyOfCollection(keyPairs, listOf("originaltrainertype", "ottype"), labelsOptional = true) { it.name.lowercase() }
            props.originalTrainer = parsePlayerProperty(keyPairs, listOf("originaltrainer", "ot"))
            props.moves = parseString(keyPairs, listOf("moves"))?.split(",")
            props.movesetBuilders = parseString(keyPairs, listOf("moveset_builders", "movesetbuilders", "moveset_builder", "movesetbuilder"))?.split(",")?.mapNotNull {
                try {
                    it.asIdentifierDefaultingNamespace()
                } catch (_: ResourceLocationException) {
                    null
                }
            }
            props.heldItem = parseItem(keyPairs, listOf("helditem", "held_item"))
            props.cosmeticItem = parseItem(keyPairs, listOf("cosmetic", "cosmeticitem", "cosmetic_item"))
            props.minPerfectIVs = parseIntProperty(keyPairs, listOf("min_perfect_ivs"))?.coerceIn(0, Stats.PERMANENT.size)
            props.scaleModifier = parseFloatProperty(keyPairs, listOf("scale_modifier"))

            val maybeIVs = IVs()
            val maybeEVs = EVs()
            Stats.PERMANENT.forEach{ stat ->
                val statName = stat.toString().lowercase()
                parseIntProperty(keyPairs, listOf("${statName}_iv"))?.coerceIn(0, IVs.MAX_VALUE)?.let { maybeIVs[stat] = it }
                parseIntProperty(keyPairs, listOf("${statName}_ev"))?.coerceIn(0, EVs.MAX_STAT_VALUE)?.let { maybeEVs[stat] = it }
            }
            props.ivs = maybeIVs
            props.evs = maybeEVs

            props.updateAspects()
            return props
        }

        private fun getMatchedKeyPair(keyPairs: MutableList<Pair<String, String?>>, labels: Iterable<String>): Pair<String, String?>? {
            return keyPairs.findLast { it.first in labels }
        }

        private fun parseText(keyPairs: MutableList<Pair<String, String?>>, labels: Iterable<String>): MutableComponent? {
            val matchingKeyPair = getMatchedKeyPair(keyPairs, labels) ?: return null
            val value = matchingKeyPair.second
            return if (value.isNullOrBlank()) {
                null
            } else {
                Component.translatable(value)
            }
        }

        private fun parseString(keyPairs: MutableList<Pair<String, String?>>, labels: Iterable<String>): String? {
            val matchingKeyPair = getMatchedKeyPair(keyPairs, labels) ?: return null
            val value = matchingKeyPair.second
            return if (value.isNullOrBlank()) {
                null
            } else {
                value
            }
        }

        private fun parseIntProperty(keyPairs: MutableList<Pair<String, String?>>, labels: Iterable<String>): Int? {
            val matchingKeyPair = getMatchedKeyPair(keyPairs, labels) ?: return null
            val value = matchingKeyPair.second
            return if (value == null || !value.isDouble()) {
                null
            } else {
                value.toDouble().toInt()
            }
        }

        private fun parseFloatProperty(keyPairs: MutableList<Pair<String, String?>>, labels: Iterable<String>): Float? {
            val matchingKeyPair = getMatchedKeyPair(keyPairs, labels) ?: return null
            val value = matchingKeyPair.second
            return if (value == null || !value.isFloat()) {
                null
            } else {
                value.toFloat()
            }
        }

        private fun parseIdentifierOfRegistry(keyPairs: MutableList<Pair<String, String?>>, validKeys: List<String>, valueFetcher: (ResourceLocation) -> String?): String? {
            val matched = getMatchedKeyPair(keyPairs, validKeys) ?: return null
            val value = matched.second?.lowercase() ?: return null
            return try {
                val identifier = value.asIdentifierDefaultingNamespace()
                valueFetcher(identifier)
            } catch (_: ResourceLocationException) {
                null
            }
        }

        private fun parseStringOfRegistry(keyPairs: MutableList<Pair<String, String?>>, validKeys: List<String>, valueFetcher: (String) -> String?): String? {
            val matched = getMatchedKeyPair(keyPairs, validKeys) ?: return null
            val value = matched.second?.lowercase() ?: return null
            return try {
                valueFetcher(value)
            } catch (_: ResourceLocationException) {
                null
            }
        }

        private fun parseSpeciesIdentifier(keyPairs: MutableList<Pair<String, String?>>): String? {
            fun cleanSpeciesName(string: String) = string.lowercase().replace("[^a-z0-9_:]".toRegex(), "")
            val matched = getMatchedKeyPair(keyPairs, listOf("species"))
            if (matched != null) {
                val value = matched.second?.let(::cleanSpeciesName) ?: return null
                return if (value.lowercase() == "random") {
                    "random"
                } else {
                    try {
                        val species = PokemonSpecies.getByIdentifier(value.asIdentifierDefaultingNamespace()) ?: return null
                        return if (species.resourceIdentifier.namespace == Cobblemon.MODID) species.resourceIdentifier.path else species.resourceIdentifier.toString()
                    } catch (e: ResourceLocationException) {
                        return null
                    }
                }
            } else {
                var species: String? = null

                val keyPair = keyPairs.find { pair ->
                    species = if (pair.second == null && pair.first.lowercase() == "random") {
                        "random"
                    } else {
                        try {
                            val identifier = cleanSpeciesName(pair.first).asIdentifierDefaultingNamespace()
                            val found = PokemonSpecies.getByIdentifier(identifier) ?: return@find false
                            if (found.resourceIdentifier.namespace == Cobblemon.MODID) found.resourceIdentifier.path else found.resourceIdentifier.toString()
                        } catch (e: ResourceLocationException) {
                            return@find false
                        }
                    }
                    return@find species != null
                }

                if (keyPair != null) {
                    keyPairs.remove(keyPair)
                }

                return species
            }
        }

        private fun parseForm(keyPairs: MutableList<Pair<String, String?>>): String? {
            val matchingKeyPair = getMatchedKeyPair(keyPairs, listOf("form")) ?: return null
            keyPairs.remove(matchingKeyPair)
            return matchingKeyPair.second
        }

        private fun parseBooleanProperty(keyPairs: MutableList<Pair<String, String?>>, labels: Iterable<String>): Boolean? {
            val matchingKeyPair = getMatchedKeyPair(keyPairs, labels) ?: return null
            keyPairs.remove(matchingKeyPair)
            return when (matchingKeyPair.second?.lowercase()) {
                null -> true
                "true", "yes" -> true
                "false", "no" -> false
                else -> null
            }
        }

        /**
         * Try and parse a Player reference, either as a Username (3 <= length <= 16) or a UUID (length == 36)
         */
        private fun parsePlayerProperty(keyPairs: MutableList<Pair<String, String?>>, labels: Iterable<String>): String? {
            val matchingKeyPair = getMatchedKeyPair(keyPairs, labels) ?: return null
            keyPairs.remove(matchingKeyPair)

            if (matchingKeyPair.second == null)
                return null

            val string = matchingKeyPair.second!!

            return if (string.length in 3..16 || (string.length == 36 && isUuid(string)) ) string else null
        }

        private fun <T> Iterable<T>.parsePropertyOfCollection(
            keyPairs: MutableList<Pair<String, String?>>,
            labels: Iterable<String>,
            labelsOptional: Boolean = false,
            stringer: (T) -> String
        ): T? {
            val matchingKeyPair = getMatchedKeyPair(keyPairs, labels)
            if (matchingKeyPair != null) {
                val value = matchingKeyPair.second?.lowercase()
                return if (value == null) {
                    null
                } else {
                    val matched = find { stringer(it).lowercase() == value }
                    if (matched != null) {
                        keyPairs.remove(matchingKeyPair)
                    }
                    matched
                }
            } else if (labelsOptional) {
                val keyPair = keyPairs.firstOrNull { pair -> any { stringer(it).lowercase() == pair.first } }
                if (keyPair != null) {
                    keyPairs.remove(keyPair)
                    return first { stringer(it).lowercase() == keyPair.first }
                }
            }
            return null
        }

        private fun parseItem(keyPairs: MutableList<Pair<String, String?>>, labels: Iterable<String>): ItemStack? {
            val matched = getMatchedKeyPair(keyPairs, labels) ?: return null
            val value = matched.second?.lowercase() ?: return null
            return try {
                val parseResult = ItemParser(RegistryAccessResolver.getAccess())
                    .parse(StringReader(value))
                val input = ItemInput(parseResult.item(), parseResult.components())

                input.createItemStack(1, false)
            } catch (_: Exception) {
                null
            }
        }
    }

    var originalString: String = ""

    var species: String? = null
    var nickname: MutableComponent? = null
    var form: String? = null
    var shiny: Boolean? = null
    var gender: Gender? = null
    var level: Int? = null
    var friendship: Int? = null
    var fullness: Int? = null
    var pokeball: String? = null
    var nature: String? = null
    var ability: String? = null
    var aspects: Set<String> = emptySet()
    var status: String? = null
    var type: String? = null
    var teraType: String? = null
    var dmaxLevel: Int? = null
    var gmaxFactor: Boolean? = null
    var tradeable: Boolean? = null
    var originalTrainerType: OriginalTrainerType? = null
    var originalTrainer: String? = null // Original Trainer by Username or UUID
    var moves: List<String>? = null
    var movesetBuilders: List<ResourceLocation>? = null
    var heldItem: ItemStack? = null
    var cosmeticItem: ItemStack? = null
    var scaleModifier: Float? = null
    var isAlpha: Boolean? = null

    var minPerfectIVs: Int? = null
    var ivs: IVs? = null
    var evs: EVs? = null
    var customProperties = mutableListOf<CustomPokemonProperty>()

    fun asRenderablePokemon() = RenderablePokemon(
        species = species?.let {
            return@let try {
                PokemonSpecies.getByIdentifier(it.asIdentifierDefaultingNamespace())
            } catch (e: ResourceLocationException) {
                PokemonSpecies.random()
            }
        } ?: PokemonSpecies.random(),
        aspects = aspects
    )

    fun apply(pokemon: Pokemon) {
        // Custom properties check could be duplicated but can't assume 3rd party hasn't done anything type specific
        this.customProperties.forEach { it.apply(pokemon) }
        this.commonApply(pokemon)
    }

    fun apply(pokemonEntity: PokemonEntity) {
        // Custom properties check could be duplicated but can't assume 3rd party hasn't done anything type specific
        this.customProperties.forEach { it.apply(pokemonEntity) }
        this.commonApply(pokemonEntity.pokemon)
    }

    fun applyCustomProperties(pokemonEntity: PokemonEntity) {
        this.customProperties.forEach { it.apply(pokemonEntity) }
    }

    private fun commonApply(pokemon: Pokemon) {
        species?.let {
            return@let try {
                if (it == "random") {
                    PokemonSpecies.implemented.random()
                } else {
                    PokemonSpecies.getByIdentifier(it.asIdentifierDefaultingNamespace())
                }
            } catch (e: ResourceLocationException) {
                null
            }
        }?.let { pokemon.species = it }
        nickname?.let { pokemon.nickname = it }
        form?.let { formID -> pokemon.species.forms.firstOrNull { it.formOnlyShowdownId().equals(formID, true) } }?.let { form -> pokemon.form = form }
        shiny?.let { pokemon.shiny = it }
        gender?.let { pokemon.gender = it }
        level?.let { pokemon.level = it }
        isAlpha?.let { pokemon.isAlpha = it }
        friendship?.also { pokemon.setFriendship(it) }
        fullness?.let { pokemon.currentFullness = it }
        pokeball?.let { PokeBalls.getPokeBall(it.asIdentifierDefaultingNamespace())?.let { pokeball -> pokemon.caughtBall = pokeball } }
        nature?.let  { Natures.getNature(it.asIdentifierDefaultingNamespace())?.let { nature -> pokemon.nature = nature } }
        customProperties.forEach { it.apply(pokemon) }
        ability?.let { this.createAbility(it, pokemon.form)?.let(pokemon::updateAbility) }
        status?.let { Statuses.getStatus(it)?.let { status -> if (status is PersistentStatus) pokemon.applyStatus(status) } }
        ivs?.let { ivs ->
            ivs.forEach { stat ->
                pokemon.setIV(stat.key, stat.value)
            }
            ivs.hyperTrainedIVs.forEach { stat ->
                pokemon.hyperTrainIV(stat.key, stat.value)
            }
        }
        minPerfectIVs?.let {
            CobblemonStatProvider.ofType(Stat.Type.PERMANENT).shuffled().take(it).forEach { stat ->
                pokemon.setIV(stat, IVs.MAX_VALUE)
            }
        }
        evs?.let { evs ->
            evs.forEach { stat ->
                pokemon.setEV(stat.key, stat.value)
            }
        }
        teraType?.let { TeraTypes.get(it.asIdentifierDefaultingNamespace())?.let { type -> pokemon.teraType = type } }
        dmaxLevel?.let { pokemon.dmaxLevel = it }
        gmaxFactor?.let { pokemon.gmaxFactor = it }
        tradeable?.let { pokemon.tradeable = it }
        // If it has been explicitly set to NONE, clear the stored information, including the originalTrainer property
        originalTrainerType?.let {
            if (it == OriginalTrainerType.NONE) {
                pokemon.removeOriginalTrainer()
                originalTrainer = null
            }
        }
        originalTrainer?.let { ot ->
            val type = originalTrainerType ?: pokemon.originalTrainerType
            when (type) {
                OriginalTrainerType.PLAYER -> {
                    when (ot.length) {
                        in 3..16 -> server()?.profileCache?.get(ot)?.get()?.id // OT is a Username
                        36 -> UUID.fromString(ot) // OT is a UUID
                        else -> null // OT is invalid
                    }?.let { uuid -> pokemon.setOriginalTrainer(uuid) }
                }
                OriginalTrainerType.NPC -> pokemon.setOriginalTrainer(ot)
                else -> {}
            }
            pokemon.refreshOriginalTrainer()
        }
        moves?.let { moves ->
            if (pokemon.moveSet.getMoves().isEmpty()) {
                pokemon.initializeMovesetFromDefault()
            }
            val moveTemplates = moves.mapNotNull(Moves::getByName).shuffled()
            val replaceableIndices = (0..3).filterNot { pokemon.moveSet[it]?.template?.let(moveTemplates::contains) == true }.shuffled()
            val insertableMoves = moveTemplates.filterNot { pokemon.moveSet.any { move -> move.template == it } }
            if (replaceableIndices.isNotEmpty() && insertableMoves.isNotEmpty()) {
                val insertingMoves = insertableMoves.subList(0, min(replaceableIndices.size, insertableMoves.size))
                pokemon.moveSet.doWithoutEmitting {
                    insertingMoves.forEachIndexed { index, move -> pokemon.moveSet.setMove(replaceableIndices[index], move.create()); pokemon.moveSet[replaceableIndices[index]]!!.update() }
                }
                pokemon.moveSet.update()
            }
        }
        movesetBuilders?.let { movesetBuilders ->
            val builders = movesetBuilders.mapNotNull { CobblemonMovesetBuilders.movesetBuilders[it] }
            if (builders.isNotEmpty()) {
                val movesetBuilder = builders.random()
                pokemon.initializeMovesetFrom(movesetBuilder)
            }
        }
        heldItem?.let { stack ->
            if (stack.isEmpty) return@let
            pokemon.swapHeldItem(stack, decrement = true, aiCanDrop = false)
        }
        cosmeticItem?.let { stack ->
            if (stack.isEmpty) return@let
            pokemon.swapCosmeticItem(stack, decrement = true)
        }
        scaleModifier?.let { pokemon.scaleModifier = it }
        pokemon.updateAspects()
    }

    fun matches(pokemon: Pokemon): Boolean {
        // Custom properties check could be duplicated but can't assume 3rd party hasn't done anything type specific
        return this.commonMatches(pokemon) && this.customProperties.none { !it.matches(pokemon) }
    }

    fun matches(pokemonEntity: PokemonEntity): Boolean {
        // Custom properties check could be duplicated but can't assume 3rd party hasn't done anything type specific
        return this.commonMatches(pokemonEntity.pokemon) && this.customProperties.none { !it.matches(pokemonEntity) }
    }

    fun matches(properties: PokemonProperties): Boolean {
        return properties.asString() == this.asString()
    }

    private fun commonMatches(pokemon: Pokemon): Boolean {
        level?.takeIf { it != pokemon.level }?.let { return false }
        shiny?.takeIf { it != pokemon.shiny }?.let { return false }
        gender?.takeIf { it != pokemon.gender }?.let { return false }
        species?.run {
            try {
                val species = if (this == "random") {
                    PokemonSpecies.species.random()
                } else {
                    PokemonSpecies.getByIdentifier(this.asIdentifierDefaultingNamespace()) ?: return@run
                }
                if (pokemon.species != species) {
                    return false
                }
            } catch (e: ResourceLocationException) {
                return false
            }
        }
        nickname?.takeIf { it.string != pokemon.nickname?.string }?.let { return false }
        form?.takeIf { !it.equals(pokemon.form.name, true) }?.let { return false }
        friendship?.takeIf { it != pokemon.friendship }?.let { return false }
        fullness?.takeIf { it != pokemon.currentFullness }?.let { return false }
        pokeball?.takeIf { it != pokemon.caughtBall.name.toString() }?.let { return false }
        nature?.takeIf { it != pokemon.nature.name.toString() }?.let { return false }
        ability?.takeIf { it != pokemon.ability.name }?.let { return false }
        isAlpha?.takeIf { it != pokemon.isAlpha }?.let { return false }
        status?.takeIf { it != pokemon.status?.status?.showdownName }?.let { return false }
        minPerfectIVs?.takeIf { pokemon.ivs.count { stat -> stat.value == IVs.MAX_VALUE } < it }?.let { return false }
        ivs?.forEach{ stat ->
            if (stat.value != pokemon.ivs[stat.key]) { return false }
        }
        evs?.forEach{ stat ->
            if (stat.value != pokemon.evs[stat.key]) { return false }
        }
        type?.takeIf { pokemon.types.none { type -> type.name.equals(it, true) } }?.let { return false }
        teraType?.takeIf { it.asIdentifierDefaultingNamespace() != pokemon.teraType.id }?.let { return false }
        dmaxLevel?.takeIf { it != pokemon.dmaxLevel }?.let { return false }
        gmaxFactor?.takeIf { it != pokemon.gmaxFactor }?.let { return false }
        tradeable?.takeIf { it != pokemon.tradeable }?.let { return false }
        originalTrainer?.takeIf { it != pokemon.originalTrainer }?.let { return false }
        originalTrainerType?.takeIf { it != pokemon.originalTrainerType }?.let { return false }
        moves?.takeIf { it.any { move -> pokemon.moveSet.none { it.template.name == move } } }?.let { return false }
        heldItem?.takeIf { stack ->
            val predicate = ItemPredicate.Builder.item()
                .of(pokemon.heldItem.item)
                .hasComponents(DataComponentPredicate.allOf(pokemon.heldItem.components))
                .build()

            return@takeIf !predicate.test(stack)
        }?.let { return false }
        cosmeticItem?.takeIf { stack ->
            val predicate = ItemPredicate.Builder.item()
                .of(pokemon.heldItem.item)
                .hasComponents(DataComponentPredicate.allOf(pokemon.heldItem.components))
                .build()

            return@takeIf !predicate.test(stack)
        }?.let { return false }
        scaleModifier?.takeIf { it != pokemon.scaleModifier }?.let { return false }
        return true
    }

    // TODO Review the need for this, usage for us is in commands that deviate from the behavior established by multiple Pokémon query equivalent
    fun isSubSetOf(properties: PokemonProperties): Boolean {
        level?.takeIf { it != properties.level }?.let { return false }
        shiny?.takeIf { it != ("shiny" in properties.aspects) }?.let { return false }
        gender?.takeIf { it != properties.gender }?.let { return false }
        species?.run {
            try {
                // TODO get context on this bit, it's highly unlikely two randoms would result in the same Pokémon, doesn't mean the prop is not equal?
                val species = if (this == "random") {
                    PokemonSpecies.species.random()
                } else {
                    PokemonSpecies.getByIdentifier(this.asIdentifierDefaultingNamespace()) ?: return@run
                }
                if (properties.species != species.resourceIdentifier.toString()) {
                    return false
                }
            } catch (_: ResourceLocationException) {}
        }
        nickname?.takeIf { it.string != properties.nickname?.string }?.let { return false }
        form?.takeIf { !it.equals(properties.form, true) }?.let { return false }
        friendship?.takeIf { it != properties.friendship }?.let { return false }
        pokeball?.takeIf { it != properties.pokeball }?.let { return false }
        nature?.takeIf { it != properties.nature }?.let { return false }
        isAlpha?.takeIf { it != properties.isAlpha }?.let { return false }
        ability?.takeIf { it != properties.ability }?.let { return false }
        status?.takeIf { it != properties.status }?.let { return false }
        minPerfectIVs?.takeIf { it != properties.minPerfectIVs }?.let { return false }
        ivs?.let{ ivs ->
            ivs.forEach{ stat ->
                //If the potential subset has IV and the main set does not then it cant be a subset
                val propertiesIVs = properties.ivs ?: return false
                if (stat.value != propertiesIVs[stat.key]) { return false }
            }
        }
        evs?.let{ evs ->
            evs.forEach{ stat ->
                //If the potential subset has EV and the main set does not then it cant be a subset
                val propertiesEVs = properties.evs ?: return false
                if (stat.value != propertiesEVs[stat.key]) { return false }
            }
        }
        type?.takeIf { !it.equals(properties.type, true) }?.let { return false }
        teraType?.takeIf { it != properties.teraType }?.let { return false }
        dmaxLevel?.takeIf { it != properties.dmaxLevel }?.let { return false }
        gmaxFactor?.takeIf { it != properties.gmaxFactor }?.let { return false }
        tradeable?.takeIf { it != properties.tradeable }?.let { return false }
        originalTrainer?.takeIf { it != properties.originalTrainer }?.let{ return false }
        originalTrainerType?.takeIf { it != properties.originalTrainerType }?.let{ return false }
        moves?.takeIf { it.any { move -> properties.moves?.none { it == move } == true } }?.let { return false }
        fullness?.takeIf { it != properties.fullness }?.let { return false }
        scaleModifier?.takeIf { it != properties.scaleModifier }?.let { return false }
        return true
    }

    @JvmOverloads
    fun create(player: ServerPlayer? = null): Pokemon {
        val pokemon = Pokemon()
        apply(pokemon)
        pokemon.initialize()
        roll(pokemon, player)
        return pokemon
    }

    // TEST YOUR LUCK!
    @JvmOverloads
    fun roll(pokemon: Pokemon, player: ServerPlayer? = null) {
        val baseTypes = pokemon.form.types.toList()
        var shinyRate = config.shinyRate
        CobblemonEvents.SHINY_CHANCE_CALCULATION.post(ShinyChanceCalculationEvent(shinyRate, pokemon)) { event ->
            shinyRate = event.calculate(player)
        }
        if (this.shiny == null) pokemon.shiny = shinyRate.checkRate()
        if (this.teraType == null) pokemon.teraType =
            if (config.teraTypeRate.checkRate()) {
                var picked = TeraTypes.random(true)
                while (picked is ElementalTypeTeraType && picked.type in pokemon.types) {
                    picked = TeraTypes.random(true)
                }
                picked
            }
            else TeraTypes.forElementalType(baseTypes.random())
        isAlpha?.let { pokemon.isAlpha = it }
        if (this.scaleModifier == null) {
            pokemon.initializeScale()
        }
    }

    @JvmOverloads
    fun createEntity(world: Level, player: ServerPlayer? = null): PokemonEntity {
        val pokemon = create(player)
        return PokemonEntity(world, pokemon).also { applyCustomProperties(it) }
    }

    // TODO Codecs at some point
    fun saveToNBT(registryLookup: HolderLookup.Provider): CompoundTag {
        val nbt = CompoundTag()
        originalString.let { nbt.putString(DataKeys.POKEMON_PROPERTIES_ORIGINAL_TEXT, it) }
        level?.let { nbt.putInt(DataKeys.POKEMON_LEVEL, it) }
        shiny?.let { nbt.putBoolean(DataKeys.POKEMON_SHINY, it) }
        gender?.let { nbt.putString(DataKeys.POKEMON_GENDER, it.name) }
        species?.let { nbt.putString(DataKeys.POKEMON_SPECIES_TEXT, it) }
        nickname?.let { nbt.putString(DataKeys.POKEMON_NICKNAME, Component.Serializer.toJson(it, registryLookup)) }
        form?.let { nbt.putString(DataKeys.POKEMON_FORM_ID, it) }
        friendship?.let { nbt.putInt(DataKeys.POKEMON_FRIENDSHIP, it) }
        fullness?.let { nbt.putInt(DataKeys.POKEMON_FULLNESS, it) }
        pokeball?.let { nbt.putString(DataKeys.POKEMON_CAUGHT_BALL, it) }
        nature?.let { nbt.putString(DataKeys.POKEMON_NATURE, it) }
        ability?.let { nbt.putString(DataKeys.POKEMON_ABILITY, it) }
        isAlpha?.let { nbt.putBoolean(DataKeys.POKEMON_ALPHA, it) }
        status?.let { nbt.putString(DataKeys.POKEMON_STATUS_NAME, it) }
        minPerfectIVs?.let { nbt.putInt(DataKeys.POKEMON_MIN_PERFECT_IVS, it) }
        ivs?.let { nbt.put(DataKeys.POKEMON_IVS, IVs.CODEC.encodeStart(NbtOps.INSTANCE, it).result().get()) }
        evs?.let { nbt.put(DataKeys.POKEMON_EVS, EVs.CODEC.encodeStart(NbtOps.INSTANCE, it).result().get()) }
        type?.let { nbt.putString(DataKeys.ELEMENTAL_TYPE, it) }
        teraType?.let { nbt.putString(DataKeys.POKEMON_TERA_TYPE, it) }
        dmaxLevel?.let { nbt.putInt(DataKeys.POKEMON_DMAX_LEVEL, it) }
        gmaxFactor?.let { nbt.putBoolean(DataKeys.POKEMON_GMAX_FACTOR, it) }
        tradeable?.let { nbt.putBoolean(DataKeys.POKEMON_TRADEABLE, it) }
        originalTrainerType?.let { nbt.putInt(DataKeys.POKEMON_ORIGINAL_TRAINER_TYPE, it.ordinal) }
        originalTrainer?.let { nbt.putString(DataKeys.POKEMON_ORIGINAL_TRAINER, it) }
        moves?.let { nbt.putString(DataKeys.POKEMON_PROPERTIES_MOVES, it.joinToString(separator = ",")) }
        movesetBuilders?.let { nbt.putString(DataKeys.POKEMON_PROPERTIES_MOVESET_BUILDERS, it.joinToString(separator = ",") { source -> source.toString() }) }
        heldItem?.let {
            val tag = ItemStack.SINGLE_ITEM_CODEC.encodeStart(NbtOps.INSTANCE, it)
            nbt.put(DataKeys.POKEMON_PROPERTIES_HELDITEM, tag.orThrow)
        }
        cosmeticItem?.let {
            val tag = ItemStack.SINGLE_ITEM_CODEC.encodeStart(NbtOps.INSTANCE, it)
            nbt.put(DataKeys.POKEMON_PROPERTIES_COSMETICITEM, tag.orThrow)
        }
        scaleModifier?.let { nbt.putFloat(DataKeys.POKEMON_SCALE_MODIFIER, it) }
        val custom = ListTag()
        customProperties.map { StringTag.valueOf(it.asString()) }.forEach { custom.add(it) }
        nbt.put(DataKeys.POKEMON_PROPERTIES_CUSTOM, custom)
        return nbt
    }

    // TODO Codecs at some point
    fun loadFromNBT(tag: CompoundTag, registryLookup: HolderLookup.Provider): PokemonProperties {
        originalString = tag.getString(DataKeys.POKEMON_PROPERTIES_ORIGINAL_TEXT)
        level = if (tag.contains(DataKeys.POKEMON_LEVEL)) tag.getInt(DataKeys.POKEMON_LEVEL) else null
        shiny = if (tag.contains(DataKeys.POKEMON_SHINY)) tag.getBoolean(DataKeys.POKEMON_SHINY) else null
        gender = if (tag.contains(DataKeys.POKEMON_GENDER)) Gender.valueOf(tag.getString(DataKeys.POKEMON_GENDER)) else null
        species = if (tag.contains(DataKeys.POKEMON_SPECIES_TEXT)) tag.getString(DataKeys.POKEMON_SPECIES_TEXT) else null
        nickname = if (tag.contains(DataKeys.POKEMON_NICKNAME)) Component.Serializer.fromJson(tag.getString(DataKeys.POKEMON_NICKNAME), registryLookup) else null
        form = if (tag.contains(DataKeys.POKEMON_FORM_ID)) tag.getString(DataKeys.POKEMON_FORM_ID) else null
        friendship = if (tag.contains(DataKeys.POKEMON_FRIENDSHIP)) tag.getInt(DataKeys.POKEMON_FRIENDSHIP) else null
        fullness = if (tag.contains(DataKeys.POKEMON_FULLNESS)) tag.getInt(DataKeys.POKEMON_FULLNESS) else null
        pokeball = if (tag.contains(DataKeys.POKEMON_CAUGHT_BALL)) tag.getString(DataKeys.POKEMON_CAUGHT_BALL) else null
        nature = if (tag.contains(DataKeys.POKEMON_NATURE)) tag.getString(DataKeys.POKEMON_NATURE) else null
        ability = if (tag.contains(DataKeys.POKEMON_ABILITY)) tag.getString(DataKeys.POKEMON_ABILITY) else null
        isAlpha = if (tag.contains(DataKeys.POKEMON_ALPHA)) tag.getBoolean(DataKeys.POKEMON_ALPHA) else null
        status = if (tag.contains(DataKeys.POKEMON_STATUS_NAME)) tag.getString(DataKeys.POKEMON_STATUS_NAME) else null
        minPerfectIVs = if (tag.contains(DataKeys.POKEMON_MIN_PERFECT_IVS)) tag.getInt(DataKeys.POKEMON_MIN_PERFECT_IVS) else null
        ivs = if (tag.contains(DataKeys.POKEMON_IVS)) IVs.CODEC.decode(NbtOps.INSTANCE, tag.getCompound(DataKeys.POKEMON_IVS)).result().getOrNull()?.first else null
        evs = if (tag.contains(DataKeys.POKEMON_EVS)) EVs.CODEC.decode(NbtOps.INSTANCE, tag.getCompound(DataKeys.POKEMON_EVS)).result().getOrNull()?.first else null
        type = if (tag.contains(DataKeys.ELEMENTAL_TYPE)) tag.getString(DataKeys.ELEMENTAL_TYPE) else null
        teraType = if (tag.contains(DataKeys.POKEMON_TERA_TYPE)) tag.getString(DataKeys.POKEMON_TERA_TYPE) else null
        dmaxLevel = if (tag.contains(DataKeys.POKEMON_DMAX_LEVEL)) tag.getInt(DataKeys.POKEMON_DMAX_LEVEL) else null
        gmaxFactor = if (tag.contains(DataKeys.POKEMON_GMAX_FACTOR)) tag.getBoolean(DataKeys.POKEMON_GMAX_FACTOR) else null
        tradeable = if (tag.contains(DataKeys.POKEMON_TRADEABLE)) tag.getBoolean(DataKeys.POKEMON_TRADEABLE) else null
        originalTrainerType = if (tag.contains(DataKeys.POKEMON_ORIGINAL_TRAINER_TYPE)) OriginalTrainerType.valueOf(tag.getString(DataKeys.POKEMON_ORIGINAL_TRAINER_TYPE)) else null
        originalTrainer = if (tag.contains(DataKeys.POKEMON_ORIGINAL_TRAINER)) tag.getString(DataKeys.POKEMON_ORIGINAL_TRAINER) else null
        moves = if (tag.contains(DataKeys.POKEMON_PROPERTIES_MOVES)) tag.getString(DataKeys.POKEMON_PROPERTIES_MOVES).split(",") else null
        movesetBuilders = if (tag.contains(DataKeys.POKEMON_PROPERTIES_MOVESET_BUILDERS)) tag.getString(DataKeys.POKEMON_PROPERTIES_MOVESET_BUILDERS).split(",").map { it.asIdentifierDefaultingNamespace() } else null
        scaleModifier = if (tag.contains(DataKeys.POKEMON_SCALE_MODIFIER)) tag.getFloat(DataKeys.POKEMON_SCALE_MODIFIER) else null
        heldItem = when(tag.contains(DataKeys.POKEMON_PROPERTIES_HELDITEM)) {
            true -> ItemStack.parse(RegistryAccessResolver.getAccess(), tag.get(DataKeys.POKEMON_PROPERTIES_HELDITEM)!!).getOrNull()
            false -> null
        }
        cosmeticItem = when(tag.contains(DataKeys.POKEMON_PROPERTIES_COSMETICITEM)) {
            true -> ItemStack.parse(RegistryAccessResolver.getAccess(), tag.get(DataKeys.POKEMON_PROPERTIES_COSMETICITEM)!!).getOrNull()
            false -> null
        }

        val custom = tag.getList(DataKeys.POKEMON_PROPERTIES_CUSTOM, Tag.TAG_STRING.toInt())
        // This is kinda gross
        custom.forEach { customProperties.addAll(parse(it.asString).customProperties) }
        updateAspects()
        return this
    }

    // TODO Codecs at some point
    fun saveToJSON(): JsonObject {
        val json = JsonObject()
        originalString.let { json.addProperty(DataKeys.POKEMON_PROPERTIES_ORIGINAL_TEXT, it) }
        level?.let { json.addProperty(DataKeys.POKEMON_LEVEL, it) }
        shiny?.let { json.addProperty(DataKeys.POKEMON_SHINY, it) }
        gender?.let { json.addProperty(DataKeys.POKEMON_GENDER, it.name) }
        species?.let { json.addProperty(DataKeys.POKEMON_SPECIES_TEXT, it) }
        nickname?.let { json.addProperty(DataKeys.POKEMON_NICKNAME, it.string) }
        form?.let { json.addProperty(DataKeys.POKEMON_FORM_ID, it) }
        friendship?.let { json.addProperty(DataKeys.POKEMON_FRIENDSHIP, it) }
        fullness?.let { json.addProperty(DataKeys.POKEMON_FULLNESS, it) }
        pokeball?.let { json.addProperty(DataKeys.POKEMON_CAUGHT_BALL, it) }
        nature?.let { json.addProperty(DataKeys.POKEMON_NATURE, it) }
        ability?.let { json.addProperty(DataKeys.POKEMON_ABILITY, it) }
        isAlpha?.let { json.addProperty(DataKeys.POKEMON_ALPHA, it) }
        status?.let { json.addProperty(DataKeys.POKEMON_STATUS_NAME, it) }
        minPerfectIVs?.let { json.addProperty(DataKeys.POKEMON_MIN_PERFECT_IVS, it) }
        ivs?.let { json.add(DataKeys.POKEMON_IVS, IVs.CODEC.encodeStart(JsonOps.INSTANCE, it).result().get()) }
        evs?.let { json.add(DataKeys.POKEMON_EVS, EVs.CODEC.encodeStart(JsonOps.INSTANCE, it).result().get()) }
        type?.let { json.addProperty(DataKeys.ELEMENTAL_TYPE, it) }
        teraType?.let { json.addProperty(DataKeys.POKEMON_TERA_TYPE, it) }
        dmaxLevel?.let { json.addProperty(DataKeys.POKEMON_DMAX_LEVEL, it) }
        gmaxFactor?.let { json.addProperty(DataKeys.POKEMON_GMAX_FACTOR, it) }
        tradeable?.let { json.addProperty(DataKeys.POKEMON_TRADEABLE, it) }
        originalTrainerType?.let { json.addProperty(DataKeys.POKEMON_ORIGINAL_TRAINER_TYPE, it.name) }
        originalTrainer?.let { json.addProperty(DataKeys.POKEMON_ORIGINAL_TRAINER, it) }
        moves?.let { json.addProperty(DataKeys.POKEMON_PROPERTIES_MOVES, it.joinToString(separator = ",")) }
        movesetBuilders?.let { json.addProperty(DataKeys.POKEMON_PROPERTIES_MOVESET_BUILDERS, it.joinToString(separator = ",") { source -> source.toString() }) }
        heldItem?.let {
            json.add(
                DataKeys.POKEMON_PROPERTIES_HELDITEM,
                ItemStack.SINGLE_ITEM_CODEC.encodeStart(JsonOps.INSTANCE, it).result().get()
            )
        }
        cosmeticItem?.let {
            json.add(
                DataKeys.POKEMON_PROPERTIES_COSMETICITEM,
                ItemStack.SINGLE_ITEM_CODEC.encodeStart(JsonOps.INSTANCE, it).result().get()
            )
        }
        scaleModifier?.let { json.addProperty(DataKeys.POKEMON_SCALE_MODIFIER, it) }
        val custom = JsonArray()
        customProperties.map { it.asString() }.forEach { custom.add(it) }
        json.add(DataKeys.POKEMON_PROPERTIES_CUSTOM, custom)

        return json
    }

    // TODO Codecs at some point
    fun loadFromJSON(json: JsonObject): PokemonProperties {
        originalString = json.get(DataKeys.POKEMON_PROPERTIES_ORIGINAL_TEXT)?.asString ?: ""
        level = json.get(DataKeys.POKEMON_LEVEL)?.asInt
        shiny = json.get(DataKeys.POKEMON_SHINY)?.asBoolean
        gender = json.get(DataKeys.POKEMON_GENDER)?.asString?.let { Gender.valueOf(it) }
        species = json.get(DataKeys.POKEMON_SPECIES_TEXT)?.asString
        nickname = json.get(DataKeys.POKEMON_NICKNAME)?.asString?.let(Component::literal)
        form = json.get(DataKeys.POKEMON_FORM_ID)?.asString
        friendship = json.get(DataKeys.POKEMON_FRIENDSHIP)?.asInt
        fullness = json.get(DataKeys.POKEMON_FULLNESS)?.asInt
        pokeball = json.get(DataKeys.POKEMON_CAUGHT_BALL)?.asString
        nature = json.get(DataKeys.POKEMON_NATURE)?.asString
        ability = json.get(DataKeys.POKEMON_ABILITY)?.asString
        isAlpha = json.get(DataKeys.POKEMON_ALPHA)?.asBoolean
        status = json.get(DataKeys.POKEMON_STATUS_NAME)?.asString
        minPerfectIVs = json.get(DataKeys.POKEMON_MIN_PERFECT_IVS)?.asInt
        ivs = json.getAsJsonObject(DataKeys.POKEMON_IVS)?.let { IVs.CODEC.decode(JsonOps.INSTANCE, it).result().getOrNull()?.first }
        evs = json.getAsJsonObject(DataKeys.POKEMON_EVS)?.let { EVs.CODEC.decode(JsonOps.INSTANCE, it).result().getOrNull()?.first }
        type = json.get(DataKeys.ELEMENTAL_TYPE)?.asString
        teraType = json.get(DataKeys.POKEMON_TERA_TYPE)?.asString
        dmaxLevel = json.get(DataKeys.POKEMON_DMAX_LEVEL)?.asInt
        gmaxFactor = json.get(DataKeys.POKEMON_GMAX_FACTOR)?.asBoolean
        tradeable = json.get(DataKeys.POKEMON_TRADEABLE)?.asBoolean
        originalTrainerType = json.get(DataKeys.POKEMON_ORIGINAL_TRAINER_TYPE)?.asString?.let { OriginalTrainerType.valueOf(it) }
        originalTrainer = json.get(DataKeys.POKEMON_ORIGINAL_TRAINER)?.asString
        moves = json.get(DataKeys.POKEMON_PROPERTIES_MOVES)?.asString?.split(",")
        movesetBuilders = json.get(DataKeys.POKEMON_PROPERTIES_MOVESET_BUILDERS)?.asString?.split(",")?.map { it.asIdentifierDefaultingNamespace() }
        heldItem = json.getAsJsonObject(DataKeys.POKEMON_PROPERTIES_HELDITEM)?.let {
            ItemStack.SINGLE_ITEM_CODEC.decode(JsonOps.INSTANCE, it).result().getOrNull()?.first
        }
        cosmeticItem = json.getAsJsonObject(DataKeys.POKEMON_PROPERTIES_COSMETICITEM)?.let {
            ItemStack.SINGLE_ITEM_CODEC.decode(JsonOps.INSTANCE, it).result().getOrNull()?.first
        }
        scaleModifier = json.get(DataKeys.POKEMON_SCALE_MODIFIER)?.asFloat
        val custom = json.get(DataKeys.POKEMON_PROPERTIES_CUSTOM)?.asJsonArray
        // This is still kinda gross
        custom?.forEach { customProperties.addAll(parse(it.asString).customProperties) }
        updateAspects()
        return this
    }

    fun asString(separator: String = " "): String {
        val pieces = mutableListOf<String>()
        species?.let { pieces.add(it) }
        nickname?.let { pieces.add("nickname=${it.string}") }
        form?.let { pieces.add("form=$it") }
        level?.let { pieces.add("level=$it") }
        shiny?.let { pieces.add("shiny=$it") }
        gender?.let { pieces.add("gender=$it")}
        friendship?.let { pieces.add("friendship=$it") }
        fullness?.let { pieces.add("fullness=$it") }
        pokeball?.let { pieces.add("pokeball=$it") }
        nature?.let { pieces.add("nature=$it") }
        ability?.let { pieces.add("ability=$it") }
        isAlpha?.let { pieces.add("alpha=$it") }
        status?.let { pieces.add("status=$it") }
        minPerfectIVs?.let { pieces.add("min_perfect_ivs=$it") }
        ivs?.forEach{ stat ->
            pieces.add("${stat.key}_iv=${stat.value}")
        }
        evs?.forEach{ stat ->
            pieces.add("${stat.key}_ev=${stat.value}")
        }
        type?.let { pieces.add("type=$it") }
        teraType?.let { pieces.add("tera_type=$it") }
        dmaxLevel?.let { pieces.add("dmax_level=$it") }
        gmaxFactor?.let { pieces.add("gmax_factor=$it") }
        tradeable?.let { pieces.add("tradeable=$it") }
        originalTrainerType?.let { pieces.add("originaltrainertype=${it.name}") }
        originalTrainer?.let { pieces.add("originaltrainer=$it") }
        customProperties.forEach { pieces.add(it.asString()) }
        moves?.let { pieces.add("moves=${it.joinToString(separator = ",")}") }
        movesetBuilders?.let { pieces.add("movesetbuilders=${it.joinToString(separator = ",") { source -> source.toString() }}") }
        heldItem?.let {pieces.add("helditem=$it")}
        cosmeticItem?.let {pieces.add("cosmeticitem=$it")}
        scaleModifier?.let { pieces.add("scale_modifier=$it") }
        return pieces.joinToString(separator)
    }

    fun updateAspects() {
        val aspects = mutableSetOf<String>()
        AspectProvider.providers.forEach { aspects.addAll(it.provide(this)) }
        this.aspects = aspects.toSet()
    }

    fun copy(): PokemonProperties {
        return PokemonProperties().loadFromJSON(this.saveToJSON())
    }

    // If the config value is at least 0, then do 1/x and use that as the property chance
    private fun Float.checkRate(): Boolean = this > 0 && (Random.nextFloat() < 1 / this)

    /**
     * Attempts to find an ability by ID and resolve if it should be forced or if it's legal for the given form.
     *
     * @param id The literal ID of the [Ability] being mapped.
     * @param form The [FormData] whose [FormData.abilities] is queried for legality.
     * @return The [Ability] with the [Ability.forced] state necessary for the given [form].
     */
    private fun createAbility(id: String, form: FormData): Ability? {
        val ability = Abilities.get(id) ?: return null
        val potentialAbility = form.abilities.firstOrNull { potential -> potential.template == ability } ?: return ability.create(true)
        return potentialAbility.template.create(false, potentialAbility.priority)
    }

    /**
     * Shared logic for figuring out what range of levels is possible for a Pokémon, given that some
     * kind of optional level range has been requested. Used mainly as a thing for spawning to avoid
     * copy-pasting code.
     */
    fun deriveLevelRange(levelRange: IntRange?): IntRange {
        return levelRange.let { levelRange ->
            val pokemonLevel = level
            levelRange
                ?: pokemonLevel?.until(pokemonLevel)
                ?: IntRange(1, config.maxPokemonLevel)
        }
    }

    fun hasSpecies() = species?.let { PokemonSpecies.getByIdentifier(it.asIdentifierDefaultingNamespace()) } != null
}
