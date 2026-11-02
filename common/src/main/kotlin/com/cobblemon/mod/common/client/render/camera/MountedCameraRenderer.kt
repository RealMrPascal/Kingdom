/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.render.camera

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.OrientationControllable
import com.cobblemon.mod.common.api.orientation.OrientationController
import com.cobblemon.mod.common.api.orientation.OrientationController.Companion.FORWARDS
import com.cobblemon.mod.common.api.orientation.OrientationController.Companion.LEFT
import com.cobblemon.mod.common.api.orientation.OrientationController.Companion.UP
import com.cobblemon.mod.common.api.riding.camera.RideLookSettings
import com.cobblemon.mod.common.client.MountedPokemonAnimationRenderController
import com.cobblemon.mod.common.client.entity.PokemonClientDelegate
import com.cobblemon.mod.common.client.render.models.blockbench.FloatingState
import com.cobblemon.mod.common.client.render.models.blockbench.PosableModel
import com.cobblemon.mod.common.client.render.models.blockbench.repository.VaryingModelRepository.getPoser
import com.cobblemon.mod.common.duck.CameraDuck
import com.cobblemon.mod.common.duck.GameRendererDuck
import com.cobblemon.mod.common.duck.RidePassenger
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.util.math.geometry.toRadians
import com.mojang.blaze3d.Blaze3D
import net.minecraft.client.Camera
import net.minecraft.client.CameraType
import net.minecraft.client.Minecraft
import net.minecraft.util.Mth
import net.minecraft.world.entity.Entity
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import org.joml.Matrix3f
import org.joml.Quaternionf
import org.joml.Vector3d
import org.joml.Vector3f
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sqrt
import kotlin.math.tan

object MountedCameraRenderer {
    private const val MIN_OFFSET_LENGTH = 1.0E-6
    // Below this the forward vector is pointing almost straight up or down so it has no usable yaw
    private const val MIN_HORIZONTAL_LENGTH_SQ = 1.0E-6f
    // Entity.turn clamps pitch to this
    private const val VANILLA_MAX_PITCH = 90f
    // Camera.getMaxZoom checks this far either side on each axis, so it reads a wall as hit if it starts closer than this
    private const val VANILLA_CAMERA_PROBE = 0.1
    // Distance in front of the camera vanilla starts drawing. GameRenderer.PROJECTION_Z_NEAR
    private const val VANILLA_NEAR_PLANE = 0.05
    // Longest step of the camera sweep. Lower follows the straight line more closely round corners but costs more
    private const val CAMERA_SWEEP_STEP = 0.25

    private var lastHandledRotationTime: Double = Double.MIN_VALUE
    private var frameTime: Double = 0.0

    private val state = RideCameraState()

    /** Drops all per ride camera state. Called whenever the camera isn't on a ride. */
    fun reset() = state.reset()

    /** Degrees to roll the first person hands this frame */
    fun getHandRoll(): Float = state.handRoll

