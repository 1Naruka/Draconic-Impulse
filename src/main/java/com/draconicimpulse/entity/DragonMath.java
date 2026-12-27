package com.draconicimpulse.entity;

import com.draconicimpulse.compat.iaf.IafCompat;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class DragonMath {
    // Matches RenderDragonBaseMixin spine rotation pivot (-0.73F * scale).
    public static final double SPINE_PIVOT_UP = 0.73D;

    private DragonMath() {
    }

    public static Quaternionf computeBaseBodyQuaternion(TamableAnimal dragon, float partialTick) {
        float bodyYaw = Mth.rotLerp(partialTick, dragon.yBodyRotO, dragon.yBodyRot);
        float dragonPitch = Mth.lerp(partialTick, IafCompat.dragon(dragon).iaf$getPrevDragonPitch(), IafCompat.dragon(dragon).iaf$getDragonPitch());
        return new Quaternionf().rotationYXZ(-bodyYaw * Mth.DEG_TO_RAD, dragonPitch * Mth.DEG_TO_RAD, 0.0F);
    }

    public static float deriveContinuousYawDeg(Quaternionf orientation, float currentYawDeg) {
        Vector3f fwd = new Vector3f(0.0F, 0.0F, 1.0F).rotate(orientation);
        Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F).rotate(orientation);
        Vector3f left = new Vector3f(1.0F, 0.0F, 0.0F).rotate(orientation);

        float fwdHoriz = Mth.sqrt(fwd.x() * fwd.x() + fwd.z() * fwd.z());
        float leftHoriz = Mth.sqrt(left.x() * left.x() + left.z() * left.z());

        float fwdWeight = smoothstep(0.30F, 0.60F, fwdHoriz) * smoothstep(0.05F, 0.35F, up.y());
        float wingWeight = smoothstep(0.35F, 0.65F, leftHoriz) * (1.0F - fwdWeight);
        if (fwdWeight + wingWeight < 0.05F) {
            return currentYawDeg;
        }

        float dx = 0.0F;
        float dz = 0.0F;
        if (fwdHoriz > 1.0E-4F) {
            dx += (fwd.x() / fwdHoriz) * fwdWeight;
            dz += (fwd.z() / fwdHoriz) * fwdWeight;
        }
        if (leftHoriz > 1.0E-4F) {
            dx += (-left.z() / leftHoriz) * wingWeight;
            dz += (left.x() / leftHoriz) * wingWeight;
        }
        if (dx * dx + dz * dz < 0.04F) {
            return currentYawDeg;
        }

        float targetYaw = (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
        float diff = Mth.wrapDegrees(targetYaw - currentYawDeg);
        if (fwdWeight < 0.95F) {
            diff = Mth.clamp(diff, -25.0F, 25.0F);
        }
        return currentYawDeg + diff;
    }

    // World-space body quaternion in camera convention (+Z forward, +Y up, +X left).
    public static Quaternionf computeDragonBodyQuaternion(
            TamableAnimal dragon,
            float partialTick,
            float bankMultiplier,
            float barrelRollMultiplier
    ) {
        Quaternionf baseQuat = computeBaseBodyQuaternion(dragon, partialTick);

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

    public static Vector3f computeSpinePivotOffset(TamableAnimal dragon, float partialTick) {
        float height = (float) SPINE_PIVOT_UP;
        float blend = dragon instanceof DragonFlightOrientationAccess orientation
                ? orientation.draconicimpulse$getInterpolatedFreeFlightBlend(partialTick) : 0.0F;
        Vector3f offset = new Vector3f(0.0F, height, 0.0F);
        // The horizontal projection of the heading reverses when a loop crosses vertical.
        if (blend < 1.0F) {
            offset.rotate(computeBaseBodyQuaternion(dragon, partialTick));
            offset.mul(1.0F - blend).add(0.0F, height * blend, 0.0F);
        }
        return offset;
    }

    public static Vec3 computeSpinePivotPos(TamableAnimal dragon, float partialTick) {
        double dragonX = Mth.lerp(partialTick, dragon.xo, dragon.getX());
        double dragonY = Mth.lerp(partialTick, dragon.yo, dragon.getY());
        double dragonZ = Mth.lerp(partialTick, dragon.zo, dragon.getZ());

        float scale = IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0F;
        Vector3f pivot = computeSpinePivotOffset(dragon, partialTick).mul(scale);
        return new Vec3(dragonX + pivot.x(), dragonY + pivot.y(), dragonZ + pivot.z());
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

    public static float easeOutCubic(float t) {
        float inv = 1.0F - Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - inv * inv * inv;
    }

    public static float easeOutBack(float t) {
        float c1 = 1.45F;
        float c3 = c1 + 1.0F;
        float x = Mth.clamp(t, 0.0F, 1.0F) - 1.0F;
        return 1.0F + c3 * x * x * x + c1 * x * x;
    }

    public static float spellScale(float age, int duration) {
        float enter = Math.min(4.0F, duration * 0.45F);
        float exit = Math.min(5.0F, duration * 0.55F);
        return easeOutBack(age / enter) * smoothstep((duration - age) / exit);
    }

    public static float approach(float current, float target, float rate) {
        float next = Mth.lerp(rate, current, target);
        if (target == 0.0F && Math.abs(next) < 0.004F) {
            return 0.0F;
        }
        return next;
    }

    public static float wrapRadians(float rad) {
        return (float) Math.atan2(Mth.sin(rad), Mth.cos(rad));
    }

    public static double wrapRadians(double angle) {
        while (angle > Math.PI) angle -= Math.PI * 2.0D;
        while (angle < -Math.PI) angle += Math.PI * 2.0D;
        return angle;
    }

    public static float lerpAngleRad(float from, float to, float t) {
        return from + wrapRadians(to - from) * t;
    }

    public static float hashSigned(int seed, int salt) {
        int h = seed * 374761393 + salt * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= (h >>> 16);
        return ((h & 0xFFFF) / 32767.5F) - 1.0F;
    }

    public static float hash01(int seed, int salt) {
        return hashSigned(seed, salt) * 0.5F + 0.5F;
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
