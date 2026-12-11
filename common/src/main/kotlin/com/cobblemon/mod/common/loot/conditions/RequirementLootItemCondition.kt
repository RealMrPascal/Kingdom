package com.cobblemon.mod.common.loot.conditions

import com.cobblemon.mod.common.api.pokemon.requirement.Requirement
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.loot.CobblemonLootItemConditions
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.world.level.storage.loot.LootContext
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType

/**
 * Allows for use of a [Requirement] as a [LootItemConditionType]
 */
class RequirementLootItemCondition(
    val requirement: Requirement
) : LootItemCondition {

    override fun getType(): LootItemConditionType {
        return CobblemonLootItemConditions.REQUIREMENT_CONDITION
    }

    override fun test(t: LootContext): Boolean {
        val entity = t.getParamOrNull(LootContextParams.THIS_ENTITY) as? PokemonEntity ?: return false
        return requirement.check(entity.pokemon)
    }

    companion object {
        val CODEC: MapCodec<RequirementLootItemCondition> = RecordCodecBuilder.mapCodec { instance ->
            instance.group(
                Requirement.CODEC.fieldOf("requirement")
                    .forGetter(RequirementLootItemCondition::requirement)
            ).apply(instance, ::RequirementLootItemCondition)
        }
    }
}