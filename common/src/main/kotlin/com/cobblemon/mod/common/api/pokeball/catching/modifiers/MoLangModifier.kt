package com.cobblemon.mod.common.api.pokeball.catching.modifiers

import com.bedrockk.molang.runtime.MoLangRuntime
import com.bedrockk.molang.runtime.value.DoubleValue
import com.cobblemon.mod.common.api.molang.MoLangFunctions.asBiomeMoLangValue
import com.cobblemon.mod.common.api.molang.MoLangFunctions.asMoLangValue
import com.cobblemon.mod.common.api.molang.MoLangFunctions.asMostSpecificMoLangValue
import com.cobblemon.mod.common.api.molang.MoLangFunctions.asStruct
import com.cobblemon.mod.common.api.molang.MoLangFunctions.asWorldMoLangValue
import com.cobblemon.mod.common.pokemon.Gender
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.util.party
import com.cobblemon.mod.common.util.toBlockPos
import com.cobblemon.mod.common.util.withQueryValue
import net.minecraft.core.registries.Registries
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.LivingEntity

interface MoLangModifier {
    fun runtime(thrower: LivingEntity, pokemon: Pokemon): MoLangRuntime {
        val biomeValue = thrower.level().getBiome(thrower.position().toBlockPos()).asBiomeMoLangValue()

        val worldValue = thrower
            .level()
            .registryAccess()
            .registryOrThrow(Registries.DIMENSION)
            .wrapAsHolder(thrower.level())
            .asWorldMoLangValue()

        var runtime = ExpressionModifier.runtime
            .withQueryValue("world", worldValue)
            .withQueryValue("biome", biomeValue)
            .withQueryValue("pokemon", pokemon.asStruct())
            .withQueryValue("thrower", thrower.asMostSpecificMoLangValue())

        if (thrower is ServerPlayer) {

            val sameGender = thrower.party()
                .mapNotNull { it }
                .any { it.gender != Gender.GENDERLESS && it.gender == pokemon.gender }

            val sameSpecies = thrower.party()
                .mapNotNull { it }
                .any { it.species.resourceIdentifier == pokemon.species.resourceIdentifier }

            runtime = runtime
                .withQueryValue("same_gender_in_party", DoubleValue(sameGender))
                .withQueryValue("same_species_in_party", DoubleValue(sameSpecies))
        }

        if (pokemon.entity?.battle != null) {
            return runtime.withQueryValue("battle", pokemon.entity!!.battle!!.asMoLangValue())
        }

        return runtime
    }
}
