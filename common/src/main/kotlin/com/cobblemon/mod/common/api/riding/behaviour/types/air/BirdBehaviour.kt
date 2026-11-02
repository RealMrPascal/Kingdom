/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.riding.behaviour.types.air

import com.bedrockk.molang.Expression
import com.bedrockk.molang.runtime.MoLangMath.lerp
import com.bedrockk.molang.runtime.value.DoubleValue
import com.cobblemon.mod.common.CobblemonRideSettings
import com.cobblemon.mod.common.OrientationControllable
import com.cobblemon.mod.common.api.molang.ObjectValue
import com.cobblemon.mod.common.api.orientation.OrientationController
import com.cobblemon.mod.common.api.orientation.OrientationController.Companion.FORWARDS
import com.cobblemon.mod.common.api.orientation.OrientationController.Companion.UP
import com.cobblemon.mod.common.api.riding.RidingStyle
import com.cobblemon.mod.common.api.riding.behaviour.*
import com.cobblemon.mod.common.api.riding.camera.RideCameraContext
import com.cobblemon.mod.common.api.riding.camera.RideLookInput
import com.cobblemon.mod.common.api.riding.camera.RideLookTake
import com.cobblemon.mod.common.api.riding.posing.PoseOption
import com.cobblemon.mod.common.api.riding.posing.PoseProvider
import com.cobblemon.mod.common.api.riding.sound.RideSoundSettingsList
import com.cobblemon.mod.common.api.riding.stats.RidingStat
import com.cobblemon.mod.common.entity.PoseType
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.util.*
import com.cobblemon.mod.common.util.math.FloatSpring
import com.cobblemon.mod.common.util.math.geometry.toRadians
import com.cobblemon.mod.common.util.math.simpleSpringDamper
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.Mth
import net.minecraft.util.SmoothDouble
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.Vec2
import net.minecraft.world.phys.Vec3
import org.joml.Matrix3f
import org.joml.Quaternionf
import org.joml.Vector3f
import kotlin.math.*

class BirdBehaviour : RidingBehaviour<BirdSettings, BirdState> {
    companion object {
        val KEY = cobblemonResource("air/bird")

        private const val FLY_POSE_SPEED = 0.1
        // At or below this the bird hovers instead of flying
        private const val HOVER_SPEED = 0.1
        // Within this many degrees of straight up or down wings level means nothing so the camera holds its roll
        private const val VERTICAL_DEADZONE_DEGREES = 15f
        private val MIN_LEVEL_UP_LENGTH_SQ = sin(VERTICAL_DEADZONE_DEGREES.toRadians()).pow(2)
        // Below this speed the bird is too slow to bank so its wings always level out
        private const val NO_BANK_SPEED = 0.2
        // Degrees before the max roll where rolling further starts easing off. Raise for a softer stop
        private const val ROLL_CAP_BAND_DEGREES = 20f
        // Degrees past the turn roll limit over which mouse pitch hands over from world up and down to the bird's own pitch
        private const val PITCH_BLEND_BAND_DEGREES = 15f
        // Pitch where mouse pitch starts handing back to the bird's own pitch. By straight up or down it's all the bird's
        // own so a loop carries on over the top instead of world up pulling it back
        private const val WORLD_PITCH_FADE_START = 60f
        // Fastest the wings level out by themselves in degrees per second
        private const val MAX_ROLL_SETTLE_RATE = 45f
        // Within this many degrees of level the settle rate eases off so it lands on level instead of overshooting
        private const val ROLL_SETTLE_ARRIVAL_DEGREES = 35f
        // How fast the settle rate can change in degrees per second squared. Same as the old per frame cap at 60 fps
        private const val ROLL_SETTLE_ACCEL = 67.5f
        // Keeps the turn roll limit from dividing by zero
        private const val MIN_TURN_ROLL_LIMIT = 1f
        private const val GLIDE_ENTRY_SPEED = 0.19
        private const val GLIDE_EXIT_SPEED = 0.13
    }

    override val key: ResourceLocation = KEY

    override fun getRidingStyle(settings: BirdSettings, state: BirdState): RidingStyle {
        return RidingStyle.AIR
    }

    val poseProvider = PoseProvider<BirdSettings, BirdState>(PoseType.HOVER)
        .with(PoseOption(PoseType.FLY) { _, state, _ -> state.rideVelocity.get().z > FLY_POSE_SPEED })

    val globalBird: BirdSettings
        get() = CobblemonRideSettings.bird

    override fun isActive(settings: BirdSettings, state: BirdState, vehicle: PokemonEntity): Boolean {
        return !(vehicle.isUnderWater)
    }

    override fun pose(settings: BirdSettings, state: BirdState, vehicle: PokemonEntity): PoseType {
        return poseProvider.select(settings, state, vehicle)
    }

    override fun speed(
        settings: BirdSettings,
        state: BirdState,
        vehicle: PokemonEntity,
        driver: Player
    ): Float {
        return state.rideVelocity.get().length().toFloat()
    }

    override fun tick(
        settings: BirdSettings,
        state: BirdState,
        vehicle: PokemonEntity,
        driver: Player,
        input: Vec3
    ) {
        if(vehicle.level().isClientSide) {
            tickStamina(settings, state, vehicle, driver)
            checkStaminaDive(state)
        }
    }

    // Out of stamina the bird can't hold itself up so it builds up a dive
    private fun checkStaminaDive(state: BirdState) {
        if (state.stamina.get() == 0.0f) {
            val diveRate = 1.0 / (2.0 * 20.0) // 2 seconds to max out
            state.staminaDiveForce.set(min(1.0, state.staminaDiveForce.get() + diveRate))
        } else {
            state.staminaDiveForce.set(0.0)
        }
    }

