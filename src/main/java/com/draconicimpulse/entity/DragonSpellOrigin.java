package com.draconicimpulse.entity;

import com.draconicimpulse.compat.iaf.IafCompat;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import javax.annotation.Nullable;

public final class DragonSpellOrigin {
    public static final float DEFAULT_CIRCLE_FORWARD = 0.55F;
    public static final int BARRAGE_COUNT = 5;

    // Symmetric 5-circle halo flanking and crowning the dragon's shoulders/back (right, up, forward in body scale).
    private static final double[][] BARRAGE_OFFSETS = {
            {-2.60D, 0.85D, 0.60D},
            {-1.55D, 2.00D, 0.30D},
            { 0.00D, 2.55D, 0.10D},
            { 1.55D, 2.00D, 0.30D},
            { 2.60D, 0.85D, 0.60D}
    };

    public record CastOrigin(Vec3 mouthPos, Vec3 aimDir, Vec3 circlePos, Vec3 spellSpawnPos, float scale) {
    }

    private DragonSpellOrigin() {
    }

    public static float getScale(TamableAnimal dragon) {
        return Math.max(0.5F, IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0F);
    }

    public static double circleForwardOffset(float scale, float forwardMultiplier) {
        return forwardMultiplier * scale;
    }

    // Always positive and past the vertical circle's front shockwave ring (~0.09 * r).
    public static double spawnAheadOffset(float scale) {
        return Mth.clamp(0.32D + 0.14D * scale, 0.35D, 0.65D);
    }

    public static Vec3 computeAimDirection(
            TamableAnimal dragon,
            @Nullable Player pilot,
            @Nullable Vec3 targetPos,
            float partialTick
    ) {
        if (pilot != null) {
            if (dragon instanceof DragonFlightOrientationAccess orient
                    && orient.draconicimpulse$isFreeFlightOrientationActive()) {
                Vec3 fwd = orient.draconicimpulse$getFlightForward(partialTick);
                if (fwd.lengthSqr() > 1.0E-6D) {
                    return fwd.normalize();
                }
            }
            float yaw = Mth.rotLerp(partialTick, pilot.yHeadRotO, pilot.yHeadRot);
            float pitch = Mth.lerp(partialTick, pilot.xRotO, pilot.getXRot());
            return DragonMagicCircleEntity.directionFromYawPitch(yaw, pitch);
        }

        if (targetPos != null) {
            Vec3 ref = computeNeckBase(dragon, partialTick);
            Vec3 toTarget = targetPos.subtract(ref);
            if (toTarget.lengthSqr() > 1.0E-6D) {
                return toTarget.normalize();
            }
        }

        LivingEntity target = dragon.getTarget();
        if (target != null && target.isAlive()) {
            Vec3 tc = new Vec3(
                    Mth.lerp(partialTick, target.xo, target.getX()),
                    Mth.lerp(partialTick, target.yo, target.getY()) + target.getBbHeight() * 0.5D,
                    Mth.lerp(partialTick, target.zo, target.getZ())
            );
            Vec3 toTarget = tc.subtract(computeNeckBase(dragon, partialTick));
            if (toTarget.lengthSqr() > 1.0E-6D) {
                return toTarget.normalize();
            }
        }

        float yaw = Mth.rotLerp(partialTick, dragon.yHeadRotO, dragon.yHeadRot);
        float pitch = Mth.lerp(partialTick, dragon.xRotO, dragon.getXRot());
        return DragonMagicCircleEntity.directionFromYawPitch(yaw, pitch);
    }