    fun getCameraPosition(
        instance: Camera,
        driver: Entity,
        vehicle: Entity,
        thirdPersonReverse: Boolean,
        eyeHeight: Double,
        eyeHeightOld: Double
    ): Vec3? {
        if (vehicle !is PokemonEntity) {
            return null
        }
        val delegate = vehicle.delegate as? PokemonClientDelegate ?: return null

        val entityPos = Vec3(
            Mth.lerp(instance.partialTickTime.toDouble(), vehicle.xOld, vehicle.x),
            Mth.lerp(instance.partialTickTime.toDouble(), vehicle.yOld, vehicle.y),
            Mth.lerp(instance.partialTickTime.toDouble(), vehicle.zOld, vehicle.z)
        )

        // Sets up the pokemon's locators so when the camera and pokemon are calculated for rendering they use the same partialTickTime.
        MountedPokemonAnimationRenderController.setup(vehicle, instance.partialTickTime)
        val rollable = vehicle as OrientationControllable
        val vehicleController = rollable.getOrientationController()

        val state = FloatingState().also { it.currentAspects = vehicle.pokemon.aspects }
        val model = getPoser(vehicle.pokemon.species.resourceIdentifier, state)

        val locatorName = delegate.getSeatLocator(driver) ?: return null
        val locator = delegate.locatorStates[locatorName] ?: return null

        // Get additional offset from poser and add to the eyeHeight offset
        val currEyeHeight: Double = Mth.lerp(instance.partialTickTime.toDouble(), eyeHeightOld, eyeHeight)
        var offset = Vec3(0.0, currEyeHeight - (driver.bbHeight / 2), 0.0)
        var eyeOffset = Vec3(0.0, currEyeHeight - (driver.bbHeight / 2), 0.0)

        val isFirstPerson = Minecraft.getInstance().options.cameraType == CameraType.FIRST_PERSON

        eyeOffset = eyeOffset.add(getFirstPersonOffset(model, locatorName))
        // Get the offset based on first person, third person, or third person with view bobbing enabled from the posers.
        offset = offset.add(
            if (isFirstPerson) {
                getFirstPersonOffset(model, locatorName)
            } else /* if (Cobblemon.config.thirdPersonViewBobbing) */ {
                getThirdPersonOffset(thirdPersonReverse, model.thirdPersonCameraOffset, locatorName)
            } /* else {
                getThirdPersonOffset(thirdPersonReverse, model.thirdPersonCameraOffsetNoViewBobbing, locatorName)
            } */
        )

        val rotation =
            if (vehicleController.isActive()) vehicleController.getRenderOrientation(instance.partialTickTime)
            else Quaternionf()
                .rotateY((Math.PI.toFloat() - Mth.lerp(instance.partialTickTime, vehicle.yRotO, vehicle.yRot).toRadians()))

        offset = rotation.transform(Vector3d(offset.x, offset.y, offset.z)).let { Vec3(it.x, it.y, it.z) }
        eyeOffset = rotation.transform(Vector3d(eyeOffset.x, eyeOffset.y, eyeOffset.z)).let { Vec3(it.x, it.y, it.z) }

        val eyeLocatorOffset = Vec3(locator.matrix.getTranslation(Vector3f()))
        val eyePos = eyeLocatorOffset.add(entityPos)

        // Get the camera position before offsets are applied (which are done with maxZoom to account for clipping). If 3rd person viewbobbing is enabled or the player is
        // in first person then base the camera position off the seat locator offset
        val pos = /* if (isFirstPerson || Cobblemon.config.thirdPersonViewBobbing)  { */
                Vec3(locator.matrix.getTranslation(Vector3f()))
                    .add(entityPos)
        /* } else {
            val pokemonCenter = Vector3f(0f, driver.bbHeight/2, 0f)

            val pivotOffsets = model.thirdPersonPivotOffset
            val pivot = Vector3f(pokemonCenter)
            val locatorName = delegate.getSeatLocator(driver)
            if (pivotOffsets.containsKey(locatorName)) {
                pivot.add(rotation.transform(pivotOffsets[locatorName]!!.toVector3f()))
            }
            pivot.add(entityPos.toVector3f())
        } */

        val eyeOffsetDistance = eyeOffset.length()
        val eyeOffsetDirection = safeDirection(eyeOffset, eyeOffsetDistance)

        // Use getMaxZoom to calculate clipping
        val eyeMaxZoom: Double = getMaxZoom(eyeOffsetDistance, eyeOffsetDirection, eyePos, instance)

        val playerRotater = driver as RidePassenger
        playerRotater.`cobblemon$setRideEyePos`(eyeOffsetDirection.scale(eyeMaxZoom).add(eyePos))
        // The seat can swing into a wall round corners so clipping from it isn't safe. Come out from the hitbox instead
        return sweepFromBody(vehicle, entityPos, offset.add(pos), nearPlaneReach(instance))
    }

    /**
     * How far the corners of the near plane are from the camera. Walls closer than this get drawn through
     * at the edges of the screen, and it grows with the FOV and how wide the window is
     */
    private fun nearPlaneReach(instance: Camera): Double {
        val minecraft = Minecraft.getInstance()
        val fov = (minecraft.gameRenderer as GameRendererDuck).`cobblemon$getFov`(instance, instance.partialTickTime)
        val window = minecraft.window
        val aspect = window.width.toDouble() / max(1, window.height)
        val halfHeight = VANILLA_NEAR_PLANE * tan(Math.toRadians(fov) * 0.5)
        val halfWidth = halfHeight * aspect
        return sqrt(VANILLA_NEAR_PLANE * VANILLA_NEAR_PLANE + halfHeight * halfHeight + halfWidth * halfWidth)
    }

