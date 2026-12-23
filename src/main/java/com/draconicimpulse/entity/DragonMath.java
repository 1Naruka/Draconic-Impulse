package com.draconicimpulse.entity;

import com.draconicimpulse.compat.iaf.IafCompat;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class DragonMath {
    // Matches RenderDragonBaseMixin spine rotation pivot (-0.73F * scale).
    public static final double SPINE_PIVOT_UP = 0.73D;

    private DragonMath() {
    }

    // World-space body quaternion in camera convention (+Z forward, +Y up, +X left).
    public static Quaternionf computeDragonBodyQuaternion(
            TamableAnimal dragon,
            float partialTick,
            float bankMultiplier,
            float barrelRollMultiplier
    ) {
        float bodyYaw = Mth.rotLerp(partialTick, dragon.yBodyRotO, dragon.yBodyRot);
        float dragonPitch = Mth.lerp(partialTick, IafCompat.dragon(dragon).iaf$getPrevDragonPitch(), IafCompat.dragon(dragon).iaf$getDragonPitch());

        Quaternionf baseQuat = new Quaternionf().rotationYXZ(
                -bodyYaw * Mth.DEG_TO_RAD,
                dragonPitch * Mth.DEG_TO_RAD,
                0.0F
        );

        if (!dragon.isInWater()
                && !dragon.isInLava()
                && dragon instanceof DragonFlightOrientationAccess orientation
                && orientation.draconicimpulse$isFreeFlightOrientationActive()) {
            float blend = Mth.clamp(orientation.draconicimpulse$getInterpolatedFreeFlightBlend(partialTick), 0.0F, 1.0F);
            if (blend > 0.001F) {
                Quaternionf bodyFlightQuat = new Quaternionf();
                orientation.draconicimpulse$getInterpolatedBodyOrientation(partialTick, bodyFlightQuat);
                if (blend >= 0.999F) {
                    baseQuat.set(bodyFlightQuat);
                } else {
                    baseQuat.slerp(bodyFlightQuat, blend);
                }
            }
        }

        float extraRollDeg = 0.0F;
        if (bankMultiplier != 0.0F && dragon instanceof DragonBankingAccess banking) {
            extraRollDeg += banking.draconicimpulse$getInterpolatedBankAngle(partialTick) * bankMultiplier;
        }
        if (barrelRollMultiplier != 0.0F && dragon instanceof DragonRollAccess roll) {
            extraRollDeg += roll.draconicimpulse$getInterpolatedRollAngle(partialTick) * barrelRollMultiplier;
        }
        if (Math.abs(extraRollDeg) > 0.001F) {
            baseQuat.rotateZ(extraRollDeg * Mth.DEG_TO_RAD);
        }

        return baseQuat.normalize();
    }

    public static Vec3 computeSpinePivotPos(TamableAnimal dragon, float partialTick) {
        double dragonX = Mth.lerp(partialTick, dragon.xo, dragon.getX());
        double dragonY = Mth.lerp(partialTick, dragon.yo, dragon.getY());
        double dragonZ = Mth.lerp(partialTick, dragon.zo, dragon.getZ());

        float scale = IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0F;
        float bodyYaw = Mth.rotLerp(partialTick, dragon.yBodyRotO, dragon.yBodyRot);
        float dragonPitch = Mth.lerp(partialTick, IafCompat.dragon(dragon).iaf$getPrevDragonPitch(), IafCompat.dragon(dragon).iaf$getDragonPitch());
        float yawRad = bodyYaw * Mth.DEG_TO_RAD;
        float pitchRad = dragonPitch * Mth.DEG_TO_RAD;

        double f0x = -Mth.sin(yawRad);
        double f0z = Mth.cos(yawRad);
        double sinP = Mth.sin(pitchRad);
        double cosP = Mth.cos(pitchRad);

        double spinePivotUp = SPINE_PIVOT_UP * scale;
        return new Vec3(
                dragonX + f0x * sinP * spinePivotUp,
                dragonY + cosP * spinePivotUp,
                dragonZ + f0z * sinP * spinePivotUp
        );
    }

    public static Vec3 computeSeatWorldPosition(TamableAnimal dragon, int seatIndex, float partialTick) {
        float scale = IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0F;
        Vec3 spineCenter = computeSpinePivotPos(dragon, partialTick);

        Quaternionf bodyQuat = computeDragonBodyQuaternion(dragon, partialTick, 1.0F, 1.0F);
        Vector3f fwdV = new Vector3f(0.0F, 0.0F, 1.0F).rotate(bodyQuat);
        Vector3f upV = new Vector3f(0.0F, 1.0F, 0.0F).rotate(bodyQuat);

        float airBlend = computeInterpolatedAirBlend(dragon, partialTick);
        float sitBlend = computeInterpolatedSitBlend(dragon, partialTick) * (1.0F - airBlend);
        double groundOrSitUp = Mth.lerp(sitBlend, 0.88D, 0.78D);
        double baseUp = Mth.lerp(airBlend, groundOrSitUp, 0.96D);

        double seatFwdScale;
        double seatUpAdjust;
        if (seatIndex <= 0) {
            seatFwdScale = 0.54D;
            seatUpAdjust = 0.0D;
        } else if (seatIndex == 1) {
            seatFwdScale = 0.14D;
            seatUpAdjust = -0.02D;
        } else {
            seatFwdScale = -0.22D;
            seatUpAdjust = -0.04D;
        }

        double upFromPivot = (baseUp + seatUpAdjust - SPINE_PIVOT_UP) * scale;
        double fwdDist = seatFwdScale * scale;

        return new Vec3(
                spineCenter.x + upV.x() * upFromPivot + fwdV.x() * fwdDist,
                spineCenter.y + upV.y() * upFromPivot + fwdV.y() * fwdDist,
                spineCenter.z + upV.z() * upFromPivot + fwdV.z() * fwdDist
        );
    }

    public static Vec3 computeFirstPersonCameraPos(TamableAnimal dragon, float partialTick) {
        return computeFirstPersonCameraPos(dragon, 0, partialTick);
    }

    public static Vec3 computeFirstPersonCameraPos(TamableAnimal dragon, int seatIndex, float partialTick) {
        float scale = IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0F;
        Vec3 spineCenter = computeSpinePivotPos(dragon, partialTick);

        Quaternionf bodyQuat = computeDragonBodyQuaternion(dragon, partialTick, 0.92F, 1.0F);
        Vector3f fwdV = new Vector3f(0.0F, 0.0F, 1.0F).rotate(bodyQuat);
        Vector3f upV = new Vector3f(0.0F, 1.0F, 0.0F).rotate(bodyQuat);

        float airBlend = computeInterpolatedAirBlend(dragon, partialTick);
        float sitBlend = computeInterpolatedSitBlend(dragon, partialTick) * (1.0F - airBlend);
        double groundOrSitUp = Mth.lerp(sitBlend, 1.00D, 0.92D);
        double baseUp = Mth.lerp(airBlend, groundOrSitUp, 1.06D);

        double baseFwd;
        double seatUpAdjust;
        if (seatIndex <= 0) {
            baseFwd = 0.54D;
            seatUpAdjust = 0.0D;
        } else if (seatIndex == 1) {
            baseFwd = 0.14D;
            seatUpAdjust = -0.02D;
        } else {
            baseFwd = -0.22D;
            seatUpAdjust = -0.04D;
        }

        double eyeClearance = 0.46D + scale * 0.04D;

        if (dragon instanceof DragonRollAccess roll && roll.draconicimpulse$isBarrelRolling()) {
            float p = Mth.clamp(Math.abs(roll.draconicimpulse$getInterpolatedRollAngle(partialTick)) / 360.0F, 0.0F, 1.0F);
            eyeClearance += Mth.sin(p * Mth.PI) * (0.20D + scale * 0.08D);
        }

        double upFromPivot = (baseUp + seatUpAdjust - SPINE_PIVOT_UP) * scale + eyeClearance;
        double fwdDist = baseFwd * scale;

        return new Vec3(
                spineCenter.x + upV.x() * upFromPivot + fwdV.x() * fwdDist,
                spineCenter.y + upV.y() * upFromPivot + fwdV.y() * fwdDist,
                spineCenter.z + upV.z() * upFromPivot + fwdV.z() * fwdDist
        );
    }

    public static Vec3 computeMountedMouthPosition(TamableAnimal dragon, Player rider, float partialTick) {
        Vec3 aimDir = DragonSpellOrigin.computeAimDirection(dragon, rider, null, partialTick);
        return DragonSpellOrigin.computeMouthPos(dragon, aimDir, partialTick);
    }

    public static float smoothstep(float x) {
        float c = Mth.clamp(x, 0.0F, 1.0F);
        return c * c * (3.0F - 2.0F * c);
    }

    public static float smoothstep(float edge0, float edge1, float x) {
        return smoothstep((x - edge0) / (edge1 - edge0));
    }

    // IaF prevAnimationProgresses indices: 0 = sitProgress, 2 = hoverProgress, 3 = flyProgress.
    public static float computeInterpolatedAirBlend(TamableAnimal dragon, float partialTick) {
        float curHover = IafCompat.dragon(dragon).iaf$getHoverProgress();
        float curFly = IafCompat.dragon(dragon).iaf$getFlyProgress();
        float hoverProg = Mth.lerp(partialTick, IafCompat.dragon(dragon).iaf$getPrevAnimProgress(2, curHover), curHover);
        float flyProg = Mth.lerp(partialTick, IafCompat.dragon(dragon).iaf$getPrevAnimProgress(3, curFly), curFly);
        float raw = Mth.clamp(Math.max(hoverProg, flyProg) / 20.0F, 0.0F, 1.0F);
        if (dragon instanceof DragonFlightAnimAccess anim) {
            raw = Math.max(raw, Mth.clamp(anim.draconicimpulse$getInterpolatedAirBlend(partialTick), 0.0F, 1.0F));
        }
        return smoothstep(raw);
    }

    public static float computeInterpolatedSitBlend(TamableAnimal dragon, float partialTick) {
        float curSit = IafCompat.dragon(dragon).iaf$getSitProgress();
        float sitProg = Mth.lerp(partialTick, IafCompat.dragon(dragon).iaf$getPrevAnimProgress(0, curSit), curSit);
        return smoothstep(sitProg / 20.0F);
    }
}