    fun tickStamina(
        settings: BirdSettings,
        state: BirdState,
        vehicle: PokemonEntity,
        driver: Player
    ) {
        val stam = state.stamina.get()
        val controller = (driver as OrientationControllable).orientationController

        if (vehicle.runtime.resolveBoolean(settings.infiniteStamina ?: globalBird.infiniteStamina!!)) {
            return
        }

        // Grab the boost time in seconds and convert to ticks. Then calculate the drain rate as inversely
        // proportional to the number of ticks of boost thus making a full boost take x ticks
        // in short: "Stamina drains slower at higher values and also replenishes slower"
        val totalStam = vehicle.runtime.resolveDouble(settings.staminaExpr ?: globalBird.staminaExpr!!) * 20.0f
        val horzMod = vehicle.runtime.resolveDouble(settings.stamDrainHorzMod ?: globalBird.stamDrainHorzMod!!)
        val glideMod = vehicle.runtime.resolveFloat(settings.stamDrainPercRateGlide ?: globalBird.stamDrainPercRateGlide!!)
        val stamDrainPerRateDive = vehicle.runtime.resolveDouble(settings.stamDrainPerRateDive ?: globalBird.stamDrainPerRateDive!!).coerceIn(0.0, 1.0) // Ensure its between 1 and 0 or things get weird

        val stamDrainHorz = if(vehicle.deltaMovement.horizontalDistance() < 1e-6) horzMod else max(1.0 + ((horzMod - 1.0) * atan( vehicle.deltaMovement.y / vehicle.deltaMovement.horizontalDistance())), 1.0)
        val diveAmount = sin(controller.pitch.toRadians()).coerceIn(0.0f, 1.0f)// from 0.0 -> 1.0 how steep is the current dive angle
        val diveMod = ((1.0 - diveAmount) * ( 1.0 - stamDrainPerRateDive ) + stamDrainPerRateDive).toFloat() // smooth between 1.0 and the dive drain mod depending upon how dived the ride is
        val stamDrainRate = (1.0f / totalStam).toFloat() * stamDrainHorz.toFloat()

        val newStam = if (driver.deltaMovement.length() > 0.1) max(0.0f,stam - stamDrainRate) // Drain at normal fly rate
            else if (state.gliding.get()) min(1.0f,stam - stamDrainRate * glideMod * diveMod) // Gliding drain logic
            else max(0.0f,stam - stamDrainRate * 0.5f) // if hovering half the stam drain

        state.stamina.set(newStam)
    }

    override fun rotation(
        settings: BirdSettings,
        state: BirdState,
        vehicle: PokemonEntity,
        driver: LivingEntity
    ): Vec2 {
        return Vec2.ZERO//Vec2(driver.xRot * 0.5f, driver.yRot)
    }

    override fun velocity(
        settings: BirdSettings,
        state: BirdState,
        vehicle: PokemonEntity,
        driver: Player,
        input: Vec3
    ): Vec3 {
        val controller = (vehicle as? OrientationControllable)?.orientationController
        if (controller == null || controller.orientation == null) return Vec3.ZERO

        //Perform ride velocity update
        calculateRideSpaceVel(settings, state, vehicle, driver)

        // Pulls the bird down once it's out of stamina
        val extraDownwardForce = state.staminaDiveForce.get().pow(2) * -0.3 // 6 blocks a second downward

        // Convert the local velocity vector into a world vector
        val localVelVec = Vector3f(
            state.rideVelocity.get().x.toFloat(),
            (state.rideVelocity.get().y).toFloat(),
            state.rideVelocity.get().z.toFloat() * -1.0f // Flip the z axis to make this left handed
        )
        var worldVelVec = localVelVec.mul(controller.orientation).toVec3d()
        worldVelVec =  worldVelVec.add(0.0, extraDownwardForce, 0.0) // Add the stamina depletion force to bring the ride down.

        return worldVelVec
    }

