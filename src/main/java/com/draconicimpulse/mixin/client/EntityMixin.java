package com.draconicimpulse.mixin.client;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.client.ShoulderSurfingCompat;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.DragonFlightOrientationAccess;
import com.draconicimpulse.entity.DragonMath;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "turn(DD)V", at = @At("HEAD"), cancellable = true)
    private void draconicimpulse$freeFlightMouseTurn(double yRotDelta, double xRotDelta, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        Entity self = (Entity) (Object) this;
        if (self != mc.player || mc.isPaused() || !DraconicImpulseConfig.isFree360FlightEnabled()) {
            return;
        }
        if (!(IafCompat.asDragonObj(self.getVehicle()) instanceof TamableAnimal dragon)) {
            return;
        }
        if (!(dragon instanceof DragonFlightOrientationAccess orientation)) {
            return;
        }
        if (dragon.getControllingPassenger() != self) {
            return;
        }

        boolean airborne = (IafCompat.dragon(dragon).iaf$isFlying() || IafCompat.dragon(dragon).iaf$isHovering())
                && !dragon.onGround()
                && !dragon.isInWater()
                && !dragon.isInLava()
                && !IafCompat.dragon(dragon).iaf$isModelDead();
        if (!airborne || ShoulderSurfingCompat.isActive()) {
            return;
        }

        float deltaPitchDeg = (float) xRotDelta * 0.15F;
        float deltaYawDeg = (float) yRotDelta * 0.15F;

        orientation.draconicimpulse$applyMouseTurn(deltaYawDeg, deltaPitchDeg);

        // Keep vanilla yaw/pitch fields synchronized with the quaternion orientation
        // without 180-degree flips near vertical pitch.
        Quaternionf flightQ = new Quaternionf();
        orientation.draconicimpulse$getRawFlightOrientation(flightQ);
        float targetYaw = DragonMath.deriveContinuousYawDeg(flightQ, self.getYRot());
        float yawDiff = Mth.wrapDegrees(targetYaw - self.getYRot());
        self.setYRot(self.getYRot() + yawDiff);
        self.yRotO += yawDiff;

        Vector3f fwd = new Vector3f(0.0F, 0.0F, 1.0F).rotate(flightQ);
        float targetPitch = Mth.clamp(
                (float) (-Math.asin(Mth.clamp(fwd.y(), -1.0F, 1.0F)) * Mth.RAD_TO_DEG),
                -89.9F,
                89.9F
        );
        float pitchDiff = targetPitch - self.getXRot();
        self.setXRot(targetPitch);
        self.xRotO = Mth.clamp(self.xRotO + pitchDiff, -89.9F, 89.9F);

        if (self.getVehicle() != null) {
            self.getVehicle().onPassengerTurned(self);
        }
        ci.cancel();
    }
}
