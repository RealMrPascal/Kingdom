/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.riding.behaviour.types.air

import com.bedrockk.molang.Expression
import com.bedrockk.molang.runtime.value.DoubleValue
import com.cobblemon.mod.common.CobblemonRideSettings
import com.cobblemon.mod.common.OrientationControllable
import com.cobblemon.mod.common.api.molang.ObjectValue
import com.cobblemon.mod.common.api.orientation.OrientationController
import com.cobblemon.mod.common.api.riding.RidingStyle
import com.cobblemon.mod.common.api.riding.behaviour.RideSteerInput
import com.cobblemon.mod.common.api.riding.behaviour.RidingBehaviour
import com.cobblemon.mod.common.api.riding.behaviour.RidingBehaviourSettings
import com.cobblemon.mod.common.api.riding.behaviour.RidingBehaviourState
import com.cobblemon.mod.common.api.riding.behaviour.Side
import com.cobblemon.mod.common.api.riding.behaviour.ridingState
import com.cobblemon.mod.common.api.riding.posing.PoseOption
import com.cobblemon.mod.common.api.riding.posing.PoseProvider
import com.cobblemon.mod.common.api.riding.sound.RideSoundSettingsList
import com.cobblemon.mod.common.api.riding.stats.RidingStat
import com.cobblemon.mod.common.api.riding.util.DistanceFieldLayer
import com.cobblemon.mod.common.api.riding.util.DistanceFieldTuning
import com.cobblemon.mod.common.api.riding.util.PrimitiveShape
import com.cobblemon.mod.common.api.riding.util.RideFrame
import com.cobblemon.mod.common.api.riding.util.collectPrimitivesFromBlocks
import com.cobblemon.mod.common.api.riding.util.estimateGradient
import com.cobblemon.mod.common.api.riding.util.sampleField
import com.cobblemon.mod.common.api.riding.util.visualizeDistanceField
import com.cobblemon.mod.common.entity.PoseType
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.util.blockPositionsAsListRounded
import com.cobblemon.mod.common.util.cobblemonResource
import com.cobblemon.mod.common.util.readNullableExpression
import com.cobblemon.mod.common.util.readRidingStats
import com.cobblemon.mod.common.util.resolveBoolean
import com.cobblemon.mod.common.util.resolveDouble
import com.cobblemon.mod.common.util.resolveFloat
import com.cobblemon.mod.common.util.writeNullableExpression
import com.cobblemon.mod.common.util.writeRidingStats
import net.minecraft.client.Minecraft
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sqrt
import net.minecraft.core.Direction
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.util.Mth
import net.minecraft.util.SmoothDouble
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec2
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.Shapes
import org.joml.Matrix3f
import org.joml.Quaternionf
import org.joml.Vector3f

class BoardBehaviour : RidingBehaviour<BoardSettings, BoardState> {
    companion object {
        val KEY = cobblemonResource("air/board")
    }

    override val key = KEY
    val globalBoard: BoardSettings
        get() = CobblemonRideSettings.board

    override fun getRidingStyle(settings: BoardSettings, state: BoardState): RidingStyle {
        return RidingStyle.LAND
    }

    val poseProvider = PoseProvider<BoardSettings, BoardState>(PoseType.HOVER)
        .with(PoseOption(PoseType.FLY) { _, state, vehicle ->
            return@PoseOption state.walking.get()
        })

    override fun isActive(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity
    ): Boolean {
        return Shapes.create(vehicle.boundingBox).blockPositionsAsListRounded().any {
            // Need to check other fluids
            if (vehicle.isInWater || vehicle.isUnderWater) {
                return@any false
            }
            // This might not actually work, depending on what the yPos actually is. yPos of the middle of the entity? the feet?
            if (it.y.toDouble() == (vehicle.position().y)) {
                val blockState = vehicle.level().getBlockState(it.below())
                return@any !blockState.isAir && blockState.fluidState.isEmpty
            }
            true
        }
    }

    override fun pose(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity
    ): PoseType {
        return this.poseProvider.select(settings, state, vehicle)
    }

    override fun speed(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity,
        driver: Player
    ): Float {
        return state.rideVelocity.get().length().toFloat()
    }