    /*
    *  Calculates the change in the ride space vector due to player input and ride state
    */
    fun calculateRideSpaceVel(settings: BirdSettings, state: BirdState, vehicle: PokemonEntity, driver: Player) {
        // retrieve stats
        val topSpeed = (vehicle.runtime.resolveDouble(settings.speedExpr ?: globalBird.speedExpr!!) / 20.0)
        val accel = topSpeed / (vehicle.runtime.resolveDouble(settings.accelerationExpr ?: globalBird.accelerationExpr!!) * 20.0)
        val glideTopSpeed = topSpeed * vehicle.runtime.resolveDouble(settings.glideSpeedExpr ?: globalBird.glideSpeedExpr!!)
        var glideSpeedChange = 0.0
        var activeInput = false

        var newVelocity = Vec3(state.rideVelocity.get().x, state.rideVelocity.get().y, state.rideVelocity.get().z)

        // Account for collision
        if (vehicle.verticalCollision || vehicle.horizontalCollision) {
            newVelocity = newVelocity.normalize().scale(vehicle.deltaMovement.length())
        }

        // speed up and slow down based on input
        if (driver.zza != 0.0f && state.stamina.get() > 0.0) {
            activeInput = true

            if (newVelocity.length() < glideTopSpeed) {
                //make sure it can't exceed top speed
                val forwardInput = when {
                    state.stamina.get() == 0.0f -> 0.0
                    driver.zza > 0 && newVelocity.z > topSpeed -> 0.0
                    driver.zza < 0 && newVelocity.z < (-topSpeed / 3.0) -> 0.0
                    else -> driver.zza.sign
                }

                newVelocity = Vec3(
                    newVelocity.x,
                    newVelocity.y,
                    (newVelocity.z + (accel * forwardInput.toDouble())))
            }
        }

        val controller = (vehicle as? OrientationControllable)?.orientationController
        if (controller != null) {
            //Base glide speed change on current pitch of the ride.
            glideSpeedChange = sin(Math.toRadians(controller.pitch.toDouble()))
            glideSpeedChange = glideSpeedChange * 0.25

            if (glideSpeedChange <= 0.0) {
                //Ensures that a propelling force is still able to be applied when
                //climbing in height
                if (driver.zza <= 0) {
                    //speed decrease should be 2x speed increase?
                    //state.currSpeed = max(state.currSpeed + (0.0166) * glideSpeedChange, 0.0 )
                    newVelocity = Vec3(
                        newVelocity.x,
                        newVelocity.y,
                        lerp( newVelocity.z, 0.0,glideSpeedChange * -0.0166 * 2 )
                    )
                }
            } else {
                // only add to the speed if it hasn't exceeded the current
                //glide angles maximum amount of speed that it can give.
                //state.currSpeed = min(state.currSpeed + ((0.0166 * 2) * glideSpeedChange), maxGlideSpeed)
                newVelocity = Vec3(
                    newVelocity.x,
                    newVelocity.y,
                    min(newVelocity.z + ((0.0166 * 2) * glideSpeedChange), glideTopSpeed)
                )
            }
        }

        //Vertical movement based on driver input.
        val vertTopSpeed = topSpeed / 2.0
        val vertInput = when {
            state.stamina.get() == 0.0f -> 0.0
            driver.jumping && state.rideVelocity.get().length() < 0.3 -> 1.0
            driver.isShiftKeyDown && state.rideVelocity.get().length() < 0.3  -> -1.0
            else -> 0.0
        }

        if (vertInput != 0.0 && state.stamina.get() > 0.0) {
            newVelocity = Vec3(
                newVelocity.x,
                (newVelocity.y + (accel * vertInput)).coerceIn(-vertTopSpeed, vertTopSpeed),
                newVelocity.z)
            activeInput = true
        }
        else {
            newVelocity = Vec3(
                newVelocity.x,
                lerp(newVelocity.y, 0.0, vertTopSpeed / 20.0),
                newVelocity.z)
        }

        //Check if the ride should be gliding
        if (driver.isLocalPlayer) {
            val powered = activeInput && state.stamina.get() > 0.0
            val requiredSpeed = if (state.gliding.get()) GLIDE_EXIT_SPEED else GLIDE_ENTRY_SPEED
            state.gliding.set(!powered && newVelocity.z >= requiredSpeed)
        }

        //air resistance
        if( abs(newVelocity.z) > 0) {
            newVelocity = newVelocity.subtract(0.0, 0.0, min(0.0015 * newVelocity.z.sign, newVelocity.z))
        }
        state.rideVelocity.set(newVelocity)
    }

    private fun rotateOverTime(
        settings: BirdSettings,
        state: BirdState,
        vehicle: PokemonEntity,
        driver: Player,
        deltaTime: Double
    ) {
        if (vehicle !is OrientationControllable) return
        val controller = (vehicle as OrientationControllable).orientationController

        val handling = vehicle.runtime.resolveDouble(settings.handlingExpr ?: globalBird.handlingExpr!!)

        // Turn rate tops out at the turn roll limit. Banking further is for show and doesn't turn any harder
        val turnRollLimit = frameTuning(settings, state, vehicle).turnRollLimit.coerceIn(MIN_TURN_ROLL_LIMIT, 90f)
        val bankFromLevel = if (abs(controller.roll) > 90f) 180f - abs(controller.roll) else abs(controller.roll)
        val turnShare = sin(min(bankFromLevel, turnRollLimit).toRadians()) / sin(turnRollLimit.toRadians()) * controller.roll.sign
        val yawDeltaDeg =  deltaTime * handling * turnShare
        val trueYawDelt = yawDeltaDeg * abs(cos(Math.toRadians(controller.pitch.toDouble()))).coerceIn(-1.0, 1.0)

        // Dampen yaw when upside down
        val yawDampen = (1 - abs(min(cos(controller.roll.toRadians()),0.0f)))
        controller.applyGlobalYaw(trueYawDelt.toFloat() * yawDampen)

        // Correct orientation when at low speeds
        correctOrientation(settings, state, vehicle, controller, deltaTime)

        val pCorr = (state.currPitchCorrectionForce.get() * deltaTime).toFloat()
        val rCorr = (state.currRollCorrectionForce.get() * deltaTime).toFloat()
        controller.applyGlobalPitch(pCorr)
        controller.rotateRoll(rCorr)

    }

