/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.pokemon.adapters

import com.cobblemon.mod.common.api.interaction.InteractionEffect
import com.cobblemon.mod.common.api.molang.ExpressionLike
import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.api.pokemon.adapters.RequirementAdapter
import com.cobblemon.mod.common.api.pokemon.requirement.Requirement
import com.cobblemon.mod.common.pokemon.evolution.adapters.LegacyItemConditionWrapperAdapter
import com.cobblemon.mod.common.pokemon.requirements.*
import com.cobblemon.mod.common.util.adapters.*
import com.cobblemon.mod.common.util.adapters.LowerCaseEnumTypeAdapterFactory
import com.cobblemon.mod.common.util.readString
import com.cobblemon.mod.common.util.writeString
import com.google.common.collect.HashBiMap
import com.google.gson.*
import net.minecraft.advancements.predicates.ItemPredicate
import net.minecraft.core.HolderLookup
import net.minecraft.core.RegistryAccess
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.resources.Identifier
import java.lang.reflect.Type
import kotlin.reflect.KClass

/**
 * The default implementation of [RequirementAdapter].
 *
 * @author Licious
 * @since March 21st, 2022
 */
class CobblemonRequirementAdapter(val registryAccess: HolderLookup.Provider = RegistryAccessResolver.getAccess()) : RequirementAdapter {

    companion object {
        private const val VARIANT = "variant"
        private const val POKEDEX_ICON = "pokedexIcon"
        private const val POKEDEX_TOOLTIP = "pokedexTooltip"

        val DEFAULT = CobblemonRequirementAdapter()
    }

    private val types = HashBiMap.create<String, KClass<out Requirement>>()

    init {
        this.registerType(AreaRequirement.ADAPTER_VARIANT, AreaRequirement::class)
        this.registerType(BiomeRequirement.ADAPTER_VARIANT, BiomeRequirement::class)
        this.registerType(FriendshipRequirement.ADAPTER_VARIANT, FriendshipRequirement::class)
        this.registerType(HeldItemRequirement.ADAPTER_VARIANT, HeldItemRequirement::class)
        this.registerType(WorldRequirement.ADAPTER_VARIANT, WorldRequirement::class)
        this.registerType(MoveSetRequirement.ADAPTER_VARIANT, MoveSetRequirement::class)
        this.registerType(MoveTypeRequirement.ADAPTER_VARIANT, MoveTypeRequirement::class)
        this.registerType(PartyMemberRequirement.ADAPTER_VARIANT, PartyMemberRequirement::class)
        this.registerType(PokemonPropertiesRequirement.ADAPTER_VARIANT, PokemonPropertiesRequirement::class)
        this.registerType(TimeRangeRequirement.ADAPTER_VARIANT, TimeRangeRequirement::class)
        this.registerType(LevelRequirement.ADAPTER_VARIANT, LevelRequirement::class)
        this.registerType(WeatherRequirement.ADAPTER_VARIANT, WeatherRequirement::class)
        this.registerType(StatCompareRequirement.ADAPTER_VARIANT, StatCompareRequirement::class)
        this.registerType(StatEqualRequirement.ADAPTER_VARIANT, StatEqualRequirement::class)
        this.registerType(AttackDefenceRatioRequirement.ADAPTER_VARIANT, AttackDefenceRatioRequirement::class)
        this.registerType(BattleCriticalHitsRequirement.ADAPTER_VARIANT, BattleCriticalHitsRequirement::class)
        this.registerType(DamageTakenRequirement.ADAPTER_VARIANT, DamageTakenRequirement::class)
        this.registerType(UseMoveRequirement.ADAPTER_VARIANT, UseMoveRequirement::class)
        this.registerType(MoonPhaseRequirement.ADAPTER_VARIANT, MoonPhaseRequirement::class)
        this.registerType(RecoilRequirement.ADAPTER_VARIANT, RecoilRequirement::class)
        this.registerType(DefeatRequirement.ADAPTER_VARIANT, DefeatRequirement::class)
        this.registerType(BlocksTraveledRequirement.ADAPTER_VARIANT, BlocksTraveledRequirement::class)
        this.registerType(StructureRequirement.ADAPTER_VARIANT, StructureRequirement::class)
        this.registerType(AnyRequirement.ADAPTER_VARIANT, AnyRequirement::class)
        this.registerType(PropertyRangeRequirement.ADAPTER_VARIANT, PropertyRangeRequirement::class)
        this.registerType(AdvancementRequirement.ADAPTER_VARIANT, AdvancementRequirement::class)
        this.registerType(OwnerHoldsItemRequirement.ADAPTER_VARIANT, OwnerHoldsItemRequirement::class)
        this.registerType(ChanceRequirement.ADAPTER_VARIANT, ChanceRequirement::class)
        this.registerType(NegateRequirement.ADAPTER_VARIANT, NegateRequirement::class)
    }

