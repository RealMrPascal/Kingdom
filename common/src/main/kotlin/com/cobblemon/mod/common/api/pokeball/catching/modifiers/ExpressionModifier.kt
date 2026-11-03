/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pokeball.catching.modifiers

import com.bedrockk.molang.runtime.MoLangRuntime
import com.cobblemon.mod.common.api.molang.ExpressionLike
import com.cobblemon.mod.common.api.molang.MoLangFunctions.setup
import com.cobblemon.mod.common.api.pokeball.catching.CatchRateModifier
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.util.asExpressionLike
import net.minecraft.world.entity.LivingEntity

class ExpressionModifier(
    val query: ExpressionLike = "1.0".asExpressionLike(),
) : CatchRateModifier, MoLangModifier {
    companion object {
        const val VARIANT = "expression"
        val runtime = MoLangRuntime().setup()
    }

    override fun isGuaranteed(): Boolean = false

    override fun value(
        thrower: LivingEntity,
        pokemon: Pokemon
    ): Float {
        if (query.getString().trim() == "1.0") return 1.0f

        return query.resolveFloat(runtime(thrower, pokemon))
    }

    override fun behavior(
        thrower: LivingEntity,
        pokemon: Pokemon
    ): CatchRateModifier.Behavior = CatchRateModifier.Behavior.MULTIPLY

    override fun isValid(
        thrower: LivingEntity,
        pokemon: Pokemon
    ): Boolean = true

    override fun modifyCatchRate(
        currentCatchRate: Float,
        thrower: LivingEntity,
        pokemon: Pokemon
    ): Float = this.behavior(thrower, pokemon).mutator(currentCatchRate, this.value(thrower, pokemon))
}