    private fun correctOrientation(
        settings: BirdSettings,
        state: BirdState,
        vehicle: PokemonEntity,
        controller: OrientationController,
        deltaTime: Double
    ) {
        // Wings only level out by themselves when the rider has let go and they're nearly level already,
        // or when the bird's too slow to bank at all. A bank the rider holds stays where they put it
        val tuning = frameTuning(settings, state, vehicle)
        val idle = state.noInputTimeRoll.get() >= tuning.rollSettleDelay
        val settling = state.rideVelocity.get().length() < NO_BANK_SPEED || (idle && abs(controller.roll) < tuning.rollSettleAngle)
        val rollError = Mth.wrapDegrees(0.0f.angleDifference(controller.roll))
        val desiredRollRate = if (settling) {
            MAX_ROLL_SETTLE_RATE * (min(ROLL_SETTLE_ARRIVAL_DEGREES, abs(rollError)) / ROLL_SETTLE_ARRIVAL_DEGREES) * -rollError.sign
        } else {
            0f
        }
        val maxRateChange = ROLL_SETTLE_ACCEL * deltaTime
        val currentRollRate = state.currRollCorrectionForce.get()
        state.currRollCorrectionForce.set(currentRollRate + (desiredRollRate - currentRollRate).coerceIn(-maxRateChange, maxRateChange))

        //Calculate correcting pitch force.
        val maxPitchCorrectionRate = if (state.staminaDiveForce.get() != 0.0) 15.0f * state.staminaDiveForce.get().toFloat() else 30.0f
        val maxPitchForce = maxPitchCorrectionRate / 40.0f
        val pitchArrivalDeg = 35.0f
        val desiredPitch = if (state.staminaDiveForce.get() != 0.0) 90.0f else 0.0f

        if((state.rideVelocity.get().length() < 0.1) || state.staminaDiveForce.get() != 0.0) {
            val pitchErrror = Mth.wrapDegrees(desiredPitch.angleDifference(controller.pitch))
            val arrivalInfluence = (min(pitchArrivalDeg,abs(pitchErrror)) / pitchArrivalDeg)
            val desiredPitchForce = maxPitchCorrectionRate * arrivalInfluence * -pitchErrror.sign
            var steeredPitchForce = desiredPitchForce - state.currPitchCorrectionForce.get()

            // Ensure the 'steering' correction force doesn't exceed our maxForce
            if (abs(steeredPitchForce) > maxPitchForce) {
                steeredPitchForce = steeredPitchForce.sign * maxPitchForce
            }

            // Apply the 'steered' force (its really not a steering force I need a better name)
            state.currPitchCorrectionForce.set(
                state.currPitchCorrectionForce.get() + steeredPitchForce
            )
        } else {
            state.currPitchCorrectionForce.set(
                //reduce rollCorrection gradually
                lerp(state.currPitchCorrectionForce.get(), 0.0, deltaTime * 0.98)
            )
        }
    }

    override fun steer(
        settings: BirdSettings,
        state: BirdState,
        vehicle: PokemonEntity,
        driver: Player,
        input: RideSteerInput
    ) {
        input.rotate(mouseRotation(settings, state, vehicle, driver, input.mousePitch, input.mouseYaw, input.mouseYSmoother, input.mouseXSmoother, input.sensitivity, input.deltaTime))
        rotateOverTime(settings, state, vehicle, driver, input.deltaTime)
    }

    private fun mouseRotation(
        settings: BirdSettings,
        state: BirdState,
        vehicle: PokemonEntity,
        driver: Player,
        mouseY: Double,
        mouseX: Double,
        mouseYSmoother: SmoothDouble,
        mouseXSmoother: SmoothDouble,
        sensitivity: Double,
        deltaTime: Double
    ): Vec3 {
        if (driver !is OrientationControllable) return Vec3.ZERO
        // Time since the rider last moved the mouse, wings only settle once it passes the settle delay
        if (abs(mouseX) < 1 && abs(mouseY) < 1) {
            state.noInputTimeRoll.set(state.noInputTimeRoll.get() + deltaTime)
        } else {
            state.noInputTimeRoll.set(0.0)
        }

        if (abs(mouseY) < 1) {
            state.noInputTimePitch.set(state.noInputTimePitch.get() + deltaTime)
        } else {
            state.noInputTimePitch.set(0.0)
        }

        return rollRotation(
            settings,
            state,
            vehicle,
            driver,
            mouseY,
            mouseX,
            mouseYSmoother,
            mouseXSmoother,
            sensitivity,
            deltaTime
            )
    }

