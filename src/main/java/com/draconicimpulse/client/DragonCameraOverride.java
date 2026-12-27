package com.draconicimpulse.client;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafDragon;
import com.draconicimpulse.entity.DragonFlightOrientationAccess;
import com.draconicimpulse.entity.DragonMath;
import com.draconicimpulse.entity.DragonRescueAccess;
import com.draconicimpulse.entity.DragonSeats;
import com.draconicimpulse.mixin.client.CameraAccessor;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DraconicImpulse.MODID, value = Dist.CLIENT)
public final class DragonCameraOverride {
    private DragonCameraOverride() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void applyThirdPersonDragonCamera(ViewportEvent.ComputeCameraAngles event) {
        Camera camera = event.getCamera();
        if (!(camera instanceof DragonCameraAccess camQuatAccess)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        CameraType cameraType = mc.options.getCameraType();
        if (!camera.isDetached() || mc.player == null || camera.getEntity() != mc.player
                || !mc.player.isAlive() || mc.player.isDeadOrDying()) {
            return;
        }
        TamableAnimal dragon = IafCompat.asDragon(mc.player.getVehicle());
        if (dragon == null
                || IafCompat.dragon(dragon).iaf$isModelDead()
                || !DragonSeats.isPlayerSeatPassenger(dragon, mc.player)) {
            return;
        }
        if (ShoulderSurfingCompat.isActive()) {
            double extra = DraconicImpulseConfig.getDragonCameraDistance();
            if (extra > 0.0D) {
                CameraAccessor camAccess = (CameraAccessor) camera;
                camAccess.draconicimpulse$move(-camAccess.draconicimpulse$getMaxZoom(extra), 0.0D, 0.0D);
            }
            return;
        }

        float partialTick = mc.getPartialTick();
        boolean frontView = cameraType == CameraType.THIRD_PERSON_FRONT;
        if (camQuatAccess.draconicimpulse$isUsingQuaternionCamera()) {
            Vec3 expectedPos = camQuatAccess.draconicimpulse$getExpectedDragonCameraPos();
            if (expectedPos == null || camera.getPosition().distanceToSqr(expectedPos) > 1.0E-6D) {
                positionThirdPersonCamera(camera, dragon, frontView, partialTick);
            }
            return;
        }

        DragonCameraDynamics.alignOnPerspectiveSwitch(dragon, mc.player, false);
        Quaternionf camQuat = new Quaternionf();
        DragonCameraDynamics.computeDragonCameraOrientation(dragon, mc.player, false, frontView, partialTick, camQuat);
        camQuatAccess.draconicimpulse$applyQuaternion(camQuat);
        camQuatAccess.draconicimpulse$setUsingQuaternionCamera(true);
        positionThirdPersonCamera(camera, dragon, frontView, partialTick);
        DragonCameraDynamics.applyMountedShake(camQuatAccess, camQuat, dragon, false, partialTick);
    }

    public static void positionThirdPersonCamera(Camera camera, TamableAnimal dragon, boolean frontView, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        CameraAccessor camAccess = (CameraAccessor) camera;
        IafDragon dragonData = IafCompat.dragon(dragon);
        float scale = dragonData.iaf$getRenderSize() / 3.0F;
        Vec3 spinePivot = DragonMath.computeSpinePivotPos(dragon, partialTick);

        Quaternionf bodyQuat = DragonMath.computeDragonBodyQuaternion(dragon, partialTick, 0.35F, 0.0F);
        Vector3f bodyFwd = new Vector3f(0.0F, 0.0F, 1.0F).rotate(bodyQuat);
        Vector3f bodyUp = new Vector3f(0.0F, 1.0F, 0.0F).rotate(bodyQuat);

        float inversion = (dragon instanceof DragonFlightOrientationAccess orientation)
                ? orientation.draconicimpulse$getInversionFactor(partialTick)
                : 0.0F;

        int seatIndex = Math.max(0, DragonSeats.getSeatIndex(dragon, mc.player));
        float airBlend = DragonMath.computeInterpolatedAirBlend(dragon, partialTick);
        float sitBlend = DragonMath.computeInterpolatedSitBlend(dragon, partialTick) * (1.0F - airBlend);
        double poseUp = Mth.lerp(airBlend, Mth.lerp(sitBlend, 0.14D, 0.06D), 0.20D);
        double seatUpAdj = seatIndex <= 0 ? 0.0D : (seatIndex == 1 ? -0.02D : -0.04D);
        double baseUpOffset = (poseUp + seatUpAdj) * scale + (0.48D + scale * 0.06D) * (1.0D - inversion * 0.35D);
        if (frontView) {
            baseUpOffset += 0.18D + scale * 0.10D;
        }
        if (seatIndex == 0 && dragon instanceof DragonRescueAccess rescue && rescue.draconicimpulse$isRescueSeatingActive()) {
            baseUpOffset += rescue.draconicimpulse$getInterpolatedRescueSeatOffsetY(partialTick) * 0.55D;
        }
        double pivotFwdDist = (seatIndex == 0 ? 0.14D : (seatIndex == 1 ? -0.08D : -0.32D)) * scale;

        Vec3 anchorPos = new Vec3(
                spinePivot.x + bodyUp.x() * baseUpOffset + bodyFwd.x() * pivotFwdDist,
                spinePivot.y + bodyUp.y() * baseUpOffset + bodyFwd.y() * pivotFwdDist,
                spinePivot.z + bodyUp.z() * baseUpOffset + bodyFwd.z() * pivotFwdDist
        );
        if (!frontView) {
            double backLift = DragonCameraDynamics.getInterpolatedBackLift(partialTick);
            if (backLift > 1.0E-4D) {
                // Clip upward before getMaxZoom so the raised pivot never enters low ceilings.
                anchorPos = DragonCameraDynamics.clipCameraPosition(
                        camAccess.draconicimpulse$getLevel(),
                        mc.player,
                        anchorPos,
                        anchorPos.add(0.0D, backLift, 0.0D)
                );
            }
        }

        double baseDistance = IafCompat.getDragonCameraBaseDistance(frontView, scale);
        double springDist = DragonCameraDynamics.getInterpolatedDistanceOffset(partialTick);
        double springLat = DragonCameraDynamics.getInterpolatedLateralOffset(partialTick);
        double springVert = DragonCameraDynamics.getInterpolatedVerticalOffset(partialTick);

        if (frontView) {
            springLat = -springLat * 0.35D;
        }

        double minDistance = frontView ? (3.6D + scale * 1.45D) : (2.4D + scale * 0.55D);
        double targetDistance = Math.max(minDistance, baseDistance + springDist)
                + DraconicImpulseConfig.getDragonCameraDistance();
        if (Math.abs(springLat) > 1.0E-4D || Math.abs(springVert) > 1.0E-4D) {
            Vector3f camUp = camera.getUpVector();
            Vector3f camLeft = camera.getLeftVector();
            Vec3 offsetPos = anchorPos.add(
                    camUp.x() * springVert + camLeft.x() * springLat,
                    camUp.y() * springVert + camLeft.y() * springLat,
                    camUp.z() * springVert + camLeft.z() * springLat
            );
            anchorPos = DragonCameraDynamics.clipCameraPosition(
                    camAccess.draconicimpulse$getLevel(), mc.player, anchorPos, offsetPos);
        }
        camAccess.draconicimpulse$setPosition(anchorPos.x, anchorPos.y, anchorPos.z);
        camAccess.draconicimpulse$move(-camAccess.draconicimpulse$getMaxZoom(targetDistance), 0.0D, 0.0D);
        if (camera instanceof DragonCameraAccess camQuatAccess) {
            camQuatAccess.draconicimpulse$setExpectedDragonCameraPos(camera.getPosition());
        }
    }
}