    override fun tick(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity,
        driver: Player,
        input: Vec3
    ) {
        if (vehicle.level().isClientSide) {
            handleSprinting(state, driver)
            inAirCheck(state, vehicle)
            tickStamina(settings, state, vehicle)
            state.walking.set(state.rideVelocity.get().horizontalDistance() > 0.1 || driver.zza != 0.0f)
            //surfDistCheck(state, vehicle)
        }

        //TODO: should be a config somewhere
        val debugVisualizeField = true;

        if (false && debugVisualizeField && !vehicle.level().isClientSide && vehicle.tickCount % 5 == 0) {
            visualizeDistanceField(
                referenceEntity = vehicle,
                center = vehicle.position().add(0.0, (vehicle.bbHeight * 0.5f).toDouble(), 0.0),
                layers = listOf(
                    DistanceFieldLayer(isoValue = 2.5f, color = Vector3f(1f, 0.2f, 0.2f))
                ),
                shape = PrimitiveShape.ELLIPSOID,
                horizontalRadius = 4.0,
                verticalRange = 4.0,
                sampleSpacing = 0.3,
                marchStep = 0.15,
                tuning = DistanceFieldTuning(smoothingRange = 0.25f)
            )
        }
    }

    /**
     * Check how far the vehicle is from the "surface"
     */
    fun surfDistCheck(
        state: BoardState,
        vehicle: PokemonEntity,
    ) {
        val center = vehicle.position()
        val horizontalRadius = 4.0;
        val verticalRange = 4.0;
        val level = vehicle.level()

        //if (level !is ServerLevel) return

        // Take a cubic area around the vehicle and gather SDF primitives from it.
        val searchBox = AABB(
            center.x - horizontalRadius, center.y - verticalRange, center.z - horizontalRadius,
            center.x + horizontalRadius, center.y + verticalRange, center.z + horizontalRadius
        )
        val primitives = collectPrimitivesFromBlocks(level,
            searchBox,
            PrimitiveShape.ELLIPSOID,
            includeFluids = true
        )
        val sp = center.toVector3f() // Sample Point
        val tuning = DistanceFieldTuning(smoothingRange = 0.25f)
        val sd = sampleField(primitives, sp.x, sp.y, sp.z, tuning)
        state.surfDist.set(sd)
    }

    fun inAirCheck(
        state: BoardState,
        vehicle: PokemonEntity,
    ) {
        // Check both vertical movement and if there are blocks below.
        val posBelow = vehicle.blockPosition().below()
        val blockStateBelow = vehicle.level().getBlockState(posBelow)
        val isAirOrLiquid = blockStateBelow.isAir || !blockStateBelow.fluidState.isEmpty

        val canSupportEntity = blockStateBelow.isFaceSturdy(vehicle.level(), posBelow, Direction.UP)
        val standingOnSolid = canSupportEntity && !isAirOrLiquid

        // inAir if not on the ground
        val inAir = !(vehicle.deltaMovement.y == 0.0 || standingOnSolid)
        state.inAir.set(true)
    }

    fun handleSprinting(
        state: BoardState,
        driver: Player
    ) {
        val sprintTimerTickLength = 7 // Emulate vanillas tick timer length
        var hasDoubleTapped = false

        // If you are not sprinting and you just pressed down and theres no
        if (!state.forwardHeldLastTick.get() && Minecraft.getInstance().options.keyUp.isDown() && !state.sprinting.get() && state.sprintTickTimer.get() == 0) {
            state.sprintTickTimer.set(sprintTimerTickLength)
        } else if (!state.forwardHeldLastTick.get() && Minecraft.getInstance().options.keyUp.isDown() && state.sprintTickTimer.get() != 0) { // If has double tapped
            hasDoubleTapped = true
        }else if(!state.sprinting.get() && state.sprintTickTimer.get() > 0) {
            state.sprintTickTimer.set(state.sprintTickTimer.get() - 1)
        } else {
            state.sprintTickTimer.set(0)
        }

        val tryingToSprint = (Minecraft.getInstance().options.keySprint.isDown() && Minecraft.getInstance().options.keyUp.isDown()) || hasDoubleTapped

        if (state.stamina.get() <= 0.0f || !Minecraft.getInstance().options.keyUp.isDown()) {
            // If stamina runs out or the player is not holding forward then stop sprinting
            state.sprinting.set(false)
            if (state.stamina.get() <= 0.0f) {
                state.sprintToggleable.set(false)
            }
        } else if (!state.sprinting.get() && !state.sprintToggleable.get() && state.stamina.get() > 0.33f) {
            // If you are not sprinting and sprint is not toggleable and you're not trying to sprint and stamina is above 0.3 then enable the toggle
            state.sprintToggleable.set(true)
        } else if (tryingToSprint && state.sprintToggleable.get()) {
            // If you are trying to sprint and the toggle allows it then start sprinting and disable toggle
            state.sprinting.set(true)
        }

        // Take not of whether forward was held last tick
        state.forwardHeldLastTick.set(Minecraft.getInstance().options.keyUp.isDown())
    }

