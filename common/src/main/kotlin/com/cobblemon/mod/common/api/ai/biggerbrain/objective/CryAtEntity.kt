package com.cobblemon.mod.common.api.ai.biggerbrain.objective

import com.cobblemon.mod.common.api.ai.BehaviourConfigurationContext
import com.cobblemon.mod.common.api.ai.biggerbrain.BiggerBrain
import com.cobblemon.mod.common.api.ai.config.objective.ObjectiveConfig
import com.cobblemon.mod.common.api.ai.resolveInt
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.entity.player.Player

class CryAtEntity(
    val cooldownTicks: Int,
    val variation: Int
) : Objective {
    var remainingCooldownTicks = 0
    override fun getDescription(entity: LivingEntity) = "Cry at entity"

    override fun perform(
        entity: LivingEntity,
        brain: BiggerBrain,
        activeObjectiveTags: MutableSet<String>
    ): ObjectiveStatus {
        if (remainingCooldownTicks > 0) {
            remainingCooldownTicks--
            return ObjectiveStatus.INACTIVE
        }

        entity as PokemonEntity

        val nearbyEntities = brain.getMemory(MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES) ?: return ObjectiveStatus.INVALID
        val toleratedLeaderPokemon = entity.pokemon.species.behaviour.herd.toleratedLeaders.mapNotNull { it.pokemon.species }

        val otherEntity = nearbyEntities.findAll {
            (it is Player && !it.isSpectator && !it.hasEffect(MobEffects.INVISIBILITY)) ||
                    (it as? PokemonEntity)?.pokemon?.species == entity.pokemon.species ||
                    toleratedLeaderPokemon.contains((it as? PokemonEntity)?.pokemon?.species.toString())
        }.minByOrNull { it.distanceTo(entity) }

        if (otherEntity == null) {
            brain.sendDebugMessage("Tried to cry, but no candidates found")
            return ObjectiveStatus.INACTIVE
        }

        brain.sendDebugMessage("Crying at entity ${otherEntity.name}")

        entity.lookAt(otherEntity, 30.0f, 30.0f)
        entity.cry()
        remainingCooldownTicks = ((cooldownTicks - variation)..(cooldownTicks + variation)).random()
        return ObjectiveStatus.ACTIVE
    }

    class Config : ObjectiveConfig {
        val cooldownTicks = createVariable("400")
        val variation = createVariable("200")

        override fun getVariables(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ) = variables(cooldownTicks, variation)

        override fun create(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ) = CryAtEntity(cooldownTicks.resolveInt(ctx.runtime), variation.resolveInt(ctx.runtime))

    }
}