    fun rollRotation(
        settings: BirdSettings,
        state: BirdState,
        vehicle: PokemonEntity,
        driver: Player,
        mouseY: Double,
        mouseX: Double,
        mouseYSmoother: SmoothDouble,
        mouseXSmoother: SmoothDouble,
        sensitivity: Double,
        deltaTime: Double
    ): Vec3 {
        if (vehicle !is OrientationControllable) return Vec3.ZERO
        val controller = (vehicle as OrientationControllable).orientationController

        val topSpeed = vehicle.runtime.resolveDouble(settings.speedExpr ?: globalBird.speedExpr!!) / 20.0
        val mouseInputMult = vehicle.runtime.resolveDouble(settings.mouseInputMult ?: globalBird.mouseInputMult!!)
        val tuning = frameTuning(settings, state, vehicle)

        //Smooth out mouse input.
        val smoothingSpeed = 2.0
        val mouseXc = (mouseX).coerceIn(-45.0, 45.0) * mouseInputMult
        val mouseYc = (mouseY).coerceIn(-45.0, 45.0) * mouseInputMult
        val xInput = mouseXSmoother.getNewDeltaValue(mouseXc * 0.1, deltaTime * smoothingSpeed)
        val yInput = mouseYSmoother.getNewDeltaValue(mouseYc * 0.1, deltaTime * smoothingSpeed)
        val currSpeed = state.rideVelocity.get().length()
        val currHorzSpeed = state.rideVelocity.get().horizontalDistance()
        val hoverSpeed = HOVER_SPEED
        val pitchDamping = abs(cos(controller.pitch.toRadians())).pow(2) // Helper value used when wanting to discard the influence of another value at steep pitches

        // Yaw locally when at or below hoverSpeed but not when pitched up or rolled over
        val globalYaw = xInput * (1 - sqrt(RidingBehaviour.scaleToRange(currHorzSpeed, hoverSpeed, topSpeed))).coerceIn(0.0, 1.0)
        controller.applyGlobalYaw(globalYaw.toFloat())

        // No pitching at hover speed and faster pitching the faster the bird goes
        val pitchInput = yInput * if (currSpeed > hoverSpeed || yInput > 0.0) RidingBehaviour.scaleToRange(currSpeed, 0.0, topSpeed).coerceIn(0.2, 1.0)
            else 0.0

        // Inside a normal bank mouse pitch is world up and down so pulling up climbs instead of tightening the turn.
        // Past the turn roll limit, or pointing near straight up or down, it hands over to the bird's own pitch
        val pastTurnRoll = smoothstep01((abs(controller.roll) - tuning.turnRollLimit) / PITCH_BLEND_BAND_DEGREES)
        val nearVertical = smoothstep01((abs(controller.pitch) - WORLD_PITCH_FADE_START) / (90f - WORLD_PITCH_FADE_START))
        val localShare = 1f - (1f - pastTurnRoll) * (1f - nearVertical)
        controller.applyGlobalPitch((pitchInput * (1f - localShare)).toFloat())

        // Pulling with the bird's own pitch while rolled turns hard so it's held back by handling there
        val p = 1.0 - vehicle.runtime.resolveDouble(settings.horizontalPitchExpr ?: globalBird.horizontalPitchExpr!!)
        val localPitch = pitchInput * localShare * (1 - abs(sin(controller.roll.toRadians())).pow(2) * p * hypot(controller.forwardVector.x.toDouble(), controller.forwardVector.z.toDouble()).toFloat())

        // Roll less when slow and not at all when at hoverSpeed or lower
        val isInputtingTowardsRoll = if ( xInput.sign == controller.roll.sign.toDouble()) 1.0 else 0.0
        val rollInput = xInput * sqrt(abs(RidingBehaviour.scaleToRange(currHorzSpeed, hoverSpeed, topSpeed)).coerceIn(0.0,1.0))
        val rollForce = if (currHorzSpeed > hoverSpeed) capRoll(rollInput, controller.roll, tuning.maxRoll) else 0.0

        // When already rolled significantly part of the roll force should turn to local yaw force
        val localYawForce = rollForce * abs(sin(controller.roll.toRadians())).pow(2) * pitchDamping * isInputtingTowardsRoll

        //yaw, pitch, roll
        return Vec3(localYawForce, localPitch, rollForce)
    }


    override fun canJump(
        settings: BirdSettings,
        state: BirdState,
        vehicle: PokemonEntity,
        driver: Player
    ): Boolean {
        return false
    }

    override fun setRideBar(
        settings: BirdSettings,
        state: BirdState,
        vehicle: PokemonEntity,
        driver: Player
    ): Float {
        return (state.stamina.get() / 1.0f)
    }

    override fun jumpForce(
        settings: BirdSettings,
        state: BirdState,
        vehicle: PokemonEntity,
        driver: Player,
        jumpStrength: Int
    ): Vec3 {
        return Vec3.ZERO
    }

    override fun gravity(
        settings: BirdSettings,
        state: BirdState,
        vehicle: PokemonEntity,
        regularGravity: Double
    ): Double {
        return 0.0
    }

    override fun rideFovMultiplier(
        settings: BirdSettings,
        state: BirdState,
        vehicle: PokemonEntity,
        driver: Player
    ): Float {
        val topSpeed = vehicle.runtime.resolveDouble(settings.speedExpr ?: globalBird.speedExpr!!) / 20.0
        val currSpeed = state.rideVelocity.get().length()

        val speedOverTopSpeed = max( 0.0, currSpeed - topSpeed)

        val normalizedGlideSpeed = RidingBehaviour.scaleToRange(speedOverTopSpeed, 0.0, 0.3)

        // Only ever want the fov change to be a max of 0.2 and for it to have non linear scaling.
        return 1.0f + normalizedGlideSpeed.pow(2).toFloat() * 0.2f
    }

    override fun inertia(settings: BirdSettings, state: BirdState, vehicle: PokemonEntity): Double {
        return 0.5
    }

    override fun shouldRoll(settings: BirdSettings, state: BirdState, vehicle: PokemonEntity): Boolean {
        return true
    }

    override fun turnOffOnGround(settings: BirdSettings, state: BirdState, vehicle: PokemonEntity): Boolean {
        return false
    }

    override fun dismountOnShift(settings: BirdSettings, state: BirdState, vehicle: PokemonEntity): Boolean {
        return false
    }

    override fun shouldRotatePokemonHead(
        settings: BirdSettings,
        state: BirdState,
        vehicle: PokemonEntity
    ): Boolean {
        return false
    }

    override fun shouldRotateRiderHead(
        settings: BirdSettings,
        state: BirdState,
        vehicle: PokemonEntity
    ): Boolean {
        return false
    }

    override fun damageOnCollision(
        settings: BirdSettings,
        state: BirdState,
        vehicle: PokemonEntity,
        impactVec: Vec3
    ): Boolean {
        if (!state.gliding.get()) return false
        val impactSpeed = impactVec.horizontalDistance().toFloat() * 10f
        return vehicle.causeFallDamage(impactSpeed, 1f, vehicle.damageSources().flyIntoWall())
    }