    fun tickStamina(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity,
    ) {
        val stam = state.stamina.get()

        if (vehicle.runtime.resolveBoolean(settings.infiniteStamina ?: globalBoard.infiniteStamina!!)) {
            return
        }


        val stamDrainRate = (1.0f / vehicle.runtime.resolveDouble(settings.staminaExpr ?: globalBoard.staminaExpr!!)).toFloat() / 20.0f

        val newStam = if (state.sprinting.get()) {
            max(0.0f,stam - stamDrainRate)
        } else {
            min(1.0f,stam + stamDrainRate * 4)
        }

        state.stamina.set(newStam.coerceIn(0F, 1F))
    }

    override fun updatePassengerRotation(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity,
        driver: LivingEntity
    ) { return }

    override fun clampPassengerRotation(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity,
        driver: LivingEntity
    ) { }


    override fun rotation(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity,
        driver: LivingEntity
    ): Vec2 {
        val turnAmount =  calcRotAmount(settings, state, vehicle, driver)
        return Vec2(vehicle.xRot, vehicle.yRot + turnAmount )

    }

    /*
   *  Calculates the rotation amount given the difference between
   *  the current player y rot and entity y rot. This gives the
   *  affect of influencing a rides rotation through the mouse
   *  without it being instant.
   */
    fun calcRotAmount(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity,
        driver: LivingEntity
    ): Float {
        val topSpeed = vehicle.runtime.resolveDouble(settings.speedExpr ?: globalBoard.speedExpr!!)
        val handling = vehicle.runtime.resolveDouble(settings.handlingExpr ?: globalBoard.handlingExpr!!)
        val walkHandlingBoost = 5
        val maxYawDiff = vehicle.runtime.resolveFloat(settings.lookYawLimit ?: globalBoard.lookYawLimit!!)

        // Normalize the current rotation diff
        val rotDiff = Mth.wrapDegrees(driver.yRot - vehicle.yRot).coerceIn(-maxYawDiff,maxYawDiff)
        val rotDiffNorm = rotDiff / maxYawDiff//(rotDiff / maxYawDiff).coerceIn(-0.2f, 0.2f)

        // Take the square root so that the ride levels out quicker when at lower differences between entity
        // y and driver y
        // This influences the speed of the turn based on how far in one direction you're looking
        val minRotMod = 0.4f // Min speed that the rotation modulation converges towards
        val rotDiffMod = ((sqrt(abs(rotDiffNorm)) * (1.0f - minRotMod)) + minRotMod) * rotDiffNorm.sign

        // Turn rate should be quick when walking and slower when sprinting.
        // Smoothly move between these based on speed
        val walkSpeed = getWalkSpeed(vehicle)
        val w = max(walkSpeed, vehicle.deltaMovement.horizontalDistance())
        val invRelSpeed = (RidingBehaviour.scaleToRange(w, walkSpeed, topSpeed ) - 1.0f) * -1.0f
        val turnRate = ((handling.toFloat() / 20.0f) * max(walkHandlingBoost * sqrt(abs(invRelSpeed)), 1.0)).toFloat()

        // Ensure you only ever rotate as much difference as there is between the angles.
        val turnSpeed = turnRate * rotDiffMod
        val rotAmount = turnSpeed.coerceIn(-abs(rotDiff), abs(rotDiff))

        return rotAmount
    }

    private fun spawnGradientDebugParticles(vehicle: PokemonEntity, normal: Vec3) {
        val level = vehicle.level()
        val headPos = vehicle.position().add(0.0, vehicle.bbHeight.toDouble(), 0.0)

        val steps = 20
        val length = 2.0
        for (i in 0..steps) {
            val t = i.toDouble() / steps
            val point = headPos.add(normal.scale(length * t))
            level.addParticle(ParticleTypes.END_ROD, point.x, point.y, point.z, 0.0, 0.0, 0.0)
        }
    }


    // This ride works along its yaw so its velocity gets turned into world space here
    override fun velocity(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity,
        driver: Player,
        input: Vec3
    ): Vec3 {
        return RideFrame.yawToWorld(localVelocity(settings, state, vehicle, driver, input), vehicle.yRot)
    }

    private fun localVelocity(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity,
        driver: Player,
        input: Vec3
    ): Vec3 {
            state.rideVelocity.set(calculateRideSpaceVel(settings, state, vehicle, driver))
            return state.rideVelocity.get()
    }

