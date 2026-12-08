/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.ai.config.sense

import com.cobblemon.mod.common.api.ai.BehaviourConfigurationContext
import com.cobblemon.mod.common.api.ai.ExpressionOrEntityVariable
import com.cobblemon.mod.common.api.ai.biggerbrain.sense.BattlingPokemonSense
import com.cobblemon.mod.common.api.ai.biggerbrain.sense.BeeHiveSense
import com.cobblemon.mod.common.api.ai.biggerbrain.sense.DefendOwnerSense
import com.cobblemon.mod.common.api.ai.biggerbrain.sense.DrowsySense
import com.cobblemon.mod.common.api.ai.biggerbrain.sense.EggSense
import com.cobblemon.mod.common.api.ai.biggerbrain.sense.FlowerSense
import com.cobblemon.mod.common.api.ai.biggerbrain.sense.HurtBySense
import com.cobblemon.mod.common.api.ai.biggerbrain.sense.IdealNestPlacementSense
import com.cobblemon.mod.common.api.ai.biggerbrain.sense.MateSense
import com.cobblemon.mod.common.api.ai.biggerbrain.sense.JukeboxSense
import com.cobblemon.mod.common.api.ai.biggerbrain.sense.KidnappableEntitiesSense
import com.cobblemon.mod.common.api.ai.biggerbrain.sense.MemoryAspectSense
import com.cobblemon.mod.common.api.ai.biggerbrain.sense.NPCBattlingSense
import com.cobblemon.mod.common.api.ai.biggerbrain.sense.NestSense
import com.cobblemon.mod.common.api.ai.biggerbrain.sense.NearbyEntitiesSense
import com.cobblemon.mod.common.api.ai.biggerbrain.sense.PokemonAdultSense
import com.cobblemon.mod.common.api.ai.biggerbrain.sense.PokemonItemSense
import com.cobblemon.mod.common.api.ai.biggerbrain.sense.RammableTargetSense
import com.cobblemon.mod.common.api.ai.biggerbrain.sense.SaccLeafSense
import com.cobblemon.mod.common.api.ai.biggerbrain.sense.Sense
import com.cobblemon.mod.common.api.ai.biggerbrain.sense.SweetBerryBushSense
import com.cobblemon.mod.common.api.npc.configuration.MoLangConfigVariable
import com.cobblemon.mod.common.util.asExpression
import com.cobblemon.mod.common.util.cobblemonResource
import com.mojang.datafixers.util.Either
import net.minecraft.world.entity.LivingEntity
import kotlin.jvm.optionals.getOrNull

/**
 * Creates a [Sense] for an entity.
 *
 * @author Hiroku
 * @since December 29th, 2025
 */
interface SenseConfig {
    companion object {
        val types = mutableMapOf(
            cobblemonResource("nearby_entities") to NearbyEntitiesSense.Config::class.java,
            cobblemonResource("defend_owner") to DefendOwnerSense.Config::class.java,
            cobblemonResource("drowsy") to DrowsySense.Config::class.java,
            cobblemonResource("hurt_by") to HurtBySense.Config::class.java,
            cobblemonResource("jukebox_playing") to JukeboxSense.Config::class.java,
            cobblemonResource("battling_pokemon") to BattlingPokemonSense.Config::class.java,
            cobblemonResource("npc_battling") to NPCBattlingSense.Config::class.java,
            cobblemonResource("pokemon_adult") to PokemonAdultSense.Config::class.java,
            cobblemonResource("mate_sensor") to MateSense.Config::class.java,
            cobblemonResource("nest_sensor") to NestSense.Config::class.java,
            cobblemonResource("egg_sensor") to EggSense.Config::class.java,
            cobblemonResource("ideal_nest_location_sensor") to IdealNestPlacementSense.Config::class.java,
            cobblemonResource("nearby_sweet_berry_bush") to SweetBerryBushSense.Config::class.java,
            cobblemonResource("pokemon_nearby_wanted_item") to PokemonItemSense.Config::class.java,
            cobblemonResource("flower_sense") to FlowerSense.Config::class.java,
            cobblemonResource("beehive_sense") to BeeHiveSense.Config::class.java,
            cobblemonResource("sacc_leaf_sense") to SaccLeafSense.Config::class.java,
            cobblemonResource("rammable_target_sense") to RammableTargetSense.Config::class.java,
            cobblemonResource("kidnappable_entities_sense") to KidnappableEntitiesSense.Config::class.java,
            cobblemonResource("memory_aspect") to MemoryAspectSense.Config::class.java,
        )
    }

    fun variables(vararg variables: ExpressionOrEntityVariable) = variables.mapNotNull { it.right().getOrNull() }
    fun createVariable(defaultExpression: String): ExpressionOrEntityVariable = Either.left(defaultExpression.asExpression())

    /** The variables that this sense config uses. These are used to declare variables on the entity cleanly. */
    fun getVariables(entity: LivingEntity, behaviourConfigurationContext: BehaviourConfigurationContext): List<MoLangConfigVariable> = emptyList()
    fun create(entity: LivingEntity, behaviourConfigurationContext: BehaviourConfigurationContext): Sense?
}
