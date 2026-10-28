/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.pokemon

import com.bedrockk.molang.Expression
import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.abilities.AbilityPool
import com.cobblemon.mod.common.api.abilities.AbilityTemplate
import com.cobblemon.mod.common.api.ai.SleepDepth
import com.cobblemon.mod.common.api.ai.config.BehaviourConfig
import com.cobblemon.mod.common.api.ai.config.task.TaskConfig
import com.cobblemon.mod.common.api.conditional.RegistryLikeCondition
import com.cobblemon.mod.common.api.data.ServerJsonDataRegistry
import com.cobblemon.mod.common.api.drop.DropEntry
import com.cobblemon.mod.common.api.drop.ItemDropMethod
import com.cobblemon.mod.common.api.entity.EntityDimensionsAdapter
import com.cobblemon.mod.common.api.molang.ExpressionLike
import com.cobblemon.mod.common.api.moves.MoveTemplate
import com.cobblemon.mod.common.api.moves.MovesetBuilder
import com.cobblemon.mod.common.api.moves.adapters.MoveTemplateAdapter
import com.cobblemon.mod.common.api.npc.configuration.MoLangConfigVariable
import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.api.pokemon.effect.ShoulderEffect
import com.cobblemon.mod.common.api.pokemon.effect.adapter.ShoulderEffectAdapter
import com.cobblemon.mod.common.api.pokemon.egg.EggGroup
import com.cobblemon.mod.common.api.pokemon.evolution.Evolution
import com.cobblemon.mod.common.api.pokemon.evolution.PreEvolution
import com.cobblemon.mod.common.api.pokemon.experience.ExperienceGroup
import com.cobblemon.mod.common.api.pokemon.experience.ExperienceGroupAdapter
import com.cobblemon.mod.common.api.pokemon.moves.Learnset
import com.cobblemon.mod.common.api.pokemon.requirement.Requirement
import com.cobblemon.mod.common.api.pokemon.stats.Stat
import com.cobblemon.mod.common.api.reactive.SimpleObservable
import com.cobblemon.mod.common.api.riding.behaviour.RidingBehaviourSettings
import com.cobblemon.mod.common.api.riding.sound.RideSoundSettingsList
import com.cobblemon.mod.common.api.spawning.TimeRange
import com.cobblemon.mod.common.api.types.ElementalType
import com.cobblemon.mod.common.api.types.adapters.ElementalTypeAdapter
import com.cobblemon.mod.common.pokemon.adapters.CobblemonRequirementAdapter
import com.cobblemon.mod.common.pokemon.ai.ObtainableItemCondition
import com.cobblemon.mod.common.pokemon.ai.ObtainableItemConditionAdapter
import com.cobblemon.mod.common.pokemon.evolution.adapters.CobblemonEvolutionAdapter
import com.cobblemon.mod.common.pokemon.evolution.adapters.CobblemonPreEvolutionAdapter
import com.cobblemon.mod.common.pokemon.evolution.adapters.LegacyItemConditionWrapperAdapter
import com.cobblemon.mod.common.util.adapters.AbilityPoolAdapter
import com.cobblemon.mod.common.util.adapters.AbilityTemplateAdapter
import com.cobblemon.mod.common.util.adapters.ActivityAdapter
import com.cobblemon.mod.common.util.adapters.BehaviourConfigAdapter
import com.cobblemon.mod.common.util.adapters.BiomeLikeConditionAdapter
import com.cobblemon.mod.common.util.adapters.BlockLikeConditionAdapter
import com.cobblemon.mod.common.util.adapters.BoxAdapter
import com.cobblemon.mod.common.util.adapters.DropEntryAdapter
import com.cobblemon.mod.common.util.adapters.EggGroupAdapter
import com.cobblemon.mod.common.util.adapters.ExpressionAdapter
import com.cobblemon.mod.common.util.adapters.ExpressionLikeAdapter
import com.cobblemon.mod.common.util.adapters.ExpressionOrEntityVariableAdapter
import com.cobblemon.mod.common.util.adapters.FluidLikeConditionAdapter
import com.cobblemon.mod.common.util.adapters.IdentifierAdapter
import com.cobblemon.mod.common.util.adapters.IntRangeAdapter
import com.cobblemon.mod.common.util.adapters.ItemLikeConditionAdapter
import com.cobblemon.mod.common.util.adapters.LazySetAdapter
import com.cobblemon.mod.common.util.adapters.LearnsetAdapter
import com.cobblemon.mod.common.util.adapters.MemoryModuleTypeAdapter
import com.cobblemon.mod.common.util.adapters.MovesetBuilderReferenceAdapter
import com.cobblemon.mod.common.util.adapters.NbtCompoundAdapter
import com.cobblemon.mod.common.util.adapters.RegistryElementAdapter
import com.cobblemon.mod.common.util.adapters.RideSoundSettingsListAdapter
import com.cobblemon.mod.common.util.adapters.RidingBehaviourSettingsAdapter
import com.cobblemon.mod.common.util.adapters.SensorTypeAdapter
import com.cobblemon.mod.common.util.adapters.StructureLikeConditionAdapter
import com.cobblemon.mod.common.util.adapters.TaskConfigAdapter
import com.cobblemon.mod.common.util.adapters.TextAdapter
import com.cobblemon.mod.common.util.adapters.TranslatedTextAdapter
import com.cobblemon.mod.common.util.adapters.pokemonPropertiesShortAdapter
import com.cobblemon.mod.common.util.asIdentifierDefaultingNamespace
import com.cobblemon.mod.common.util.cobblemonResource
import com.google.gson.*
import com.google.gson.reflect.TypeToken
import com.mojang.datafixers.util.Either
import net.minecraft.advancements.predicates.ItemPredicate
import net.minecraft.core.HolderLookup
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import java.lang.reflect.Type
import kotlin.reflect.KMutableProperty
import kotlin.reflect.full.declaredMemberProperties
import kotlin.reflect.javaType
import kotlin.reflect.jvm.isAccessible
import net.minecraft.server.packs.PackType
import net.minecraft.server.level.ServerPlayer
import net.minecraft.resources.Identifier
import net.minecraft.world.effect.MobEffect
import net.minecraft.world.entity.EntityDimensions
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.ai.sensing.SensorType
import net.minecraft.world.entity.schedule.Activity
import net.minecraft.world.item.Item
import net.minecraft.world.level.biome.Biome
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.levelgen.structure.Structure
import net.minecraft.world.level.material.Fluid
import net.minecraft.world.phys.AABB