    /**
     * Slides a small box from the middle of the ride's hitbox out to [target] and returns where it ends up.
     * The hitbox never sits in blocks so this never starts inside a wall. The box is big enough that the near
     * plane can't reach a wall from its middle and vanilla's zoom clipping can't start inside one
     */
    private fun sweepFromBody(vehicle: Entity, lerpedPos: Vec3, target: Vec3, nearPlaneReach: Double): Vec3 {
        val level = vehicle.level()
        val halfSize = max(VANILLA_CAMERA_PROBE, nearPlaneReach)
        var start = lerpedPos.add(0.0, vehicle.bbHeight * 0.5, 0.0)
        // Lerping between ticks can cut across a corner the ride went round, so fall back to where it really is
        if (level.getBlockCollisions(null, AABB(start, start).inflate(halfSize)).any()) start = vehicle.boundingBox.center
        var box = AABB(start, start).inflate(halfSize)
        val path = target.subtract(start)
        // Small steps so it slides along the straight line instead of going one axis at a time
        val steps = max(1, ceil(path.length() / CAMERA_SWEEP_STEP).toInt())
        val step = path.scale(1.0 / steps)
        repeat(steps) {
            box = box.move(Entity.collideBoundingBox(null, step, box, level, emptyList()))
        }
        return box.center
    }

    // Return value is false if the vanilla camera rotations should be applied.
    fun setRotation(instance: Camera): Boolean {
        val cameraDuck = instance as CameraDuck
        state.handRoll = 0f

        // Calculate the current frametime
        val d = Blaze3D.getTime()
        frameTime = if (lastHandledRotationTime != Double.Companion.MIN_VALUE) d - lastHandledRotationTime else 0.0
        lastHandledRotationTime = d

        // Don't assume the camera to be attached to an entity. Ponder Scenes from create et.al. for example aren't.
        val vehicle: Entity? = cameraDuck.`cobblemon$getEntity`()?.vehicle ?: return false
        if (vehicle !is OrientationControllable) return false
        state.bindTo(vehicle.id)

        // If the current vehicle has no orientation then return and perform
        // vanilla camera rotations
        val vehicleController = vehicle.getOrientationController()
        if (vehicleController.orientation == null) return false

        // If the controller has been deactivated but the orientation isn't null yet
        // then perform transition from rolled ride/camera to vanilla
        if (!vehicleController.isActive() && vehicleController.orientation != null) {
            state.lookSeeded = false
            return applyTransitionRotation(vehicleController, instance)
        } else { // Otherwise perform cobblemon specific camera rotation and set transition helper variables
            applyCameraRotation(instance)
            state.returnTimer = 0f
            state.rollAngleStart = instance.rotation().getEulerAnglesYXZ(Vector3f()).z()
            return true
        }
    }

