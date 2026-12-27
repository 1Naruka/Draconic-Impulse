package com.draconicimpulse.mixin.client;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.client.DragonCameraAccess;
import com.draconicimpulse.client.DragonCameraDynamics;
import com.draconicimpulse.client.DragonCameraOverride;
import com.draconicimpulse.client.ShoulderSurfingCompat;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.DragonMath;
import com.draconicimpulse.entity.DragonSeats;
import com.draconicimpulse.entity.LightMounts;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

@Mixin(value = Camera.class, priority = 900)
public abstract class CameraMixin implements DragonCameraAccess {
    @Shadow
    @Final
    private Quaternionf rotation;

    @Shadow
    @Final
    private Vector3f forwards;

    @Shadow
    @Final
    private Vector3f up;

    @Shadow
    @Final
    private Vector3f left;

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Unique
    private boolean draconicimpulse$usingQuaternionCamera = false;

    @Unique
    private Vec3 draconicimpulse$expectedDragonCameraPos = null;

    @Override
    public void draconicimpulse$applyQuaternion(Quaternionf quat) {
        if (quat == null
                || !Float.isFinite(quat.x) || !Float.isFinite(quat.y)
                || !Float.isFinite(quat.z) || !Float.isFinite(quat.w)
                || quat.lengthSquared() <= 1.0E-8F) {
            return;
        }
        this.rotation.set(quat).normalize();
        this.forwards.set(0.0F, 0.0F, 1.0F).rotate(this.rotation);
        this.up.set(0.0F, 1.0F, 0.0F).rotate(this.rotation);
        this.left.set(1.0F, 0.0F, 0.0F).rotate(this.rotation);
    }

    @Override
    public boolean draconicimpulse$isUsingQuaternionCamera() {
        return this.draconicimpulse$usingQuaternionCamera;
    }

    @Override
    public void draconicimpulse$setUsingQuaternionCamera(boolean active) {
        this.draconicimpulse$usingQuaternionCamera = active;
    }

    @Override
    public Vec3 draconicimpulse$getExpectedDragonCameraPos() {
        return this.draconicimpulse$expectedDragonCameraPos;
    }

    @Override
    public void draconicimpulse$setExpectedDragonCameraPos(Vec3 pos) {
        this.draconicimpulse$expectedDragonCameraPos = pos;
    }

