/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.riding.behaviour

import com.bedrockk.molang.runtime.value.DoubleValue
import com.cobblemon.mod.common.api.molang.MoLangFunctions.asMoLangValue
import com.cobblemon.mod.common.api.molang.ObjectValue
import com.cobblemon.mod.common.api.riding.RidingStyle
import com.cobblemon.mod.common.api.riding.camera.RideCameraContext
import com.cobblemon.mod.common.api.riding.camera.RideLookInput
import com.cobblemon.mod.common.api.riding.camera.RideLookTake
import com.cobblemon.mod.common.api.riding.camera.RideLookSettings
import com.cobblemon.mod.common.api.riding.sound.RideSoundSettingsList
import com.cobblemon.mod.common.api.riding.util.RideFrame
import com.cobblemon.mod.common.entity.PoseType
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.Vec2
import net.minecraft.world.phys.Vec3
import org.joml.Quaternionf
import org.joml.Vector3f

/**
 * Represents the behaviour of a Pokemon when being ridden.
 * This is intended to contain the logic for how a Pokemon should behave when being ridden.
 *
 * This class should remain stateless as it is intended to be shared between multiple instances of Pokemon.
 *
 * @author landonjw
 */
interface RidingBehaviour<Settings : RidingBehaviourSettings, State : RidingBehaviourState> {
    val key: ResourceLocation

    fun getRidingStyle(settings: Settings, state: State): RidingStyle

    fun isActive(settings: Settings, state: State, vehicle: PokemonEntity): Boolean

    fun tick(settings: Settings, state: State, vehicle: PokemonEntity, driver: Player, input: Vec3) {}

    fun pose(settings: Settings, state: State, vehicle: PokemonEntity): PoseType

    /** Ride speed for vanilla's setSpeed. Only reads state, anything that changes state goes in [driverTick]. */
    fun speed(settings: Settings, state: State, vehicle: PokemonEntity, driver: Player): Float

    /**
     * Runs once a tick only on the client that's steering, after [tick] and the ride's rotation.
     * Whatever it works out reaches the server and other players through the riding state sync.
     */
    fun driverTick(settings: Settings, state: State, vehicle: PokemonEntity, driver: Player) {}

    fun clampPassengerRotation(settings: Settings, state: State, vehicle: PokemonEntity, driver: LivingEntity) {}

    fun updatePassengerRotation(settings: Settings, state: State, vehicle: PokemonEntity, driver: LivingEntity) {}

    fun rotation(settings: Settings, state: State, vehicle: PokemonEntity, driver: LivingEntity): Vec2

    /**
     * Ride velocity for this tick in world space blocks per tick.
     * [RideFrame.yawToWorld] turns a velocity worked out along the ride's yaw into world space.
     */
    fun velocity(settings: Settings, state: State, vehicle: PokemonEntity, driver: Player, input: Vec3): Vec3

    /**
     * True to have the driver's client call [velocity] a second time each tick inside travel.
     * Vanilla already asks for it once in getRiddenInput and travel always asked again, so every ride's
     * numbers are tuned around running twice a tick. Return false once a ride is retuned for a single run.
     */
    fun velocityRunsTwicePerTick(settings: Settings, state: State, vehicle: PokemonEntity): Boolean = true

    /** Moves the ride itself this tick instead of the shared velocity and inertia. True if it did */
    fun travel(settings: Settings, state: State, vehicle: PokemonEntity, driver: Player): Boolean = false

    /**
     * Turns the ride for one frame while it rolls. Runs every frame on the client that's driving with the mouse
     * share the ride took in [consumeLook]. Rotate through [RideSteerInput.controller] or its helpers.
     */
    fun steer(settings: Settings, state: State, vehicle: PokemonEntity, driver: Player, input: RideSteerInput) {}

    fun canJump(settings: Settings, state: State, vehicle: PokemonEntity, driver: Player): Boolean

    fun setRideBar(settings: Settings, state: State, vehicle: PokemonEntity, driver: Player): Float

    fun jumpForce(settings: Settings, state: State, vehicle: PokemonEntity, driver: Player, jumpStrength: Int): Vec3

    fun gravity(settings: Settings, state: State, vehicle: PokemonEntity, regularGravity: Double): Double

    fun rideFovMultiplier(settings: Settings, state: State, vehicle: PokemonEntity, driver: Player): Float

    fun inertia(settings: Settings, state: State, vehicle: PokemonEntity): Double

