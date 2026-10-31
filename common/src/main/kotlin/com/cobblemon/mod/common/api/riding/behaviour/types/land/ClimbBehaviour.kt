/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.riding.behaviour.types.land

import com.bedrockk.molang.Expression
import com.cobblemon.mod.common.CobblemonRideSettings
import com.cobblemon.mod.common.OrientationControllable
import com.cobblemon.mod.common.api.orientation.OrientationController
import com.cobblemon.mod.common.api.orientation.OrientationController.Companion.UP
import com.cobblemon.mod.common.api.riding.RidingStyle
import com.cobblemon.mod.common.api.riding.behaviour.*
import com.cobblemon.mod.common.api.riding.camera.RideCameraContext
import com.cobblemon.mod.common.api.riding.camera.RideLookInput
import com.cobblemon.mod.common.api.riding.camera.RideLookSettings
import com.cobblemon.mod.common.api.riding.camera.RideLookTake
import com.cobblemon.mod.common.api.riding.posing.PoseOption
import com.cobblemon.mod.common.api.riding.posing.PoseProvider
import com.cobblemon.mod.common.api.riding.util.FieldPrimitive
import com.cobblemon.mod.common.api.riding.util.PrimitiveShape
import com.cobblemon.mod.common.api.riding.util.collectCollisionPrimitives
import com.cobblemon.mod.common.api.riding.util.collectPrimitivesFromBlocks
import com.cobblemon.mod.common.api.riding.util.estimateGradient
import com.cobblemon.mod.common.api.riding.util.sampleField
import com.cobblemon.mod.common.api.riding.sound.RideSoundSettingsList
import com.cobblemon.mod.common.api.riding.stats.RidingStat
import com.cobblemon.mod.common.api.riding.util.DistanceFieldTuning
import com.cobblemon.mod.common.api.riding.util.RideFrame
import com.cobblemon.mod.common.entity.PoseType
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.util.*
import com.cobblemon.mod.common.util.math.QuatSpring
import com.cobblemon.mod.common.util.math.geometry.toRadians
import com.cobblemon.mod.common.util.math.simpleSpringDamperQuat
import net.minecraft.core.Direction
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.resources.ResourceLocation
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
import kotlin.math.*
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.MoverType

class ClimbBehaviour : RidingBehaviour<ClimbSettings, ClimbState> {
    companion object {
        val KEY = cobblemonResource("land/climb")
        // Vanilla gravity per tick
        private const val VANILLA_GRAVITY = 0.08
        // Pull into a wall or ceiling per tick. Floors pull with gravity instead
        private const val WALL_STICK_FORCE = 0.08
        // Blocks past the hitbox a surface still pulls from, while moving and while still. Scales up with bigger hitboxes
        private const val STICK_REACH_MOVING = 1.5
        private const val STICK_REACH_IDLE = 0.1
        // Gap in blocks from the hitbox to a surface that still counts as stuck to it
        private const val ATTACH_DISTANCE = 0.5
        // Ticks to blend the body's up into a new surface and back out once it lets go
        private const val ATTACH_BLEND_TICKS = 5
        // Share of along surface speed kept each tick. Lower stops quicker
        private const val SURFACE_GRIP = 0.6
        // Share of into and out of surface speed kept each tick
        private const val NORMAL_DRAG = 0.98
        // Going over an outside edge the body steps this far back over it before reaching for the next face
        private const val EDGE_STEP_BACK = 0.25
        // Extra reach past this tick's movement when looking for the next face round an edge
        private const val EDGE_REACH_EXTRA = 0.1
        private const val EDGE_ATTACH_TRIES = 2
        // Least share of the way back along an axis before the edge wrap bothers reaching along it
        private const val EDGE_AXIS_MIN_SHARE = 0.25
        // Lean of the surface pull toward the surface it's on, so opposite walls don't cancel out
        private const val PULL_TIE_BREAK = 0.001
        // Looking within this many degrees of straight into or out of the surface has no clear way along it so the body's forward is used
        private const val VIEW_DEAD_ZONE_DEGREES = 5.0
        private val MIN_VIEW_ALONG_SURFACE = sin(Math.toRadians(VIEW_DEAD_ZONE_DEGREES))
        // Looking within this many degrees of the surface normal travel blends into the heading it already had. Bigger holds the line round corners better but follows the look less
        private const val VIEW_TAKEOVER_DEGREES = 20.0
        private val VIEW_TAKEOVER = sin(Math.toRadians(VIEW_TAKEOVER_DEGREES))
        // Gap in blocks to a face that still counts as touching it. Collision leaves bodies flush so this only covers rounding
        private const val CONTACT_GAP = 1.0E-3
        // Ticks after a jump before surfaces can grab the body again
        private const val JUMP_DETACH_TICKS = 8
        // Blocks of leap per point of jumpExpr
        private const val JUMP_BLOCKS_PER_STAT = 2.0
        // Steepest slope in degrees that still walks like normal ground instead of climbing
        private const val FLOOR_MAX_SLOPE = 30.0
        private val FLOOR_UP_DOT = cos(Math.toRadians(FLOOR_MAX_SLOPE))
        // Blocks a normal walk steps up per block of hitbox width. Anything taller gets climbed
        private const val FLOOR_STEP_HEIGHT = 1.0f
        // How square on a wall has to be to the way it's walking before bumping it starts a climb. 1 is dead ahead, 0 is anything in front
        private const val CLIMB_START_DOT = 0.5
        // Walking normally only feels for the ground
        private val FLOOR_FACES = listOf(Direction.DOWN)
        // Share of the body's roll the first person hands lean with
        private const val HAND_ROLL_SHARE = 0.5f
        // Seconds the camera spring takes to settle onto a new face
        private const val CAMERA_HALFLIFE = 0.25f
        // Degrees past halfway a new face has to be before the camera switches to it
        private const val FACE_SNAP_HYSTERESIS = 8f
        // Share of the gap to the surface's up the body closes each tick
        private const val UP_ALIGN_RATE_PER_TICK = 0.5
        // Seconds the drawn body takes to close half the gap to the real one. Lower snaps round corners quicker but shows more jitter
        private const val RENDER_HALFLIFE = 0.05f
        private const val MIN_LENGTH_SQ = 1.0E-6
        // Blend width of the surface field. Bigger rounds inside corners wider, 0 leaves them as a hard crease
        private const val CLIMB_FIELD_SMOOTHING = 0.05f
        // Blocks back from the hitbox edge the surface normal is read at. Outside edges round over with this radius so bigger tips over corners earlier and softer
        private const val FIELD_SAMPLE_LIFT = 0.25

        // The 6 sides of a cube
        private val CAMERA_FACES: List<Vector3f> = Direction.entries.map { Vector3f(it.stepX.toFloat(), it.stepY.toFloat(), it.stepZ.toFloat()) }
    }