    override fun getRideSounds(
        settings: BirdSettings,
        state: BirdState,
        vehicle: PokemonEntity
    ): RideSoundSettingsList {
        return settings.rideSounds
    }

    override fun createDefaultState(settings: BirdSettings) = BirdState()

    /**
     * Keeps the camera level until the bird rolls past the engage angle, then eases it into the bird's roll.
     * It levels out again once the bird comes back under the release angle. Yaw and pitch always follow the bird.
     */
    override fun cameraBase(
        settings: BirdSettings,
        state: BirdState,
        vehicle: PokemonEntity,
        context: RideCameraContext
    ): Quaternionf {
        val ride = context.defaultBase()
        val tuning = frameTuning(settings, state, vehicle)
        val roll = context.data as? BirdCameraRoll ?: BirdCameraRoll().also { context.data = it }

        val forward = FORWARDS.rotate(ride, Vector3f())
        val up = UP.rotate(ride, Vector3f())

        // Up with wings level. Pointing near straight up or down it flips sides so it's only used away from vertical
        val levelUp = Vector3f(0f, 1f, 0f).sub(Vector3f(forward).mul(forward.y))
        val hasLevel = levelUp.lengthSquared() > MIN_LEVEL_UP_LENGTH_SQ
        if (hasLevel) {
            levelUp.normalize()
            val rideRoll = signedAngle(levelUp, up, forward)
            if (roll.engaged && abs(rideRoll) < tuning.rollRelease) {
                roll.engaged = false
            } else if (!roll.engaged && abs(rideRoll) > tuning.rollEngage) {
                roll.engaged = true
            }
        }

        // Camera up lives in world space so the level up flipping over the top of a loop can't drag the camera round
        val cameraUp = roll.cameraUp?.let { flatten(it, forward) } ?: Vector3f(up)
        val target = when {
            roll.engaged -> up
            hasLevel -> levelUp
            else -> Vector3f(cameraUp)
        }

        if (roll.cameraUp == null) {
            cameraUp.set(target)
        } else if (context.frameSeconds > 0f) {
            // Spring the leftover angle so it builds up speed and settles instead of lunging at the start
            roll.spring.value = signedAngle(target, cameraUp, forward)
            simpleSpringDamper(roll.spring, 0f, tuning.rollHalflife, context.frameSeconds)
            cameraUp.set(target).rotateAxis(roll.spring.value * Mth.DEG_TO_RAD, forward.x, forward.y, forward.z)
        }
        roll.cameraUp = cameraUp

        return levelFrame(forward, cameraUp)
    }

    override fun firstPersonHandRoll(
        settings: BirdSettings,
        state: BirdState,
        vehicle: PokemonEntity,
        context: RideCameraContext
    ): Float {
        return context.rideRollAroundView() * frameTuning(settings, state, vehicle).handRollShare
    }

    // Hovering the rider can look up and down freely and around up to the hover limit. Only pushing past it turns the bird
    override fun consumeLook(
        settings: BirdSettings,
        state: BirdState,
        vehicle: PokemonEntity,
        input: RideLookInput
    ): RideLookTake {
        // Only forward speed counts so rising or sinking on the spot is still hovering
        if (state.rideVelocity.get().horizontalDistance() > HOVER_SPEED) return RideLookTake.all(input)
        val limit = frameTuning(settings, state, vehicle).hoverLookYawLimit
        // Never snap a look that's already past the limit, it just can't be pushed further out
        val bound = max(limit, abs(input.yaw))
        val target = input.yaw + input.yawDelta
        val pushed = target - target.coerceIn(-bound, bound)
        return RideLookTake(pushed, 0f, recenterYaw = false, recenterPitch = false)
    }

    /** Knobs the bird reads every frame, resolved at most once a tick so MoLang doesn't run per frame. */
    private fun frameTuning(settings: BirdSettings, state: BirdState, vehicle: PokemonEntity): BirdTuning {
        val cached = state.frameTuning.get()
        if (cached != null && cached.tick == vehicle.tickCount) return cached
        val runtime = vehicle.runtime
        return BirdTuning(
            tick = vehicle.tickCount,
            rollEngage = runtime.resolveFloat(settings.cameraRollEngage ?: globalBird.cameraRollEngage!!),
            rollRelease = runtime.resolveFloat(settings.cameraRollRelease ?: globalBird.cameraRollRelease!!),
            rollHalflife = runtime.resolveFloat(settings.cameraRollHalflife ?: globalBird.cameraRollHalflife!!),
            hoverLookYawLimit = runtime.resolveFloat(settings.hoverLookYawLimit ?: globalBird.hoverLookYawLimit!!),
            turnRollLimit = runtime.resolveFloat(settings.turnRollLimit ?: globalBird.turnRollLimit!!),
            maxRoll = runtime.resolveFloat(settings.maxRoll ?: globalBird.maxRoll!!),
            rollSettleAngle = runtime.resolveFloat(settings.rollSettleAngle ?: globalBird.rollSettleAngle!!),
            rollSettleDelay = runtime.resolveFloat(settings.timeToRollCorrect ?: globalBird.timeToRollCorrect!!),
            handRollShare = runtime.resolveFloat(settings.handRollShare ?: globalBird.handRollShare!!)
        ).also { state.frameTuning.set(it) }
    }