    fun applyCameraRotation(instance: Camera) {
        val cameraDuck = instance as CameraDuck

        val driver = cameraDuck.`cobblemon$getEntity`() ?: return
        val vehicle = driver.vehicle ?: return
        val controllableVehicle = vehicle as? OrientationControllable ?: return
        if (vehicle.getOrientationController().orientation == null || !controllableVehicle.getOrientationController().active) return

        // Grab the driver and vehicle orientation controllers.
        val vehicleController: OrientationController = controllableVehicle.getOrientationController()

        val isDriving = driver.controlledVehicle != null
        val ride = vehicle as? PokemonEntity

        val context = state.context
        context.update(
            vehicleController.orientation!!.normal(Matrix3f()).getNormalizedRotation(Quaternionf()),
            vehicleController.getRenderOrientation(instance.partialTickTime),
            isDriving,
            if (Minecraft.getInstance().isPaused) 0f else frameTime.toFloat(),
            instance.partialTickTime
        )
        // The ride picks what the camera hangs off. disableRoll still gets the last word below since it's the player's setting
        var newRotation = ride?.let { pokemon ->
            pokemon.ifRidingAvailableSupply<Quaternionf?>(null) { behaviour, settings, rideState ->
                behaviour.cameraBase(settings, rideState, pokemon, context)
            }
        } ?: context.defaultBase()

        // Unroll the current rotation if no roll is requested and not currently freelooking
        if (Cobblemon.config.disableRoll) {
            // Init the smooth rotation if it has not been set yet.
            if (state.smoothRotation == null) {
                state.smoothRotation = Quaternionf().set(instance.rotation())
            }
            val rideAngs = newRotation.getEulerAnglesYXZ(Vector3f())
            val cameraAngs = state.smoothRotation!!.getEulerAnglesYXZ(Vector3f())

            val degDiff = Mth.degreesDifference(
                Math.toDegrees(cameraAngs.y().toDouble()).toFloat(),
                Math.toDegrees(rideAngs.y().toDouble()).toFloat()
            )

            val pitchDeadzoneDeg = 15.0 // x degrees of deadzone about +-90 degrees of pitch.
            val pitchDeg = vehicleController.pitch
            // ConsiderPitch to be already 90 if within the deadzone around it.
            val cutoffPitch = min(1.0, (Mth.abs(pitchDeg) / (90.0f - pitchDeadzoneDeg))) * 90.0f * sign(pitchDeg)
            val lerpRateMod = Mth.cos(Math.toRadians(cutoffPitch).toFloat())

            // Apply smoothing from the cameras current yaw to the yaw of the velocity
            // vector of the ride

            // Some smoothing constant k. 0.0 when game is paused to prevent lerping when game isn't running.
            val k = if(Minecraft.getInstance().isPaused) 0.0f else 10.0f
            val smoothingFactor: Double = lerpRateMod * frameTime * k
            val newYaw = cameraAngs.y() + (Math.toRadians(degDiff.toDouble()) * smoothingFactor)

            val newPitch = Mth.lerp(
                frameTime * k,
                cameraAngs.x().toDouble(),
                rideAngs.x().toDouble()
            )

            //var newYaw = (float)Mth.lerp(smoothingFactor, cameraAngs.y(), rideAngs.y());
            val maxRoll = Math.toRadians(0.0) // idk wat possessed me to give this roll as a 'no roll camera'
            val newRoll = Mth.lerp(
                frameTime * k / 2.0,
                cameraAngs.z().toDouble(),
                0.0
            ).toFloat()

            // Set rotations
            val smoothedRot = Quaternionf().rotateYXZ(newYaw.toFloat(), newPitch.toFloat(), newRoll)
            state.smoothRotation?.set(smoothedRot)
            newRotation.set(smoothedRot)

        }

        // newRotation is the camera base from here on
        val playerRotater = driver as RidePassenger
        // First frame on a roll ride so carry over wherever the player was already looking
        if (!state.lookSeeded) {
            seedLook(driver, playerRotater, newRotation)
            state.lookSeeded = true
        } else {
            val lookSettings = ride?.let { pokemon ->
                pokemon.ifRidingAvailableSupply(RideLookSettings.DEFAULT) { behaviour, settings, rideState ->
                    behaviour.lookSettings(settings, rideState, pokemon)
                }
            } ?: RideLookSettings.DEFAULT
            val previousBase = context.previousBase
            // Full carry is exactly what the look angles already do so skip the work
            if (lookSettings.carry < RideLookSettings.FULL_CARRY && previousBase != null) {
                val oldYaw = playerRotater.`cobblemon$getRideYRot`()
                val oldPitch = playerRotater.`cobblemon$getRideXRot`()
                carryLook(playerRotater, previousBase, newRotation, lookSettings.carry)
                // The base turning drags the look along at its limits but never pushes it further out than it was
                playerRotater.`cobblemon$setRideYRot`(clampOutward(playerRotater.`cobblemon$getRideYRot`(), oldYaw, lookSettings.maxYaw))
                playerRotater.`cobblemon$setRideXRot`(clampOutward(playerRotater.`cobblemon$getRideXRot`(), oldPitch, lookSettings.maxPitch))
            }
        }
        context.finishFrame(newRotation)

        // Look sits on top of the base. Built straight as a quaternion so nothing round trips through euler angles
        val view = Quaternionf(newRotation).mul(lookRotation(playerRotater)).normalize()

        // Mirroring only flips the camera so the player still aims where they look
        val cameraRotation = if (Minecraft.getInstance().options.cameraType.isMirrored) Quaternionf(view).rotateY(Mth.PI) else view
        setCameraRotations(cameraRotation, instance, cameraDuck)
        lookAlong(driver, view)

        // Third person shows the player model which already leans with the ride
        context.updateView(view)
        if (Minecraft.getInstance().options.cameraType.isFirstPerson) {
            state.handRoll = ride?.let { pokemon ->
                pokemon.ifRidingAvailableSupply(0f) { behaviour, settings, rideState ->
                    behaviour.firstPersonHandRoll(settings, rideState, pokemon, context)
                }
            } ?: 0f
        }
    }

    /** Sets ride look angles so the view keeps pointing where [player] already looks once [base] takes over. */
    private fun seedLook(player: Entity, rotater: RidePassenger, base: Quaternionf) {
        val local = Quaternionf(base).invert().transform(player.calculateViewVector(player.xRot, player.yRot).toVector3f())
        setLookFromLocal(rotater, local)
    }