    override val key = KEY

    override fun getRidingStyle(settings: ClimbSettings, state: ClimbState): RidingStyle {
        return RidingStyle.LAND
    }

    val poseProvider = PoseProvider<ClimbSettings, ClimbState>(PoseType.STAND)
        .with(PoseOption(PoseType.WALK) { _, state, vehicle ->
            return@PoseOption state.rideVelocity.get().lengthSqr() > MIN_LENGTH_SQ
        })

    override fun isActive(
        settings: ClimbSettings,
        state: ClimbState,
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
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity
    ): PoseType {
        return this.poseProvider.select(settings, state, vehicle)
    }

    override fun speed(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity,
        driver: Player
    ): Float {
        return state.rideVelocity.get().length().toFloat()
    }

    override fun tick(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity,
        driver: Player,
        input: Vec3
    ) {
        handleSprinting(state, driver)
        inAirCheck(state, vehicle)
        tickStamina(settings, state, vehicle)

        // Attachment and the surface normal are worked out in travel now
    }

    /**
     * Computes the smoothed field-gradient normal used for rendering only (up-vector
     * alignment in rotateOverTime). Cached here at tick rate since collecting primitives
     * and sampling the field is real work - actually applying the rotation happens
     * separately at frame rate, same pattern as HorseBehaviour's surfDist/BoardBehaviour's
     * surfaceNormal.
     */
    fun updateRenderSurfaceNormal(state: ClimbState, vehicle: PokemonEntity) {
        val level = vehicle.level()
        val center = vehicle.position().add(0.0, (vehicle.bbHeight * 0.5f).toDouble(), 0.0)
        val horizontalRadius = 1.5
        val verticalRange = 1.5

        val searchBox = AABB(
            center.x - horizontalRadius, center.y - verticalRange, center.z - horizontalRadius,
            center.x + horizontalRadius, center.y + verticalRange, center.z + horizontalRadius
        )

        val primitives: List<FieldPrimitive> = collectPrimitivesFromBlocks(level, searchBox, PrimitiveShape.ELLIPSOID)
        if (primitives.isEmpty()) return

        val tuning = DistanceFieldTuning(smoothingRange = 0.5f)
        val gradient = estimateGradient(primitives, center, tuning)
        state.renderSurfaceNormal.set(gradient)
    }

    /** Debug viz: draws a short line of particles from the vehicle out along the current attachment normal. */
    fun spawnAttachmentNormalParticles(vehicle: PokemonEntity, normal: Vec3) {
        val level = vehicle.level()
        if (!level.isClientSide) return
        if (normal.lengthSqr() < 1e-6) return

        val origin = vehicle.position().add(0.0, (vehicle.bbHeight * 0.5f).toDouble(), 0.0)
        val length = 1.5
        val steps = 15
        for (i in 0..steps) {
            val t = i.toDouble() / steps
            val point = origin.add(normal.scale(length * t))
            level.addParticle(ParticleTypes.END_ROD, point.x, point.y, point.z, 0.0, 0.0, 0.0)
        }
    }

    fun inAirCheck(
        state: ClimbState,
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
        state.inAir.set(inAir)
    }

    fun handleSprinting(
        state: ClimbState,
        driver: Player
    ) {
        if (state.sprinting.get()) {
            state.sprinting.set(driver.isSprinting && state.stamina.get() > 0.0f)
        } else {
            // Only allow sprinting to start if over x percentage of stamina left
            val stamSprintPerc = 25.0f
            state.sprinting.set(driver.isSprinting && state.stamina.get() > stamSprintPerc / 100.0f)
        }
    }

    fun tickStamina(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity,
    ) {
        val stam = state.stamina.get()
        var newStam = stam
        val stamDrainRate = (1.0f / vehicle.runtime.resolveDouble(settings.staminaExpr)).toFloat() / 20.0f

        if (state.sprinting.get()) {
            newStam = max(0.0f,stam - stamDrainRate)

        } else {
            newStam = min(1.0f,stam + stamDrainRate * 4)
        }

        state.stamina.set(newStam)
    }

    override fun updatePassengerRotation(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity,
        driver: LivingEntity
    ) { return }

    override fun clampPassengerRotation(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity,
        driver: LivingEntity
    ) { }


    override fun rotation(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity,
        driver: LivingEntity
    ): Vec2 {
        return Vec2(vehicle.xRot, vehicle.yRot )

    }

    /*
   *  Calculates the rotation amount given the difference between
   *  the current player y rot and entity y rot. This gives the
   *  affect of influencing a rides rotation through the mouse
   *  without it being instant.
   *
   * THIS IS ADAPTED FOR 3D ORIENTATION
   */
    fun calcRotAmount(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity,
        driver: LivingEntity
    ): Float {
        val topSpeed = vehicle.runtime.resolveDouble(settings.speedExpr)
        val handling = vehicle.runtime.resolveDouble(settings.handlingExpr)
        val walkHandlingBoost = 5
        val maxYawDiff = vehicle.runtime.resolveFloat(settings.lookYawLimit)

        // Normalize the current rotation diff
        val controller = (vehicle as? OrientationControllable)?.orientationController
        if (controller == null || controller.orientation == null) return 0.0f

        val rotDiff = Mth.wrapDegrees(Mth.wrapDegrees(driver.yRot) - controller.yaw).coerceIn(-maxYawDiff,maxYawDiff)
        val rotDiffNorm = rotDiff / maxYawDiff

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
        val turnRate = ((handling.toFloat() / 20.0f) * max(walkHandlingBoost * invRelSpeed, 1.0)).toFloat()

        // Ensure you only ever rotate as much difference as there is between the angles.
        val turnSpeed = turnRate * rotDiffMod
        val rotAmount = turnSpeed.coerceIn(-abs(rotDiff), abs(rotDiff))

        return rotAmount
    }