    private fun calculateRideSpaceVel(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity,
        driver: Player
    ): Vec3 {
        val canSprint = vehicle.runtime.resolveBoolean(settings.canSprint ?: globalBoard.canSprint!!)
        val canJump = vehicle.runtime.resolveBoolean(settings.canJump ?: globalBoard.canJump!!)
        val jumpForce = vehicle.runtime.resolveDouble(settings.jumpExpr ?: globalBoard.jumpExpr!!) * 0.75
        val rideTopSpeed = vehicle.runtime.resolveDouble(settings.speedExpr ?: globalBoard.speedExpr!!)
        val walkSpeed = getWalkSpeed(vehicle)
        val topSpeed = if(canSprint && state.sprinting.get()) rideTopSpeed else walkSpeed
        val accelTime = if(state.sprinting.get()) (vehicle.runtime.resolveDouble(settings.accelerationExpr ?: globalBoard.accelerationExpr!!) * 20.0) else 0.5 * 20.0
        val accel = topSpeed / accelTime
        var activeInput = false

        /******************************************************
         * Gather the previous velocity and check for horizontal
         * collisions
         *****************************************************/
        var newVelocity = state.rideVelocity.get() //.normalize().scale(vehicle.deltaMovement.horizontalDistance())

        /******************************************************
         * Gather the previous velocity and check for horizontal
         * collisions
         *****************************************************/
        if (vehicle.horizontalCollision) {
            var horizontalVec = Vec3(newVelocity.x, 0.0, newVelocity.z)
            horizontalVec = horizontalVec.normalize().scale(min(horizontalVec.length(), 0.3))
            newVelocity = Vec3(horizontalVec.x, newVelocity.y, horizontalVec.z)
        }

        /******************************************************
         * Speed up and slow down based on input
         *****************************************************/
        if (driver.zza != 0.0f) {

            // If on a tight turn then do not speed up past half of top speed in order to turn quicker
            // Also determine how fast to be slowing down based on how far turned you are
            val lookYawLimit = vehicle.runtime.resolveFloat(settings.lookYawLimit ?: globalBoard.lookYawLimit!!)
            val percOfMaxTurnSpeed = abs(Mth.wrapDegrees(driver.yRot - vehicle.yRot) / lookYawLimit) * 100.0f
            val turnPercThresh = 0.0f
            val s = min(((percOfMaxTurnSpeed - turnPercThresh) / (100.0f - turnPercThresh)).pow(1),1.0f)
            val effectiveTopSpeed = if (percOfMaxTurnSpeed > turnPercThresh) topSpeed / max(2.0f*s,1.0f) else topSpeed
            val turningSlowDown = s * 0.1

            //make sure it can't exceed top speed
            val forwardInput = when {
                driver.zza > 0 && newVelocity.z > effectiveTopSpeed -> 0.0
                driver.zza < 0 && newVelocity.z < (-effectiveTopSpeed / 3.0) -> 0.0
                else -> driver.zza.sign
            }

            // Add extra friction if trying to slow down to turn faster
            if (newVelocity.z > effectiveTopSpeed) {
                newVelocity = newVelocity.subtract(0.0, 0.0, min(turningSlowDown * newVelocity.z.sign, newVelocity.z))
            }

            newVelocity = Vec3(
                newVelocity.x,
                newVelocity.y,
                (newVelocity.z + (accel * forwardInput.toDouble())))

            activeInput = true
        }

        /******************************************************
         * Gravity logic
         *****************************************************/
//         if(state.surfDist.get() > 1.6f) {
//            val gravity = (9.8 / ( 20.0)) * 0.2 * 0.6
//            val terminalVel = 2.0
//            newVelocity = Vec3(newVelocity.x, max(newVelocity.y - gravity, -terminalVel), newVelocity.z)
//        } else if(state.surfDist.get() > 1.4f && state.surfDist.get() <= 1.6f) {
//             newVelocity = Vec3(newVelocity.x, 0.0, newVelocity.z)
//        } else if(state.surfDist.get() <= 1.4f) {
//             val gravity = -(9.8 / ( 20.0)) * 0.2 * 0.6
//             val terminalVel = -2.0
//             newVelocity = Vec3(newVelocity.x, min(newVelocity.y - gravity, -terminalVel), newVelocity.z)
//        }

        /******************************************************
         * Hover logic - non-predictive: correct against current position
         *****************************************************/
        val correctionGain = 0.5
        val maxCorrectionSpeed = 0.3
        val center = vehicle.position()
        val horizontalRadius = 4.0;
        val verticalRange = 4.0;
        val level = vehicle.level()

        // Take a cubic area around the vehicle and gather SDF primitives from it.
        val searchBox = AABB(
            center.x - horizontalRadius, center.y - verticalRange, center.z - horizontalRadius,
            center.x + horizontalRadius, center.y + vehicle.bbHeight, center.z + horizontalRadius
        )
        val primitives = collectPrimitivesFromBlocks(level,
            searchBox,
            PrimitiveShape.ELLIPSOID,
            includeFluids = true
        )
        val tuning = DistanceFieldTuning(smoothingRange = 0.25f)

        val currentPos = vehicle.position()
        val currentDist = sampleField(primitives, currentPos.x.toFloat(), currentPos.y.toFloat(), currentPos.z.toFloat(), tuning)
        val normal = estimateGradient(primitives, currentPos, tuning)
        state.surfaceNormal.set(normal)
        //spawnGradientDebugParticles(vehicle, normal) // LETS SEE IT!

        // Only correct when under the hover surface.
        // Otherwise allow gravity to do its thing
//        if (currentDist < targetHoverDist) {
//            val error = currentDist - targetHoverDist
//            val normalSpeed = newVelocity.dot(normal)
//            val tangentialVelocity = newVelocity.subtract(normal.scale(normalSpeed))
//
//            val correctionSpeed = (-error * correctionGain).coerceIn(-maxCorrectionSpeed, maxCorrectionSpeed)
//            newVelocity = tangentialVelocity.add(normal.scale(correctionSpeed))
//        } else {
//            val hoverCoolnessLowGravFactor = 0.5
//            val gravity = (9.8 / ( 20.0)) * 0.2 * 0.6 * hoverCoolnessLowGravFactor
//            val terminalVel = 2.0 * hoverCoolnessLowGravFactor
//            newVelocity = Vec3(newVelocity.x, max(newVelocity.y - gravity, -terminalVel), newVelocity.z)
//        }

        /******************************************************
         * Hover logic
         *****************************************************/
        val hoverActivationDist = 3.0f
        val targetHoverDist = 1.0f
        val hoverCoolnessLowGravFactor = 0.70
        val gravity = (9.8 / 20.0) * 0.2 * 0.6 * hoverCoolnessLowGravFactor
        val terminalVel = 2.0 * hoverCoolnessLowGravFactor
//        val repelStrength = 0.05 // tested and was alright
//        val hoverDamping = 0.15
        val repelStrength = 0.1
        val hoverDamping = 0.2

        val surfDist = currentDist

        if (surfDist > hoverActivationDist) {
            // Free fall - no surface influence yet, same as before.
            newVelocity = Vec3(newVelocity.x, max(newVelocity.y - gravity, -terminalVel), newVelocity.z)
        } else {
            // Getting close - push back toward targetHoverDist, harder the nearer we are.
            val closeness = ((hoverActivationDist - surfDist) / (hoverActivationDist - targetHoverDist)).coerceIn(0f, 1.5f)
            val repelForce = closeness * repelStrength
            val dampingForce = -newVelocity.y * hoverDamping // resists overshoot/bounce

            newVelocity = Vec3(newVelocity.x, newVelocity.y + repelForce + dampingForce - gravity * 0.3, newVelocity.z)
        }



        /******************************************************
         * Ground Friction
//         *****************************************************/
//        if( (newVelocity.horizontalDistance() > 0 && vehicle.onGround() && !activeInput) || newVelocity.horizontalDistance() > topSpeed) {
//            newVelocity = newVelocity.subtract(0.0, 0.0, min(0.03 * newVelocity.z.sign, newVelocity.z))
//        }

        /******************************************************
         * Jump Logic
         *****************************************************/
        if (state.jumpTicks.get() > 0 || (state.jumpTicks.get() >= 0 && driver.jumping && vehicle.onGround() && canJump && driver.deltaMovement.y <= 0.1)) {
            // Spread out jumpforce so that variable height jumps are possible
            val jumpInputTicks = 6
            if (driver.jumping && (state.jumpTicks.get() >= 0 && state.jumpTicks.get() < jumpInputTicks)) {
                val appliedJumpForce = ((jumpForce*1.5) / jumpInputTicks) //* (1 - state.jumpTicks.get() / jumpInputTicks)
                newVelocity = Vec3(newVelocity.x, newVelocity.y + appliedJumpForce, newVelocity.z)
                state.jumpTicks.set(state.jumpTicks.get() + 1)
            } else {
                // Set delay before next jump is possible after hitting ground
                val tickJumpDelay = 3
                state.jumpTicks.set(-tickJumpDelay)
            }
        } else if (vehicle.onGround() && state.jumpTicks.get() < 0) {
            // Tick off the delay once reaching the ground
            state.jumpTicks.set(state.jumpTicks.get() + 1)
        }

        // Zero out lateral velocity possibly picked up from a controller transition
        newVelocity = Vec3(0.0, newVelocity.y, newVelocity.z)


        return newVelocity
    }