    public static Vec3 computeMouthPos(TamableAnimal dragon, Vec3 aimDir, float partialTick) {
        Vec3 dir = aimDir.lengthSqr() > 1.0E-6D ? aimDir.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
        float rawScale = Math.max(0.15F, IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0F);
        Vec3 spine = DragonMath.computeSpinePivotPos(dragon, partialTick);

        // Zero bank/roll multiplier keeps server and client anchors identical in multiplayer.
        Quaternionf bodyQuat = DragonMath.computeDragonBodyQuaternion(dragon, partialTick, 0.0F, 0.0F);
        Vector3f fwdV = new Vector3f(0.0F, 0.0F, 1.0F).rotate(bodyQuat);
        Vector3f upV = new Vector3f(0.0F, 1.0F, 0.0F).rotate(bodyQuat);
        Vector3f leftV = new Vector3f(1.0F, 0.0F, 0.0F).rotate(bodyQuat);

        Vec3 bodyFwd = new Vec3(fwdV.x(), fwdV.y(), fwdV.z());
        Vec3 bodyUp = new Vec3(upV.x(), upV.y(), upV.z());
        Vec3 bodyRight = new Vec3(-leftV.x(), -leftV.y(), -leftV.z());

        double neckBaseUp = (dragon.isOrderedToSit() ? 0.02D : 0.10D) * rawScale;
        double neckBaseFwd = 0.51D * rawScale;
        Vec3 neckBase = spine.add(bodyUp.scale(neckBaseUp)).add(bodyFwd.scale(neckBaseFwd));

        // Project aimDir into dragon body space and clamp to neck limits so mouth stays aligned with aim
        // on both server and client without client-only lookYaw desync or yBodyRot lateral drift.
        double localFwd = dir.dot(bodyFwd);
        double localRight = dir.dot(bodyRight);
        double localUp = dir.dot(bodyUp);
        double localHoriz = Math.hypot(localFwd, localRight);

        float relYawRad = (float) Math.atan2(localRight, localFwd);
        float relPitchRad = (float) Math.atan2(-localUp, localHoriz);
        float clampedYaw = Mth.clamp(relYawRad, -65.0F * Mth.DEG_TO_RAD, 65.0F * Mth.DEG_TO_RAD);
        float clampedPitch = Mth.clamp(relPitchRad, -58.0F * Mth.DEG_TO_RAD, 60.0F * Mth.DEG_TO_RAD);

        double cosY = Mth.cos(clampedYaw);
        double sinY = Mth.sin(clampedYaw);
        double cosP = Mth.cos(clampedPitch);
        double sinP = Mth.sin(clampedPitch);

        Vec3 neckDir = bodyFwd.scale(cosP * cosY)
                .add(bodyRight.scale(cosP * sinY))
                .add(bodyUp.scale(-sinP))
                .normalize();

        return neckBase.add(neckDir.scale(1.28D * rawScale)).add(bodyUp.scale(-0.06D * rawScale));
    }

    public static CastOrigin compute(
            TamableAnimal dragon,
            @Nullable Player pilot,
            @Nullable Vec3 aimOverride,
            float forwardMultiplier,
            float partialTick
    ) {
        float scale = getScale(dragon);
        Vec3 aimDir = (aimOverride != null && aimOverride.lengthSqr() > 1.0E-6D)
                ? aimOverride.normalize()
                : computeAimDirection(dragon, pilot, null, partialTick);
        Vec3 mouthPos = computeMouthPos(dragon, aimDir, partialTick);
        Vec3 circlePos = mouthPos.add(aimDir.scale(circleForwardOffset(scale, forwardMultiplier)));
        Vec3 spellSpawnPos = circlePos.add(aimDir.scale(spawnAheadOffset(scale)));
        return new CastOrigin(mouthPos, aimDir, circlePos, spellSpawnPos, scale);
    }

    public static CastOrigin fromMounted(TamableAnimal dragon, Player pilot) {
        return compute(dragon, pilot, null, DEFAULT_CIRCLE_FORWARD, 1.0F);
    }

    public static CastOrigin fromMounted(TamableAnimal dragon, Player pilot, float forwardMultiplier) {
        return compute(dragon, pilot, null, forwardMultiplier, 1.0F);
    }

    public static CastOrigin fromAutonomous(TamableAnimal dragon, Vec3 targetPos) {
        return fromAutonomous(dragon, targetPos, DEFAULT_CIRCLE_FORWARD);
    }

    public static CastOrigin fromAutonomous(TamableAnimal dragon, Vec3 targetPos, float forwardMultiplier) {
        float scale = getScale(dragon);
        Vec3 roughDir = computeAimDirection(dragon, null, targetPos, 1.0F);
        Vec3 mouthPos = computeMouthPos(dragon, roughDir, 1.0F);
        Vec3 toTarget = targetPos.subtract(mouthPos);
        Vec3 aimDir = toTarget.lengthSqr() > 1.0E-6D ? toTarget.normalize() : roughDir;
        Vec3 circlePos = mouthPos.add(aimDir.scale(circleForwardOffset(scale, forwardMultiplier)));
        Vec3 spellSpawnPos = circlePos.add(aimDir.scale(spawnAheadOffset(scale)));
        return new CastOrigin(mouthPos, aimDir, circlePos, spellSpawnPos, scale);
    }

