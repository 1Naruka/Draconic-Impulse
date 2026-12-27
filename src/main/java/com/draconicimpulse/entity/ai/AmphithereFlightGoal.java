package com.draconicimpulse.entity.ai;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.AerialKinematics;
import com.draconicimpulse.entity.DragonMath;
import com.draconicimpulse.entity.LightMounts;
import com.draconicimpulse.entity.WildAirspaceGuard;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import javax.annotation.Nullable;

public final class AmphithereFlightGoal extends Goal {
    private enum Phase {
        TAKEOFF,
        CRUISE,
        LANDING
    }

    private final TamableAnimal amp;
    private Phase phase = Phase.TAKEOFF;
    private BlockPos flightOrigin;
    private Vec3 waypoint = Vec3.ZERO;
    @Nullable
    private BlockPos landingPos;
    private float cruiseHeading;
    private float escortAngle;
    private int nextTakeoffTick = -1;
    private int phaseTicks;
    private int waypointTicks;
    private int flightEndTick;
    private int glideSwitchTick;
    private int stuckCheckTicks;
    private int escapeTicks;
    private Vec3 lastCheckPos = Vec3.ZERO;
    private boolean gliding;
    private boolean forceLand;
    private boolean active;
    private byte modeHint = AerialKinematics.MODE_GROUND;