    override fun velocity(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity,
        driver: Player,
        input: Vec3
    ): Vec3 {
        // travel does the moving, this only reports it
        return vehicle.deltaMovement
    }

    private fun localVelocity(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity,
        driver: Player,
        input: Vec3
    ): Vec3 {
        state.rideVelocity.set(calculateRideSpaceVel(settings, state, vehicle, driver))
        return state.rideVelocity.get()
    }

    private fun calculateRideSpaceVel(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity,
        driver: Player
    ): Vec3 {
        val globalHorse: HorseSettings = CobblemonRideSettings.horse
        val canSprint = vehicle.runtime.resolveBoolean(settings.canSprint ?: globalHorse.canSprint!!)
        val canJump = vehicle.runtime.resolveBoolean(settings.canJump ?: globalHorse.canJump!!)
        val jumpForce = vehicle.runtime.resolveDouble(settings.jumpExpr ?: globalHorse.jumpExpr!!) * 0.75
        val rideTopSpeed = vehicle.runtime.resolveDouble(settings.speedExpr ?: globalHorse.speedExpr!!)
        val walkSpeed = getWalkSpeed(vehicle)
        val topSpeed = if(canSprint && state.sprinting.get()) rideTopSpeed else walkSpeed
        val accelTime = if(state.sprinting.get()) (vehicle.runtime.resolveDouble(settings.accelerationExpr ?: globalHorse.accelerationExpr!!) * 20.0) else 0.5 * 20.0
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
            val lookYawLimit = vehicle.runtime.resolveFloat(settings.lookYawLimit ?: globalHorse.lookYawLimit!!)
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
        val isOnTopSurface = state.attachmentNormal.get() == Vec3(0.0, 1.0, 0.0)
        if (isOnTopSurface) {
            if (!vehicle.onGround() && state.jumpTicks.get() <= 0) {
                val gravity = (9.8 / ( 20.0)) * 0.2 * 0.6
                val terminalVel = 2.0
                newVelocity = Vec3(newVelocity.x, max(newVelocity.y - gravity, -terminalVel), newVelocity.z)
            } else if(vehicle.onGround()) {
                newVelocity = Vec3(newVelocity.x, 0.0, newVelocity.z)
            }
        } else {
            // Wall/ceiling - small constant pull to stay stuck, not real gravity.
            val stickForce = 0.08
            newVelocity = Vec3(newVelocity.x, newVelocity.y - stickForce, newVelocity.z)
        }


        /******************************************************
         * Ground Friction
         *****************************************************/
        if( (newVelocity.horizontalDistance() > 0 && vehicle.onGround() && !activeInput) || newVelocity.horizontalDistance() > topSpeed) {
            newVelocity = newVelocity.subtract(0.0, 0.0, min(0.03 * newVelocity.z.sign, newVelocity.z))
        }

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
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity,
        driver: Player,
        deltaTime: Double
    ) {
        if (vehicle !is OrientationControllable) return
        val controller = vehicle.orientationController

        // Body up follows the same surface normal the movement uses
        val frameBlend = 1.0 - (1.0 - UP_ALIGN_RATE_PER_TICK).pow(deltaTime * 20.0)
        alignUpToSurfaceNormal(controller, state.attachmentNormal.get(), frameBlend.toFloat())

    }

    /**
     * Rotates [controller]'s orientation so its up vector moves a fraction of the way
     * toward [targetUp] - partial per call, not instant, so alignment settles smoothly
     * rather than snapping every time the target changes.
     */
    private fun alignUpToSurfaceNormal(controller: OrientationController, targetUp: Vec3, alignmentBlend: Float) {
        if (targetUp.lengthSqr() < 1e-6) return
        val targetUpVec = Vector3f(targetUp.x.toFloat(), targetUp.y.toFloat(), targetUp.z.toFloat()).normalize()

        controller.updateOrientation { current ->
            val currentUp = current.transform(Vector3f(UP), Vector3f())
            if (currentUp.lengthSquared() < 1e-6f) return@updateOrientation current

            // Full rotation that would exactly align currentUp to targetUp...
            val fullCorrection = Quaternionf().rotationTo(currentUp, targetUpVec)
            // ...but only take a partial step toward it, so alignment is smooth, not instant.
            val steppedCorrection = Quaternionf().slerp(fullCorrection, alignmentBlend)

            Matrix3f().set(steppedCorrection).mul(current, Matrix3f())
        }
    }

    override fun steer(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity,
        driver: Player,
        input: RideSteerInput
    ) {
        // Body faces where the rider looks while walking. Standing still the look gets lookYawLimit either side before the body comes with it
        val controller = input.controller
        val up = controller.upVector.toVec3d()
        val forward = flatten(controller.forwardVector.toVec3d(), up)
        val view = viewAlong(driver, up)
        if (forward != null && view != null) {
            // Positive is a left turn round the body's up
            val angle = atan2(up.dot(forward.cross(view)), forward.dot(view)).toFloat() * Mth.RAD_TO_DEG
            val limit = if (driver.zza != 0f) 0f else vehicle.runtime.resolveFloat(settings.lookYawLimit)
            val turn = angle - angle.coerceIn(-limit, limit)
            if (turn != 0f) controller.rotateYaw(-turn)
        }
        rotateOverTime(settings, state, vehicle, driver, input.deltaTime)
    }

    // Normal step up while walking. Climbing gets over things on its own
    override fun maxUpStep(settings: ClimbSettings, state: ClimbState, vehicle: PokemonEntity): Float? {
        return if (state.climbing.get()) 0f else FLOOR_STEP_HEIGHT * max(1f, vehicle.bbWidth)
    }

    override fun canJump(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity,
        driver: Player
    ): Boolean {
        return false
    }

