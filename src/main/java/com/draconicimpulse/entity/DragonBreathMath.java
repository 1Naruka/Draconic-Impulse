package com.draconicimpulse.entity;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.DragonKind;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafDragon;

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

public final class DragonBreathMath {
    public static final double BREATH_RANGE_MULTIPLIER = 2.6D;
    public static final double MIN_BREATH_RANGE = 21.5D;
    public static final double MAX_BREATH_RANGE = 86.0D;

    private static final double[] STAGE_RANGE_FRACTIONS = { 0.25D, 0.40D, 0.60D, 0.80D, 1.00D };
    private static final float[] STAGE_SCALE_BOUNDS = { 0.15F, 0.40F, 0.67F, 1.00F, 1.50F };

    private DragonBreathMath() {
    }

    public static double getBreathRange(TamableAnimal dragon) {
        IafDragon iaf = IafCompat.dragon(dragon);
        return getBreathRange(iaf.iaf$getDragonStage(), iaf.iaf$getRenderSize() / 3.0F);
    }

    public static double getBreathRange(int stage, float scale) {
        int clampedStage = Mth.clamp(stage, 1, 5);
        double base;
        if (clampedStage >= 5) {
            base = MAX_BREATH_RANGE;
        } else {
            int idx = clampedStage - 1;
            float minScale = STAGE_SCALE_BOUNDS[idx];
            float maxScale = STAGE_SCALE_BOUNDS[idx + 1];
            float progress = Mth.clamp((scale - minScale) / (maxScale - minScale), 0.0F, 1.0F);
            double frac = Mth.lerp(progress, STAGE_RANGE_FRACTIONS[idx], STAGE_RANGE_FRACTIONS[idx + 1]);
            base = Mth.clamp(MAX_BREATH_RANGE * frac, MIN_BREATH_RANGE, MAX_BREATH_RANGE);
        }
        return base * DraconicImpulseConfig.getDragonBreathRangeMultiplier();
    }

    public record BreathRay(Vec3 start, Vec3 end, Vec3 dir, float scale, boolean hitBlock, Vec3 hitNormal) {
        public double length() {
            return start.distanceTo(end);
        }
    }

    public static float getBreathScale(TamableAnimal dragon) {
        return Mth.clamp(IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0F, 0.35F, 2.4F);
    }

    public static Vec3 computeMouthOrigin(TamableAnimal dragon, float partialTick) {
        if (dragon.getControllingPassenger() instanceof Player rider) {
            return DragonMath.computeMountedMouthPosition(dragon, rider, partialTick);
        }
        Vec3 head = IafCompat.dragon(dragon).iaf$getHeadPosition();
        if (head != null && head.lengthSqr() > 1.0E-4D) {
            double dx = Mth.lerp(partialTick, dragon.xo, dragon.getX()) - dragon.getX();
            double dy = Mth.lerp(partialTick, dragon.yo, dragon.getY()) - dragon.getY();
            double dz = Mth.lerp(partialTick, dragon.zo, dragon.getZ()) - dragon.getZ();
            return head.add(dx, dy, dz);
        }
        float scale = getBreathScale(dragon);
        float yaw = Mth.rotLerp(partialTick, dragon.yHeadRotO, dragon.yHeadRot);
        float pitch = Mth.lerp(partialTick, dragon.xRotO, dragon.getXRot());
        Vec3 look = Vec3.directionFromRotation(pitch, yaw);
        return new Vec3(
                Mth.lerp(partialTick, dragon.xo, dragon.getX()),
                Mth.lerp(partialTick, dragon.yo, dragon.getY()) + dragon.getBbHeight() * 0.62D,
                Mth.lerp(partialTick, dragon.zo, dragon.getZ())
        ).add(look.scale(1.8D * scale));
    }

    public static Vec3 computeAimDirection(TamableAnimal dragon, Vec3 mouthOrigin, float partialTick) {
        LivingEntity rider = dragon.getControllingPassenger();
        if (rider != null) {
            if (dragon instanceof DragonFlightOrientationAccess orient && orient.draconicimpulse$isFreeFlightOrientationActive()) {
                Vec3 fwd = orient.draconicimpulse$getFlightForward(partialTick);
                if (fwd.lengthSqr() > 1.0E-6D) {
                    return fwd.normalize();
                }
            }
            Vec3 look = rider.getViewVector(partialTick);
            if (look.lengthSqr() > 1.0E-6D) {
                return look.normalize();
            }
        }
        LivingEntity target = dragon.getTarget();
        if (target != null && target.isAlive()) {
            Vec3 targetCenter = new Vec3(
                    Mth.lerp(partialTick, target.xo, target.getX()),
                    Mth.lerp(partialTick, target.yo, target.getY()) + target.getBbHeight() * 0.5D,
                    Mth.lerp(partialTick, target.zo, target.getZ())
            );
            Vec3 toTarget = targetCenter.subtract(mouthOrigin);
            if (toTarget.lengthSqr() > 0.25D) {
                return toTarget.normalize();
            }
        }
        float yaw = Mth.rotLerp(partialTick, dragon.yHeadRotO, dragon.yHeadRot);
        float pitch = Mth.lerp(partialTick, dragon.xRotO, dragon.getXRot());
        return Vec3.directionFromRotation(pitch, yaw).normalize();
    }

