package com.cobblemon.mod.common.api.pokeball.catching.modifiers

import com.bedrockk.molang.runtime.MoLangRuntime
import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.molang.MoLangFunctions.asBiomeMoLangValue
import com.cobblemon.mod.common.api.molang.MoLangFunctions.asMoLangValue
import com.cobblemon.mod.common.api.molang.MoLangFunctions.asMostSpecificMoLangValue
import com.cobblemon.mod.common.api.molang.MoLangFunctions.asStruct
import com.cobblemon.mod.common.api.molang.MoLangFunctions.asWorldMoLangValue
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.util.toBlockPos
import com.cobblemon.mod.common.util.withPlayerValue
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

        return ExpressionModifier.runtime
            .withQueryValue("world", worldValue)
            .withQueryValue("biome", biomeValue)
            .withQueryValue("pokemon", pokemon.asStruct())
            .withQueryValue("thrower", thrower.asMostSpecificMoLangValue())
            .let {
                if (pokemon.entity?.battle != null) {
                    return@let it.withQueryValue("battle", pokemon.entity!!.battle!!.asMoLangValue())
                }

                it
            }
    }
}