    val gson: Gson by lazy {
        GsonBuilder()
            .registerTypeAdapter(Identifier::class.java, IdentifierAdapter)
            .registerTypeAdapter(PokemonProperties::class.java, pokemonPropertiesShortAdapter)
            .registerTypeAdapter(ItemPredicate::class.java, LegacyItemConditionWrapperAdapter(registryAccess))
            .registerTypeAdapter(Requirement::class.java, CobblemonRequirementAdapter)
            .registerTypeAdapter(InteractionEffect::class.java, InteractionEffectAdapter)
            .registerTypeAdapter(ExpressionLike::class.java, ExpressionLikeAdapter)
            .registerTypeAdapter(IntRange::class.java, IntRangeAdapter)
            .registerTypeAdapterFactory(LowerCaseEnumTypeAdapterFactory())
            .setPrettyPrinting()
            .create()
    }

    override fun <T : Requirement> registerType(id: String, type: KClass<T>) {
        this.types[id.lowercase()] = type
    }

    override fun deserialize(json: JsonElement, typeOfT: Type, context: JsonDeserializationContext): Requirement {
        val obj = json.asJsonObject
        val variant = obj.get(VARIANT).asString.lowercase()
        val type = getRequirementType(variant)
        val requirement = context.deserialize<Requirement>(json, type.java)

        obj.get(POKEDEX_ICON)?.takeIf { !it.isJsonNull }
            ?.let { context.deserialize<Identifier>(it, Identifier::class.java) }
            ?.let { Requirement.pokedexIconOverrides[requirement] = it }
        obj.get(POKEDEX_TOOLTIP)?.takeIf { !it.isJsonNull }?.asString
            ?.let { Requirement.pokedexTooltipOverrides[requirement] = it }

        return requirement
    }

    override fun serialize(requirement: Requirement, typeOfSrc: Type, context: JsonSerializationContext): JsonElement {
        val json = context.serialize(requirement, requirement::class.java).asJsonObject
        val variant = getVariant(requirement)
        json.addProperty(VARIANT, variant)
        Requirement.pokedexIconOverrides[requirement]?.let { json.add(POKEDEX_ICON, context.serialize(it, Identifier::class.java)) }
        Requirement.pokedexTooltipOverrides[requirement]?.let { json.addProperty(POKEDEX_TOOLTIP, it) }
        return json
    }

    fun encode(requirement: Requirement, buffer: FriendlyByteBuf) {
        buffer.writeString(gson.toJson(requirement, Requirement::class.java))
    }

    fun decode(buffer: FriendlyByteBuf): Requirement {
        return gson.fromJson(buffer.readString(), Requirement::class.java)
    }

    private fun getVariant(requirement: Requirement): String {
        val variant = this.types.inverse()[requirement::class]
        if (variant == null) {
            throw IllegalArgumentException("Cannot resolve evolution requirement for type ${requirement::class.qualifiedName}")
        }

        return variant
    }

    private fun getRequirementType(variant: String): KClass<out Requirement> {
        val requirementType = this.types[variant]
        if (requirementType == null) {
            throw IllegalArgumentException("Cannot resolve evolution requirement type for variant $variant")
        }

        return requirementType
    }
}