    /** Smoothstep of [t] clamped to 0 to 1. */
    private fun smoothstep01(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    /**
     * Eases roll that would take the bird further from level to a stop at [maxRoll] degrees.
     * Rolling back toward level is never held back.
     */
    private fun capRoll(rollDelta: Double, roll: Float, maxRoll: Float): Double {
        if (rollDelta.sign != roll.sign.toDouble()) return rollDelta
        val room = (maxRoll - abs(roll)).coerceAtLeast(0f)
        val ease = (room / ROLL_CAP_BAND_DEGREES).coerceIn(0f, 1f)
        val eased = rollDelta * ease * ease * (3f - 2f * ease)
        // Never step past the cap in one frame
        return eased.coerceIn(-room.toDouble(), room.toDouble())
    }

    /** Signed degrees from [from] to [to] turning around [axis]. Both have to be perpendicular to it. */
    private fun signedAngle(from: Vector3f, to: Vector3f, axis: Vector3f): Float {
        return atan2(Vector3f(from).cross(to).dot(axis), from.dot(to)) * Mth.RAD_TO_DEG
    }

    /** [vector] with the part along [axis] removed, or null if nothing is left. */
    private fun flatten(vector: Vector3f, axis: Vector3f): Vector3f? {
        val flat = Vector3f(vector).sub(Vector3f(axis).mul(vector.dot(axis)))
        return if (flat.lengthSquared() > 0f) flat.normalize() else null
    }

    /** Rotation whose forward is [forward] and up is [up]. They have to be unit length and perpendicular. */
    private fun levelFrame(forward: Vector3f, up: Vector3f): Quaternionf {
        val right = Vector3f(forward).cross(up)
        val back = Vector3f(forward).negate()
        return Quaternionf().setFromNormalized(Matrix3f(right, up, back))
    }

    override fun asMoLangValue(
        settings: BirdSettings,
        state: BirdState,
        vehicle: PokemonEntity
    ): ObjectValue<RidingBehaviour<BirdSettings, BirdState>> {
        val value = super.asMoLangValue(settings, state, vehicle)
        value.functions.put("gliding") { DoubleValue(state.gliding.get()) }
        value.functions.put("last_glide") { DoubleValue(state.lastGlide.get()) }
        return value
    }
}

class BirdSettings : RidingBehaviourSettings {
    override val key = BirdBehaviour.KEY
    override val stats = mutableMapOf<RidingStat, IntRange>()

    var infiniteAltitude: Expression? = null
        private set

    var infiniteStamina: Expression? = null
        private set

    var timeToRollCorrect: Expression? = null
        private set

    var handlingExpr: Expression? = null
    var horizontalPitchExpr: Expression? = null
    var mouseInputMult: Expression? = null
    var speedExpr: Expression? = null
    // Seconds from stationary to top speed
    var accelerationExpr: Expression? = null
    var staminaExpr: Expression? = null

    var glideSpeedExpr: Expression? = null
        private set

    // debuff to stamina drain (increases stamina drain?) depending on how horizontal you're looking (so just drain more when climbing in altitude)
    // So for the base 1.5: If looking straight up and holding forward you drain at 150 percent the rate you would if
    // you were horizontal.
    var stamDrainHorzMod: Expression? = null
        private set

    // long ass variable name
    // Percent of stamina drain during glide (percent of normal drain rate) So base is 25 percent. (change to 0 if you want no drain or negative if you want regen)
    var stamDrainPercRateGlide: Expression? = null
        private set

    // Percent of stamina drain as a factor of how hard you're diving. So if its zero then at full dive you drain no stam.
    // This stacks with `stamDrainPercRateGlide`
    // This is coerced between 1 and 0 or things would get weird.
    var stamDrainPerRateDive: Expression? = null
        private set
    // Degrees of roll before the camera starts rolling with the bird. 0 always rolls
    var cameraRollEngage: Expression? = null
        private set

    // Degrees the bird has to roll back under before the camera levels out. Keep it below engage so it doesn't flicker
    var cameraRollRelease: Expression? = null
        private set

    // Seconds the camera roll spring takes to settle. Raise for a lazier camera
    var cameraRollHalflife: Expression? = null
        private set

    // Degrees either side the rider can look while hovering before pushing further turns the bird
    var hoverLookYawLimit: Expression? = null
        private set

    // Roll in degrees where turning tops out and mouse pitch stops being world up and down
    var turnRollLimit: Expression? = null
        private set

    // Furthest the bird can roll from level in degrees. Keep cameraRollEngage just above it so the camera
    // stays level through normal flying and only rolls in loops and flips. 180 lets it roll all the way over
    var maxRoll: Expression? = null
        private set

    // Within this many degrees of level the wings settle back to level once the rider lets go of the mouse
    var rollSettleAngle: Expression? = null
        private set

    // Share of the bird's roll the first person hands lean with, 0 to 1
    var handRollShare: Expression? = null
        private set

    var rideSounds: RideSoundSettingsList = RideSoundSettingsList()

    override fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeRidingStats(stats)
        rideSounds.encode(buffer)
        buffer.writeNullableExpression(infiniteAltitude)
        buffer.writeNullableExpression(infiniteStamina)
        buffer.writeNullableExpression(glideSpeedExpr)
        buffer.writeNullableExpression(handlingExpr)
        buffer.writeNullableExpression(horizontalPitchExpr)
        buffer.writeNullableExpression(mouseInputMult)
        buffer.writeNullableExpression(speedExpr)
        buffer.writeNullableExpression(accelerationExpr)
        buffer.writeNullableExpression(staminaExpr)
        buffer.writeNullableExpression(stamDrainHorzMod)
        buffer.writeNullableExpression(stamDrainPercRateGlide)
        buffer.writeNullableExpression(stamDrainPerRateDive)
        buffer.writeNullableExpression(timeToRollCorrect)
        buffer.writeNullableExpression(cameraRollEngage)
        buffer.writeNullableExpression(cameraRollRelease)
        buffer.writeNullableExpression(cameraRollHalflife)
        buffer.writeNullableExpression(hoverLookYawLimit)
        buffer.writeNullableExpression(turnRollLimit)
        buffer.writeNullableExpression(maxRoll)
        buffer.writeNullableExpression(rollSettleAngle)
        buffer.writeNullableExpression(handRollShare)
    }