    private fun getWalkSpeed( vehicle: PokemonEntity ): Double {
        val walkspeed = vehicle.runtime.resolveDouble(vehicle.behaviour.moving.walk.walkSpeed)
        val movementSpeed = vehicle.attributes.getValue(Attributes.MOVEMENT_SPEED)
        val speedModifier = 1.2 * 0.35
        return walkspeed * movementSpeed * speedModifier

    }

    private fun rotateOverTime(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity,
        driver: Player,
        deltaTime: Double
    ) {
        if (vehicle !is OrientationControllable) return
        val controller = (vehicle as OrientationControllable).orientationController

        // turning
        val turnMaxRate = 5.5
        val turnAccel = 1.0
        val turnFriction = 0.75

        val targetYawRate = -driver.xxa.toDouble() * turnMaxRate
        val currentYawRate = state.yawAngularVelocity.get()
        val newYawRate = if (abs(targetYawRate) > 0.001) {
            moveToward(currentYawRate, targetYawRate, turnAccel * deltaTime * 20.0)
        } else {
            moveToward(currentYawRate, 0.0, turnFriction * deltaTime * 20.0)
        }
        state.yawAngularVelocity.set(newYawRate)
        controller.applyGlobalYaw((newYawRate * deltaTime * 20.0).toFloat())

        // up-vector alignment framerate-independent
        val upAlignmentRatePerTick = 0.1 // fraction of the remaining gap closed per tick
        val frameBlend = 1.0 - (1.0 - upAlignmentRatePerTick).pow(deltaTime * 20.0)
        alignUpToSurfaceNormal(controller, state.surfaceNormal.get(), frameBlend.toFloat())

        // lean into turns (cosmetic local roll)
        val maxLeanDeg = 35.0
        val leanPerYawRate = 4.0 * 3.0
        val leanRatePerTick = 0.25 * 1.5

        val desiredLean = (newYawRate * leanPerYawRate).coerceIn(-maxLeanDeg, maxLeanDeg)
        val leanFrameBlend = 1.0 - (1.0 - leanRatePerTick).pow(deltaTime * 20.0)
        val leanError = controller.roll.angleDifference(desiredLean.toFloat())
        controller.rotateRoll((leanError * leanFrameBlend).toFloat())

    }

