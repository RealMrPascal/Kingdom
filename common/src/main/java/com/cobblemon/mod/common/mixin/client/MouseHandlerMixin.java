/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.mixin.client;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.OrientationControllable;
import com.cobblemon.mod.common.api.orientation.OrientationController;
import com.cobblemon.mod.common.api.riding.camera.RideLookInput;
import com.cobblemon.mod.common.api.riding.camera.RideLookSettings;
import com.cobblemon.mod.common.api.riding.camera.RideLookTake;
import com.cobblemon.mod.common.client.CobblemonClient;
import com.cobblemon.mod.common.client.keybind.keybinds.PartySendBinding;
import com.cobblemon.mod.common.client.keybind.keybinds.RidingFreelookBinding;
import com.cobblemon.mod.common.duck.RidePassenger;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokedex.scanner.PokedexUsageContext;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.Blaze3D;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.SmoothDouble;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.cobblemon.mod.common.client.gui.party.PartyTutorialToasts;

import static com.google.common.primitives.Floats.min;
import static net.minecraft.util.Mth.lerp;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    // Entity.turn scales mouse movement to degrees by this
    @Unique private static final float COBBLEMON$VANILLA_DEGREES_PER_MOUSE_UNIT = 0.15F;
    // Share of the look offset closed per second as it drifts back to centre. Raise to recentre faster
    @Unique private static final float COBBLEMON$LOOK_RECENTER_RATE = 5.0F;

    @Shadow private double accumulatedScrollY;
    @Shadow @Final private Minecraft minecraft;

    @Unique SmoothDouble xMouseSmoother = new SmoothDouble();
    @Unique SmoothDouble yMouseSmoother = new SmoothDouble();
    @Unique SmoothDouble pitchSmoother = new SmoothDouble();
    @Unique SmoothDouble rollSmoother = new SmoothDouble();
    @Unique SmoothDouble yawSmoother = new SmoothDouble();

    @Shadow @Final private SmoothDouble smoothTurnY;

    @Shadow @Final private SmoothDouble smoothTurnX;

    @Shadow private double accumulatedDX;

    @Shadow private double accumulatedDY;

    @Shadow private double lastHandleMovementTime;

    @Shadow public abstract boolean isMouseGrabbed();

    @Shadow protected abstract void turnPlayer(double movementTime);

    @Unique private double cobblemon$timeDelta;

    @Inject(
            method = "onScroll",
            at = @At(
                    value = "FIELD",
                    target="Lnet/minecraft/client/MouseHandler;accumulatedScrollY:D",
                    opcode = Opcodes.PUTFIELD,
                    ordinal = 2,
                    shift = At.Shift.BEFORE
            ),
            cancellable = true
    )
    public void cobblemon$scrollParty(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (PartySendBinding.INSTANCE.getWasDown()) {
            int i = (int) accumulatedScrollY;
            if (i > 0) {
                accumulatedScrollY -= i;
                CobblemonClient.INSTANCE.getStorage().shiftSelected(false);
                ci.cancel();
                PartySendBinding.INSTANCE.actioned();
                PartyTutorialToasts.INSTANCE.onHoldKeyScrollSwitchedSlot();
            } else if (i < 0) {
                accumulatedScrollY -= i;
                CobblemonClient.INSTANCE.getStorage().shiftSelected(true);
                ci.cancel();
                PartySendBinding.INSTANCE.actioned();
                PartyTutorialToasts.INSTANCE.onHoldKeyScrollSwitchedSlot();
            }
        }
    }

    @Inject(
        method = "onScroll",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Inventory;swapPaint(D)V"
        ),
        cancellable = true
    )
    public void cobblemon$doPokedexZoom(long window, double horizontal, double vertical, CallbackInfo ci) {
        PokedexUsageContext usageContext = CobblemonClient.INSTANCE.getPokedexUsageContext();
        if (usageContext.getScanningGuiOpen()) {
            usageContext.adjustZoom(vertical);
            ci.cancel();
        }
    }

    @WrapWithCondition(
            method = "turnPlayer",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"
            )
    )
    public boolean cobblemon$modifyRotation(
        LocalPlayer player,
        double cursorDeltaX,
        double cursorDeltaY,
        @Local(argsOnly = true) double d,
        @Local(argsOnly = true) double movementTime
    ) {
        PokedexUsageContext usageContext = CobblemonClient.INSTANCE.getPokedexUsageContext();
        boolean returnValue = true;
        if (usageContext.getScanningGuiOpen()) {
            this.smoothTurnY.reset();
            this.smoothTurnX.reset();
            var defaultSensitivity = this.minecraft.options.sensitivity().get() * 0.6 + 0.2;
            var spyglassSensitivity = Math.pow(defaultSensitivity, 3);
            var lookSensitivity = spyglassSensitivity * 8.0;
            var sensitivity = lerp(usageContext.getFovMultiplier(), spyglassSensitivity, lookSensitivity);
            var yRotationFlip = this.minecraft.options.invertYMouse().get() ? -1 : 1;
            player.turn(this.accumulatedDX * sensitivity, (this.accumulatedDY * sensitivity * yRotationFlip));
            returnValue = false;
        }

        var vehicle = player.getVehicle();
        if (!(vehicle instanceof PokemonEntity)) return returnValue;

        // Clamp player rotation if riding and the vehicle demands it
        if (player.isPassenger() && vehicle instanceof PokemonEntity pokeVehicle) {
            pokeVehicle.clampPassengerRotation(player);
        }

        // If the ride is not orientation controllable then return and perform the normal turnPlayer logic
        if (!(vehicle instanceof OrientationControllable controllableVehicle) || !controllableVehicle.getOrientationController().isActive()) {
            xMouseSmoother.reset();
            yMouseSmoother.reset();
            pitchSmoother.reset();
            rollSmoother.reset();
            yawSmoother.reset();
            return returnValue;
        }

        var vehicleController = controllableVehicle.getOrientationController();
        var pokemonVehicle = (PokemonEntity) vehicle;
        var playerRotater = (RidePassenger)player;
        float yawDelta = (float)cursorDeltaX * COBBLEMON$VANILLA_DEGREES_PER_MOUSE_UNIT;
        float pitchDelta = (float)cursorDeltaY * COBBLEMON$VANILLA_DEGREES_PER_MOUSE_UNIT;

        // Passengers only ever look around
        if (player.getControlledVehicle() == null) {
            cobblemon$addLook(player, yawDelta, pitchDelta);
            return false;
        }

        // The ride takes what it wants of the mouse to steer with and the rest moves the look. Freelook keeps it all for the look
        var lookInput = new RideLookInput(yawDelta, pitchDelta, playerRotater.cobblemon$getRideYRot(), playerRotater.cobblemon$getRideXRot());
        RideLookTake take = RidingFreelookBinding.INSTANCE.isDown() ? RideLookTake.NONE : pokemonVehicle.ifRidingAvailableSupply(RideLookTake.all(lookInput), (behaviour, settings, state) -> {
            return behaviour.consumeLook(settings, state, pokemonVehicle, lookInput);
        });
        float lookYaw = yawDelta - take.getYaw();
        float lookPitch = pitchDelta - take.getPitch();
        if (lookYaw != 0.0f || lookPitch != 0.0f) {
            cobblemon$addLook(player, lookYaw, lookPitch);
        }

        // Drift the look back to centre on the axes the ride steers with
        float recenter = min(COBBLEMON$LOOK_RECENTER_RATE * (float)movementTime, 1.0f);
        if (take.getRecenterYaw()) {
            playerRotater.cobblemon$setRideYRot(lerp(recenter, Mth.wrapDegrees(playerRotater.cobblemon$getRideYRot()), 0.0f));
        }
        if (take.getRecenterPitch()) {
            playerRotater.cobblemon$setRideXRot(lerp(recenter, Mth.wrapDegrees(playerRotater.cobblemon$getRideXRot()), 0.0f));
        }

        // Hand the ride its share back in mouse units since that's what rotationOnMouseXY is tuned for
        double rideDeltaX = yawDelta == 0.0f ? 0.0 : cursorDeltaX * (take.getYaw() / yawDelta);
        double rideDeltaY = pitchDelta == 0.0f ? 0.0 : cursorDeltaY * (take.getPitch() / pitchDelta);
        Vec3 angVecMouse = cobblemon$getRideMouseRotation(rideDeltaX, rideDeltaY, movementTime);

        // Perform Rotation using mouse influenced rotation deltas.
        vehicleController.rotate(
            (float) angVecMouse.x,
            (float) angVecMouse.y,
            (float) angVecMouse.z
        );

        // Gather and apply the current rotation deltas
        var angRot = cobblemon$getAngularVelocity(movementTime);

        // Apply smoothing if requested by the controller.
        if(cobblemon$shouldUseAngVelSmoothing()) {
            var yaw = yawSmoother.getNewDeltaValue(angRot.x * 0.5f, d);
            var pitch = pitchSmoother.getNewDeltaValue(angRot.y * 0.5f, d);
            var roll = rollSmoother.getNewDeltaValue(angRot.z * 0.5f, d);
            vehicleController.rotate((float) yaw, (float) pitch, (float) roll);
        }
        else {
            vehicleController.rotate((float) (angRot.x * 10 * d), (float) (angRot.y * 10 * d), (float) (angRot.z * 10 * d));
        }

        // The camera sets the player's rotation from the look every frame so vanilla turn would only get overwritten
        return false;
    }

    @Inject(method = "handleAccumulatedMovement", at = @At("HEAD"))
    private void cobblemon$maintainMovementWhenInScreens2(CallbackInfo ci) {
        double time = Blaze3D.getTime();
        cobblemon$timeDelta = time - this.lastHandleMovementTime;
    }

    @Inject(method = "handleAccumulatedMovement", at = @At("TAIL"))
    private void cobblemon$maintainMovementWhenInScreens(CallbackInfo ci) {
        if (minecraft.player == null) return;
        if (!(minecraft.player.getVehicle() instanceof OrientationControllable vehicleControllable)) return;
        if (!(vehicleControllable.getOrientationController() instanceof OrientationController vehicleController)) return;
        if (vehicleController.getOrientation() == null) return;
        if (minecraft.isPaused()) return;
        if (this.isMouseGrabbed()) return; // return if turnPlayer() has already run this pass

        this.turnPlayer(cobblemon$timeDelta);
    }

    @Unique
    private Vec3 cobblemon$getAngularVelocity(double deltaTime) {
        var player = minecraft.player;
        if (player == null) return Vec3.ZERO;
        if (!(player instanceof OrientationControllable)) return Vec3.ZERO;

        var playerVehicle = player.getVehicle();
        if (playerVehicle == null) return Vec3.ZERO;
        if (!(playerVehicle instanceof PokemonEntity pokemonEntity)) return Vec3.ZERO;
        return pokemonEntity.ifRidingAvailableSupply(Vec3.ZERO, (behaviour, settings, state) -> {
            return behaviour.angRollVel(settings, state, pokemonEntity, player, deltaTime);
        });
    }

    @Unique
    private Vec3 cobblemon$getRideMouseRotation(double mouseX, double mouseY, double deltaTime) {
        var player = minecraft.player;
        if (player == null) return Vec3.ZERO;
        var vehicle = player.getVehicle();
        if (vehicle == null) return Vec3.ZERO;
        if (!(vehicle instanceof PokemonEntity pokemonEntity)) return Vec3.ZERO;

        var invertYaw = Cobblemon.config.getInvertYaw();
        var invertPitch = Cobblemon.config.getInvertPitch();

        var xValue = mouseX * Cobblemon.config.getXAxisSensitivity();
        var yValue = mouseY * Cobblemon.config.getYAxisSensitivity();

        var swapXAndY = Cobblemon.config.getSwapXAndYAxes();

        var yaw = (swapXAndY ? yValue : xValue) * (invertYaw? -1.0f : 1.0f);

        var pitch = (swapXAndY ? xValue : yValue) * (invertPitch? -1.0f : 1.0f);

        var sensitivity = cobblemon$getRidingSensitivity();
        return pokemonEntity.ifRidingAvailableSupply(Vec3.ZERO, (behaviour, settings, state) -> {
            return behaviour.rotationOnMouseXY(
                    settings,
                    state,
                    pokemonEntity,
                    player,
                    pitch,
                    yaw,
                    yMouseSmoother,
                    xMouseSmoother,
                    sensitivity,
                    deltaTime
            );
        });
    }

    @Unique
    private double cobblemon$getRidingSensitivity() {
        var sensitivity = this.minecraft.options.sensitivity().get() * 0.6000000238418579 + 0.20000000298023224;
        return Math.pow(sensitivity, 3);
    }

    /** Moves the ride look by degrees within the ride's look limits. Same job as vanilla turn but on the look instead of the player. */
    @Unique
    private void cobblemon$addLook(LocalPlayer player, float yawDelta, float pitchDelta) {
        var playerRotater = (RidePassenger)player;
        var lookSettings = cobblemon$getLookSettings(player);
        playerRotater.cobblemon$setRideXRot(cobblemon$softClamp(playerRotater.cobblemon$getRideXRot(), pitchDelta, lookSettings.getMaxPitch()));
        playerRotater.cobblemon$setRideYRot(cobblemon$softClamp(playerRotater.cobblemon$getRideYRot(), yawDelta, lookSettings.getMaxYaw()));
        if (player.getVehicle() != null) {
            player.getVehicle().onPassengerTurned(player);
        }
    }

    /**
     * Moves an angle by delta while keeping it inside the limit. An angle already past the limit
     * (the base turning under a low carry look can put it there) isn't snapped back, it just can't go further out.
     */
    @Unique
    private static float cobblemon$softClamp(float angle, float delta, float limit) {
        float bound = Math.max(limit, Math.abs(angle));
        return Mth.clamp(angle + delta, -bound, bound);
    }

    @Unique
    private RideLookSettings cobblemon$getLookSettings(LocalPlayer player) {
        if (!(player.getVehicle() instanceof PokemonEntity pokemonEntity)) return RideLookSettings.DEFAULT;
        return pokemonEntity.ifRidingAvailableSupply(RideLookSettings.DEFAULT, (behaviour, settings, state) -> {
            return behaviour.lookSettings(settings, state, pokemonEntity);
        });
    }

    @Unique
    private boolean cobblemon$shouldUseAngVelSmoothing() {
        var player = minecraft.player;
        if (player == null) return true;

        var playerVehicle = player.getVehicle();
        if (playerVehicle == null) return true;
        if (!(playerVehicle instanceof PokemonEntity pokemonEntity)) return true;
        return pokemonEntity.ifRidingAvailableSupply(true, (behaviour, settings, state) -> {
            return behaviour.useAngVelSmoothing(settings, state, pokemonEntity);
        });
    }

}