    public AmphithereFlightGoal(TamableAnimal amp) {
        this.amp = amp;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    public boolean isControllingFlight() {
        return active;
    }

    public boolean isWildFlight() {
        return active && !amp.isTame() && !amp.isVehicle();
    }

    public boolean shouldHoldFlight() {
        return active && phase != Phase.LANDING;
    }

    public byte getModeHint() {
        return active ? modeHint : AerialKinematics.MODE_GROUND;
    }

    public void requestLanding() {
        forceLand = true;
    }

    public void deferTakeoff() {
        nextTakeoffTick = amp.tickCount + 220 + amp.getRandom().nextInt(300);
    }

    @Override
    public boolean canUse() {
        if (!canAutonomouslyFly()) {
            return false;
        }
        if ((IafCompat.amphithere(amp).iaf$isFlying() && !amp.onGround() && !LightMounts.isTouchingSolidGround(amp))
                || isUntamedRodeo()) {
            return true;
        }
        if (isEscortingOwner()) {
            LivingEntity owner = amp.getOwner();
            if (owner != null && amp.distanceToSqr(owner) > 16.0D * 16.0D && AerialKinematics.hasHeadroom(amp, 4)) {
                return true;
            }
        }
        if (nextTakeoffTick < 0) {
            nextTakeoffTick = amp.tickCount + 70 + amp.getRandom().nextInt(160);
            return false;
        }
        if (amp.tickCount < nextTakeoffTick) {
            return false;
        }
        if (!AerialKinematics.hasHeadroom(amp, 4)) {
            nextTakeoffTick = amp.tickCount + 70;
            return false;
        }
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (!canAutonomouslyFly()) {
            return false;
        }
        if (phase == Phase.LANDING && (amp.onGround() || LightMounts.isTouchingSolidGround(amp)) && phaseTicks > 8) {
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
        flightOrigin = amp.blockPosition();
        phaseTicks = 0;
        waypointTicks = 0;
        stuckCheckTicks = 0;
        escapeTicks = 0;
        landingPos = null;
        lastCheckPos = amp.position();
        amp.getNavigation().stop();
        cruiseHeading = amp.getYRot();
        escortAngle = amp.getRandom().nextFloat() * Mth.TWO_PI;

        RandomSource rand = amp.getRandom();
        flightEndTick = amp.tickCount + 440 + rand.nextInt(420);
        gliding = false;
        glideSwitchTick = amp.tickCount + 45 + rand.nextInt(45);

        int canopyY = AerialKinematics.surfaceY(amp.level(), amp.getBlockX(), amp.getBlockZ());
        boolean alreadyHigh = IafCompat.amphithere(amp).iaf$isFlying() && !amp.onGround() && amp.getY() > canopyY + 5.0D;
        IafCompat.amphithere(amp).iaf$setFlying(true);

        if (forceLand && !isUntamedRodeo()) {
            beginLanding();
        } else if (alreadyHigh) {
            phase = Phase.CRUISE;
            pickCruiseWaypoint(false);
        } else {
            phase = Phase.TAKEOFF;
            modeHint = AerialKinematics.MODE_TAKEOFF;
            IafCompat.amphithere(amp).iaf$flapWings();
            pickTakeoffWaypoint();
        }
    }

    @Override
    public void stop() {
        active = false;
        modeHint = AerialKinematics.MODE_GROUND;
        forceLand = false;
        landingPos = null;
        escapeTicks = 0;
        if (!(amp.getControllingPassenger() instanceof Player) && (amp.onGround() || LightMounts.isTouchingSolidGround(amp))) {
            IafCompat.amphithere(amp).iaf$setFlying(false);
            Vec3 vel = amp.getDeltaMovement();
            amp.setDeltaMovement(vel.x * 0.25D, Math.min(vel.y, 0.0D), vel.z * 0.25D);
        }
        nextTakeoffTick = amp.tickCount + 220 + amp.getRandom().nextInt(300);
    }

    @Override
    public void tick() {
        phaseTicks++;
        waypointTicks++;
        amp.getNavigation().stop();

        if (phase == Phase.CRUISE && !isUntamedRodeo()
                && (forceLand || (amp.tickCount >= flightEndTick && !isEscortingOwner()))) {
            beginLanding();
        }

        if (phase != Phase.LANDING && !IafCompat.amphithere(amp).iaf$isFlying()) {
            IafCompat.amphithere(amp).iaf$setFlying(true);
        }

        if (phase != Phase.LANDING && escapeTicks == 0) {
            stuckCheckTicks++;
            if (stuckCheckTicks >= 12) {
                if (amp.position().distanceToSqr(lastCheckPos) < 0.45D) {
                    escapeTicks = 16;
                    gliding = false;
                    pickCruiseWaypoint(true);
                }
                lastCheckPos = amp.position();
                stuckCheckTicks = 0;
            }
        }

        if (escapeTicks > 0) {
            escapeTicks--;
            modeHint = AerialKinematics.MODE_FLAP;
            if ((escapeTicks & 7) == 0) {
                IafCompat.amphithere(amp).iaf$flapWings();
            }
            float rad = (cruiseHeading + 55.0F) * Mth.DEG_TO_RAD;
            Vec3 escape = amp.position().add(-Mth.sin(rad) * 10.0D, 8.0D, Mth.cos(rad) * 10.0D);
            AerialKinematics.steerFlight(amp, escape, 0.42D, 0.30D, 7.0F, 0.22D);
            return;
        }

        switch (phase) {
            case TAKEOFF -> tickTakeoff();
            case CRUISE -> tickCruise();
            case LANDING -> tickLanding();
        }
    }

    private void tickTakeoff() {
        modeHint = AerialKinematics.MODE_TAKEOFF;
        if (phaseTicks == 1 || phaseTicks == 14) {
            IafCompat.amphithere(amp).iaf$flapWings();
        }
        Vec3 steerTarget = AerialKinematics.avoidForwardObstacle(amp, waypoint, 7.5D);
        double speed = Mth.lerp(Mth.clamp(phaseTicks / 22.0D, 0.0D, 1.0D), 0.24D, 0.48D);
        Vec3 vel = AerialKinematics.steerFlight(amp, steerTarget, speed, 0.30D, 6.0F, 0.20D);
        if (phaseTicks <= 10 && vel.y < 0.24D) {
            amp.setDeltaMovement(vel.x, 0.26D, vel.z);
        }

        int canopyY = AerialKinematics.surfaceY(amp.level(), amp.getBlockX(), amp.getBlockZ());
        if (phaseTicks >= 30 || (phaseTicks >= 15 && amp.getY() >= canopyY + 8.0D)) {
            if (forceLand && !isUntamedRodeo()) {
                beginLanding();
            } else {
                phase = Phase.CRUISE;
                phaseTicks = 0;
                pickCruiseWaypoint(false);
            }
        }
    }

    private void tickCruise() {
        Level level = amp.level();
        int canopyY = AerialKinematics.surfaceY(level, amp.getBlockX(), amp.getBlockZ());
        double clearance = amp.getY() - canopyY;

        if (isEscortingOwner()) {
            tickOwnerEscort(canopyY);
            return;
        }

        if (amp.tickCount >= glideSwitchTick) {
            RandomSource rand = amp.getRandom();
            if (gliding) {
                gliding = false;
                glideSwitchTick = amp.tickCount + 50 + rand.nextInt(45);
                IafCompat.amphithere(amp).iaf$flapWings();
            } else if (clearance >= 9.0D) {
                gliding = true;
                glideSwitchTick = amp.tickCount + 80 + rand.nextInt(70);
            } else {
                glideSwitchTick = amp.tickCount + 30;
            }
        }
        if (gliding && clearance < 7.0D) {
            gliding = false;
            glideSwitchTick = amp.tickCount + 55 + amp.getRandom().nextInt(35);
            IafCompat.amphithere(amp).iaf$flapWings();
        }

        double horizDist = Math.hypot(waypoint.x - amp.getX(), waypoint.z - amp.getZ());
        boolean unsafe = isWildFlight() && WildAirspaceGuard.shouldCheckThisTick(amp)
                && !WildAirspaceGuard.isSafeSegment(level, amp.getX(), amp.getZ(), waypoint.x, waypoint.z);
        if (horizDist < 9.0D || waypointTicks > 150 || amp.horizontalCollision || unsafe) {
            pickCruiseWaypoint(amp.horizontalCollision);
            horizDist = Math.hypot(waypoint.x - amp.getX(), waypoint.z - amp.getZ());
        }

        Vec3 target = waypoint;
        double minCruiseY = canopyY + (gliding ? 7.5D : 12.0D);
        if (target.y < minCruiseY) {
            target = new Vec3(target.x, minCruiseY, target.z);
        }

        double dy = target.y - amp.getY();
        boolean swooping = !gliding && dy < -5.5D && clearance > 12.0D && horizDist > 12.0D;
        if (swooping) {
            modeHint = AerialKinematics.MODE_DIVE;
        } else if (gliding) {
            double glideY = Math.max(canopyY + 7.5D, amp.getY() - 1.1D);
            target = new Vec3(target.x, Math.min(target.y, glideY), target.z);
            modeHint = AerialKinematics.MODE_GLIDE;
        } else {
            modeHint = AerialKinematics.MODE_FLAP;
        }

        Vec3 steerTarget = AerialKinematics.avoidForwardObstacle(amp, target, 9.0D);
        if (steerTarget != target) {
            gliding = false;
            modeHint = AerialKinematics.MODE_FLAP;
        }

        double speed = swooping ? 0.66D : (gliding ? 0.56D : 0.48D);
        double maxVert = swooping ? 0.34D : (gliding ? 0.14D : 0.26D);
        float turnRate = gliding ? 4.4F : 5.6F;
        AerialKinematics.steerFlight(amp, steerTarget, speed, maxVert, turnRate, gliding ? 0.13D : 0.19D);
    }

    private void tickOwnerEscort(int canopyY) {
        LivingEntity owner = amp.getOwner();
        if (owner == null) {
            return;
        }
        escortAngle += 0.045F;
        double radius = 14.0D;
        double tx = owner.getX() + Math.cos(escortAngle) * radius;
        double tz = owner.getZ() + Math.sin(escortAngle) * radius;
        int targetSurf = AerialKinematics.surfaceY(amp.level(), Mth.floor(tx), Mth.floor(tz));
        double ty = Math.max(Math.max(owner.getY() + 10.0D, targetSurf + 8.0D), canopyY + 7.0D);

        Vec3 rawTarget = new Vec3(tx, ty, tz);
        Vec3 steerTarget = AerialKinematics.avoidForwardObstacle(amp, rawTarget, 8.5D);
        double distOwner = Math.hypot(owner.getX() - amp.getX(), owner.getZ() - amp.getZ());
        boolean catchingUp = distOwner > 26.0D;
        boolean climbing = steerTarget.y - amp.getY() > 2.2D;
        modeHint = (catchingUp || climbing) ? AerialKinematics.MODE_FLAP : AerialKinematics.MODE_GLIDE;
        double speed = catchingUp ? 0.62D : 0.50D;
        AerialKinematics.steerFlight(amp, steerTarget, speed, 0.28D, 5.8F, 0.18D);
    }

    private void tickLanding() {
        boolean wild = isWildFlight();
        if (landingPos == null || (wild && !WildAirspaceGuard.isTicking(amp.level(), landingPos.getX(), landingPos.getZ()))) {
            BlockPos center = wild ? amp.blockPosition() : anchorPos();
            landingPos = AerialKinematics.findLandingPos(amp, center, wild ? 0 : 8, 30, false, false);
            if (landingPos == null) {
                if (forceLand) {
                    modeHint = AerialKinematics.MODE_LANDING;
                    AerialKinematics.steerFlight(amp, amp.position().add(0.0D, -6.0D, 0.0D), 0.12D, 0.16D, 4.5F, 0.18D);
                    return;
                }
                phase = Phase.CRUISE;
                phaseTicks = 0;
                flightEndTick = amp.tickCount + 140;
                pickCruiseWaypoint(false);
                return;
            }
        }

        double lx = landingPos.getX() + 0.5D;
        double ly = landingPos.getY();
        double lz = landingPos.getZ() + 0.5D;
        double horizDist = Math.hypot(lx - amp.getX(), lz - amp.getZ());
        double heightAbove = amp.getY() - ly;

        if (LightMounts.isTouchingSolidGround(amp) || (!wild && horizDist < 1.8D && heightAbove <= 0.65D)) {
            IafCompat.amphithere(amp).iaf$setFlying(false);
            Vec3 vel = amp.getDeltaMovement();
            amp.setDeltaMovement(vel.x * 0.25D, Math.min(vel.y, -0.15D), vel.z * 0.25D);
            modeHint = AerialKinematics.MODE_GROUND;
            phaseTicks = 100;
            return;
        }

        if (phaseTicks > 210 && (!wild || amp.getDeltaMovement().y >= -0.05D)) {
            landingPos = null;
            phaseTicks = 0;
            if (!forceLand && !wild) {
                phase = Phase.CRUISE;
                flightEndTick = amp.tickCount + 120;
                pickCruiseWaypoint(false);
            }
            return;
        }

        boolean flaring = horizDist < 10.5D && heightAbove < 6.5D;
        modeHint = flaring ? AerialKinematics.MODE_LANDING : AerialKinematics.MODE_GLIDE;

        boolean close = wild && horizDist <= 7.5D;
        double targetY = close ? ly - 0.5D : ly;
        if (horizDist > 7.5D) {
            targetY += Math.min(8.0D, 2.5D + horizDist * 0.25D);
        }
        Vec3 approach = new Vec3(lx, targetY, lz);
        if (!flaring && !close) {
            approach = AerialKinematics.avoidForwardObstacle(amp, approach, 7.5D);
        }

        double speed = flaring ? Mth.clamp(horizDist * 0.045D, 0.09D, 0.34D) : 0.46D;
        if (close) {
            speed = Math.min(speed, 0.46D * DragonMath.smoothstep(0.0F, 7.5F, (float) horizDist));
        }
        double maxVert = flaring ? 0.16D : 0.22D;
        boolean braking = flaring || close;
        AerialKinematics.steerFlight(amp, approach, speed, maxVert, braking ? 6.5F : 4.8F, braking ? 0.22D : 0.15D);
    }

    private void beginLanding() {
        phase = Phase.LANDING;
        phaseTicks = 0;
        escapeTicks = 0;
        gliding = false;
        landingPos = null;
        modeHint = AerialKinematics.MODE_GLIDE;
    }

    private void pickTakeoffWaypoint() {
        Level level = amp.level();
        float yaw = amp.getYRot();
        for (int attempt = 0; attempt < 5; attempt++) {
            float tryYaw = yaw + (attempt == 0 ? 0.0F : ((attempt & 1) == 0 ? 1 : -1) * attempt * 35.0F);
            float rad = tryYaw * Mth.DEG_TO_RAD;
            double tx = amp.getX() - Mth.sin(rad) * 14.0D;
            double tz = amp.getZ() + Mth.cos(rad) * 14.0D;
            if (isWildFlight() && !WildAirspaceGuard.isTicking(level, tx, tz)) {
                continue;
            }
            int canopyY = AerialKinematics.surfaceY(level, Mth.floor(tx), Mth.floor(tz));
            Vec3 cand = new Vec3(tx, Math.max(amp.getY() + 9.0D, canopyY + 11.0D), tz);
            if (AerialKinematics.isPathClear(level, amp.getEyePosition().add(0.0D, 1.5D, 0.0D), cand, amp)) {
                waypoint = cand;
                cruiseHeading = tryYaw;
                waypointTicks = 0;
                return;
            }
        }
        int canopyY = AerialKinematics.surfaceY(level, amp.getBlockX(), amp.getBlockZ());
        waypoint = new Vec3(amp.getX(), Math.max(amp.getY() + 10.0D, canopyY + 12.0D), amp.getZ());
        waypointTicks = 0;
    }

    private void pickCruiseWaypoint(boolean turnHard) {
        Level level = amp.level();
        RandomSource rand = amp.getRandom();

        boolean wild = isWildFlight();
        BlockPos home = wild ? flightOrigin : IafCompat.amphithere(amp).iaf$getHomePos();
        if (!isUntamedRodeo() && (wild || IafCompat.amphithere(amp).iaf$hasHomePosition()) && home != null) {
            double hdx = home.getX() + 0.5D - amp.getX();
            double hdz = home.getZ() + 0.5D - amp.getZ();
            if (hdx * hdx + hdz * hdz > 42.0D * 42.0D) {
                float homeYaw = (float) (Mth.atan2(hdz, hdx) * Mth.RAD_TO_DEG) - 90.0F;
                cruiseHeading = homeYaw + (rand.nextFloat() - 0.5F) * 50.0F;
            } else {
                cruiseHeading += (rand.nextFloat() - 0.5F) * (turnHard ? 140.0F : 95.0F);
            }
        } else {
            cruiseHeading += (rand.nextFloat() - 0.5F) * (turnHard ? 150.0F : 110.0F);
        }

        for (int attempt = 0; attempt < 6; attempt++) {
            float tryHeading = cruiseHeading + attempt * 38.0F * ((attempt & 1) == 0 ? 1.0F : -1.0F);
            float rad = tryHeading * Mth.DEG_TO_RAD;
            double dist = wild ? 22.0D + rand.nextDouble() * 14.0D : 28.0D + rand.nextDouble() * 24.0D;
            double tx = amp.getX() - Mth.sin(rad) * dist;
            double tz = amp.getZ() + Mth.cos(rad) * dist;
            BlockPos check = BlockPos.containing(tx, amp.getY(), tz);
            boolean safe = wild ? WildAirspaceGuard.isSafeSegment(level, amp.getX(), amp.getZ(), tx, tz)
                    : level.hasChunkAt(check);
            if (!safe) {
                continue;
            }
            int canopyY = AerialKinematics.surfaceY(level, check.getX(), check.getZ());
            int minY = Math.max(level.getMinBuildHeight() + 10, canopyY + (gliding ? 8 : 12));
            double ty = Mth.clamp(minY + rand.nextDouble() * 10.0D, level.getMinBuildHeight() + 10, level.getMaxBuildHeight() - 12);
            BlockPos airPos = BlockPos.containing(tx, ty, tz);
            if (AerialKinematics.isAirClear(level, airPos)) {
                cruiseHeading = tryHeading;
                waypoint = new Vec3(tx, ty, tz);
                waypointTicks = 0;
                return;
            }
        }

        int canopyY = AerialKinematics.surfaceY(level, amp.getBlockX(), amp.getBlockZ());
        if (wild) {
            double inward = WildAirspaceGuard.computeInteriorCurveHeading(amp, WildAirspaceGuard.currentHeadingRad(amp));
            Vec3 nearby = WildAirspaceGuard.pickSafeAirPoint(amp, inward, new double[]{16.0D}, false,
                    (x, z, ticking) -> canopyY + 14.0D);
            waypoint = nearby != null ? nearby : amp.position();
            if (nearby == null) {
                flightEndTick = amp.tickCount;
            }
        } else {
            waypoint = new Vec3(amp.getX(), Math.max(amp.getY() + 6.0D, canopyY + 14.0D), amp.getZ());
        }
        waypointTicks = 0;
    }

    private BlockPos anchorPos() {
        if (IafCompat.amphithere(amp).iaf$hasHomePosition() && IafCompat.amphithere(amp).iaf$getHomePos() != null && !forceLand) {
            return IafCompat.amphithere(amp).iaf$getHomePos();
        }
        return amp.blockPosition();
    }

    private boolean isUntamedRodeo() {
        return !amp.isTame() && IafCompat.amphithere(amp).iaf$getUntamedRider() != null;
    }

    private boolean isEscortingOwner() {
        return amp.isTame() && IafCompat.amphithere(amp).iaf$getCommand() == 2 && amp.getOwner() != null && !amp.isOrderedToSit();
    }

    private boolean canAutonomouslyFly() {
        return amp.isAlive()
                && !(amp.getControllingPassenger() instanceof Player)
                && !amp.isBaby()
                && !amp.isOrderedToSit()
                && !amp.isInLove()
                && !IafCompat.amphithere(amp).iaf$isFallen()
                && !amp.isInWater()
                && !amp.isInLava()
                && IafCompat.amphithere(amp).iaf$canMove()
                && amp.getTarget() == null;
    }
}