    private fun moveToward(current: Double, target: Double, maxDelta: Double): Double {
        val diff = target - current
        return if (abs(diff) <= maxDelta) target else current + maxDelta * diff.sign
    }

    private fun alignUpToSurfaceNormal(controller: OrientationController, targetUp: Vec3, alignmentBlend: Float) {
        if (targetUp.lengthSqr() < 1e-6) return
        val targetUpVec = Vector3f(targetUp.x.toFloat(), targetUp.y.toFloat(), targetUp.z.toFloat()).normalize()

        controller.updateOrientation { current ->
            val currentUp = current.transform(Vector3f(OrientationController.UP), Vector3f())
            if (currentUp.lengthSquared() < 1e-6f) return@updateOrientation current

            // Full rotation that would exactly align currentUp to targetUp...
            val fullCorrection = Quaternionf().rotationTo(currentUp, targetUpVec)
            // ...but only take a partial step toward it, so alignment is smooth, not instant.
            val steppedCorrection = Quaternionf().slerp(fullCorrection, alignmentBlend)

            // Pre-multiply (world-space correction), same pattern applyGlobalYaw uses.
            Matrix3f().set(steppedCorrection).mul(current, Matrix3f())
        }
    }

    override fun steer(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity,
        driver: Player,
        input: RideSteerInput
    ) {
        input.rotate(mouseRotation(settings, state, vehicle, driver, input.mousePitch, input.mouseYaw, input.mouseYSmoother, input.mouseXSmoother, input.sensitivity, input.deltaTime))
        rotateOverTime(settings, state, vehicle, driver, input.deltaTime)
    }