internal object SpeciesAdditions : ServerJsonDataRegistry<SpeciesAdditions.AdditionParameter> {

    override val id = cobblemonResource("species_additions")
    override val type = PackType.SERVER_DATA
    override val observable  = SimpleObservable<SpeciesAdditions>()
    override fun setupParser(registry: HolderLookup.Provider): Gson {
        return GsonBuilder()
            .registerTypeAdapter(Stat::class.java, Cobblemon.statProvider.typeAdapter)
            .registerTypeAdapter(MemoryModuleType::class.java, MemoryModuleTypeAdapter)
            .registerTypeAdapter(SensorType::class.java, SensorTypeAdapter)
            .registerTypeAdapter(BehaviourConfig::class.java, BehaviourConfigAdapter)
            .registerTypeAdapter(TaskConfig::class.java, TaskConfigAdapter)
            .registerTypeAdapter(
                TypeToken.getParameterized(Either::class.java, Expression::class.java, MoLangConfigVariable::class.java).type,
                ExpressionOrEntityVariableAdapter
            )
            .registerTypeAdapter(Activity::class.java, ActivityAdapter)
            .registerTypeAdapter(Component::class.java, TranslatedTextAdapter)
            .registerTypeAdapter(ElementalType::class.java, ElementalTypeAdapter)
            .registerTypeAdapter(AbilityTemplate::class.java, AbilityTemplateAdapter)
            .registerTypeAdapter(ShoulderEffect::class.java, ShoulderEffectAdapter)
            .registerTypeAdapter(MoveTemplate::class.java, MoveTemplateAdapter)
            .registerTypeAdapter(ExperienceGroup::class.java, ExperienceGroupAdapter)
            .registerTypeAdapter(EntityDimensions::class.java, EntityDimensionsAdapter)
            .registerTypeAdapter(Learnset::class.java, LearnsetAdapter)
            .registerTypeAdapter(Evolution::class.java, CobblemonEvolutionAdapter)
            .registerTypeAdapter(AABB::class.java, BoxAdapter)
            .registerTypeAdapter(AbilityPool::class.java, AbilityPoolAdapter)
            .registerTypeAdapter(Requirement::class.java, CobblemonRequirementAdapter(registry))
            .registerTypeAdapter(PreEvolution::class.java, CobblemonPreEvolutionAdapter)
            .registerTypeAdapter(TypeToken.getParameterized(Set::class.java, Evolution::class.java).type, LazySetAdapter(
                registry,
                Evolution::class
            ))
            .registerTypeAdapter(IntRange::class.java, IntRangeAdapter)
            .registerTypeAdapter(PokemonProperties::class.java, pokemonPropertiesShortAdapter)
            .registerTypeAdapter(Identifier::class.java, IdentifierAdapter)
            .registerTypeAdapter(TimeRange::class.java, TimeRange.adapter)
            .registerTypeAdapter(ItemDropMethod::class.java, ItemDropMethod.adapter)
            .registerTypeAdapter(SleepDepth::class.java, SleepDepth.adapter)
            .registerTypeAdapter(DropEntry::class.java, DropEntryAdapter)
            .registerTypeAdapter(CompoundTag::class.java, NbtCompoundAdapter)
            .registerTypeAdapter(Expression::class.java, ExpressionAdapter)
            .registerTypeAdapter(ExpressionLike::class.java, ExpressionLikeAdapter)
            .registerTypeAdapter(Component::class.java, TextAdapter)
            .registerTypeAdapter(TypeToken.getParameterized(RegistryLikeCondition::class.java, Biome::class.java).type, BiomeLikeConditionAdapter)
            .registerTypeAdapter(TypeToken.getParameterized(RegistryLikeCondition::class.java, Block::class.java).type, BlockLikeConditionAdapter)
            .registerTypeAdapter(TypeToken.getParameterized(RegistryLikeCondition::class.java, Item::class.java).type, ItemLikeConditionAdapter)
            .registerTypeAdapter(TypeToken.getParameterized(RegistryLikeCondition::class.java, Structure::class.java).type, StructureLikeConditionAdapter)
            .registerTypeAdapter(TypeToken.getParameterized(RegistryLikeCondition::class.java, Fluid::class.java).type, FluidLikeConditionAdapter)
            .registerTypeAdapter(EggGroup::class.java, EggGroupAdapter)
            .registerTypeAdapter(MobEffect::class.java, RegistryElementAdapter<MobEffect>(BuiltInRegistries::MOB_EFFECT))
            .registerTypeAdapter(ItemPredicate::class.java, LegacyItemConditionWrapperAdapter(registry))
            .registerTypeAdapter(RidingBehaviourSettings::class.java, RidingBehaviourSettingsAdapter)
            .registerTypeAdapter(RideSoundSettingsList::class.java, RideSoundSettingsListAdapter)
            .registerTypeAdapter(ObtainableItemCondition::class.java, ObtainableItemConditionAdapter)
            .registerTypeAdapter(MovesetBuilder::class.java, MovesetBuilderReferenceAdapter)
            .disableHtmlEscaping()
            .enableComplexMapKeySerialization()
            .create()
    }
    override val typeToken: TypeToken<AdditionParameter> = TypeToken.get(AdditionParameter::class.java)
    override val resourcePath: String = this.id.path