    public static BreathRay traceBreath(TamableAnimal dragon, float partialTick) {
        IafDragon iaf = IafCompat.dragon(dragon);
        float scale = getBreathScale(dragon);
        double maxRange = getBreathRange(dragon);

        Vec3 start = computeMouthOrigin(dragon, partialTick);
        Vec3 dir = computeAimDirection(dragon, start, partialTick);
        DragonKind kind = iaf.iaf$getDragonKind();
        Level level = dragon.level();
        boolean snappedToTarget = false;

        LivingEntity rider = dragon.getControllingPassenger();
        if (rider != null) {
            Vec3 eye = rider.getEyePosition(partialTick);
            Vec3 eyeEnd = eye.add(dir.scale(maxRange));
            BlockHitResult eyeBlock = level.clip(new ClipContext(
                    eye, eyeEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, rider));
            Vec3 aimPoint = eyeBlock.getType() == HitResult.Type.BLOCK ? eyeBlock.getLocation() : eyeEnd;
            EntityHitResult eyeEntity = ProjectileUtil.getEntityHitResult(
                    level, dragon, eye, aimPoint, new AABB(eye, aimPoint).inflate(0.75D),
                    e -> e instanceof LivingEntity le && le.isAlive() && e != dragon && e != rider
                            && !dragon.hasPassenger(e) && e.getRootVehicle() != dragon,
                    0.35F
            );
            if (eyeEntity != null) {
                Entity hitEntity = eyeEntity.getEntity();
                aimPoint = new Vec3(
                        Mth.lerp(partialTick, hitEntity.xo, hitEntity.getX()),
                        Mth.lerp(partialTick, hitEntity.yo, hitEntity.getY()) + hitEntity.getBbHeight() * 0.55D,
                        Mth.lerp(partialTick, hitEntity.zo, hitEntity.getZ())
                );
            }
            Vec3 fromMouth = aimPoint.subtract(start);
            double mouthDistSq = fromMouth.lengthSqr();
            if (mouthDistSq > 1.0D) {
                Vec3 aimDir = fromMouth.normalize();
                if (aimDir.dot(dir) > 0.15D) {
                    dir = aimDir;
                    maxRange = Math.min(maxRange, Math.sqrt(mouthDistSq) + 0.75D);
                }
            }
        } else if (kind == DragonKind.LIGHTNING && dragon.getTarget() == null) {
            Vec3 syncedTarget = iaf.iaf$getLightningTarget();
            if (syncedTarget != null) {
                Vec3 toSynced = syncedTarget.subtract(start);
                double distSq = toSynced.lengthSqr();
                if (distSq > 0.25D && distSq <= (maxRange + 12.0D) * (maxRange + 12.0D)) {
                    dir = toSynced.normalize();
                    maxRange = Math.min(maxRange, Math.sqrt(distSq));
                    snappedToTarget = true;
                }
            }
        }

        Vec3 maxEnd = start.add(dir.scale(maxRange));
        BlockHitResult hit = level.clip(new ClipContext(
                start, maxEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, dragon));
        Vec3 end = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : maxEnd;
        boolean hitSurface = hit.getType() == HitResult.Type.BLOCK || snappedToTarget;
        Vec3 normal = hit.getType() == HitResult.Type.BLOCK
                ? Vec3.atLowerCornerOf(hit.getDirection().getNormal())
                : (snappedToTarget ? dir.scale(-1.0D) : Vec3.ZERO);

        if (kind == DragonKind.LIGHTNING) {
            AABB search = new AABB(start, end).inflate(0.9D);
            EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                    level, dragon, start, end, search,
                    e -> e instanceof LivingEntity le && le.isAlive() && e != dragon && !dragon.hasPassenger(e) && e.getRootVehicle() != dragon,
                    0.45F
            );
            if (entityHit != null) {
                Entity target = entityHit.getEntity();
                Vec3 targetCenter = new Vec3(
                        Mth.lerp(partialTick, target.xo, target.getX()),
                        Mth.lerp(partialTick, target.yo, target.getY()) + target.getBbHeight() * 0.55D,
                        Mth.lerp(partialTick, target.zo, target.getZ())
                );
                if (start.distanceToSqr(targetCenter) <= start.distanceToSqr(end) + 1.0D) {
                    Vec3 toTarget = targetCenter.subtract(start);
                    if (toTarget.lengthSqr() > 0.25D) {
                        dir = toTarget.normalize();
                    }
                    end = targetCenter;
                    hitSurface = true;
                    normal = dir.scale(-1.0D);
                }
            }
        }

        return new BreathRay(start, end, dir, scale, hitSurface, normal);
    }
}
