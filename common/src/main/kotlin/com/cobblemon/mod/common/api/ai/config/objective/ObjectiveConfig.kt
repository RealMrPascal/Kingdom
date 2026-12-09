/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.ai.config.objective

import com.cobblemon.mod.common.api.ai.BehaviourConfigurationContext
import com.cobblemon.mod.common.api.ai.ExpressionOrEntityVariable
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.AggressiveBehaviour
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.AvoidLight
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.CircleAround
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.AvoidTarget
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.Dance
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.DefendOwner
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.Breed
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.Cry
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.DefendNest
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.EggRecovery
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.Defensive
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.EatGrass
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.EatHeldItem
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.FaceSun
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.FindAir
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.FocusDuringBattle
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.FriendlyBehaviour
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.GatherNectar
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.GoToSleep
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.HarvestSweetBerryBush
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.HealUsingHealingMachine
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.Herd
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.LookAtNearbyEntities
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.MaintainFluidY
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.MoveIntoWater
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.Objective
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.StayAfloat
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.StayNearOwner
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.MoveOutOfWater
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.MoveToRestingPlace
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.PickupItem
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.WanderAround
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.JumpOutOfWater
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.LookAtSpeaker
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.LookInDirection
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.KidnapEntity
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.NeutralBehaviour
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.PointToSpawn
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.RamTarget
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.RandomFollowPlayer
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.SeekShelter
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.SkittishBehaviour
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.SleepOnTrainerBed
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.TerritorialBehaviour
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.WalkTowardsParent
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.WalkOutOfWater
import com.cobblemon.mod.common.api.npc.configuration.MoLangConfigVariable
import com.cobblemon.mod.common.util.asExpression
import com.cobblemon.mod.common.util.cobblemonResource
import com.mojang.datafixers.util.Either
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.LivingEntity
import kotlin.jvm.optionals.getOrNull

interface ObjectiveConfig {
    companion object {
        val types: MutableMap<ResourceLocation, Class<out ObjectiveConfig>> = mutableMapOf(
            cobblemonResource("focus_during_battle") to FocusDuringBattle.Config::class.java,
            cobblemonResource("look_at_nearby_entities") to LookAtNearbyEntities.Config::class.java,
            cobblemonResource("stay_near_owner") to StayNearOwner.Config::class.java,
            cobblemonResource("wander_around") to WanderAround.Config::class.java,
            cobblemonResource("eat_grass") to EatGrass.Config::class.java,
            cobblemonResource("herd") to Herd.Config::class.java,
            cobblemonResource("stay_afloat") to StayAfloat.Config::class.java,
            cobblemonResource("maintain_fluid_y") to MaintainFluidY.Config::class.java,
            cobblemonResource("move_out_of_water") to MoveOutOfWater.Config::class.java,
            cobblemonResource("move_into_water") to MoveIntoWater.Config::class.java,
            cobblemonResource("walk_out_of_water") to WalkOutOfWater.Config::class.java,
            cobblemonResource("jump_out_of_water") to JumpOutOfWater.Config::class.java,
            cobblemonResource("move_to_resting_place") to MoveToRestingPlace.Config::class.java,
            cobblemonResource("go_to_sleep") to GoToSleep.Config::class.java,
            cobblemonResource("defend_nest") to DefendNest.Config::class.java,
            cobblemonResource("breed") to Breed.Config::class.java,
            cobblemonResource("egg_recovery") to EggRecovery.Config::class.java,
            cobblemonResource("harvest_sweet_berry_bush") to HarvestSweetBerryBush.Config::class.java,
            cobblemonResource("pickup_item") to PickupItem.Config::class.java,
            cobblemonResource("eat_held_item") to EatHeldItem.Config::class.java,
            cobblemonResource("gather_nectar") to GatherNectar.Config::class.java,
            cobblemonResource("find_air") to FindAir.Config::class.java,
            cobblemonResource("dance") to Dance.Config::class.java,
            cobblemonResource("defend_owner") to DefendOwner.Config::class.java,
            cobblemonResource("point_to_spawn") to PointToSpawn.Config::class.java,
            cobblemonResource("circle_around") to CircleAround.Config::class.java,
            cobblemonResource("walk_to_parent") to WalkTowardsParent.Config::class.java,
            cobblemonResource("avoid_target") to AvoidTarget.Config::class.java,
            cobblemonResource("combat_defensive") to Defensive.Config::class.java,
            cobblemonResource("combat_aggressive") to AggressiveBehaviour.Config::class.java,
            cobblemonResource("combat_territorial") to TerritorialBehaviour.Config::class.java,
            cobblemonResource("combat_neutral") to NeutralBehaviour.Config::class.java,
            cobblemonResource("combat_skittish") to SkittishBehaviour.Config::class.java,
            cobblemonResource("behaviour_friendly") to FriendlyBehaviour.Config::class.java,
            cobblemonResource("sleep_on_trainer_bed") to SleepOnTrainerBed.Config::class.java,
            cobblemonResource("seek_shelter") to SeekShelter.Config::class.java,
            cobblemonResource("avoid_light") to AvoidLight.Config::class.java,
            cobblemonResource("face_sun") to FaceSun.Config::class.java,
            cobblemonResource("cry") to Cry.Config::class.java,
            cobblemonResource("rams") to RamTarget.Config::class.java,
            cobblemonResource("randomly_follow_players") to RandomFollowPlayer.Config::class.java,
            cobblemonResource("kidnap_entity") to KidnapEntity.Config::class.java,
            cobblemonResource("look_in_direction") to LookInDirection.Config::class.java,
            cobblemonResource("look_at_speaker") to LookAtSpeaker.Config::class.java,
            cobblemonResource("run_script") to RunScript.Config::class.java,
            cobblemonResource("heal_using_healing_machine") to HealUsingHealingMachine.Config::class.java
            )
    }

    fun variables(vararg variables: ExpressionOrEntityVariable) = variables.mapNotNull { it.right().getOrNull() }
    fun createVariable(defaultExpression: String): ExpressionOrEntityVariable = Either.left(defaultExpression.asExpression())

    /** The variables that this objective config uses. These are used to declare variables on the entity cleanly. */
    fun getVariables(entity: LivingEntity, ctx: BehaviourConfigurationContext): List<MoLangConfigVariable>
    fun create(entity: LivingEntity, ctx: BehaviourConfigurationContext): Objective?
}
