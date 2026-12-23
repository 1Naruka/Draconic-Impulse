package com.draconicimpulse.entity.ai;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.AerialKinematics;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import javax.annotation.Nullable;

public final class HippogryphHuntDiveGoal extends Goal {
    private enum Phase {
        CLIMB,
        DIVE,
        PULL_OUT
    }

    private final TamableAnimal hippo;
    private Phase phase = Phase.CLIMB;
    private int phaseTicks;
    private int strikeCooldown;
    private boolean struckThisPass;
    private boolean active;
    private byte modeHint = AerialKinematics.MODE_GROUND;
    private float pullOutYaw;
    @Nullable
    private Vec3 lastVelocity;

    public HippogryphHuntDiveGoal(TamableAnimal hippo) {
        this.hippo = hippo;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    public boolean isControllingFlight() {
        return active;
    }

    public byte getModeHint() {
        return active ? modeHint : AerialKinematics.MODE_GROUND;
    }

    @Nullable
    public Vec3 consumeLastVelocity() {
        Vec3 v = lastVelocity;
        lastVelocity = null;
        return v;
    }

    @Override
    public boolean canUse() {
        LivingEntity target = validTarget();
        if (target == null) {
            return false;
        }
        double distSq = hippo.distanceToSqr(target);
        if (distSq > 48.0D * 48.0D) {
            return false;
        }
        if (IafCompat.hippogryph(hippo).iaf$isFlying() || IafCompat.hippogryph(hippo).iaf$isHovering()) {
            return true;
        }
        return distSq >= 10.0D * 10.0D
                && AerialKinematics.hasHeadroom(hippo, 5)
                && hippo.level().canSeeSky(target.blockPosition().above());
    }

    @Override
    public boolean canContinueToUse() {
        if (phase == Phase.PULL_OUT && phaseTicks < 26 && !hippo.isVehicle() && !hippo.isOrderedToSit()) {
            return true;
        }
        LivingEntity target = validTarget();
        if (target == null) {
            return false;
        }
        if (hippo.distanceToSqr(target) > 56.0D * 56.0D) {
            return false;
        }
        if (!IafCompat.hippogryph(hippo).iaf$isFlying() && !IafCompat.hippogryph(hippo).iaf$isHovering() && hippo.onGround() && phaseTicks > 12) {
            return false;
        }
        return true;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        active = true;
        phaseTicks = 0;
        strikeCooldown = 0;
        struckThisPass = false;
        hippo.getNavigation().stop();
        IafCompat.hippogryph(hippo).iaf$setHovering(false);
        IafCompat.hippogryph(hippo).iaf$setFlying(true);

        LivingEntity target = hippo.getTarget();
        if (target != null && hippo.getY() >= target.getY() + 8.0D && hippo.distanceToSqr(target) >= 100.0D) {
            phase = Phase.DIVE;
            modeHint = AerialKinematics.MODE_DIVE;
        } else {
            phase = Phase.CLIMB;
            modeHint = hippo.onGround() ? AerialKinematics.MODE_TAKEOFF : AerialKinematics.MODE_FLAP;
        }
    }

    @Override
    public void stop() {
        active = false;
        lastVelocity = null;
        modeHint = AerialKinematics.MODE_GROUND;
    }

    @Override
    public void tick() {
        phaseTicks++;
        if (strikeCooldown > 0) {
            strikeCooldown--;
        }
        hippo.getNavigation().stop();
        if (IafCompat.hippogryph(hippo).iaf$isHovering()) {
            IafCompat.hippogryph(hippo).iaf$setHovering(false);
        }
        if (!IafCompat.hippogryph(hippo).iaf$isFlying()) {
            IafCompat.hippogryph(hippo).iaf$setFlying(true);
        }

        LivingEntity target = validTarget();
        if (phase == Phase.PULL_OUT) {
            tickPullOut(target);
            return;
        }
        if (target == null) {
            beginPullOut();
            return;
        }

        switch (phase) {
            case CLIMB -> tickClimb(target);
            case DIVE -> tickDive(target);
            case PULL_OUT -> tickPullOut(target);
        }
    }

    private void tickClimb(LivingEntity target) {
        modeHint = phaseTicks <= 16 && hippo.getY() < target.getY() + 5.0D
                ? AerialKinematics.MODE_TAKEOFF
                : AerialKinematics.MODE_FLAP;

        double dx = hippo.getX() - target.getX();
        double dz = hippo.getZ() - target.getZ();
        double horizDist = Math.hypot(dx, dz);
        double dirX = horizDist > 0.2D ? dx / horizDist : -Mth.sin(hippo.getYRot() * Mth.DEG_TO_RAD);
        double dirZ = horizDist > 0.2D ? dz / horizDist : Mth.cos(hippo.getYRot() * Mth.DEG_TO_RAD);

        double vantageDist = 14.0D;
        double vx = target.getX() + dirX * vantageDist;
        double vz = target.getZ() + dirZ * vantageDist;
        double ceilingY = HippogryphFlightGoal.maxAltitudeY(hippo.level(), Mth.floor(vx), Mth.floor(vz));
        double desiredY = Math.min(
                Math.max(target.getY() + 12.0D, AerialKinematics.surfaceY(hippo.level(), target.getBlockX(), target.getBlockZ()) + 10.0D),
                ceilingY - 1.0D
        );
        Vec3 vantage = new Vec3(vx, desiredY, vz);
        Vec3 steer = AerialKinematics.avoidForwardObstacle(hippo, vantage, 8.0D);
        if (steer.y > ceilingY - 1.0D) {
            steer = new Vec3(steer.x, ceilingY - 1.0D, steer.z);
        }
        lastVelocity = AerialKinematics.steerFlight(hippo, steer, 0.56D, 0.32D, 6.5F, 0.20D);

        boolean highEnough = hippo.getY() >= target.getY() + 8.5D;
        boolean spacedEnough = horizDist >= 9.0D && horizDist <= 28.0D;
        if ((highEnough && spacedEnough && phaseTicks >= 18) || phaseTicks >= 65) {
            if (AerialKinematics.isPathClear(hippo.level(), hippo.getEyePosition(), target.getEyePosition(), hippo)) {
                phase = Phase.DIVE;
                phaseTicks = 0;
                struckThisPass = false;
                modeHint = AerialKinematics.MODE_DIVE;
            } else if (phaseTicks >= 80) {
                beginPullOut();
            }
        }
    }

    private void tickDive(LivingEntity target) {
        modeHint = AerialKinematics.MODE_DIVE;
        Vec3 lead = target.position().add(0.0D, target.getBbHeight() * 0.55D, 0.0D)
                .add(target.getDeltaMovement().scale(3.0D));

        double distSq = hippo.distanceToSqr(target);
        if (distSq <= 42.0D && !struckThisPass
                && IafCompat.hippogryph(hippo).iaf$isIdleForHuntAttack()) {
            IafCompat.hippogryph(hippo).iaf$triggerHuntAttack(hippo.getRandom().nextBoolean());
        }

        if (distSq <= 11.5D && strikeCooldown == 0 && !struckThisPass) {
            struckThisPass = true;
            strikeCooldown = 14;
            double dmg = hippo.getAttribute(Attributes.ATTACK_DAMAGE) != null
                    ? hippo.getAttribute(Attributes.ATTACK_DAMAGE).getValue()
                    : 5.0D;
            target.hurt(hippo.level().damageSources().mobAttack(hippo), (float) dmg);
            Vec3 knock = hippo.getDeltaMovement();
            double kLen = Math.max(0.15D, Math.hypot(knock.x, knock.z));
            target.push((knock.x / kLen) * 0.45D, 0.25D, (knock.z / kLen) * 0.45D);
            beginPullOut();
            return;
        }

        if (hippo.horizontalCollision || hippo.verticalCollisionBelow || phaseTicks > 70) {
            beginPullOut();
            return;
        }

        lastVelocity = AerialKinematics.steerFlight(hippo, lead, 0.80D, 0.56D, 8.0F, 0.24D);
    }

    private void tickPullOut(@Nullable LivingEntity target) {
        modeHint = AerialKinematics.MODE_FLAP;
        float rad = pullOutYaw * Mth.DEG_TO_RAD;
        double tx = hippo.getX() - Mth.sin(rad) * 18.0D;
        double tz = hippo.getZ() + Mth.cos(rad) * 18.0D;
        double ceilingY = HippogryphFlightGoal.maxAltitudeY(hippo.level(), Mth.floor(tx), Mth.floor(tz));
        Vec3 climbTarget = new Vec3(tx, Math.min(hippo.getY() + 10.0D, ceilingY - 2.0D), tz);
        Vec3 steer = AerialKinematics.avoidForwardObstacle(hippo, climbTarget, 9.0D);
        if (steer.y > ceilingY - 1.0D) {
            steer = new Vec3(steer.x, ceilingY - 1.0D, steer.z);
        }
        lastVelocity = AerialKinematics.steerFlight(hippo, steer, 0.54D, 0.30D, 5.5F, 0.20D);

        if (phaseTicks >= 32) {
            if (target != null && target.isAlive() && hippo.distanceToSqr(target) < 42.0D * 42.0D) {
                phase = Phase.CLIMB;
                phaseTicks = 0;
            }
        }
    }

    private void beginPullOut() {
        phase = Phase.PULL_OUT;
        phaseTicks = 0;
        modeHint = AerialKinematics.MODE_FLAP;
        pullOutYaw = hippo.getYRot() + (hippo.getRandom().nextBoolean() ? 22.0F : -22.0F);
    }

    @Nullable
    private LivingEntity validTarget() {
        if (!hippo.isAlive() || hippo.isVehicle() || hippo.isBaby() || hippo.isOrderedToSit()
                || !IafCompat.hippogryph(hippo).iaf$canMove() || hippo.isInWater() || hippo.isInLava()) {
            return null;
        }
        LivingEntity target = hippo.getTarget();
        if (target == null || !target.isAlive()) {
            return null;
        }
        if (target instanceof Player p && (p.isCreative() || p.isSpectator())) {
            return null;
        }
        return target;
    }
}