    fun shouldRoll(settings: Settings, state: State, vehicle: PokemonEntity): Boolean

    fun turnOffOnGround(settings: Settings, state: State, vehicle: PokemonEntity): Boolean

    fun dismountOnShift(settings: Settings, state: State, vehicle: PokemonEntity): Boolean

    fun shouldRotatePokemonHead(settings: Settings, state: State, vehicle: PokemonEntity): Boolean

    fun shouldRotateRiderHead(settings: Settings, state: State, vehicle: PokemonEntity): Boolean

    fun getRideSounds(settings: Settings, state: State, vehicle: PokemonEntity): RideSoundSettingsList

    fun maxUpStep(settings: Settings, state: State, vehicle: PokemonEntity): Float? = null

    /**
     * True if this ride moves along paths the server can't replay as one straight move, like climbing round edges.
     * The server then takes where the rider says it landed as long as the hitbox is clear there, instead of snapping it back
     */
    fun serverTrustsLanding(settings: Settings, state: State, vehicle: PokemonEntity): Boolean = false

    fun canStopRiding(settings: Settings, state: State, vehicle: PokemonEntity, passenger: Player): Boolean = true

    fun createDefaultState(settings: Settings): State

    /**
     * Calculate the damage a horizontal collision will do to a ridden Pokémon. This is only relevant to fast flying behaviours, fall damage is separate!
     */
    fun damageOnCollision(settings: Settings, state: State, vehicle: PokemonEntity, impactVec: Vec3): Boolean = false

    /**
     * Called in [com.cobblemon.mod.common.client.render.pokemon.PokemonRenderer] to allow the controller to set rotations
     * through code using partialTicks and right before rendering.
     * //TODO: This needs to be further refined. Maybe only the orientationController needs affected? Maybe the rotations set here don't need to be applied to the controller/camera
     */
    fun applyRenderRotation(settings: Settings, state: State, vehicle: PokemonEntity, partialTicks: Float) {}

    /**
     * How much of this frame's mouse look the ride takes to steer with. What it takes goes through
     * [steer] and the rest moves the rider's look. Only asked for the driver and never while freelooking.
     */
    fun consumeLook(settings: Settings, state: State, vehicle: PokemonEntity, input: RideLookInput): RideLookTake = RideLookTake.all(input)

    /**
     * Rotation the rider's camera hangs off while the ride rolls. Called every frame on the client
     * and the rider's look sits on top of it. The player's disableRoll setting still applies after this.
     */
    fun cameraBase(settings: Settings, state: State, vehicle: PokemonEntity, context: RideCameraContext): Quaternionf = context.defaultBase()

    /** Degrees to roll the first person hands and held items */
    fun firstPersonHandRoll(settings: Settings, state: State, vehicle: PokemonEntity, context: RideCameraContext): Float = 0f

    /** Blocks to shift the model and its locators by once [orientation] has turned it, so a ride can keep its model on what it's standing on */
    fun renderOffset(settings: Settings, state: State, vehicle: PokemonEntity, orientation: Quaternionf): Vector3f = Vector3f()

    /** Seconds the drawn orientation takes to close half the gap to the real one. Null keeps the controller's default */
    fun renderHalflife(settings: Settings, state: State, vehicle: PokemonEntity): Float? = null

    /** Look limits and carry for riders while the ride rolls. */
    fun lookSettings(settings: Settings, state: State, vehicle: PokemonEntity): RideLookSettings = RideLookSettings.DEFAULT

    /**
     * Used in MoLang functions for querying states for animations or other magical MoLang effects.
     */
    fun asMoLangValue(settings: Settings, state: State, vehicle: PokemonEntity): ObjectValue<RidingBehaviour<Settings, State>> {
        val value = ObjectValue(
            this
        )
        value.functions.put("ride_velocity") { state.rideVelocity.get().asMoLangValue() }
        value.functions.put("stamina") { DoubleValue(state.stamina.get()) }
        return value
    }

    /**
     * Internal helpers to help behaviour specific calculations
     */
    companion object {
        /**
         *  Scales a given value between a min and a max.
         *  The result is clamped between 0.0 and 1.0, where 0.0 represents x is at or below min
         *  and 1.0 represents x is at or above it.
         */
        internal fun scaleToRange(x: Double, min: Double, max: Double): Double {
            return if ((max - min) < 0.01) 0.0 else ((x - min) / (max - min)).coerceIn(0.0, 1.0)
        }
    }
}