    public static Vec3 computeBarrageCirclePos(TamableAnimal dragon, int slotIndex, float partialTick) {
        int idx = Mth.clamp(slotIndex, 0, BARRAGE_COUNT - 1);
        float scale = getScale(dragon);
        Vec3 spine = DragonMath.computeSpinePivotPos(dragon, partialTick);
        Quaternionf bodyQuat = DragonMath.computeDragonBodyQuaternion(dragon, partialTick, 0.0F, 0.0F);
        Vector3f fwdV = new Vector3f(0.0F, 0.0F, 1.0F).rotate(bodyQuat);
        Vector3f upV = new Vector3f(0.0F, 1.0F, 0.0F).rotate(bodyQuat);
        Vector3f leftV = new Vector3f(1.0F, 0.0F, 0.0F).rotate(bodyQuat);

        Vec3 bodyFwd = new Vec3(fwdV.x(), fwdV.y(), fwdV.z());
        Vec3 bodyUp = new Vec3(upV.x(), upV.y(), upV.z());
        Vec3 bodyRight = new Vec3(-leftV.x(), -leftV.y(), -leftV.z());

        double[] off = BARRAGE_OFFSETS[idx];
        return spine
                .add(bodyRight.scale(off[0] * scale))
                .add(bodyUp.scale(off[1] * scale))
                .add(bodyFwd.scale(off[2] * scale));
    }

    public static Vec3 computeBarrageSpawnPos(Vec3 circlePos, Vec3 dirToTarget, float scale) {
        Vec3 dir = dirToTarget.lengthSqr() > 1.0E-6D ? dirToTarget.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
        return circlePos.add(dir.scale(spawnAheadOffset(scale)));
    }

    public static Vec3 resolveMountedAimPoint(Level level, TamableAnimal dragon, Player pilot, double maxRange) {
        Vec3 eye = pilot.getEyePosition();
        Vec3 aimDir = computeAimDirection(dragon, pilot, null, 1.0F);
        Vec3 maxEnd = eye.add(aimDir.scale(maxRange));

        BlockHitResult blockHit = level.clip(new ClipContext(eye, maxEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, pilot));
        Vec3 traceEnd = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : maxEnd;

        AABB search = new AABB(eye, traceEnd).inflate(1.25D);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                level, pilot, eye, traceEnd, search,
                e -> e instanceof LivingEntity le && le.isAlive()
                        && e != dragon && e != pilot && !dragon.hasPassenger(e) && e.getRootVehicle() != dragon
                        && !DragonFriendlyFire.isProtectedAlly(dragon, pilot, pilot.getUUID(), le),
                0.65F
        );
        if (entityHit != null && entityHit.getEntity() instanceof LivingEntity target) {
            return target.getBoundingBox().getCenter();
        }
        if (blockHit.getType() != HitResult.Type.MISS && eye.distanceToSqr(traceEnd) >= 25.0D) {
            return traceEnd;
        }
        return eye.add(aimDir.scale(Math.min(48.0D, maxRange)));
    }

    @Nullable
    public static Player findDragonPilot(TamableAnimal dragon) {
        if (dragon.getControllingPassenger() instanceof Player p) {
            return p;
        }
        for (Entity passenger : dragon.getPassengers()) {
            if (passenger instanceof Player p) {
                return p;
            }
        }
        return null;
    }

    private static Vec3 computeNeckBase(TamableAnimal dragon, float partialTick) {
        float rawScale = Math.max(0.15F, IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0F);
        Vec3 spine = DragonMath.computeSpinePivotPos(dragon, partialTick);
        Quaternionf bodyQuat = DragonMath.computeDragonBodyQuaternion(dragon, partialTick, 0.0F, 0.0F);
        Vector3f fwdV = new Vector3f(0.0F, 0.0F, 1.0F).rotate(bodyQuat);
        Vector3f upV = new Vector3f(0.0F, 1.0F, 0.0F).rotate(bodyQuat);
        double neckBaseUp = (dragon.isOrderedToSit() ? 0.02D : 0.10D) * rawScale;
        double neckBaseFwd = 0.51D * rawScale;
        return spine.add(
                upV.x() * neckBaseUp + fwdV.x() * neckBaseFwd,
                upV.y() * neckBaseUp + fwdV.y() * neckBaseFwd,
                upV.z() * neckBaseUp + fwdV.z() * neckBaseFwd
        );
    }
}