    override fun setRideBar(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity,
        driver: Player
    ): Float {
        return (state.stamina.get() / 1.0f)
    }

    override fun jumpForce(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity,
        driver: Player,
        jumpStrength: Int
    ): Vec3 {
        return Vec3.ZERO
    }

    override fun gravity(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity,
        regularGravity: Double
    ): Double {
        return 0.0
    }

    override fun rideFovMultiplier(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity,
        driver: Player
    ): Float {
        return 1.0f
    }

    override fun inertia(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity
    ): Double {
        return 1.0
    }

    override fun shouldRoll(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity
    ): Boolean {
        return true
    }

    override fun turnOffOnGround(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity
    ): Boolean {
        return false
    }

    override fun dismountOnShift(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity
    ): Boolean {
        return false
    }

    override fun shouldRotatePokemonHead(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity
    ): Boolean {
        return false
    }

    override fun shouldRotateRiderHead(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity
    ): Boolean {
        return true
    }

    override fun getRideSounds(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity
    ): RideSoundSettingsList {
        return settings.rideSounds
    }

    override fun createDefaultState(settings: ClimbSettings) = ClimbState()

    /**
     * Walks normally on the ground and climbs anything too tall to step up. Climbing finds which way
     * surfaces are pulling, works out the surface normal, pushes along it from W and S, sticks to it,
     * moves, and wraps round outside edges.
     */
    override fun travel(settings: ClimbSettings, state: ClimbState, vehicle: PokemonEntity, driver: Player): Boolean {
        if (vehicle !is OrientationControllable) return false
        val controller = vehicle.orientationController
        val scale = max(1.0, vehicle.bbWidth.toDouble())
        val moving = driver.zza != 0f
        val crouching = driver.isShiftKeyDown

        if (state.detachTicks.get() > 0) state.detachTicks.set(state.detachTicks.get() - 1)
        val canAttach = state.detachTicks.get() == 0
        // Holding crouch climbs right away so walking off an edge wraps round it instead of falling off
        if (crouching && canAttach) state.climbing.set(true)
        val climbing = state.climbing.get()

        val scan = scanSurfaces(vehicle, (if (moving) STICK_REACH_MOVING else STICK_REACH_IDLE) * scale, if (climbing) Direction.entries else FLOOR_FACES, state.attachmentNormal.get())
        val attached = canAttach && scan.closestGap < ATTACH_DISTANCE * scale
        updateSurfaceNormal(state, vehicle, attached, climbing, scan.direction)
        val up = state.attachmentNormal.get()

        // Floors pull with gravity and walls and ceilings with a steady stick, along the blend of nearby surfaces
        val uprightness = max(up.y, 0.0)
        var stick = if (canAttach && climbing) {
            scan.direction.scale(VANILLA_GRAVITY * uprightness + WALL_STICK_FORCE * (1.0 - uprightness))
        } else {
            Vec3(0.0, -VANILLA_GRAVITY, 0.0)
        }

        val forward = travelHeading(state, driver, controller, up)
        state.lastHeading.set(forward)
        state.lastHeadingUp.set(up)
        val push = forward.scale(driver.zza.toDouble())
        // Push that settles at top speed against the grip, v = push * grip / (1 - grip)
        val pushStrength = getWalkSpeed(vehicle) * (1.0 - SURFACE_GRIP) / SURFACE_GRIP
        var motion = vehicle.deltaMovement
        val heading = if (push.lengthSqr() > MIN_LENGTH_SQ) push.normalize() else null
        var moveDir: Vec3? = null
        if (heading != null) {
            var direction = heading
            if (climbing) {
                // Pushing into a face it's touching goes nowhere so the whole push slides along it. That's what turns walking into a wall into walking up it
                var slide = heading!!
                var blocker: Vec3? = null
                for (contact in scan.contacts) {
                    val into = slide.dot(contact)
                    if (into < 0.0) {
                        slide = slide.subtract(contact.scale(into))
                        blocker = contact
                    }
                }
                direction = if (slide.length() > MIN_VIEW_ALONG_SURFACE) slide.normalize()
                // Walked square into an inside corner so carry on out along the face it ran into
                else blocker?.let { flatten(up, it) } ?: heading
            }
            // Don't let the stick fight the way it's walking
            stick = stick.subtract(direction.scale(direction.dot(stick)))
            motion = motion.add(direction.scale(push.length() * pushStrength))
            moveDir = direction
        }

        // Leap away from the surface
        val jumpPressed = driver.jumping && !state.jumpHeld.get()
        state.jumpHeld.set(driver.jumping)
        if (jumpPressed && attached && settings.canJump.let { vehicle.runtime.resolveBoolean(it) }) {
            val height = vehicle.runtime.resolveDouble(settings.jumpExpr) * JUMP_BLOCKS_PER_STAT
            val normalSpeed = up.dot(motion)
            motion = motion.subtract(up.scale(normalSpeed)).add(up.scale(sqrt(2.0 * VANILLA_GRAVITY * height)))
            state.detachTicks.set(JUMP_DETACH_TICKS)
            stick = Vec3(0.0, -VANILLA_GRAVITY, 0.0)
        }

        motion = motion.add(stick)
        val before = vehicle.position()
        vehicle.deltaMovement = motion
        vehicle.move(MoverType.SELF, motion)
        val moved = vehicle.position().subtract(before)

        // Sides that got blocked point away from the surface they hit
        val blocked = Vec3(
            if (abs(moved.x - motion.x) > 1.0E-3) -sign(motion.x) else 0.0,
            if (abs(moved.y - motion.y) > 1.0E-3) -sign(motion.y) else 0.0,
            if (abs(moved.z - motion.z) > 1.0E-3) -sign(motion.z) else 0.0
        )

        // Grip along the way it's going, a little drag into and out of the surface
        val after = vehicle.deltaMovement
        val gripAxis = moveDir ?: flatten(after, up)
        val normalAxis = gripAxis?.let { flatten(up, it) } ?: up
        var along = if (gripAxis != null) gripAxis.dot(after) else 0.0
        // Walking keeps only speed along the heading so it never drifts off the look. Heading back the other way stops it first
        if (moveDir != null) along = max(along, 0.0)
        val gripPart = gripAxis?.scale(along) ?: Vec3.ZERO
        val normalPart = normalAxis.scale(normalAxis.dot(after))
        vehicle.deltaMovement = gripPart.scale(SURFACE_GRIP).add(normalPart.scale(NORMAL_DRAG))

        if (canAttach && climbing) wrapOutsideEdge(vehicle, state.prevBlockedSides.get(), blocked, up, motion, moveDir)
        state.prevBlockedSides.set(blocked)

        // Walked into something step up couldn't get over so climb it
        val wall = Vec3(blocked.x, 0.0, blocked.z)
        if (!climbing && heading != null && canAttach && wall.lengthSqr() > 0.0 && wall.normalize().dot(heading) < -CLIMB_START_DOT) {
            state.climbing.set(true)
        }
        // Back on something flat enough to walk on and nothing beside it to climb
        if (climbing && !crouching && up.y > FLOOR_UP_DOT && scan.contacts.none { it.y == 0.0 }) state.climbing.set(false)

        val touching = vehicle.horizontalCollision || vehicle.verticalCollision
        vehicle.setOnGround(touching)
        if (attached) vehicle.resetFallDistance()
        state.rideVelocity.set(vehicle.deltaMovement)
        return true
    }