    @Inject(
            method = "setup(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/world/entity/Entity;ZZF)V",
            at = @At("TAIL")
    )
    private void draconicimpulse$setupDragonCamera(
            BlockGetter level,
            Entity entity,
            boolean detached,
            boolean thirdPersonReverse,
            float partialTick,
            CallbackInfo ci
    ) {
        this.draconicimpulse$usingQuaternionCamera = false;
        this.draconicimpulse$expectedDragonCameraPos = null;

        if (entity == null || !entity.isAlive() || (entity instanceof LivingEntity living && living.isDeadOrDying())) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (entity != mc.player) {
            return;
        }
        Camera camera = (Camera) (Object) this;
        if (!(IafCompat.asDragonObj(entity.getVehicle()) instanceof TamableAnimal dragon)
                || IafCompat.dragon(dragon).iaf$isModelDead()
                || !DragonSeats.isPlayerSeatPassenger(dragon, entity)) {
            if (detached && DraconicImpulseConfig.isLightMountFlightEffectsEnabled()
                    && LightMounts.isControlledLightMount(entity.getVehicle())) {
                float safePt = mc.getPartialTick();
                double distOff = DragonCameraDynamics.getInterpolatedLightDistanceOffset(safePt);
                double latOff = DragonCameraDynamics.getInterpolatedLightLateralOffset(safePt);
                double vertOff = DragonCameraDynamics.getInterpolatedLightVerticalOffset(safePt);
                if (thirdPersonReverse) {
                    latOff = -latOff * 0.35D;
                }
                if (Math.abs(distOff) > 1.0E-4D || Math.abs(latOff) > 1.0E-4D || Math.abs(vertOff) > 1.0E-4D) {
                    Vec3 basePos = camera.getPosition();
                    Vec3 desiredPos = basePos.add(
                            -this.forwards.x() * distOff + this.left.x() * latOff + this.up.x() * vertOff,
                            -this.forwards.y() * distOff + this.left.y() * latOff + this.up.y() * vertOff,
                            -this.forwards.z() * distOff + this.left.z() * latOff + this.up.z() * vertOff
                    );
                    Vec3 safePos = DragonCameraDynamics.clipCameraPosition(level, entity, basePos, desiredPos);
                    this.setPosition(safePos.x, safePos.y, safePos.z);
                }
            }
            return;
        }

        float safePartialTick = mc.getPartialTick();
        boolean firstPerson = !detached && mc.options.getCameraType().isFirstPerson();

        DragonCameraDynamics.alignOnPerspectiveSwitch(dragon, entity, firstPerson);
        if (ShoulderSurfingCompat.isActive()) {
            return;
        }

        Quaternionf camQuat = new Quaternionf();
        DragonCameraDynamics.computeDragonCameraOrientation(
                dragon,
                entity,
                firstPerson,
                thirdPersonReverse,
                safePartialTick,
                camQuat
        );
        this.draconicimpulse$applyQuaternion(camQuat);
        this.draconicimpulse$usingQuaternionCamera = true;

        if (firstPerson) {
            int seatIndex = Math.max(0, DragonSeats.getSeatIndex(dragon, entity));
            Vec3 basePos = DragonMath.computeFirstPersonCameraPos(dragon, seatIndex, safePartialTick);
            Vec3 localSway = DragonCameraDynamics.computeFirstPersonLocalSway(dragon, seatIndex, safePartialTick);

            Quaternionf bodyQuat = DragonMath.computeDragonBodyQuaternion(dragon, safePartialTick, 0.92F, 1.0F);
            Vector3f fwdV = new Vector3f(0.0F, 0.0F, 1.0F).rotate(bodyQuat);
            Vector3f upV = new Vector3f(0.0F, 1.0F, 0.0F).rotate(bodyQuat);
            Vector3f leftV = new Vector3f(1.0F, 0.0F, 0.0F).rotate(bodyQuat);

            Vec3 desiredPos = new Vec3(
                    basePos.x - leftV.x() * localSway.x + upV.x() * localSway.y + fwdV.x() * localSway.z,
                    basePos.y - leftV.y() * localSway.x + upV.y() * localSway.y + fwdV.y() * localSway.z,
                    basePos.z - leftV.z() * localSway.x + upV.z() * localSway.y + fwdV.z() * localSway.z
            );

            Vec3 safeAnchor = DragonMath.computeSpinePivotPos(dragon, safePartialTick);
            Vec3 safePos = DragonCameraDynamics.clipCameraPosition(
                    level, entity, safeAnchor, desiredPos, ClipContext.Block.COLLIDER);
            if (!safePos.equals(desiredPos)) {
                // Recover height lost against a wall without crossing the ceiling.
                Vec3 bodyUp = new Vec3(upV);
                double lostHeight = desiredPos.subtract(safePos).dot(bodyUp);
                Vec3 raisedPos = safePos.add(bodyUp.scale(lostHeight));
                safePos = DragonCameraDynamics.clipCameraPosition(
                        level, entity, safePos, raisedPos, ClipContext.Block.COLLIDER);
            }
            this.setPosition(safePos.x, safePos.y, safePos.z);
        } else if (camera.isDetached()) {
            DragonCameraOverride.positionThirdPersonCamera(camera, dragon, thirdPersonReverse, safePartialTick);
        }
        DragonCameraDynamics.applyMountedShake(this, camQuat, dragon, firstPerson, safePartialTick);
    }
}
