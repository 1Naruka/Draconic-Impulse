package com.draconicimpulse.client;

import com.draconicimpulse.DraconicImpulse;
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
        Minecraft mc = Minecraft.getInstance();
        Camera camera = event.getCamera();
        CameraType cameraType = mc.options.getCameraType();
        if (cameraType.isFirstPerson() || mc.player == null || camera.getEntity() != mc.player
                || !mc.player.isAlive() || mc.player.isDeadOrDying()) {
            return;
        }
        TamableAnimal dragon = IafCompat.asDragon(mc.player.getVehicle());
        if (dragon == null
                || IafCompat.dragon(dragon).iaf$isModelDead()
                || !DragonSeats.isPlayerSeatPassenger(dragon, mc.player)) {
            return;
        }

        float partialTick = mc.getPartialTick();
        boolean frontView = cameraType == CameraType.THIRD_PERSON_FRONT;
        CameraAccessor camAccess = (CameraAccessor) camera;
        IafDragon dragonData = IafCompat.dragon(dragon);

        // Reuse quaternion set by CameraMixin; only compute here if bypassed.
        if (camera instanceof DragonCameraAccess camQuatAccess && !camQuatAccess.draconicimpulse$isUsingQuaternionCamera()) {
            DragonCameraDynamics.alignOnPerspectiveSwitch(dragon, mc.player, false);
            Quaternionf camQuat = new Quaternionf();
            DragonCameraDynamics.computeDragonCameraOrientation(
                    dragon,
                    mc.player,
                    false,
                    frontView,
                    partialTick,
                    camQuat
            );
            camQuatAccess.draconicimpulse$applyQuaternion(camQuat);
            camQuatAccess.draconicimpulse$setUsingQuaternionCamera(true);
        }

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
        double targetDistance = Math.max(minDistance, baseDistance + springDist);

        // Raycast from anchorPos with vanilla Camera.getMaxZoom first so wall collision and zoom hooks stay intact.
        camAccess.draconicimpulse$setPosition(anchorPos.x, anchorPos.y, anchorPos.z);
        double clippedDistance = camAccess.draconicimpulse$getMaxZoom(targetDistance);

        Vector3f camFwd = camera.getLookVector();
        Vector3f camUp = camera.getUpVector();
        Vector3f camLeft = camera.getLeftVector();

        Vec3 desiredPos = anchorPos.add(
                -camFwd.x() * clippedDistance + camUp.x() * springVert + camLeft.x() * springLat,
                -camFwd.y() * clippedDistance + camUp.y() * springVert + camLeft.y() * springLat,
                -camFwd.z() * clippedDistance + camUp.z() * springVert + camLeft.z() * springLat
        );

        Vec3 safePos = (Math.abs(springVert) > 1.0E-4D || Math.abs(springLat) > 1.0E-4D)
                ? DragonCameraDynamics.clipCameraPosition(camAccess.draconicimpulse$getLevel(), mc.player, anchorPos, desiredPos)
                : desiredPos;
        camAccess.draconicimpulse$setPosition(safePos.x, safePos.y, safePos.z);
    }
}