    /** Sum of the [faces] with a surface in reach, weighted by how close each is. Ties lean toward the surface under [up] */
    private fun scanSurfaces(vehicle: PokemonEntity, reach: Double, faces: List<Direction>, up: Vec3): SurfaceScan {
        val box = vehicle.boundingBox
        var direction = Vec3.ZERO
        var closestGap = Double.MAX_VALUE
        val contacts = mutableListOf<Vec3>()
        for (face in faces) {
            val step = Vec3(face.stepX.toDouble(), face.stepY.toDouble(), face.stepZ.toDouble())
            val searchBox = box.expandTowards(step.scale(reach))
            var gap = Double.MAX_VALUE
            for (shape in vehicle.level().getBlockCollisions(vehicle, searchBox)) {
                for (other in shape.toAabbs()) {
                    gapTowards(box, other, face)?.let { gap = min(gap, it) }
                }
            }
            if (gap == Double.MAX_VALUE) continue
            closestGap = min(closestGap, gap)
            if (gap < CONTACT_GAP) contacts.add(step.scale(-1.0))
            direction = direction.add(step.scale(1.0 - min(gap, reach) / reach))
        }
        // Opposite walls that cancel keep it on the one it's already on. With nothing in reach it keeps reaching for the last surface while the normal blends back to world up, so that turns into falling
        val down = up.scale(-1.0)
        val pull = if (direction.lengthSqr() > MIN_LENGTH_SQ) direction.normalize().add(down.scale(PULL_TIE_BREAK)).normalize() else down
        return SurfaceScan(pull, closestGap, contacts)
    }

    /** Blocks from [box] to [other] going toward [face], 0 if already touching, null if [other] isn't in front of that face */
    private fun gapTowards(box: AABB, other: AABB, face: Direction): Double? {
        // Has to cover part of the face, not just meet it along an edge
        for (side in Direction.Axis.entries) {
            if (side == face.axis) continue
            if (other.min(side) >= box.max(side) - CONTACT_GAP || other.max(side) <= box.min(side) + CONTACT_GAP) return null
        }
        val gap = when (face) {
            Direction.EAST -> other.minX - box.maxX
            Direction.WEST -> box.minX - other.maxX
            Direction.UP -> other.minY - box.maxY
            Direction.DOWN -> box.minY - other.maxY
            Direction.SOUTH -> other.minZ - box.maxZ
            Direction.NORTH -> box.minZ - other.maxZ
        }
        // Behind the face means it's some other surface the body is up against
        return if (gap < -CONTACT_GAP) null else max(gap, 0.0)
    }

    /**
     * Smooth surface normal from the distance field where the body meets the surfaces pulling on it.
     * Plain world up while walking normally. Blends in over a few ticks when it grabs a surface and
     * back to world up once it lets go
     */
    private fun updateSurfaceNormal(state: ClimbState, vehicle: PokemonEntity, attached: Boolean, climbing: Boolean, pull: Vec3) {
        if (attached && !climbing) {
            state.lastSurfaceNormal.set(Vec3(0.0, 1.0, 0.0))
        }
        if (attached && climbing) {
            // Sampling the middle of a wide or tall box reads the closest face, not the one it's standing on, so sample at the box's edge toward the pull
            val center = vehicle.position().add(0.0, vehicle.bbHeight * 0.5, 0.0)
            val toEdge = (abs(pull.x) + abs(pull.z)) * vehicle.bbWidth * 0.5 + abs(pull.y) * vehicle.bbHeight * 0.5
            // Read a little off the surface so the normal rolls round outside edges instead of flipping
            val sample = center.add(pull.scale(max(toEdge - FIELD_SAMPLE_LIFT, 0.0)))
            val primitives = collectCollisionPrimitives(vehicle, AABB(sample, sample).inflate(STICK_REACH_MOVING))
            if (primitives.isNotEmpty()) {
                state.lastSurfaceNormal.set(estimateGradient(primitives, sample, DistanceFieldTuning(smoothingRange = CLIMB_FIELD_SMOOTHING)))
            }
        }
        if (attached) {
            state.attachedTicks.set(min(ATTACH_BLEND_TICKS, state.attachedTicks.get() + 1))
        } else {
            state.attachedTicks.set(max(0, state.attachedTicks.get() - 1))
        }
        val blend = state.attachedTicks.get().toDouble() / ATTACH_BLEND_TICKS
        val worldUp = Vec3(0.0, 1.0, 0.0)
        val normal = worldUp.add(state.lastSurfaceNormal.get().subtract(worldUp).scale(blend))
        state.attachmentNormal.set(if (normal.lengthSqr() > MIN_LENGTH_SQ) normal.normalize() else worldUp)
    }

