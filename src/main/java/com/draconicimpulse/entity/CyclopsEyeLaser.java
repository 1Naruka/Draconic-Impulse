package com.draconicimpulse.entity;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafCyclops;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

public final class CyclopsEyeLaser {
    public static final int STATE_IDLE = 0;
    public static final int STATE_CHARGING = 1;
    public static final int STATE_FIRING = 2;

    public static final int CHARGE_TICKS = 22;
    public static final int FIRE_TICKS = 46;
    private static final int COOLDOWN_TICKS = 110;
    private static final int DAMAGE_INTERVAL = 5;

    private static final double MIN_RANGE_SQ = 10.0D * 10.0D;
    private static final double MAX_RANGE_SQ = 32.0D * 32.0D;
    private static final double ABORT_RANGE_SQ = 38.0D * 38.0D;
    private static final double BEAM_MAX_LENGTH = 34.0D;
    private static final double BEAM_HIT_RADIUS = 0.42D;
    private static final float BEAM_DAMAGE = 3.5F;

    private static final UUID SPEED_MODIFIER_UUID = UUID.fromString("c1c10950-7b2e-4f1a-9d63-4e8a9c5b2130");
    private static final double SPEED_BONUS = 0.30D;

    private CyclopsEyeLaser() {
    }

    public static void ensureSpeedModifier(Mob cyclops) {
        AttributeInstance attr = cyclops.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attr == null) {
            return;
        }
        if (attr.getModifier(SPEED_MODIFIER_UUID) == null) {
            attr.addTransientModifier(new AttributeModifier(
                    SPEED_MODIFIER_UUID,
                    "draconicimpulse_cyclops_speed",
                    SPEED_BONUS,
                    AttributeModifier.Operation.MULTIPLY_BASE
            ));
        }
    }

    public static Vec3 getEyeOrigin(Mob cyclops, float partialTick) {
        double x = Mth.lerp(partialTick, cyclops.xo, cyclops.getX());
        double y = Mth.lerp(partialTick, cyclops.yo, cyclops.getY());
        double z = Mth.lerp(partialTick, cyclops.zo, cyclops.getZ());
        float bodyYaw = Mth.rotLerp(partialTick, cyclops.yBodyRotO, cyclops.yBodyRot);
        float headYaw = Mth.rotLerp(partialTick, cyclops.yHeadRotO, cyclops.yHeadRot);
        float yawRad = headYaw * Mth.DEG_TO_RAD;
        float bodyYawRad = bodyYaw * Mth.DEG_TO_RAD;

        // Forward kinematics matching ModelCyclops theropod spine (scale 2.25)
        boolean hunched = DraconicImpulseConfig.isCyclopsAnimationOverhaulEnabled();
        double eyeHeight;
        double bodyFwd;
        double headFwd;
        if (hunched) {
            float headPitchRad = 0.08F + Mth.lerp(partialTick, cyclops.xRotO, cyclops.getXRot()) * Mth.DEG_TO_RAD;
            float cp = Mth.cos(headPitchRad);
            float sp = Mth.sin(headPitchRad);
            eyeHeight = 4.85D + 0.72D * cp - 0.96D * sp;
            bodyFwd = 2.04D;
            headFwd = 0.72D * sp + 0.96D * cp;
        } else {
            eyeHeight = 7.45D;
            bodyFwd = 0.15D;
            headFwd = 0.25D;
        }

        double ox = x - Mth.sin(bodyYawRad) * bodyFwd - Mth.sin(yawRad) * headFwd;
        double oy = y + eyeHeight;
        double oz = z + Mth.cos(bodyYawRad) * bodyFwd + Mth.cos(yawRad) * headFwd;
        return new Vec3(ox, oy, oz);
    }

    public static final class ServerState {
        private int state = STATE_IDLE;
        private int phaseTicks;
        private int cooldown = 40;
        private Vec3 aimPos = Vec3.ZERO;

        public void tick(Mob cyclops, CyclopsLaserAccess access) {
            if (cooldown > 0) {
                cooldown--;
            }

            LivingEntity target = cyclops.getTarget();
            boolean validTarget = isValidTarget(cyclops, target);
            IafCyclops data = IafCompat.cyclops(cyclops);
            boolean canRun = cyclops.isAlive()
                    && !data.iaf$isBlinded()
                    && !cyclops.isVehicle()
                    && data.iaf$getAnimationKind() == IafCyclops.ANIM_NONE;

            if (state == STATE_IDLE) {
                if (!canRun || !validTarget || cooldown > 0) {
                    return;
                }
                double distSq = cyclops.distanceToSqr(target);
                if (distSq < MIN_RANGE_SQ || distSq > MAX_RANGE_SQ) {
                    return;
                }
                Vec3 origin = getEyeOrigin(cyclops, 1.0F);
                Vec3 targetCenter = target.getBoundingBox().getCenter();
                if (!hasClearSight(cyclops, origin, targetCenter)) {
                    return;
                }

                state = STATE_CHARGING;
                phaseTicks = 0;
                aimPos = targetCenter;
                access.draconicimpulse$setLaserSync(STATE_CHARGING, aimPos.x, aimPos.y, aimPos.z);
                cyclops.level().playSound(null, origin.x, origin.y, origin.z,
                        SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.4F, 0.65F);
                cyclops.level().playSound(null, origin.x, origin.y, origin.z,
                        SoundEvents.BLAZE_AMBIENT, SoundSource.HOSTILE, 1.2F, 0.55F);
                return;
            }

            if (!canRun || !validTarget || cyclops.distanceToSqr(target) > ABORT_RANGE_SQ) {
                stop(access, 40);
                return;
            }

            phaseTicks++;
            cyclops.getNavigation().stop();
            Vec3 vel = cyclops.getDeltaMovement();
            cyclops.setDeltaMovement(vel.x * 0.55D, vel.y, vel.z * 0.55D);
            cyclops.getLookControl().setLookAt(target, 32.0F, 32.0F);

            Vec3 origin = getEyeOrigin(cyclops, 1.0F);
            Vec3 desiredTarget = target.getBoundingBox().getCenter();

            if (state == STATE_CHARGING) {
                aimPos = lerpVec(aimPos, desiredTarget, 0.35D);
                Vec3 clipped = clipBeam(cyclops, origin, aimPos);
                access.draconicimpulse$setLaserSync(STATE_CHARGING, clipped.x, clipped.y, clipped.z);

                if (phaseTicks == CHARGE_TICKS / 2) {
                    cyclops.level().playSound(null, origin.x, origin.y, origin.z,
                            SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 0.7F, 1.55F);
                }

                if (phaseTicks >= CHARGE_TICKS) {
                    state = STATE_FIRING;
                    phaseTicks = 0;
                    cyclops.level().playSound(null, origin.x, origin.y, origin.z,
                            SoundEvents.WITHER_SHOOT, SoundSource.HOSTILE, 1.4F, 0.62F);
                    cyclops.level().playSound(null, origin.x, origin.y, origin.z,
                            SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.2F, 0.55F);
                }
                return;
            }

            if (state == STATE_FIRING) {
                aimPos = lerpVec(aimPos, desiredTarget, 0.14D);
                Vec3 beamEnd = clipBeam(cyclops, origin, aimPos);
                access.draconicimpulse$setLaserSync(STATE_FIRING, beamEnd.x, beamEnd.y, beamEnd.z);

                if (phaseTicks % DAMAGE_INTERVAL == 1) {
                    damageEntitiesAlongSegment(cyclops, origin, beamEnd);
                }
                if (phaseTicks % 10 == 0) {
                    cyclops.level().playSound(null, beamEnd.x, beamEnd.y, beamEnd.z,
                            SoundEvents.FIRE_AMBIENT, SoundSource.HOSTILE, 0.9F, 0.85F);
                }
                if (phaseTicks >= FIRE_TICKS) {
                    stop(access, COOLDOWN_TICKS);
                }
            }
        }

        private void stop(CyclopsLaserAccess access, int nextCooldown) {
            state = STATE_IDLE;
            phaseTicks = 0;
            cooldown = Math.max(cooldown, nextCooldown);
            access.draconicimpulse$setLaserSync(STATE_IDLE, 0.0D, 0.0D, 0.0D);
        }
    }

    public static void spawnClientParticles(Mob cyclops, int state, Vec3 endPos) {
        Level level = cyclops.level();
        Vec3 origin = getEyeOrigin(cyclops, 1.0F);
        if (state == STATE_CHARGING) {
            for (int i = 0; i < 3; i++) {
                double ox = (cyclops.getRandom().nextDouble() - 0.5D) * 1.4D;
                double oy = (cyclops.getRandom().nextDouble() - 0.5D) * 1.4D;
                double oz = (cyclops.getRandom().nextDouble() - 0.5D) * 1.4D;
                level.addParticle(ParticleTypes.FLAME,
                        origin.x + ox, origin.y + oy, origin.z + oz,
                        -ox * 0.16D, -oy * 0.16D, -oz * 0.16D);
            }
            if (cyclops.tickCount % 2 == 0) {
                level.addParticle(ParticleTypes.SMOKE, origin.x, origin.y, origin.z, 0.0D, 0.03D, 0.0D);
            }
        } else if (state == STATE_FIRING) {
            for (int i = 0; i < 2; i++) {
                double rx = (cyclops.getRandom().nextDouble() - 0.5D) * 0.35D;
                double ry = cyclops.getRandom().nextDouble() * 0.25D;
                double rz = (cyclops.getRandom().nextDouble() - 0.5D) * 0.35D;
                level.addParticle(ParticleTypes.FLAME, endPos.x, endPos.y, endPos.z, rx, ry, rz);
            }
            if (cyclops.tickCount % 3 == 0) {
                level.addParticle(ParticleTypes.LAVA, endPos.x, endPos.y, endPos.z, 0.0D, 0.05D, 0.0D);
            }
            double t = cyclops.getRandom().nextDouble();
            Vec3 mid = origin.lerp(endPos, t);
            level.addParticle(ParticleTypes.SMOKE, mid.x, mid.y, mid.z, 0.0D, 0.02D, 0.0D);
        }
    }

    private static boolean isValidTarget(Mob cyclops, LivingEntity target) {
        if (target == null || !target.isAlive() || target.isRemoved()) {
            return false;
        }
        if (target instanceof Player player && (player.isCreative() || player.isSpectator())) {
            return false;
        }
        return !cyclops.isAlliedTo(target);
    }

    private static boolean hasClearSight(Mob cyclops, Vec3 origin, Vec3 targetPos) {
        HitResult hit = cyclops.level().clip(new ClipContext(
                origin, targetPos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, cyclops));
        return hit.getType() == HitResult.Type.MISS;
    }

    private static Vec3 clipBeam(Mob cyclops, Vec3 origin, Vec3 aimPos) {
        Vec3 dir = aimPos.subtract(origin);
        double lenSq = dir.lengthSqr();
        if (lenSq < 1.0E-4D) {
            return origin.add(cyclops.getLookAngle().scale(4.0D));
        }
        Vec3 maxEnd = origin.add(dir.normalize().scale(BEAM_MAX_LENGTH));
        HitResult hit = cyclops.level().clip(new ClipContext(
                origin, maxEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, cyclops));
        return hit.getType() == HitResult.Type.MISS ? maxEnd : hit.getLocation();
    }

    private static void damageEntitiesAlongSegment(Mob cyclops, Vec3 start, Vec3 end) {
        Vec3 dir = end.subtract(start);
        double lenSq = dir.lengthSqr();
        if (lenSq < 1.0E-4D) {
            return;
        }
        Vec3 pushDir = dir.normalize();
        AABB box = new AABB(start, end).inflate(BEAM_HIT_RADIUS + 0.5D);
        List<LivingEntity> victims = cyclops.level().getEntitiesOfClass(LivingEntity.class, box, e ->
                e != cyclops
                        && e.isAlive()
                        && !e.isSpectator()
                        && !(e instanceof Player p && p.isCreative())
                        && !cyclops.isAlliedTo(e)
        );

        for (LivingEntity victim : victims) {
            AABB inflated = victim.getBoundingBox().inflate(BEAM_HIT_RADIUS);
            if (!inflated.contains(start) && inflated.clip(start, end).isEmpty()) {
                continue;
            }
            if (victim.invulnerableTime > 3) {
                victim.invulnerableTime = 3;
            }
            if (victim.hurt(cyclops.damageSources().mobAttack(cyclops), BEAM_DAMAGE)) {
                victim.setSecondsOnFire(3);
                victim.push(pushDir.x * 0.24D, Math.max(0.06D, pushDir.y * 0.14D), pushDir.z * 0.24D);
                victim.hurtMarked = true;
            }
        }
    }

    private static Vec3 lerpVec(Vec3 a, Vec3 b, double t) {
        return new Vec3(
                Mth.lerp(t, a.x, b.x),
                Mth.lerp(t, a.y, b.y),
                Mth.lerp(t, a.z, b.z)
        );
    }
}