    private fun mouseRotation(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity,
        driver: Player,
        mouseY: Double,
        mouseX: Double,
        mouseYSmoother: SmoothDouble,
        mouseXSmoother: SmoothDouble,
        sensitivity: Double,
        deltaTime: Double
    ): Vec3 {
        //Smooth out mouse input.
        val smoothingSpeed = 4
        val xInput = mouseXSmoother.getNewDeltaValue(mouseX * 0.1, deltaTime * smoothingSpeed);
        val yInput = mouseYSmoother.getNewDeltaValue(mouseY * 0.1, deltaTime * smoothingSpeed);

        //yaw, pitch, roll
        return Vec3(0.0, yInput, xInput)
    }

    override fun canJump(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity,
        driver: Player
    ): Boolean {
        return false
    }

    override fun setRideBar(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity,
        driver: Player
    ): Float {
        return (state.stamina.get() / 1.0f)
    }

    override fun jumpForce(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity,
        driver: Player,
        jumpStrength: Int
    ): Vec3 {
        return Vec3.ZERO
    }

    override fun gravity(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity,
        regularGravity: Double
    ): Double {
        return 0.0
    }

    override fun rideFovMultiplier(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity,
        driver: Player
    ): Float {
        return if (state.sprinting.get()) 1.15f else 1.0f
    }

    override fun inertia(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity
    ): Double {
            return 1.0
    }

    override fun shouldRoll(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity
    ): Boolean {
        return true
    }

    override fun turnOffOnGround(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity
    ): Boolean {
        return false
    }

    override fun dismountOnShift(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity
    ): Boolean {
        return false
    }

    override fun shouldRotatePokemonHead(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity
    ): Boolean {
        return false
    }

    override fun shouldRotateRiderHead(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity
    ): Boolean {
        return true
    }

    override fun maxUpStep(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity
    ): Float? {
        return if (state.inAir.get()) 0.0f else 1.2f
    }

    override fun getRideSounds(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity
    ): RideSoundSettingsList {
        return settings.rideSounds
    }

    override fun createDefaultState(settings: BoardSettings) = BoardState()

    override fun asMoLangValue(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity
    ): ObjectValue<RidingBehaviour<BoardSettings, BoardState>> {
        val canJump = vehicle.runtime.resolveBoolean(settings.canJump ?: globalBoard.canJump!!)
        val value = super.asMoLangValue(settings, state, vehicle)
        value.functions.put("sprinting") { DoubleValue(state.sprinting.get()) }
        value.functions.put("walking") { DoubleValue(state.walking.get()) }
        value.functions.put("in_air") { DoubleValue(state.inAir.get() || (state.rideVelocity.get().y >= 0.0 && (vehicle.controllingPassenger as? Player)?.jumping == true && canJump) || (state.rideVelocity.get().y > 0.0)) }
        return value
    }
}

class BoardSettings : RidingBehaviourSettings {
    override val key = BoardBehaviour.KEY
    override val stats = mutableMapOf<RidingStat, IntRange>()

    var infiniteStamina: Expression? = null
        private set
    var canJump: Expression? = null
        private set

    var canSprint: Expression? = null
        private set

    var lookYawLimit: Expression? = null
        private set

    var speedExpr: Expression? = null
        private set

    // Max accel is a whole 1.0 in 1 second. The conversion in the function below is to convert seconds to ticks
    var accelerationExpr: Expression? = null
        private set

    // Between 30 seconds and 10 seconds at the lowest when at full speed.
    var staminaExpr: Expression? = null
        private set

    //Between a one block jump and a six block jump
    var jumpExpr: Expression? = null
        private set

    var handlingExpr: Expression? = null
        private set

    var rideSounds: RideSoundSettingsList = RideSoundSettingsList()

    override fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeRidingStats(stats)
        rideSounds.encode(buffer)
        buffer.writeNullableExpression(infiniteStamina)
        buffer.writeNullableExpression(canJump)
        buffer.writeNullableExpression(canSprint)
        buffer.writeNullableExpression(lookYawLimit)
        buffer.writeNullableExpression(speedExpr)
        buffer.writeNullableExpression(accelerationExpr)
        buffer.writeNullableExpression(staminaExpr)
        buffer.writeNullableExpression(jumpExpr)
        buffer.writeNullableExpression(handlingExpr)
        buffer.writeNullableExpression(canJump)
        buffer.writeNullableExpression(canSprint)
    }

    override fun decode(buffer: RegistryFriendlyByteBuf) {
        stats.putAll(buffer.readRidingStats())


        rideSounds = RideSoundSettingsList.decode(buffer)
        infiniteStamina = buffer.readNullableExpression()
        canJump = buffer.readNullableExpression()
        canSprint = buffer.readNullableExpression()
        lookYawLimit = buffer.readNullableExpression()
        speedExpr = buffer.readNullableExpression()
        accelerationExpr = buffer.readNullableExpression()
        staminaExpr = buffer.readNullableExpression()
        jumpExpr = buffer.readNullableExpression()
        handlingExpr = buffer.readNullableExpression()
        canJump = buffer.readNullableExpression()
        canSprint = buffer.readNullableExpression()
    }
}