    /**
     * Where the rider looks flattened onto the surface. Looking near straight into or out of it gives no clear way along it,
     * so that blends into last tick's heading carried round onto this surface the same way the surface turned
     */
    private fun travelHeading(state: ClimbState, driver: Player, controller: OrientationController, up: Vec3): Vec3 {
        val carried = carriedHeading(state, up)
            ?: flatten(controller.forwardVector.toVec3d(), up) ?: flatten(Vec3(0.0, 0.0, -1.0), up) ?: Vec3(0.0, 0.0, -1.0)
        val view = driver.getViewVector(1f)
        val along = view.subtract(up.scale(up.dot(view)))
        // 0 looking straight along the normal up to 1 once the look is far enough off it to follow
        val trust = (along.length() / VIEW_TAKEOVER).coerceIn(0.0, 1.0)
        if (trust >= 1.0) return along.normalize()
        val looked = if (along.lengthSqr() > MIN_LENGTH_SQ) along.normalize().scale(trust) else Vec3.ZERO
        val mixed = looked.add(carried.scale(1.0 - trust))
        return if (mixed.lengthSqr() > MIN_LENGTH_SQ) mixed.normalize() else carried
    }

    /** Last tick's heading turned by however much the surface turned since, or null if there isn't one */
    private fun carriedHeading(state: ClimbState, up: Vec3): Vec3? {
        val last = state.lastHeading.get()
        val lastUp = state.lastHeadingUp.get()
        if (last.lengthSqr() < MIN_LENGTH_SQ || lastUp.lengthSqr() < MIN_LENGTH_SQ) return null
        val turn = Quaternionf().rotationTo(lastUp.toVector3f().normalize(), up.toVector3f().normalize())
        return flatten(Vec3(turn.transform(last.toVector3f())), up)
    }

    /** Where [driver] is looking flattened onto the plane with normal [up], or null if they're looking too close to straight along [up] */
    private fun viewAlong(driver: Player, up: Vec3): Vec3? {
        val view = driver.getViewVector(1f)
        val along = view.subtract(up.scale(up.dot(view)))
        return if (along.length() > MIN_VIEW_ALONG_SURFACE) along.normalize() else null
    }

    /**
     * A side blocked last tick and free now means the body walked off an edge. Step back over it and
     * reach round for the next face. Put everything back if there isn't one so it falls instead
     */
    private fun wrapOutsideEdge(vehicle: PokemonEntity, previous: Vec3, blocked: Vec3, up: Vec3, motion: Vec3, moveDir: Vec3?) {
        // Moving away from a face on purpose, like lifting off the floor up a wall, isn't walking off its edge
        val freedX = previous.x != 0.0 && blocked.x == 0.0 && motion.x * previous.x <= 0.0
        val freedY = previous.y != 0.0 && blocked.y == 0.0 && motion.y * previous.y <= 0.0
        val freedZ = previous.z != 0.0 && blocked.z == 0.0 && motion.z * previous.z <= 0.0
        if (!freedX && !freedY && !freedZ) return

        val savedPos = vehicle.position()
        val savedMotion = vehicle.deltaMovement
        val savedOnGround = vehicle.onGround()
        val savedHorizontal = vehicle.horizontalCollision
        val savedVertical = vehicle.verticalCollision

        vehicle.move(MoverType.SELF, Vec3(
            if (freedX) -previous.x * EDGE_STEP_BACK else 0.0,
            if (freedY) -previous.y * EDGE_STEP_BACK else 0.0,
            if (freedZ) -previous.z * EDGE_STEP_BACK else 0.0
        ))

        val stepped = vehicle.position()

        // Round the edge the next face is back the way it was walking. Down for the body if it wasn't walking. Strongest axis first
        val back = (moveDir ?: up).scale(-1.0)
        val candidates = listOf(
            Vec3(sign(back.x), 0.0, 0.0) to if (freedX) 0.0 else abs(back.x),
            Vec3(0.0, sign(back.y), 0.0) to if (freedY) 0.0 else abs(back.y),
            Vec3(0.0, 0.0, sign(back.z)) to if (freedZ) 0.0 else abs(back.z)
        ).filter { it.second > EDGE_AXIS_MIN_SHARE }.sortedByDescending { it.second }.map { it.first }
        val distance = motion.length() + EDGE_REACH_EXTRA
        var touched = false
        for (toward in candidates) {
            if (touched) break
            vehicle.setPos(stepped)
            repeat(EDGE_ATTACH_TRIES) {
                if (!touched) {
                    vehicle.move(MoverType.SELF, toward.scale(distance))
                    touched = vehicle.horizontalCollision || vehicle.verticalCollision
                }
            }
        }

        if (touched) {
            vehicle.deltaMovement = Vec3.ZERO
        } else {
            vehicle.setPos(savedPos)
            vehicle.deltaMovement = savedMotion
            vehicle.setOnGround(savedOnGround)
            vehicle.horizontalCollision = savedHorizontal
            vehicle.verticalCollision = savedVertical
        }
    }

    /** [vector] with the part along [axis] taken out, or null if nothing's left */
    private fun flatten(vector: Vec3, axis: Vec3): Vec3? {
        val flat = vector.subtract(axis.scale(axis.dot(vector)))
        return if (flat.lengthSqr() > MIN_LENGTH_SQ) flat.normalize() else null
    }

    // The mouse only ever moves the look. steer turns the body to follow it
    override fun consumeLook(settings: ClimbSettings, state: ClimbState, vehicle: PokemonEntity, input: RideLookInput) = RideLookTake.NONE

    // The camera base doesn't turn with the body so the look can go all the way round. No carry so a face switch leaves the look where it was in the world
    override fun lookSettings(settings: ClimbSettings, state: ClimbState, vehicle: PokemonEntity) = RideLookSettings(maxYaw = Float.POSITIVE_INFINITY, carry = 0f)