    /**
     * Turns the look by only [carry] of how far the base turned since last frame.
     * Whatever the look doesn't follow ends up as a change in the look angles instead.
     */
    private fun carryLook(rotater: RidePassenger, previousBase: Quaternionf, base: Quaternionf, carry: Float) {
        val worldLook = Quaternionf(previousBase).mul(lookRotation(rotater))
        val baseDelta = Quaternionf(base).mul(Quaternionf(previousBase).invert())
        Quaternionf().slerp(baseDelta, carry).mul(worldLook, worldLook)
        val local = Quaternionf(base).invert().transform(FORWARDS.rotate(worldLook, Vector3f()))
        setLookFromLocal(rotater, local)
    }

    /** Keeps [angle] within [limit] either side, or within [previous] if that was already further out */
    private fun clampOutward(angle: Float, previous: Float, limit: Float): Float {
        val bound = max(limit, abs(previous))
        return angle.coerceIn(-bound, bound)
    }

    /** Look as a rotation relative to the base. */
    private fun lookRotation(rotater: RidePassenger): Quaternionf = Quaternionf().rotationYXZ(
        -Mth.DEG_TO_RAD * rotater.`cobblemon$getRideYRot`(),
        -Mth.DEG_TO_RAD * rotater.`cobblemon$getRideXRot`(),
        0.0f
    )

    /** Look angles that point along [local], a direction in the base's frame. Inverse of [lookRotation]. */
    private fun setLookFromLocal(rotater: RidePassenger, local: Vector3f) {
        rotater.`cobblemon$setRideXRot`(-asin(local.y.coerceIn(-1f, 1f)) * Mth.RAD_TO_DEG)
        rotater.`cobblemon$setRideYRot`(atan2(local.x, -local.z) * Mth.RAD_TO_DEG)
    }

    /**
     * Points [player] along [view] so picking, bows and other clients follow the camera.
     * Yaw stays continuous so partial tick lerps never sweep through a 360 wrap.
     */
    private fun lookAlong(player: Entity, view: Quaternionf) {
        val forward = FORWARDS.rotate(view, Vector3f())
        val pitch = pitchOf(forward)
        val yaw = player.yRot + Mth.wrapDegrees(yawOf(forward, player.yRot) - player.yRot)
        // Shift the old values by the same amount like vanilla turn does so the lerped view vector doesn't trail a tick behind
        player.xRotO = Mth.clamp(player.xRotO + pitch - player.xRot, -VANILLA_MAX_PITCH, VANILLA_MAX_PITCH)
        player.yRotO += yaw - player.yRot
        player.xRot = pitch
        player.yRot = yaw
    }

    /** Vanilla style pitch in degrees for a forward vector. */
    private fun pitchOf(forward: Vector3f): Float = -asin(forward.y.coerceIn(-1f, 1f)) * Mth.RAD_TO_DEG

    /** Vanilla style yaw in degrees for a forward vector, or [fallback] when looking straight up or down. */
    private fun yawOf(forward: Vector3f, fallback: Float): Float {
        if (forward.x * forward.x + forward.z * forward.z < MIN_HORIZONTAL_LENGTH_SQ) return fallback
        return atan2(-forward.x, forward.z) * Mth.RAD_TO_DEG
    }

    private fun applyTransitionRotation(
        vehicleController: OrientationController,
        instance: Camera
    ): Boolean {
        val cameraDuck = instance as CameraDuck
        val entity = cameraDuck.`cobblemon$getEntity`()!!
        // If the transition has just started then
        if (state.returnTimer == 0f) {
            resetDriverRotations(instance, entity)
        }

        if (state.returnTimer < 1f) {
            // Rotation is taken from entity since we no longer handle mouse ourselves
            // Stops a period of time when you can't input anything.
            val interpolatedRoll = Mth.lerp(state.returnTimer, state.rollAngleStart, 0.0f)
            val pitch = Math.toRadians(-entity.xRot.toDouble()).toFloat()
            val yaw = Math.toRadians((180 - entity.yRot).toDouble()).toFloat()

            val interRot = Quaternionf()
            interRot.rotationYXZ(yaw, pitch, interpolatedRoll)

            setCameraRotations(interRot, instance, cameraDuck)

            if (state.rollAngleStart == 0f) {
                state.rollAngleStart = 1f
                vehicleController.reset()
                resetDriverRotations(instance, entity)
                return false
            }
            state.returnTimer += instance.partialTickTime * (1.0f / 20.0f)
            return true
        } else {
            state.returnTimer = 1f
            vehicleController.reset()
            resetDriverRotations(instance, entity)
            return false
        }
    }