    override fun decode(buffer: RegistryFriendlyByteBuf) {
        stats.putAll(buffer.readRidingStats())
        rideSounds = RideSoundSettingsList.decode(buffer)
        infiniteAltitude = buffer.readNullableExpression()
        infiniteStamina = buffer.readNullableExpression()
        glideSpeedExpr = buffer.readNullableExpression()
        handlingExpr = buffer.readNullableExpression()
        horizontalPitchExpr = buffer.readNullableExpression()
        mouseInputMult = buffer.readNullableExpression()
        speedExpr = buffer.readNullableExpression()
        accelerationExpr = buffer.readNullableExpression()
        staminaExpr = buffer.readNullableExpression()
        stamDrainHorzMod = buffer.readNullableExpression()
        stamDrainPercRateGlide = buffer.readNullableExpression()
        stamDrainPerRateDive = buffer.readNullableExpression()
        timeToRollCorrect = buffer.readNullableExpression()
        cameraRollEngage = buffer.readNullableExpression()
        cameraRollRelease = buffer.readNullableExpression()
        cameraRollHalflife = buffer.readNullableExpression()
        hoverLookYawLimit = buffer.readNullableExpression()
        turnRollLimit = buffer.readNullableExpression()
        maxRoll = buffer.readNullableExpression()
        rollSettleAngle = buffer.readNullableExpression()
        handRollShare = buffer.readNullableExpression()
    }
}

class BirdState : RidingBehaviourState() {
    var gliding = ridingState(false, Side.BOTH)
    var lastGlide = ridingState(-100L, Side.CLIENT)
    var currRollCorrectionForce = ridingState(0.0, Side.CLIENT)
    var currPitchCorrectionForce = ridingState(0.0, Side.CLIENT)
    var noInputTimeRoll = ridingState(0.0, Side.CLIENT)
    var noInputTimePitch = ridingState(0.0, Side.CLIENT)
    var staminaDiveForce = ridingState(0.0, Side.CLIENT)
    // Client only cache of the knobs read every frame, never synced
    var frameTuning = ridingState<BirdTuning?>(null, Side.CLIENT)

    override fun encode(buffer: FriendlyByteBuf) {
        super.encode(buffer)
        buffer.writeBoolean(gliding.get())
    }

    override fun decode(buffer: FriendlyByteBuf) {
        super.decode(buffer)
        gliding.set(buffer.readBoolean(), forced = true)
    }

    override fun reset() {
        super.reset()
        gliding.set(false, forced = true)
        lastGlide.set(-100L, forced = true)
        currRollCorrectionForce.set(0.0, forced = true)
        currPitchCorrectionForce.set(0.0, forced = true)
        noInputTimeRoll.set(0.0, forced = true)
        noInputTimePitch.set(0.0, forced = true)
        frameTuning.set(null, forced = true)
    }

    override fun toString(): String {
        return "BirdState(rideVelocity=${rideVelocity.get()}, stamina=${stamina.get()}, gliding=${gliding.get()})"
    }

    override fun copy() = BirdState().also {
        it.rideVelocity.set(this.rideVelocity.get(), forced = true)
        it.stamina.set(this.stamina.get(), forced = true)
        it.gliding.set(this.gliding.get(), forced = true)
        it.lastGlide.set(this.lastGlide.get(), forced = true)
        it.currRollCorrectionForce.set(this.currRollCorrectionForce.get(), forced = true)
        it.currPitchCorrectionForce.set(this.currPitchCorrectionForce.get(), forced = true)
        it.noInputTimeRoll.set(this.noInputTimeRoll.get(), forced = true)
        it.noInputTimePitch.set(this.noInputTimePitch.get(), forced = true)
    }

    override fun shouldSync(previous: RidingBehaviourState): Boolean {
        if (previous !is BirdState) return false
        if (previous.gliding.get() != gliding.get()) return true
        return super.shouldSync(previous)
    }
}

/**
 * Calculates the shortest difference between two angles.
 * The result will be in the range [-180, 180].
 * A positive result indicates a clockwise direction from this angle to the other,
 * a negative result indicates a counter-clockwise direction.
 */
fun Float.angleDifference(other: Float): Float {
    var diff = other - this
    while (diff <= -180F) diff += 360F
    while (diff > 180F) diff -= 360F
    return diff
}

/** Bird knobs resolved for one tick. */
data class BirdTuning(
    val tick: Int,
    val rollEngage: Float,
    val rollRelease: Float,
    val rollHalflife: Float,
    val hoverLookYawLimit: Float,
    val turnRollLimit: Float,
    val maxRoll: Float,
    val rollSettleAngle: Float,
    val rollSettleDelay: Float,
    val handRollShare: Float
)

/** Bird's camera roll smoothing, kept in the camera context between frames. */
class BirdCameraRoll {
    var engaged = false
    // World space up the camera had last frame, null until the first frame
    var cameraUp: Vector3f? = null
    // Degrees left between the camera and where it's heading, plus how fast that's closing
    val spring = FloatSpring()
}