    /** Camera stands on the cube side closest to the surface. Its heading only turns when the side does */
    override fun cameraBase(settings: ClimbSettings, state: ClimbState, vehicle: PokemonEntity, context: RideCameraContext): Quaternionf {
        val camera = context.data as? ClimbCamera ?: ClimbCamera().also { context.data = it }
        val surface = state.attachmentNormal.get()
        val normal = Vector3f(surface.x.toFloat(), surface.y.toFloat(), surface.z.toFloat()).normalize()

        val best = CAMERA_FACES.maxBy { it.dot(normal) }
        val current = camera.face
        if (current == null || angleBetween(normal, best) < angleBetween(normal, current) - FACE_SNAP_HYSTERESIS) {
            camera.face = best
        }
        val up = camera.face!!

        // Heading tips over onto the new face the same way the face turned
        val forward = camera.lastForward?.let { Vector3f(it) } ?: OrientationController.FORWARDS.rotate(context.defaultBase(), Vector3f())
        if (current != null && current != up) forward.rotate(Quaternionf().rotationTo(current, up))
        forward.sub(Vector3f(up).mul(forward.dot(up)))
        if (forward.lengthSquared() < MIN_LENGTH_SQ) {
            forward.set(OrientationController.FORWARDS).rotate(context.defaultBase())
            forward.sub(Vector3f(up).mul(forward.dot(up)))
            if (forward.lengthSquared() < MIN_LENGTH_SQ) return Quaternionf(camera.spring.quat)
        }
        forward.normalize()
        camera.lastForward = Vector3f(forward)

        val target = RideCameraContext.frameOf(forward, up)
        if (!camera.started) {
            camera.spring.quat.set(target)
            camera.started = true
        } else if (context.frameSeconds > 0f) {
            simpleSpringDamperQuat(camera.spring, target, CAMERA_HALFLIFE, context.frameSeconds)
        }
        return Quaternionf(camera.spring.quat)
    }

    private fun angleBetween(a: Vector3f, b: Vector3f): Float = acos(a.dot(b).coerceIn(-1f, 1f)) * Mth.RAD_TO_DEG

    override fun firstPersonHandRoll(settings: ClimbSettings, state: ClimbState, vehicle: PokemonEntity, context: RideCameraContext): Float {
        return context.rideRollAroundView() * HAND_ROLL_SHARE
    }

    override fun renderHalflife(settings: ClimbSettings, state: ClimbState, vehicle: PokemonEntity): Float = RENDER_HALFLIFE

    // The model turns round the hitbox middle so on a wall its feet sink in or float off. Slide it along its up until the feet sit where the hitbox touches
    override fun renderOffset(settings: ClimbSettings, state: ClimbState, vehicle: PokemonEntity, orientation: Quaternionf): Vector3f {
        val up = orientation.transform(Vector3f(UP))
        // How far the hitbox reaches from its middle the way the feet point
        val support = (abs(up.x) + abs(up.z)) * vehicle.bbWidth * 0.5f + abs(up.y) * vehicle.bbHeight * 0.5f
        return up.mul(vehicle.bbHeight * 0.5f - support)
    }
}

class ClimbSettings : RidingBehaviourSettings {
    override val key = ClimbBehaviour.KEY
    override val stats = mutableMapOf<RidingStat, IntRange>()

    var canJump = "true".asExpression()
        private set

    var canSprint = "true".asExpression()
        private set

    // Degrees either side the rider can look while standing still before the body turns with them
    var lookYawLimit = "105.0f".asExpression()
        private set

    var speedExpr: Expression = "q.get_ride_stats('SPEED', 'LAND', 1.0, 0.4)".asExpression()
        private set

    // Max accel is a whole 1.0 in 1 second. The conversion in the function below is to convert seconds to ticks
    var accelerationExpr: Expression =
        "q.get_ride_stats('ACCELERATION', 'LAND', 0.5, 2.0)".asExpression()
        private set

    // Between 30 seconds and 10 seconds at the lowest when at full speed.
    var staminaExpr: Expression = "q.get_ride_stats('STAMINA', 'LAND', 30.0, 10.0)".asExpression()
        private set

    //Between a one block jump and a six block jump
    var jumpExpr: Expression = "q.get_ride_stats('JUMP', 'LAND', 1.0, 0.38)".asExpression()
        private set

    var handlingExpr: Expression = "q.get_ride_stats('SKILL', 'LAND', 180.0, 40.0)".asExpression()
        private set

    var rideSounds: RideSoundSettingsList = RideSoundSettingsList()

    override fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeResourceLocation(key)
        buffer.writeRidingStats(stats)
        rideSounds.encode(buffer)
        buffer.writeExpression(speedExpr)
        buffer.writeExpression(accelerationExpr)
        buffer.writeExpression(staminaExpr)
        buffer.writeExpression(jumpExpr)
        buffer.writeExpression(handlingExpr)
        buffer.writeExpression(canJump)
        buffer.writeExpression(canSprint)
        buffer.writeExpression(lookYawLimit)
    }

    override fun decode(buffer: RegistryFriendlyByteBuf) {
        stats.putAll(buffer.readRidingStats())
        rideSounds = RideSoundSettingsList.decode(buffer)
        speedExpr = buffer.readExpression()
        accelerationExpr = buffer.readExpression()
        staminaExpr = buffer.readExpression()
        jumpExpr = buffer.readExpression()
        handlingExpr = buffer.readExpression()
        canJump = buffer.readExpression()
        canSprint = buffer.readExpression()
        lookYawLimit = buffer.readExpression()
    }
}

class ClimbState : RidingBehaviourState() {
    var sprinting = ridingState(false, Side.CLIENT)
    var inAir = ridingState(false, Side.CLIENT)
    var jumpTicks = ridingState(0, Side.CLIENT)

    // Discrete, physics-facing: which of the 6 faces we're attached to right now.
    // Drives newDownForce in velocity(). Set by updateAttachment().
    var attachmentNormal = ridingState(Vec3(0.0, 1.0, 0.0), Side.CLIENT)
    var attachmentPoint = ridingState(Vec3(0.0, 1.0, 0.0), Side.CLIENT)

    // Smoothed, rendering-facing: the field-gradient normal used only to slowly rotate
    // the model's visual up vector in rotateOverTime(). Deliberately separate from
    // attachmentNormal - see comments in tick(). Set by updateRenderSurfaceNormal().
    var renderSurfaceNormal = ridingState(Vec3(0.0, 1.0, 0.0), Side.CLIENT)