    fun resetDriverRotations(
        instance: Camera,
        driver: Entity,
    ) {
        val eulerAngs = Quaternionf(instance.rotation()).getEulerAnglesYXZ(Vector3f())
        val playerRotater = driver as RidePassenger
        // Backticks because kotlin explodes otherwise due to syntax
        playerRotater.`cobblemon$setRideXRot`(-eulerAngs.x() * Mth.RAD_TO_DEG)
        playerRotater.`cobblemon$setRideYRot`(180.0f - (eulerAngs.y() * Mth.RAD_TO_DEG))
    }


    private fun getThirdPersonOffset(
        thirdPersonReverse: Boolean,
        cameraOffsets: Map<String, Vec3>,
        locatorName: String,
    ): Vec3 {
        val offset = if (thirdPersonReverse && cameraOffsets.containsKey(locatorName + "_reverse")) {
            cameraOffsets[locatorName + "_reverse"]!!
        } else if (thirdPersonReverse && cameraOffsets.containsKey("seat_default_reverse")) {
            cameraOffsets["seat_default_reverse"]!!
        } else if (cameraOffsets.containsKey(locatorName)) {
            cameraOffsets[locatorName]!!
        } else if (cameraOffsets.containsKey("seat_default")) {
            cameraOffsets["seat_default"]!!
        } else {
            Vec3.ZERO
        }

        return if (thirdPersonReverse) offset.multiply(1.0, 1.0, -1.0) else offset
    }

    private fun getFirstPersonOffset(model: PosableModel, locatorName: String): Vec3 {
        val cameraOffsets = model.firstPersonCameraOffset

        return if (cameraOffsets.containsKey(locatorName)) {
            cameraOffsets[locatorName]!!
        } else if (cameraOffsets.containsKey("seat_default")) {
            cameraOffsets["seat_default"]!!
        } else {
            Vec3.ZERO
        }
    }


    /** Unit direction of [offset], or zero when it's too short to have one (avoids NaN from 0 / 0). */
    private fun safeDirection(offset: Vec3, length: Double): Vec3 =
        if (length > MIN_OFFSET_LENGTH) offset.scale(1 / length) else Vec3.ZERO

    private fun getMaxZoom(maxZoom: Double, directionVector: Vec3, positionVector: Vec3, instance: Camera): Double {
        var maxZoom = maxZoom
        for (i in 0 .. 7) {
            val g = ((i and 1) * 2 - 1).toFloat()
            val h = ((i shr 1 and 1) * 2 - 1).toFloat()
            val j = ((i shr 2 and 1) * 2 - 1).toFloat()
            val vec3 = positionVector.add((g * 0.1f).toDouble(), (h * 0.1f).toDouble(), (j * 0.1f).toDouble())
            val vec32 = vec3.add(directionVector.scale(maxZoom))
            val level = (instance as CameraDuck).`cobblemon$getLevel`()
            val hitResult: HitResult = level.clip(
                ClipContext(
                    vec3,
                    vec32,
                    ClipContext.Block.VISUAL,
                    ClipContext.Fluid.NONE,
                    instance.entity
                )
            )
            if (hitResult.type != HitResult.Type.MISS) {
                val k = hitResult.getLocation().distanceToSqr(positionVector)
                if (k < Mth.square(maxZoom)) {
                    maxZoom = sqrt(k)
                }
            }
        }

        return maxZoom
    }

    private fun setCameraRotations(rotation: Quaternionf, instance: Camera, duck: CameraDuck) {
        val cameraRotation = instance.rotation().set(rotation).normalize()
        FORWARDS.rotate(cameraRotation, duck.`cobblemon$getForwards`())
        UP.rotate(cameraRotation, duck.`cobblemon$getUp`())
        LEFT.rotate(cameraRotation, duck.`cobblemon$getLeft`())

        // Same yaw and pitch convention vanilla setRotation stores since vanilla reads these back
        val forward = duck.`cobblemon$getForwards`()
        duck.`cobblemon$setXRot`(pitchOf(forward))
        duck.`cobblemon$setYRot`(yawOf(forward, duck.`cobblemon$getYRot`()))
    }
}