    override fun reload(data: Map<Identifier, AdditionParameter>, registry: HolderLookup.Provider) {
        for ((identifier,parameter) in data) {
            val species = PokemonSpecies.getByIdentifier(parameter.targetIdentifier)
            if (species == null) {
                Cobblemon.LOGGER.warn("Cannot find species {} for addition {}, skipping", parameter.targetIdentifier.toString(), identifier.toString())
                continue
            }
            parameter.additions.forEach { addition ->
                try {
                    var value = addition.value
                    // Catch collection properties that append
                    val appendKeywordsCollection = listOf("forms", "evolutions")
                    if ((appendKeywordsCollection.any { it == addition.property.name }) && (value is MutableCollection<*>)) {
                        val existing = addition.property.getter.call(species) as MutableCollection<Any>
                        existing.addAll(value.filterNotNull())
                        value = existing
                    }
                    addition.property.setter.call(species, value)
                } catch (e: Exception) {
                    Cobblemon.LOGGER.error("Caught exception applying addition {} to {}", identifier.toString(), parameter.targetIdentifier.toString(), e)
                }
            }
        }
        Cobblemon.LOGGER.info("Finished additions")
        this.observable.emit(this)
    }

    override fun sync(player: ServerPlayer) {}

    data class AdditionParameter(
        val targetIdentifier: Identifier,
        val additions: Collection<Addition>
    )

    data class Addition(
        val property: KMutableProperty<*>,
        val value: Any
    )

    object AdditionParameterAdapter : JsonDeserializer<AdditionParameter> {

        private const val TARGET = "target"
        private val properties = hashMapOf<String, KMutableProperty<*>>()

        init {
            for (property in Species::class.declaredMemberProperties) {
                if (property.isLateinit || property !is KMutableProperty<*>) {
                    continue
                }
                if (!property.isAccessible) {
                    property.isAccessible = true
                }
                this.properties[property.name] = property
            }
        }

        @OptIn(ExperimentalStdlibApi::class)
        override fun deserialize(element: JsonElement, type: Type, context: JsonDeserializationContext): AdditionParameter {
            val jObject = element.asJsonObject
            val target = jObject.get(TARGET).asString.asIdentifierDefaultingNamespace()
            val additions = arrayListOf<Addition>()
            for ((key, jElement) in jObject.entrySet()) {
                if (key == TARGET || !this.properties.containsKey(key)) {
                    continue
                }
                val property = this.properties[key]!!
                val value = context.deserialize<Any>(jElement, property.returnType.javaType)
                additions += Addition(property, value)
            }
            return AdditionParameter(target, additions)
        }
    }

}