    // Climbing, all client only. attachmentNormal above is the blended surface normal now
    var lastSurfaceNormal = ridingState(Vec3(0.0, 1.0, 0.0), Side.CLIENT)
    var attachedTicks = ridingState(0, Side.CLIENT)
    var prevBlockedSides = ridingState(Vec3.ZERO, Side.CLIENT)
    var detachTicks = ridingState(0, Side.CLIENT)
    var jumpHeld = ridingState(false, Side.CLIENT)
    // Heading travel took last tick and the surface normal it was on, so it can carry round corners
    var lastHeading = ridingState(Vec3.ZERO, Side.CLIENT)
    var lastHeadingUp = ridingState(Vec3.ZERO, Side.CLIENT)
    // False while walking normally on the ground
    var climbing = ridingState(false, Side.CLIENT)

    override fun encode(buffer: FriendlyByteBuf) {
        super.encode(buffer)
        buffer.writeBoolean(sprinting.get())
        buffer.writeBoolean(inAir.get())
        buffer.writeInt(jumpTicks.get())
    }

    override fun decode(buffer: FriendlyByteBuf) {
        super.decode(buffer)
        sprinting.set(buffer.readBoolean(), forced = true)
        inAir.set(buffer.readBoolean(), forced = true)
        jumpTicks.set(buffer.readInt(), forced = true)
    }

    override fun reset() {
        super.reset()
        sprinting.set(false, forced = true)
        inAir.set(false, forced = true)
        jumpTicks.set(0, forced = true)
        attachmentNormal.set(Vec3(0.0, 1.0, 0.0), forced = true)
        attachmentPoint.set(Vec3(0.0, 1.0, 0.0), forced = true)
        renderSurfaceNormal.set(Vec3(0.0, 1.0, 0.0), forced = true)
        lastSurfaceNormal.set(Vec3(0.0, 1.0, 0.0), forced = true)
        attachedTicks.set(0, forced = true)
        prevBlockedSides.set(Vec3.ZERO, forced = true)
        detachTicks.set(0, forced = true)
        jumpHeld.set(false, forced = true)
        lastHeading.set(Vec3.ZERO, forced = true)
        lastHeadingUp.set(Vec3.ZERO, forced = true)
        climbing.set(false, forced = true)
    }

    override fun copy() = ClimbState().also {
        it.rideVelocity.set(this.rideVelocity.get(), forced = true)
        it.stamina.set(this.stamina.get(), forced = true)
        it.sprinting.set(this.sprinting.get(), forced = true)
        it.inAir.set(this.inAir.get(), forced = true)
        it.jumpTicks.set(this.jumpTicks.get(), forced = true)
        it.attachmentNormal.set(this.attachmentNormal.get(), forced = true)
        it.attachmentPoint.set(this.attachmentNormal.get(), forced = true)
        it.renderSurfaceNormal.set(this.renderSurfaceNormal.get(), forced = true)
    }

    override fun shouldSync(previous: RidingBehaviourState): Boolean {
        if (previous !is ClimbState) return false
        if (previous.sprinting.get() != sprinting.get()) return true
        if (previous.inAir.get() != inAir.get()) return true
        return super.shouldSync(previous)
    }
}

fun updateAttachment(state: ClimbState, vehicle: PokemonEntity) {
    val probeMargin = 0.15
    val currentFace = AttachmentFace.entries.firstOrNull { it.normal == state.attachmentNormal.get() }
    val face = determineAttachmentFace(vehicle, currentFace, probeMargin)
    if (face != null) {
        state.attachmentNormal.set(face.normal)
    }
    // face == null means nothing's currently in reach - leave attachmentNormal as
    // whatever it last was until the jump/detach state takes over.
}

enum class AttachmentFace(val normal: Vec3) {
    UP(Vec3(0.0, 1.0, 0.0)),
    DOWN(Vec3(0.0, -1.0, 0.0)),
    NORTH(Vec3(0.0, 0.0, -1.0)),
    SOUTH(Vec3(0.0, 0.0, 1.0)),
    EAST(Vec3(1.0, 0.0, 0.0)),
    WEST(Vec3(-1.0, 0.0, 0.0))
}

/** Thin slab test on one face of the vehicle's actual bounding box - true if anything solid is touching that side. */
fun probeFaceContact(vehicle: PokemonEntity, face: AttachmentFace, probeMargin: Double): Boolean {
    val box = vehicle.boundingBox
    val testBox = when (face) {
        AttachmentFace.UP    -> AABB(box.minX, box.maxY, box.minZ, box.maxX, box.maxY + probeMargin, box.maxZ)
        AttachmentFace.DOWN  -> AABB(box.minX, box.minY - probeMargin, box.minZ, box.maxX, box.minY, box.maxZ)
        AttachmentFace.NORTH -> AABB(box.minX, box.minY, box.minZ - probeMargin, box.maxX, box.maxY, box.minZ)
        AttachmentFace.SOUTH -> AABB(box.minX, box.minY, box.maxZ, box.maxX, box.maxY, box.maxZ + probeMargin)
        AttachmentFace.EAST  -> AABB(box.maxX, box.minY, box.minZ, box.maxX + probeMargin, box.maxY, box.maxZ)
        AttachmentFace.WEST  -> AABB(box.minX - probeMargin, box.minY, box.minZ, box.minX, box.maxY, box.maxZ)
    }
    return !vehicle.level().noCollision(vehicle, testBox)
}

/** Stays on the current face if it's still touching, otherwise scans for a new one. */
fun determineAttachmentFace(vehicle: PokemonEntity, currentFace: AttachmentFace?, probeMargin: Double): AttachmentFace? {
    if (currentFace != null && probeFaceContact(vehicle, currentFace, probeMargin)) {
        return currentFace
    }
    return AttachmentFace.entries.firstOrNull { probeFaceContact(vehicle, it, probeMargin) }
}

/** Pull direction toward nearby surfaces, the gap to the closest one, and the normals of the faces it's touching */
data class SurfaceScan(val direction: Vec3, val closestGap: Double, val contacts: List<Vec3>)

/** Climb camera smoothing kept in the camera context between frames */
class ClimbCamera {
    var started = false
    var face: Vector3f? = null
    var lastForward: Vector3f? = null
    val spring = QuatSpring()
}