class BoardState : RidingBehaviourState() {
    var sprinting = ridingState(false, Side.CLIENT)
    var walking = ridingState(false, Side.BOTH)
    var sprintToggleable = ridingState(false, Side.CLIENT)
    var inAir = ridingState(false, Side.CLIENT)
    var jumpTicks = ridingState(0, Side.CLIENT)
    var sprintTickTimer = ridingState(0, Side.CLIENT)
    var forwardHeldLastTick = ridingState(false, Side.CLIENT)
    var surfDist = ridingState(Float.POSITIVE_INFINITY, Side.BOTH)
    var surfaceNormal = ridingState(Vec3(0.0, 1.0, 0.0), Side.CLIENT)
    var yawAngularVelocity = ridingState(0.0, Side.CLIENT)

    override fun encode(buffer: FriendlyByteBuf) {
        super.encode(buffer)
        buffer.writeBoolean(sprinting.get())
        buffer.writeBoolean(walking.get())
        buffer.writeBoolean(sprintToggleable.get())
        buffer.writeBoolean(inAir.get())
        buffer.writeInt(jumpTicks.get())
        buffer.writeInt(sprintTickTimer.get())
        buffer.writeBoolean(forwardHeldLastTick.get())
        buffer.writeFloat(surfDist.get())
        buffer.writeVec3(surfaceNormal.get())
        buffer.writeDouble(yawAngularVelocity.get())
    }

    override fun decode(buffer: FriendlyByteBuf) {
        super.decode(buffer)
        sprinting.set(buffer.readBoolean(), forced = true)
        walking.set(buffer.readBoolean(), forced = true)
        sprintToggleable.set(buffer.readBoolean(), forced = true)
        inAir.set(buffer.readBoolean(), forced = true)
        jumpTicks.set(buffer.readInt(), forced = true)
        sprintTickTimer.set(buffer.readInt(), forced = true)
        forwardHeldLastTick.set(buffer.readBoolean(), forced = true)
        surfDist.set(buffer.readFloat(), forced = true)
        surfaceNormal.set(buffer.readVec3(), forced = true)
        yawAngularVelocity.set(buffer.readDouble(), forced = true)
    }

    override fun reset() {
        super.reset()
        sprinting.set(false, forced = true)
        walking.set(false, forced = true)
        sprintToggleable.set(false, forced = true)
        inAir.set(false, forced = true)
        jumpTicks.set(0, forced = true)
        sprintTickTimer.set(0, forced = true)
        forwardHeldLastTick.set(false, forced = true)
        surfDist.set(Float.POSITIVE_INFINITY, forced = true)
        surfaceNormal.set(Vec3(0.0, 1.0, 0.0), forced = true)
        yawAngularVelocity.set(0.0, forced = true)
    }

    override fun copy() = BoardState().also {
        it.rideVelocity.set(this.rideVelocity.get(), forced = true)
        it.stamina.set(this.stamina.get(), forced = true)
        it.sprinting.set(this.sprinting.get(), forced = true)
        it.walking.set(this.sprinting.get(), forced = true)
        it.sprintToggleable.set(this.sprintToggleable.get(), forced = true)
        it.inAir.set(this.inAir.get(), forced = true)
        it.jumpTicks.set(this.jumpTicks.get(), forced = true)
        it.sprintTickTimer.set(this.sprintTickTimer.get(), forced = true)
        it.forwardHeldLastTick.set(this.forwardHeldLastTick.get(), forced = true)
        it.surfDist.set(this.surfDist.get(), forced = true)
        it.surfaceNormal.set(this.surfaceNormal.get(), forced = true)
        it.yawAngularVelocity.set(this.yawAngularVelocity.get(), forced = true)
    }

    override fun shouldSync(previous: RidingBehaviourState): Boolean {
        if (previous !is BoardState) return false
        if (previous.sprinting.get() != sprinting.get()) return true
        if (previous.walking.get() != walking.get()) return true
        if (previous.sprintToggleable.get() != sprintToggleable.get()) return true
        if (previous.inAir.get() != inAir.get()) return true
        if (previous.surfDist.get() != surfDist.get()) return true
        return super.shouldSync(previous)
    }
}
