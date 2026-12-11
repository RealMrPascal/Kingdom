package com.cobblemon.mod.common.pokemon.requirements

import com.cobblemon.mod.common.api.pokemon.requirement.Requirement
import com.cobblemon.mod.common.pokemon.Pokemon

/**
 * A [Requirement] that checks if a [Pokemon] has a certain aspect.
 *
 * @property aspect The aspect to check for.
 * @author whatsy
 */
class AspectRequirement(val target: String) : Requirement {
    override fun check(pokemon: Pokemon): Boolean {
        return target in pokemon.aspects
    }

    companion object {
        val ADAPTER_VARIANT = "aspect"
    }
}