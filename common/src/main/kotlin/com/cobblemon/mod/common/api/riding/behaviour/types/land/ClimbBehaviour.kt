/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.riding.behaviour.types.land

import com.bedrockk.molang.Expression
import com.cobblemon.mod.common.Cobblemon.LOGGER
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
import com.cobblemon.mod.common.api.riding.util.collectCollisionPrimitives
import com.cobblemon.mod.common.api.riding.util.estimateGradient
import com.cobblemon.mod.common.api.riding.sound.RideSoundSettingsList
import com.cobblemon.mod.common.api.riding.stats.RidingStat
import com.cobblemon.mod.common.api.riding.util.DistanceFieldTuning
import com.cobblemon.mod.common.entity.PoseType
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.util.*
import com.cobblemon.mod.common.util.math.QuatSpring
import com.cobblemon.mod.common.util.math.simpleSpringDamperQuat
import net.minecraft.core.Direction
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec2
import net.minecraft.world.phys.Vec3
import org.joml.Matrix3f
import org.joml.Quaternionf
import org.joml.Vector3f
import kotlin.math.*
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.MoverType

class ClimbBehaviour : RidingBehaviour<ClimbSettings, ClimbState> {
    companion object {
        val KEY = cobblemonResource("land/climb")
        // Vanilla gravity, vertical drag and in air drag per tick. LivingEntity.travel
        private const val VANILLA_GRAVITY = 0.08
        private const val VANILLA_VERTICAL_DRAG = 0.98
        private const val VANILLA_AIR_DRAG = 0.91
        // Vanilla push per tick while in the air. LivingEntity.getFrictionInfluencedSpeed
        private const val VANILLA_AIR_CONTROL = 0.02
        private const val VANILLA_TICKS_PER_SECOND = 20.0
        // Scales the species walkSpeed into blocks per tick. Carried over from the original climb tuning
        private const val WALK_SPEED_SCALE = 1.2 * 0.35
        // Pull into a wall or ceiling per tick. Floors pull with gravity instead
        private const val WALL_STICK_FORCE = 0.08
        // Share of speed along the heading kept each tick. Lower stops quicker
        private const val SURFACE_GRIP = 0.6
        // How far off head on walking into a wall can be and still climb onto it. Bigger grabs walls from shallower bumps
        private const val ENTER_MAX_DEGREES = 45.0
        private val ENTER_DOT = cos(Math.toRadians(ENTER_MAX_DEGREES))
        // Blocks the floor steps up like vanilla, per block of hitbox width. Walls and ceilings climb every bump instead
        private const val STEP_HEIGHT = 1.0
        // Gap in blocks under the body that still counts as standing on the surface
        private const val SUPPORT_GAP = 0.05
        // Going over an outside edge the body drops this far past it before reaching back for the next face
        private const val EDGE_STEP_BACK = 0.25
        // Extra reach past this tick's movement when looking for the next face round an edge
        private const val EDGE_REACH_EXTRA = 0.1
        // Movement this far short of what was asked counts as blocked
        private const val BLOCKED_EPSILON = 1.0E-3
        // Ticks after a jump before surfaces can grab the body again
        private const val JUMP_DETACH_TICKS = 8
        // Blocks of leap per point of jumpExpr
        private const val JUMP_BLOCKS_PER_STAT = 2.0
        // Share of the body's roll the first person hands lean with
        private const val HAND_ROLL_SHARE = 0.5f
        // Seconds the camera spring takes to settle onto a new face
        private const val CAMERA_HALFLIFE = 0.25f
        // The drawn body has to be within this many degrees of the face it's on before the camera moves onto that face. Lower holds the camera through more slopes and steps, higher follows face changes sooner
        private const val CAMERA_FACE_SWITCH_DEGREES = 20.0
        // Seconds the drawn body takes to close half the gap to the real one. Lower snaps round corners quicker but shows more jitter
        private const val RENDER_HALFLIFE = 0.05f
        // Share of the gap to the drawn up the body closes each tick
        private const val UP_ALIGN_RATE_PER_TICK = 0.5
        // Fastest the drawn body turns. Lower spreads going round an outside edge over more time, higher follows it closer
        private const val VISUAL_MAX_TURN_DEGREES_PER_SECOND = 360.0
        // How far off the surface the drawn tilt reads the field, as a share of the hitbox size. Edges and steps round off by this much so bigger takes one block steps as gentler slopes
        private const val VISUAL_LIFT_SHARE = 1.0
        // Field blend width as a share of the hitbox size. Bigger smooths steps and inside corners over a wider stretch
        private const val VISUAL_BLEND_SHARE = 1.0
        // smoothMinimum blends over this many times its smoothingRange
        private const val SMOOTH_MIN_WIDTH_PER_RANGE = 4f
        // How far out the read grid spreads as a share of the hitbox's half width. Past 1 it reads beyond the body so it starts tipping before it gets there
        private const val VISUAL_SPREAD_SHARE = 1.5
        // Samples along each side of the read grid. Smoother with more but it costs this squared
        private const val VISUAL_GRID = 5
        // Pull of the face it's on, worth this many samples. Bigger keeps the drawn body nearer the face, smaller lets the field tilt it more
        private const val VISUAL_FACE_PULL = 0.5
        // Furthest the drawn body tilts off the surface it's on so it never looks like it's already on the next face
        private const val VISUAL_MAX_TILT_DEGREES = 60.0
        private val VISUAL_MIN_UP_DOT = cos(Math.toRadians(VISUAL_MAX_TILT_DEGREES))
        private val VISUAL_MAX_TILT_SIN = sin(Math.toRadians(VISUAL_MAX_TILT_DEGREES))
        private const val MIN_LENGTH_SQ = 1.0E-6
        private val WORLD_UP = Vec3(0.0, 1.0, 0.0)
        private val AXES = listOf(Vec3(1.0, 0.0, 0.0), Vec3(0.0, 1.0, 0.0), Vec3(0.0, 0.0, 1.0))
        // Temporary. Logs every face change, edge result and anything that moved the body between ticks
        private const val DEBUG_LOG = true
        // Moved further than this between ticks counts as something else moving it
        private const val DEBUG_MOVED_BETWEEN_TICKS = 1.0E-4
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
        // Water hands over to whatever swims
        return !vehicle.isInWater && !vehicle.isUnderWater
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

    private fun getWalkSpeed( vehicle: PokemonEntity ): Double {
        val walkspeed = vehicle.runtime.resolveDouble(vehicle.behaviour.moving.walk.walkSpeed)
        val movementSpeed = vehicle.attributes.getValue(Attributes.MOVEMENT_SPEED)
        return walkspeed * movementSpeed * WALK_SPEED_SCALE

    }

    override fun steer(
        settings: ClimbSettings,
        state: ClimbState,
        vehicle: PokemonEntity,
        driver: Player,
        input: RideSteerInput
    ) {
        // A and D turn the body round the surface it's on. The mouse only looks
        val heading = state.heading.get()
        val turnDegrees = driver.xxa * vehicle.runtime.resolveDouble(settings.handlingExpr) * input.deltaTime
        if (turnDegrees != 0.0 && heading.lengthSqr() > MIN_LENGTH_SQ) {
            // Positive round the normal turns left, the same way A pushes
            state.heading.set(rotateAround(heading, state.attachmentNormal.get(), Math.toRadians(turnDegrees)))
        }
        orientBody(state, input.controller, input.deltaTime)
    }

    /** Points the body along the heading with its up eased toward the drawn surface normal */
    private fun orientBody(state: ClimbState, controller: OrientationController, deltaTime: Double) {
        val target = state.visualUp.get()
        val current = state.renderUp.get().takeIf { it.lengthSqr() > MIN_LENGTH_SQ } ?: target
        val blend = 1.0 - (1.0 - UP_ALIGN_RATE_PER_TICK).pow(deltaTime * VANILLA_TICKS_PER_SECOND)
        val up = turnToward(current, target, blend, Math.toRadians(VISUAL_MAX_TURN_DEGREES_PER_SECOND) * deltaTime)
        state.renderUp.set(up)
        val forward = headingOn(state, up) ?: return
        val upF = up.toVector3f()
        val forwardF = forward.toVector3f()
        val right = Vector3f(forwardF).cross(upF)
        controller.updateOrientation { Matrix3f(right, upF, Vector3f(forwardF).negate()) }
    }

    /** [from] turned [share] of the way to [to] but never more than [maxRadians]. Copes with them pointing opposite ways */
    private fun turnToward(from: Vec3, to: Vec3, share: Double, maxRadians: Double): Vec3 {
        val fromF = from.toVector3f().normalize()
        val toF = to.toVector3f().normalize()
        val angle = acos(fromF.dot(toF).coerceIn(-1f, 1f).toDouble())
        val step = if (angle > MIN_LENGTH_SQ) min(share, maxRadians / angle) else share
        val turn = Quaternionf().rotationTo(fromF, toF)
        return Vec3(Quaternionf().slerp(turn, step.toFloat()).transform(fromF))
    }

    /** [vector] turned [radians] round [axis] by the right hand rule */
    private fun rotateAround(vector: Vec3, axis: Vec3, radians: Double): Vec3 {
        val c = cos(radians)
        val s = sin(radians)
        return vector.scale(c).add(axis.cross(vector).scale(s)).add(axis.scale(axis.dot(vector) * (1.0 - c)))
    }

    // Going round an edge is several moves in one tick so the server's straight line replay lands somewhere else
    override fun serverTrustsLanding(settings: ClimbSettings, state: ClimbState, vehicle: PokemonEntity) = true

    // Vanilla step up on the floor. Every other face steps over bumps in travel
    override fun maxUpStep(settings: ClimbSettings, state: ClimbState, vehicle: PokemonEntity): Float? {
        return if (isFloor(state.attachmentNormal.get())) (STEP_HEIGHT * max(1.0, vehicle.bbWidth.toDouble())).toFloat() else 0f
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
     * Sticks to one face at a time. W and S push along the body's heading and the face only changes when
     * walking head on into another one or walking off an outside edge. The floor steps up like vanilla, walls
     * and ceilings climb over bumps face by face. Nothing near the body pulls on it except the face it's on
     */
    override fun travel(settings: ClimbSettings, state: ClimbState, vehicle: PokemonEntity, driver: Player): Boolean {
        if (vehicle !is OrientationControllable) return false
        val controller = vehicle.orientationController
        val stepHeight = STEP_HEIGHT * max(1.0, vehicle.bbWidth.toDouble())
        val crouching = driver.isShiftKeyDown

        if (state.detachTicks.get() > 0) state.detachTicks.set(state.detachTicks.get() - 1)
        val canAttach = state.detachTicks.get() == 0

        val n = state.attachmentNormal.get()
        val onFloor = isFloor(n)
        val heading = flatten(state.heading.get(), n) ?: flatten(controller.forwardVector.toVec3d(), n) ?: perpendicularTo(n)
        if (DEBUG_LOG) {
            val last = state.debugLastPos.get()
            val jump = vehicle.position().subtract(last)
            if (last != Vec3.ZERO && jump.length() > DEBUG_MOVED_BETWEEN_TICKS) {
                LOGGER.info("[climb] moved between ticks by {} on {} supported={}", fmt(jump), fmt(n), state.supported.get())
            }
        }
        state.heading.set(heading)
        // Walking normally falls off edges. Crouching or being on a wall or ceiling holds on round them
        val holdsOnEdges = !onFloor || crouching
        val supported = state.supported.get()
        // What it's standing on before it moves, so an edge it walks off can be found from it
        val support = if (supported) supportBoxes(vehicle, n) else emptyList()

        val velocity = vehicle.deltaMovement
        // Push that settles at walk speed against the grip, v = push / (1 - grip)
        val along = heading.dot(velocity) * SURFACE_GRIP + driver.zza * getWalkSpeed(vehicle) * (1.0 - SURFACE_GRIP)
        var normal = n.dot(velocity) * VANILLA_VERTICAL_DRAG - if (onFloor) VANILLA_GRAVITY else WALL_STICK_FORCE

        // Leap away from the surface
        val jumpPressed = driver.jumping && !state.jumpHeld.get()
        state.jumpHeld.set(driver.jumping)
        var jumped = false
        if (jumpPressed && supported && settings.canJump.let { vehicle.runtime.resolveBoolean(it) }) {
            normal = sqrt(2.0 * VANILLA_GRAVITY * vehicle.runtime.resolveDouble(settings.jumpExpr) * JUMP_BLOCKS_PER_STAT)
            state.detachTicks.set(JUMP_DETACH_TICKS)
            jumped = true
        }

        // On a surface the velocity is only ever along the heading and the normal, so there's nothing sideways to drift with. In the air it's vanilla
        val motion = if (supported) {
            heading.scale(along).add(n.scale(normal))
        } else {
            Vec3(velocity.x * VANILLA_AIR_DRAG, velocity.y * VANILLA_VERTICAL_DRAG - VANILLA_GRAVITY, velocity.z * VANILLA_AIR_DRAG)
                .add(heading.scale(driver.zza * VANILLA_AIR_CONTROL))
        }

        val before = vehicle.position()
        vehicle.deltaMovement = motion
        vehicle.move(MoverType.SELF, motion)
        val moved = vehicle.position().subtract(before)

        if (supported) {
            // Keep the speed unless something stopped it, and don't keep pushing into the surface once it's on it
            val movedAlong = moved.dot(heading)
            val alongAfter = if (abs(movedAlong) + BLOCKED_EPSILON < abs(along)) movedAlong else along
            val normalAfter = if (normal < 0.0 && touching(vehicle, n, SUPPORT_GAP)) 0.0 else normal
            vehicle.deltaMovement = heading.scale(alongAfter).add(n.scale(normalAfter))
        }

        val moveDir = if (abs(along) > MIN_LENGTH_SQ) heading.scale(sign(along)) else heading
        var supportedNow = touching(vehicle, n, SUPPORT_GAP)

        // Walked head on into something too tall to step over so climb onto it. Shallower bumps just slide along it
        val enter = if (canAttach) blockingFace(motion, moved, n, moveDir) else null
        if (enter != null) {
            if (DEBUG_LOG) LOGGER.info("[climb] inside corner {} -> {} at {}", fmt(n), fmt(enter), fmt(vehicle.position()))
            changeFace(state, vehicle, n, enter, along)
            supportedNow = true
        } else if (!supportedNow && supported && !jumped && holdsOnEdges && canAttach) {
            // Walked off an outside edge. Crouching on the floor always goes over too, that's what it's for
            val edgePos = vehicle.position()
            val next = wrapOutsideEdge(vehicle, n, support, moveDir, motion.length() + EDGE_REACH_EXTRA)
            if (next != null) {
                if (DEBUG_LOG) LOGGER.info("[climb] outside edge {} -> {} from {} to {}", fmt(n), fmt(next), fmt(edgePos), fmt(vehicle.position()))
                changeFace(state, vehicle, n, next, along)
                supportedNow = true
            } else if (DEBUG_LOG) {
                LOGGER.info("[climb] outside edge FAILED on {} at {} moveDir={} motion={} box={}", fmt(n), fmt(edgePos), fmt(moveDir), fmt(motion), vehicle.boundingBox)
                logTouching(vehicle, stepHeight)
            }
        } else if (DEBUG_LOG && !supportedNow && supported) {
            LOGGER.info("[climb] let go on {} jumped={} holdsOnEdges={} canAttach={} crouching={}", fmt(n), jumped, holdsOnEdges, canAttach, crouching)
        }
        // Nothing to hold onto any more so fall like normal
        if (!supportedNow && !isFloor(state.attachmentNormal.get())) {
            if (DEBUG_LOG) {
                LOGGER.info("[climb] DETACH from {} at {} box={}", fmt(n), fmt(vehicle.position()), vehicle.boundingBox)
                logTouching(vehicle, stepHeight)
            }
            state.heading.set(flatten(heading, WORLD_UP) ?: flatten(n, WORLD_UP) ?: perpendicularTo(WORLD_UP))
            state.attachmentNormal.set(WORLD_UP)
        }

        state.supported.set(supportedNow)
        val face = state.attachmentNormal.get()
        state.visualUp.set(if (supportedNow) visualNormal(vehicle, face, state.heading.get(), state.visualUp.get()) else WORLD_UP)
        vehicle.setOnGround(supportedNow)
        if (supportedNow) vehicle.resetFallDistance()
        state.rideVelocity.set(vehicle.deltaMovement)
        if (DEBUG_LOG) state.debugLastPos.set(vehicle.position())
        return true
    }

    private fun logTouching(vehicle: PokemonEntity, stepHeight: Double) {
        for (axis in AXES) for (face in listOf(axis, axis.scale(-1.0))) {
            LOGGER.info("[climb]   face {} touching={} withinStep={}", fmt(face), touching(vehicle, face, SUPPORT_GAP), touching(vehicle, face, stepHeight))
        }
    }

    private fun fmt(v: Vec3) = "(%.3f, %.3f, %.3f)".format(v.x, v.y, v.z)

    /** The face that stopped the move along the surface if it was walked into close enough to head on, pointing back out of it */
    private fun blockingFace(motion: Vec3, moved: Vec3, n: Vec3, moveDir: Vec3): Vec3? {
        var best: Vec3? = null
        var bestDot = -ENTER_DOT
        for (axis in AXES) {
            if (abs(axis.dot(n)) > 0.5) continue
            val asked = axis.dot(motion)
            if (abs(asked) < BLOCKED_EPSILON || abs(axis.dot(moved) - asked) < BLOCKED_EPSILON) continue
            val face = axis.scale(-sign(asked))
            val dot = moveDir.dot(face)
            if (dot < bestDot) {
                bestDot = dot
                best = face
            }
        }
        return best
    }

    /**
     * Walked off an outside edge. Which edges it went over comes from where the hitbox ended up next to the blocks it
     * was standing on at the start of the tick, so it's the real edge whichever way it was heading. Drops just past it
     * and reaches straight back across each edge in turn, most along the way it was walking first, then across all of
     * them at once for a corner where it's clear of the block on both sides. This tick took it at most its own movement
     * past an edge so reaching back that far finds the face round it. Gives that face's normal, or puts everything back
     * and gives null if there isn't one
     */
    private fun wrapOutsideEdge(vehicle: PokemonEntity, n: Vec3, support: List<AABB>, moveDir: Vec3, reach: Double): Vec3? {
        val savedPos = vehicle.position()
        val savedMotion = vehicle.deltaMovement
        val savedOnGround = vehicle.onGround()
        val savedHorizontal = vehicle.horizontalCollision
        val savedVertical = vehicle.verticalCollision

        val box = vehicle.boundingBox
        val crossed = mutableListOf<Vec3>()
        for (block in support) for (axis in AXES) {
            if (abs(axis.dot(n)) > 0.5) continue
            val side = directionAxis(axis)
            if (box.min(side) >= block.max(side) - BLOCKED_EPSILON) crossed.add(axis)
            if (box.max(side) <= block.min(side) + BLOCKED_EPSILON) crossed.add(axis.scale(-1.0))
        }
        val faces = crossed.distinct().sortedByDescending { it.dot(moveDir) }
        val tries = faces.map { listOf(it) } + if (faces.size > 1) listOf(faces) else emptyList()
        for (group in tries) {
            vehicle.setPos(savedPos)
            slide(vehicle, n.scale(-EDGE_STEP_BACK))
            // Each axis gets the full reach so a corner reaches back as far on both sides
            slide(vehicle, group.fold(Vec3.ZERO) { back, face -> back.subtract(face.scale(reach)) })
            val landed = group.filter { touching(vehicle, it, SUPPORT_GAP) }.maxByOrNull { it.dot(moveDir) }
            if (DEBUG_LOG) LOGGER.info("[climb]   wrap across {} moved {} landed on {}", group.joinToString { fmt(it) }, fmt(vehicle.position().subtract(savedPos)), landed?.let { fmt(it) })
            if (landed != null) return landed
        }

        vehicle.setPos(savedPos)
        vehicle.deltaMovement = savedMotion
        vehicle.setOnGround(savedOnGround)
        vehicle.horizontalCollision = savedHorizontal
        vehicle.verticalCollision = savedVertical
        return null
    }

    /** Collision boxes of whatever the body is standing on, against the side facing away from [n] */
    private fun supportBoxes(vehicle: PokemonEntity, n: Vec3): List<AABB> {
        val slab = slabBeyond(vehicle.boundingBox, n, SUPPORT_GAP)
        return vehicle.level().getBlockCollisions(vehicle, slab).flatMap { it.toAabbs() }.filter { it.intersects(slab) }
    }

    private fun directionAxis(axis: Vec3): Direction.Axis = when {
        abs(axis.x) > 0.5 -> Direction.Axis.X
        abs(axis.y) > 0.5 -> Direction.Axis.Y
        else -> Direction.Axis.Z
    }
    /**
     * Moves the body by [delta] stopping at blocks and nothing else. No step up, which would climb straight back over
     * the edge it's reaching round, and none of move's fall or ground updates since this is only feeling for a face
     */
    private fun slide(vehicle: PokemonEntity, delta: Vec3) {
        val box = vehicle.boundingBox
        val level = vehicle.level()
        val allowed = Entity.collideBoundingBox(vehicle, delta, box, level, level.getEntityCollisions(vehicle, box.expandTowards(delta)))
        vehicle.setPos(vehicle.position().add(allowed))
    }

    /** Moves onto the face [to] from [from]. The heading tips over the edge between them and keeps its speed */
    private fun changeFace(state: ClimbState, vehicle: PokemonEntity, from: Vec3, to: Vec3, along: Double) {
        val turn = Quaternionf().rotationTo(from.toVector3f(), to.toVector3f())
        val heading = flatten(Vec3(turn.transform(state.heading.get().toVector3f())), to) ?: perpendicularTo(to)
        state.heading.set(heading)
        state.attachmentNormal.set(to)
        vehicle.deltaMovement = heading.scale(along)
    }

    /** True if there's something solid within [depth] of the hitbox on the side facing away from [normal] */
    private fun touching(vehicle: PokemonEntity, normal: Vec3, depth: Double): Boolean {
        return !vehicle.level().noCollision(vehicle, slabBeyond(vehicle.boundingBox, normal, depth))
    }

    /** The [depth] thick slab against [box] on the side facing away from [normal] */
    private fun slabBeyond(box: AABB, normal: Vec3, depth: Double): AABB = when {
        normal.x > 0.5 -> AABB(box.minX - depth, box.minY, box.minZ, box.minX, box.maxY, box.maxZ)
        normal.x < -0.5 -> AABB(box.maxX, box.minY, box.minZ, box.maxX + depth, box.maxY, box.maxZ)
        normal.y > 0.5 -> AABB(box.minX, box.minY - depth, box.minZ, box.maxX, box.minY, box.maxZ)
        normal.y < -0.5 -> AABB(box.minX, box.maxY, box.minZ, box.maxX, box.maxY + depth, box.maxZ)
        normal.z > 0.5 -> AABB(box.minX, box.minY, box.minZ - depth, box.maxX, box.maxY, box.minZ)
        else -> AABB(box.minX, box.minY, box.maxZ, box.maxX, box.maxY, box.maxZ + depth)
    }

    /**
     * Surface normal the body is drawn with. Reads the field on a grid under the body lifted off the surface, the way
     * the hoverboard reads it from its hover height. Up there every edge and step is rounded off by the lift, so a
     * one block step reads as a slope instead of a wall. The grid hangs off last tick's drawn up so it turns smoothly
     * through face changes, and only the part of each gradient along the heading counts so walls beside the body never
     * roll it. The face it's on pulls weakly underneath. Lift, spread and blend grow with the hitbox. Never tilts more
     * than [VISUAL_MAX_TILT_DEGREES] off the face it's on
     */
    private fun visualNormal(vehicle: PokemonEntity, n: Vec3, heading: Vec3, previous: Vec3): Vec3 {
        val box = vehicle.boundingBox
        // Mean of the hitbox's three sides
        val size = (box.xsize + box.ysize + box.zsize) / 3.0
        val lift = size * VISUAL_LIFT_SHARE
        val blend = size * VISUAL_BLEND_SHARE
        val up = previous.normalize()
        val across = heading.cross(n).normalize()
        val along = up.cross(across).normalize()
        // Middle of the underside, lifted off the surface
        val middle = box.center.add(up.scale(lift - halfWidthAlong(box, up)))
        val halfAlong = halfWidthAlong(box, along) * VISUAL_SPREAD_SHARE
        val halfAcross = halfWidthAlong(box, across) * VISUAL_SPREAD_SHARE
        val primitives = collectCollisionPrimitives(vehicle, box.inflate(lift + blend + max(halfAlong, halfAcross)))
        if (primitives.isEmpty()) return n

        val tuning = DistanceFieldTuning(smoothingRange = blend.toFloat() / SMOOTH_MIN_WIDTH_PER_RANGE)
        var sum = n.scale(VISUAL_FACE_PULL)
        for (i in 0 until VISUAL_GRID) for (j in 0 until VISUAL_GRID) {
            val point = middle.add(along.scale(gridStep(i) * halfAlong)).add(across.scale(gridStep(j) * halfAcross))
            val gradient = estimateGradient(primitives, point, tuning)
            sum = sum.add(gradient.subtract(across.scale(gradient.dot(across))))
        }
        if (sum.lengthSqr() < MIN_LENGTH_SQ) return n
        val normal = sum.normalize()
        if (normal.dot(n) >= VISUAL_MIN_UP_DOT) return normal
        val side = flatten(normal, n) ?: return n
        return n.scale(VISUAL_MIN_UP_DOT).add(side.scale(VISUAL_MAX_TILT_SIN))
    }

    /** Half the hitbox's width measured along [axis], for any direction */
    private fun halfWidthAlong(box: AABB, axis: Vec3): Double = (abs(axis.x) * box.xsize + abs(axis.y) * box.ysize + abs(axis.z) * box.zsize) * 0.5

    /** Where grid sample [index] sits across the hitbox, -1 to 1 */
    private fun gridStep(index: Int): Double = index * 2.0 / (VISUAL_GRID - 1) - 1.0

    private fun isFloor(n: Vec3) = n.y > 0.5

    /** Any direction along the face with normal [n] */
    private fun perpendicularTo(n: Vec3): Vec3 = n.cross(if (abs(n.y) < 0.5) WORLD_UP else Vec3(1.0, 0.0, 0.0)).normalize()

    /** [vector] with the part along [axis] taken out, or null if nothing's left */
    private fun flatten(vector: Vec3, axis: Vec3): Vec3? {
        val flat = vector.subtract(axis.scale(axis.dot(vector)))
        return if (flat.lengthSqr() > MIN_LENGTH_SQ) flat.normalize() else null
    }

    // The mouse only ever moves the look. A and D steer
    override fun consumeLook(settings: ClimbSettings, state: ClimbState, vehicle: PokemonEntity, input: RideLookInput) = RideLookTake.NONE

    // The look turns with the body, both when A and D steer and when it goes round onto another face
    override fun lookSettings(settings: ClimbSettings, state: ClimbState, vehicle: PokemonEntity) =
        RideLookSettings(maxYaw = vehicle.runtime.resolveFloat(settings.lookYawLimit))

    /**
     * Camera stands on one of the 6 cube sides and heads the way the body does. It only moves to the face the body
     * is really on, and only once the drawn body has turned to within [CAMERA_FACE_SWITCH_DEGREES] of it. Steps and
     * slopes change the face back and forth but the drawn body only leans partway, so the camera stays put
     */
    override fun cameraBase(settings: ClimbSettings, state: ClimbState, vehicle: PokemonEntity, context: RideCameraContext): Quaternionf {
        val camera = context.data as? ClimbCamera ?: ClimbCamera().also { context.data = it }
        val face = state.attachmentNormal.get()
        val surface = (state.renderUp.get().takeIf { it.lengthSqr() > MIN_LENGTH_SQ } ?: face).normalize()
        val previous = camera.face
        if (previous == null || (previous != face && angleBetween(surface, face) <= CAMERA_FACE_SWITCH_DEGREES)) {
            camera.face = face
        }
        val up = camera.face!!
        val forward = headingOn(state, up) ?: return if (camera.started) Quaternionf(camera.spring.quat) else context.defaultBase()
        val target = RideCameraContext.frameOf(forward.toVector3f(), up.toVector3f())
        if (!camera.started) {
            camera.spring.quat.set(target)
            camera.started = true
        } else if (context.frameSeconds > 0f) {
            simpleSpringDamperQuat(camera.spring, target, CAMERA_HALFLIFE, context.frameSeconds)
        }
        return Quaternionf(camera.spring.quat)
    }

    private fun angleBetween(a: Vec3, b: Vec3): Double = Math.toDegrees(acos(a.dot(b).coerceIn(-1.0, 1.0)))

    /**
     * The body's heading seen from a surface with normal [up] instead of the face it's really on. It's tipped over the
     * edge between the two the shortest way, so going diagonally up a riser still reads as going diagonally along the
     * ceiling it came from. Flattening it straight onto [up] would leave only the sideways part. Null if nothing's left
     */
    private fun headingOn(state: ClimbState, up: Vec3): Vec3? {
        val face = state.attachmentNormal.get()
        val heading = state.heading.get()
        val tipped = Vec3(Quaternionf().rotationTo(face.toVector3f().normalize(), up.toVector3f().normalize()).transform(heading.toVector3f()))
        return flatten(tipped, up)
    }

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

    // Climbing, all client only. The face the body is on, always one of the 6 axes
    var attachmentNormal = ridingState(Vec3(0.0, 1.0, 0.0), Side.CLIENT)
    var detachTicks = ridingState(0, Side.CLIENT)
    var jumpHeld = ridingState(false, Side.CLIENT)
    // Way W pushes, always along the face
    var heading = ridingState(Vec3.ZERO, Side.CLIENT)
    // Whether the body was on its face at the end of last tick
    var supported = ridingState(false, Side.CLIENT)
    // Surface normal the body is drawn with, and how far the drawn up has eased toward it
    var visualUp = ridingState(Vec3(0.0, 1.0, 0.0), Side.CLIENT)
    var renderUp = ridingState(Vec3.ZERO, Side.CLIENT)
    // Temporary, for DEBUG_LOG
    var debugLastPos = ridingState(Vec3.ZERO, Side.CLIENT)

    override fun encode(buffer: FriendlyByteBuf) {
        super.encode(buffer)
        buffer.writeBoolean(sprinting.get())
        buffer.writeBoolean(inAir.get())
    }

    override fun decode(buffer: FriendlyByteBuf) {
        super.decode(buffer)
        sprinting.set(buffer.readBoolean(), forced = true)
        inAir.set(buffer.readBoolean(), forced = true)
    }

    override fun reset() {
        super.reset()
        sprinting.set(false, forced = true)
        inAir.set(false, forced = true)
        attachmentNormal.set(Vec3(0.0, 1.0, 0.0), forced = true)
        detachTicks.set(0, forced = true)
        jumpHeld.set(false, forced = true)
        heading.set(Vec3.ZERO, forced = true)
        supported.set(false, forced = true)
        visualUp.set(Vec3(0.0, 1.0, 0.0), forced = true)
        renderUp.set(Vec3.ZERO, forced = true)
    }

    override fun copy() = ClimbState().also {
        it.rideVelocity.set(this.rideVelocity.get(), forced = true)
        it.stamina.set(this.stamina.get(), forced = true)
        it.sprinting.set(this.sprinting.get(), forced = true)
        it.inAir.set(this.inAir.get(), forced = true)
        it.attachmentNormal.set(this.attachmentNormal.get(), forced = true)
        it.detachTicks.set(this.detachTicks.get(), forced = true)
        it.jumpHeld.set(this.jumpHeld.get(), forced = true)
        it.heading.set(this.heading.get(), forced = true)
        it.supported.set(this.supported.get(), forced = true)
        it.visualUp.set(this.visualUp.get(), forced = true)
        it.renderUp.set(this.renderUp.get(), forced = true)
    }

    override fun shouldSync(previous: RidingBehaviourState): Boolean {
        if (previous !is ClimbState) return false
        if (previous.sprinting.get() != sprinting.get()) return true
        if (previous.inAir.get() != inAir.get()) return true
        return super.shouldSync(previous)
    }
}

/** Climb camera smoothing kept in the camera context between frames */
class ClimbCamera {
    var started = false
    // Cube side the camera stands on
    var face: Vec3? = null
    val spring = QuatSpring()
}
