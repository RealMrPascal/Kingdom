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
import com.cobblemon.mod.common.api.riding.camera.RideCameraContext
import com.cobblemon.mod.common.api.riding.camera.RideLookInput
import com.cobblemon.mod.common.api.riding.camera.RideLookSettings
import com.cobblemon.mod.common.api.riding.camera.RideLookTake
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
import com.cobblemon.mod.common.util.math.QuatSpring
import com.cobblemon.mod.common.util.math.simpleSpringDamperQuat
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sqrt
import kotlin.math.tan
import net.minecraft.client.Minecraft
import net.minecraft.core.Direction
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.util.Mth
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
        // Ticks for a turn to build to full rate and to settle once A or D is let go
        private const val TURN_RAMP_TICKS = 5.5
        private const val TURN_RELEASE_TICKS = 7.3
        // Share of the speed above top speed lost each tick, like just after letting go of sprint
        private const val OVERSPEED_DRAG = 0.05
        // Stamina has to refill past this after running dry before sprinting works again
        private const val SPRINT_RESUME_STAMINA = 0.33f
        // Braking against the way the board is moving is this many times stronger than speeding up
        private const val BRAKE_STRENGTH = 2.0
        // Share of speed lost each tick with no forward or back held. Raise for a shorter glide
        private const val COAST_DRAG = 0.01
        // Fastest backwards as a share of top speed
        private const val REVERSE_SHARE = 1.0 / 3.0
        private const val NANOS_PER_SECOND = 1.0E9
        // Blocks above the hover height where the hover takes hold of a falling board
        private const val HOVER_RANGE = 2.0f
        // Share of the height gap the hover pushes back each tick. Raise for a stiffer, bouncier hover
        private const val HOVER_STIFFNESS = 0.15
        // Share of vertical speed the hover soaks up each tick so it settles instead of bouncing forever
        private const val HOVER_DAMPING = 0.36
        // Within this many blocks above hover height the board counts as on the ground for jumping
        private const val GROUND_MARGIN = 1.0f
        // Share of hover height the board sinks to while a jump is held
        private const val CROUCH_HOVER_SHARE = 0.5f
        // Share of the full jump height a quick tap gives
        private const val MIN_JUMP_SHARE = 0.3
        // Ticks ahead the board looks at the ground so it can rise before reaching a slope
        private const val LOOKAHEAD_TICKS = 6.0
        // Furthest ahead in blocks the board looks
        private const val MAX_LOOKAHEAD_DISTANCE = 6.0
        // Degrees past maxTilt a slope can be and still get climbed instead of hit like a wall
        private const val CLIMB_TILT_MARGIN = 10f
        // Share of the remaining gap to the ground's up the board closes each tick. Raise for snappier tilting
        private const val UP_ALIGN_RATE_PER_TICK = 0.25
        // Keeps speed shares from dividing by zero
        private const val MIN_TOP_SPEED = 0.01
        // Forward this close to straight along the camera up can't give the camera a heading
        private const val MIN_FLAT_FORWARD_LENGTH_SQ = 1.0E-4f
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
            inAirCheck(state, vehicle)
            if (driver.isLocalPlayer) {
                updateSprint(settings, state, vehicle, driver)
            }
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

    // Sprint needs forward held, the sprint key and stamina. Once stamina runs dry it has to refill a bit first
    private fun updateSprint(settings: BoardSettings, state: BoardState, vehicle: PokemonEntity, driver: Player) {
        val canSprint = vehicle.runtime.resolveBoolean(settings.canSprint ?: globalBoard.canSprint!!)
        val wantsSprint = canSprint && driver.zza > 0f && Minecraft.getInstance().options.keySprint.isDown
        val stamina = state.stamina.get()
        if (stamina <= 0f) {
            state.sprintToggleable.set(false)
        } else if (!state.sprintToggleable.get() && stamina > SPRINT_RESUME_STAMINA) {
            state.sprintToggleable.set(true)
        }
        state.sprinting.set(wantsSprint && state.sprintToggleable.get() && stamina > 0f)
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


    // Every board number is per tick so velocity only runs once a tick
    override fun velocityRunsTwicePerTick(settings: BoardSettings, state: BoardState, vehicle: PokemonEntity) = false

    // Board velocity lives in world space so turning only changes where the push goes
    override fun velocity(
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
        val canJump = vehicle.runtime.resolveBoolean(settings.canJump ?: globalBoard.canJump!!)
        val jumpHeight = vehicle.runtime.resolveDouble(settings.jumpExpr ?: globalBoard.jumpExpr!!)
        val hoverHeight = vehicle.runtime.resolveFloat(settings.hoverHeight ?: globalBoard.hoverHeight!!)
        val cruiseSpeed = vehicle.runtime.resolveDouble(settings.speedExpr ?: globalBoard.speedExpr!!)
        val sprintSpeedFactor = vehicle.runtime.resolveDouble(settings.sprintSpeedFactor ?: globalBoard.sprintSpeedFactor!!)
        val topSpeed = if (state.sprinting.get()) cruiseSpeed * sprintSpeedFactor else cruiseSpeed
        // Scales with top speed so sprint gets there in the same time
        val accel = topSpeed / (vehicle.runtime.resolveDouble(settings.accelerationExpr ?: globalBoard.accelerationExpr!!) * 20.0)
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
        // Split the speed into along the board's heading and across it
        val heading = RideFrame.yawToWorld(Vec3(0.0, 0.0, 1.0), vehicle.yRot)
        var forwardSpeed = newVelocity.x * heading.x + newVelocity.z * heading.z
        val sideX = newVelocity.x - heading.x * forwardSpeed
        val sideZ = newVelocity.z - heading.z * forwardSpeed

        if (driver.zza != 0.0f) {
            val forwardInput = when {
                driver.zza > 0 && forwardSpeed > topSpeed -> 0.0
                driver.zza < 0 && forwardSpeed < -topSpeed * REVERSE_SHARE -> 0.0
                else -> driver.zza.sign.toDouble()
            }
            val braking = forwardInput * forwardSpeed < 0.0
            forwardSpeed += accel * forwardInput * if (braking) BRAKE_STRENGTH else 1.0
            activeInput = true
        } else {
            // Hovering has little to slow it so the board glides a while
            forwardSpeed *= 1.0 - COAST_DRAG
        }
        if (forwardSpeed > topSpeed) {
            forwardSpeed -= (forwardSpeed - topSpeed) * OVERSPEED_DRAG
        }

        // Speed across the board bleeds off much faster than along it so a turn carves the momentum round to the new heading
        val sideKeep = 1.0 - vehicle.runtime.resolveDouble(settings.sideGrip ?: globalBoard.sideGrip!!).coerceIn(0.0, 1.0)
        newVelocity = Vec3(
            heading.x * forwardSpeed + sideX * sideKeep,
            newVelocity.y,
            heading.z * forwardSpeed + sideZ * sideKeep
        )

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

        // Where the board will be in a few ticks so slopes get seen before they're hit
        val horizontalSpeed = newVelocity.horizontalDistance()
        val lookaheadDistance = min(horizontalSpeed * LOOKAHEAD_TICKS, MAX_LOOKAHEAD_DISTANCE)
        val aheadPos = if (horizontalSpeed > 0.0) {
            center.add(Vec3(newVelocity.x, 0.0, newVelocity.z).scale(lookaheadDistance / horizontalSpeed))
        } else {
            center
        }

        // Take a cubic area around the vehicle and where it's heading and gather SDF primitives from it.
        val searchBox = AABB(
            min(center.x, aheadPos.x) - horizontalRadius, center.y - verticalRange, min(center.z, aheadPos.z) - horizontalRadius,
            max(center.x, aheadPos.x) + horizontalRadius, center.y + vehicle.bbHeight + verticalRange, max(center.z, aheadPos.z) + horizontalRadius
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
        val aheadDist = sampleField(primitives, aheadPos.x.toFloat(), aheadPos.y.toFloat(), aheadPos.z.toFloat(), tuning)
        val aheadNormal = estimateGradient(primitives, aheadPos, tuning)
        state.aheadNormal.set(aheadNormal)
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
        val hoverActivationDist = hoverHeight + HOVER_RANGE
        val hoverCoolnessLowGravFactor = 0.70
        val gravity = (9.8 / 20.0) * 0.2 * 0.6 * hoverCoolnessLowGravFactor * 2.0
        val terminalVel = 2.0 * hoverCoolnessLowGravFactor

        val surfDist = currentDist
        val grounded = !state.launched.get() && surfDist <= hoverHeight + GROUND_MARGIN

        // Holding jump crouches the board lower and charges, letting go launches it
        val charging = canJump && grounded && driver.jumping
        if (charging) {
            val chargeSeconds = vehicle.runtime.resolveDouble(settings.jumpChargeSeconds ?: globalBoard.jumpChargeSeconds!!)
            state.jumpCharge.set((state.jumpCharge.get() + 1.0 / (chargeSeconds * 20.0)).coerceAtMost(1.0))
        } else if (grounded && state.jumpCharge.get() > 0.0) {
            // Launch speed that reaches the charged height against gravity, v = sqrt(2gh)
            val height = jumpHeight * (MIN_JUMP_SHARE + (1.0 - MIN_JUMP_SHARE) * state.jumpCharge.get())
            newVelocity = Vec3(newVelocity.x, sqrt(2.0 * gravity * height), newVelocity.z)
            state.launched.set(true)
            state.jumpCharge.set(0.0)
        } else {
            state.jumpCharge.set(0.0)
        }
        val targetHoverDist = if (charging) hoverHeight * CROUCH_HOVER_SHARE else hoverHeight

        // Hover lets go on the way up from a jump and catches the board again once it's falling
        if (state.launched.get() && newVelocity.y <= 0.0) {
            state.launched.set(false)
        }

        if (state.launched.get() || surfDist > hoverActivationDist) {
            newVelocity = Vec3(newVelocity.x, max(newVelocity.y - gravity, -terminalVel), newVelocity.z)
        } else {
            // Spring toward hover height. It holds the board up by itself so gravity is left out here
            val push = (targetHoverDist - surfDist) * HOVER_STIFFNESS
            newVelocity = Vec3(newVelocity.x, newVelocity.y + push - newVelocity.y * HOVER_DAMPING, newVelocity.z)
        }

        /******************************************************
         * Climbing
         *****************************************************/
        // Ground rising ahead gets climbed in time instead of hit. Rise whatever's needed to be at hover
        // height by the time the board gets there. Slopes too steep to ride stay walls
        if (!state.launched.get() && horizontalSpeed > 0.0 && aheadDist < targetHoverDist && surfDist <= hoverActivationDist) {
            val maxTilt = frameTuning(settings, state, vehicle).maxTilt
            val aheadUp = if (aheadNormal.lengthSqr() > 0.0) aheadNormal.normalize() else Vec3(0.0, 1.0, 0.0)
            val aheadTilt = acos(aheadUp.y.coerceIn(-1.0, 1.0)) * Mth.RAD_TO_DEG
            if (aheadTilt <= maxTilt + CLIMB_TILT_MARGIN) {
                val ticksToAhead = lookaheadDistance / horizontalSpeed
                val neededRise = (targetHoverDist - aheadDist) / ticksToAhead
                val maxRise = horizontalSpeed * tan((maxTilt + CLIMB_TILT_MARGIN) * Mth.DEG_TO_RAD)
                val climbSpeed = min(neededRise, maxRise)
                if (newVelocity.y < climbSpeed) {
                    newVelocity = Vec3(newVelocity.x, climbSpeed, newVelocity.z)
                }
            }
        }



        /******************************************************
         * Ground Friction
//         *****************************************************/
//        if( (newVelocity.horizontalDistance() > 0 && vehicle.onGround() && !activeInput) || newVelocity.horizontalDistance() > topSpeed) {
//            newVelocity = newVelocity.subtract(0.0, 0.0, min(0.03 * newVelocity.z.sign, newVelocity.z))
//        }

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

        // Handling is degrees per second. Sprinting turns less
        val tuning = frameTuning(settings, state, vehicle)
        val turnMaxRate = tuning.handling / 20.0 * if (state.sprinting.get()) tuning.sprintTurnShare else 1.0
        val turnAccel = turnMaxRate / TURN_RAMP_TICKS
        val turnFriction = turnMaxRate / TURN_RELEASE_TICKS

        // Turning eases off as speed builds so fast turns are wider and have to be committed to
        val speedShare = (state.rideVelocity.get().horizontalDistance() / tuning.topSpeed).coerceIn(0.0, 1.0)
        val turnShare = 1.0 - (1.0 - tuning.topSpeedTurnShare) * speedShare * speedShare * (3.0 - 2.0 * speedShare)
        val targetYawRate = -driver.xxa.toDouble() * turnMaxRate * turnShare
        val currentYawRate = state.yawAngularVelocity.get()
        val newYawRate = if (abs(targetYawRate) > 0.001) {
            moveToward(currentYawRate, targetYawRate, turnAccel * deltaTime * 20.0)
        } else {
            moveToward(currentYawRate, 0.0, turnFriction * deltaTime * 20.0)
        }
        state.yawAngularVelocity.set(newYawRate)
        controller.applyGlobalYaw((newYawRate * deltaTime * 20.0).toFloat())

        // Tilts toward the ground here and ahead together so it's already pitching up as a slope arrives
        val frameBlend = 1.0 - (1.0 - UP_ALIGN_RATE_PER_TICK).pow(deltaTime * 20.0)
        val maxTilt = frameTuning(settings, state, vehicle).maxTilt
        val groundUp = state.surfaceNormal.get().add(state.aheadNormal.get())
        alignUpToSurfaceNormal(controller, limitTilt(groundUp, maxTilt), frameBlend.toFloat())

        // lean into turns (cosmetic local roll)
        val maxLeanDeg = 35.0
        val leanPerYawRate = 4.0 * 3.0
        val leanRatePerTick = 0.25 * 1.5

        val desiredLean = (newYawRate * leanPerYawRate).coerceIn(-maxLeanDeg, maxLeanDeg)
        val leanFrameBlend = 1.0 - (1.0 - leanRatePerTick).pow(deltaTime * 20.0)
        val leanError = controller.roll.angleDifference(desiredLean.toFloat())
        controller.rotateRoll((leanError * leanFrameBlend).toFloat())

        // Nothing tips the board further than maxTilt from upright
        controller.updateOrientation { current ->
            val up = current.transform(Vector3f(OrientationController.UP), Vector3f()).normalize()
            val limited = limitTilt(up, maxTilt)
            if (limited === up) return@updateOrientation current
            Matrix3f().set(Quaternionf().rotationTo(up, limited)).mul(current, Matrix3f())
        }
    }

    /** [up] tipped back toward world up so it's at most [maxTilt] degrees from it */
    private fun limitTilt(up: Vector3f, maxTilt: Float): Vector3f {
        val tilt = acos(up.y.coerceIn(-1f, 1f))
        val max = maxTilt * Mth.DEG_TO_RAD
        if (tilt <= max) return up
        val axis = Vector3f(0f, 1f, 0f).cross(up)
        if (axis.lengthSquared() < MIN_FLAT_FORWARD_LENGTH_SQ) return Vector3f(0f, 1f, 0f)
        axis.normalize()
        return Vector3f(0f, 1f, 0f).rotateAxis(max, axis.x, axis.y, axis.z)
    }

    private fun limitTilt(up: Vec3, maxTilt: Float): Vec3 {
        if (up.lengthSqr() < 1e-6) return up
        val limited = limitTilt(Vector3f(up.x.toFloat(), up.y.toFloat(), up.z.toFloat()).normalize(), maxTilt)
        return Vec3(limited.x.toDouble(), limited.y.toDouble(), limited.z.toDouble())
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
        rotateOverTime(settings, state, vehicle, driver, input.deltaTime)
    }

    // The mouse only looks around and A and D steer. Leave the mouse alone a moment and the look swings back behind the board
    override fun consumeLook(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity,
        input: RideLookInput
    ): RideLookTake {
        val now = System.nanoTime()
        if (input.yawDelta != 0f || input.pitchDelta != 0f) {
            state.lastLookMoveNanos.set(now)
            return RideLookTake.NONE
        }
        val idleSeconds = (now - state.lastLookMoveNanos.get()) / NANOS_PER_SECOND
        if (idleSeconds < frameTuning(settings, state, vehicle).lookRecenterDelay) return RideLookTake.NONE
        return RideLookTake(0f, 0f, recenterYaw = true, recenterPitch = false)
    }

    // The camera follows the board round
    override fun lookSettings(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity
    ): RideLookSettings {
        return RideLookSettings(maxYaw = frameTuning(settings, state, vehicle).lookYawLimit)
    }

    /**
     * Camera heads the way the board does with world up, and tilts with the surface once it's steeper than the engage angle.
     * The board's lean into turns stays out of it.
     */
    override fun cameraBase(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity,
        context: RideCameraContext
    ): Quaternionf {
        val tuning = frameTuning(settings, state, vehicle)
        val camera = context.data as? BoardCamera ?: BoardCamera().also { context.data = it }

        val surface = state.surfaceNormal.get()
        val normal = Vector3f(surface.x.toFloat(), surface.y.toFloat(), surface.z.toFloat())
        if (normal.lengthSquared() > 0f) normal.normalize() else normal.set(0f, 1f, 0f)
        normal.set(limitTilt(normal, tuning.maxTilt))
        // Capped so rounding can't take it past maxTilt
        val tilt = min(acos(normal.y.coerceIn(-1f, 1f)) * Mth.RAD_TO_DEG, tuning.maxTilt)
        if (camera.tilted && tilt < tuning.cameraTiltRelease) {
            camera.tilted = false
        } else if (!camera.tilted && tilt > tuning.cameraTiltEngage) {
            camera.tilted = true
        }
        val up = if (camera.tilted) normal else Vector3f(0f, 1f, 0f)

        val forward = OrientationController.FORWARDS.rotate(context.defaultBase(), Vector3f())
        forward.sub(Vector3f(up).mul(forward.dot(up)))
        if (forward.lengthSquared() < MIN_FLAT_FORWARD_LENGTH_SQ) {
            forward.set(camera.lastForward ?: Vector3f(OrientationController.FORWARDS))
            forward.sub(Vector3f(up).mul(forward.dot(up)))
        }
        forward.normalize()
        camera.lastForward = Vector3f(forward)

        val target = RideCameraContext.frameOf(forward, up)
        if (!camera.started) {
            camera.spring.quat.set(target)
            camera.started = true
        } else if (context.frameSeconds > 0f) {
            simpleSpringDamperQuat(camera.spring, target, tuning.cameraHalflife, context.frameSeconds)
        }
        return Quaternionf(camera.spring.quat)
    }

    override fun firstPersonHandRoll(
        settings: BoardSettings,
        state: BoardState,
        vehicle: PokemonEntity,
        context: RideCameraContext
    ): Float {
        return context.rideRollAroundView() * frameTuning(settings, state, vehicle).handRollShare
    }

    /** Knobs read every frame, resolved at most once a tick so MoLang doesn't run per frame */
    private fun frameTuning(settings: BoardSettings, state: BoardState, vehicle: PokemonEntity): BoardTuning {
        val cached = state.frameTuning.get()
        if (cached != null && cached.tick == vehicle.tickCount) return cached
        val runtime = vehicle.runtime
        return BoardTuning(
            tick = vehicle.tickCount,
            lookYawLimit = runtime.resolveFloat(settings.lookYawLimit ?: globalBoard.lookYawLimit!!),
            handRollShare = runtime.resolveFloat(settings.handRollShare ?: globalBoard.handRollShare!!),
            cameraTiltEngage = runtime.resolveFloat(settings.cameraTiltEngage ?: globalBoard.cameraTiltEngage!!),
            cameraTiltRelease = runtime.resolveFloat(settings.cameraTiltRelease ?: globalBoard.cameraTiltRelease!!),
            cameraHalflife = runtime.resolveFloat(settings.cameraHalflife ?: globalBoard.cameraHalflife!!),
            maxTilt = runtime.resolveFloat(settings.maxTilt ?: globalBoard.maxTilt!!),
            topSpeed = runtime.resolveDouble(settings.speedExpr ?: globalBoard.speedExpr!!).coerceAtLeast(MIN_TOP_SPEED),
            topSpeedTurnShare = runtime.resolveDouble(settings.topSpeedTurnShare ?: globalBoard.topSpeedTurnShare!!),
            topSpeedFovBoost = runtime.resolveFloat(settings.topSpeedFovBoost ?: globalBoard.topSpeedFovBoost!!),
            lookRecenterDelay = runtime.resolveDouble(settings.lookRecenterDelay ?: globalBoard.lookRecenterDelay!!),
            handling = runtime.resolveDouble(settings.handlingExpr ?: globalBoard.handlingExpr!!),
            sprintTurnShare = runtime.resolveDouble(settings.sprintTurnShare ?: globalBoard.sprintTurnShare!!),
            sprintSpeedFactor = runtime.resolveDouble(settings.sprintSpeedFactor ?: globalBoard.sprintSpeedFactor!!).coerceAtLeast(1.0),
            sprintFovBump = runtime.resolveFloat(settings.sprintFovBump ?: globalBoard.sprintFovBump!!)
        ).also { state.frameTuning.set(it) }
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
        // Jumps out as soon as sprint starts then widens more as the board nears sprint speed
        val tuning = frameTuning(settings, state, vehicle)
        val speedShare = (state.rideVelocity.get().horizontalDistance() / (tuning.topSpeed * tuning.sprintSpeedFactor)).coerceIn(0.0, 1.0).toFloat()
        val sprintBump = if (state.sprinting.get()) tuning.sprintFovBump else 0f
        return 1f + sprintBump + tuning.topSpeedFovBoost * speedShare * speedShare * (3f - 2f * speedShare)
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

    // Blocks the board jumps above its hover height at full charge
    var jumpExpr: Expression? = null
        private set

    // Blocks the board hovers above the ground
    var hoverHeight: Expression? = null
        private set

    // Seconds of holding jump to reach full charge
    var jumpChargeSeconds: Expression? = null
        private set

    // Top speed while sprinting as a multiple of normal top speed
    var sprintSpeedFactor: Expression? = null
        private set

    // Share of the turn rate left while sprinting, 0 to 1
    var sprintTurnShare: Expression? = null
        private set

    // Extra field of view the moment sprint starts, 0.1 is 10% wider
    var sprintFovBump: Expression? = null
        private set

    var handlingExpr: Expression? = null
        private set

    // Share of the board's roll the first person hands lean with, 0 to 1
    var handRollShare: Expression? = null
        private set

    // Surface tilt in degrees before the camera tilts with it
    var cameraTiltEngage: Expression? = null
        private set

    // Surface tilt in degrees the camera goes back to world up under. Keep it below engage
    var cameraTiltRelease: Expression? = null
        private set

    // Seconds the camera spring takes to settle
    var cameraHalflife: Expression? = null
        private set

    // Furthest the board tips from upright in degrees, from slopes and leaning together
    var maxTilt: Expression? = null
        private set

    // Share of the speed across the board lost each tick, 0 to 1. Lower lets it slide more in turns
    var sideGrip: Expression? = null
        private set

    // Share of the full turn rate left at top speed, 0 to 1. Lower makes fast turns wider
    var topSpeedTurnShare: Expression? = null
        private set

    // Extra field of view at top speed, 0.15 is 15% wider
    var topSpeedFovBoost: Expression? = null
        private set

    // Seconds without moving the mouse before the look swings back behind the board
    var lookRecenterDelay: Expression? = null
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
        buffer.writeNullableExpression(handRollShare)
        buffer.writeNullableExpression(cameraTiltEngage)
        buffer.writeNullableExpression(cameraTiltRelease)
        buffer.writeNullableExpression(cameraHalflife)
        buffer.writeNullableExpression(maxTilt)
        buffer.writeNullableExpression(sideGrip)
        buffer.writeNullableExpression(topSpeedTurnShare)
        buffer.writeNullableExpression(topSpeedFovBoost)
        buffer.writeNullableExpression(lookRecenterDelay)
        buffer.writeNullableExpression(hoverHeight)
        buffer.writeNullableExpression(jumpChargeSeconds)
        buffer.writeNullableExpression(sprintSpeedFactor)
        buffer.writeNullableExpression(sprintTurnShare)
        buffer.writeNullableExpression(sprintFovBump)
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
        handRollShare = buffer.readNullableExpression()
        cameraTiltEngage = buffer.readNullableExpression()
        cameraTiltRelease = buffer.readNullableExpression()
        cameraHalflife = buffer.readNullableExpression()
        maxTilt = buffer.readNullableExpression()
        sideGrip = buffer.readNullableExpression()
        topSpeedTurnShare = buffer.readNullableExpression()
        topSpeedFovBoost = buffer.readNullableExpression()
        lookRecenterDelay = buffer.readNullableExpression()
        hoverHeight = buffer.readNullableExpression()
        jumpChargeSeconds = buffer.readNullableExpression()
        sprintSpeedFactor = buffer.readNullableExpression()
        sprintTurnShare = buffer.readNullableExpression()
        sprintFovBump = buffer.readNullableExpression()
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
    // Ground up where the board is heading, client only
    var aheadNormal = ridingState(Vec3(0.0, 1.0, 0.0), Side.CLIENT)
    var yawAngularVelocity = ridingState(0.0, Side.CLIENT)
    // Client only cache of the knobs read every frame, never synced
    var frameTuning = ridingState<BoardTuning?>(null, Side.CLIENT)
    // When the rider last moved the mouse, client only
    var lastLookMoveNanos = ridingState(0L, Side.CLIENT)
    // 0 to 1 how charged the held jump is, client only
    var jumpCharge = ridingState(0.0, Side.CLIENT)
    // True on the way up from a jump while the hover lets go, client only
    var launched = ridingState(false, Side.CLIENT)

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
        aheadNormal.set(Vec3(0.0, 1.0, 0.0), forced = true)
        yawAngularVelocity.set(0.0, forced = true)
        frameTuning.set(null, forced = true)
        lastLookMoveNanos.set(0L, forced = true)
        jumpCharge.set(0.0, forced = true)
        launched.set(false, forced = true)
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

/** Board knobs resolved for one tick */
data class BoardTuning(
    val tick: Int,
    val lookYawLimit: Float,
    val handRollShare: Float,
    val cameraTiltEngage: Float,
    val cameraTiltRelease: Float,
    val cameraHalflife: Float,
    val maxTilt: Float,
    val topSpeed: Double,
    val topSpeedTurnShare: Double,
    val topSpeedFovBoost: Float,
    val lookRecenterDelay: Double,
    val handling: Double,
    val sprintTurnShare: Double,
    val sprintSpeedFactor: Double,
    val sprintFovBump: Float
)

/** Board camera smoothing kept in the camera context between frames */
class BoardCamera {
    var started = false
    var tilted = false
    var lastForward: Vector3f? = null
    val spring = QuatSpring()
}
