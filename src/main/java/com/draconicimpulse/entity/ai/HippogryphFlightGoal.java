package com.draconicimpulse.entity.ai;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.AerialKinematics;
import com.draconicimpulse.entity.LightMounts;
import com.draconicimpulse.entity.WildAirspaceGuard;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.EnumSet;

public final class HippogryphFlightGoal extends Goal {
    private enum Phase {
        TAKEOFF,
        CRUISE,
        LANDING
    }

    private final TamableAnimal hippo;
    private Phase phase = Phase.TAKEOFF;
    private Vec3 waypoint = Vec3.ZERO;
    @Nullable
    private BlockPos landingPos;
    private float cruiseHeading;
    private int nextTakeoffTick = -1;
    private int phaseTicks;
    private int waypointTicks;
    private int flightEndTick;
    private int glideSwitchTick;
    private int stallTicks;
    private int borderRetargetCooldown;
    private boolean gliding;
    private boolean forceLand;
    private boolean landed;
    private boolean active;
    private byte modeHint = AerialKinematics.MODE_GROUND;
    @Nullable
    private Vec3 lastVelocity;

    public HippogryphFlightGoal(TamableAnimal hippo) {
        this.hippo = hippo;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    public boolean isControllingFlight() {
        return active;
    }

    public boolean shouldHoldFlight() {
        return active && phase != Phase.LANDING;
    }

    public boolean isLanding() {
        return active && phase == Phase.LANDING;
    }

    public boolean isRestingOnGround() {
        return !active && (nextTakeoffTick < 0 || hippo.tickCount < nextTakeoffTick);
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

    public void requestLanding() {
        forceLand = true;
    }

    public void deferTakeoff() {
        nextTakeoffTick = hippo.tickCount + 260 + hippo.getRandom().nextInt(200);
    }

    @Override
    public boolean canUse() {
        if (!canAutonomouslyFly()) {
            return false;
        }
        if ((IafCompat.hippogryph(hippo).iaf$isFlying() || IafCompat.hippogryph(hippo).iaf$isHovering())
                && !hippo.onGround() && !LightMounts.isTouchingSolidGround(hippo)) {
            return true;
        }
        if (nextTakeoffTick < 0) {
            nextTakeoffTick = hippo.tickCount + 140 + hippo.getRandom().nextInt(240);
            return false;
        }
        if (hippo.tickCount < nextTakeoffTick) {
            return false;
        }
        if (!AerialKinematics.hasHeadroom(hippo, 5)) {
            nextTakeoffTick = hippo.tickCount + 80;
            return false;
        }
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (!canAutonomouslyFly() || landed) {
            return false;
        }
        if (phase == Phase.LANDING && (hippo.onGround() || LightMounts.isTouchingSolidGround(hippo)) && phaseTicks > 6) {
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
        landed = false;
        phaseTicks = 0;
        waypointTicks = 0;
        stallTicks = 0;
        borderRetargetCooldown = 0;
        landingPos = null;
        hippo.setNoActionTime(0);
        hippo.getNavigation().stop();
        cruiseHeading = hippo.getYRot();

        RandomSource rand = hippo.getRandom();
        boolean alreadyHigh = (IafCompat.hippogryph(hippo).iaf$isFlying() || IafCompat.hippogryph(hippo).iaf$isHovering()) && !hippo.onGround()
                && hippo.getY() > AerialKinematics.surfaceY(hippo.level(), hippo.getBlockX(), hippo.getBlockZ()) + 6;
        flightEndTick = hippo.tickCount + (alreadyHigh ? 320 + rand.nextInt(400) : 520 + rand.nextInt(360));
        gliding = false;
        glideSwitchTick = hippo.tickCount + 50 + rand.nextInt(45);

        IafCompat.hippogryph(hippo).iaf$setHovering(false);
        IafCompat.hippogryph(hippo).iaf$setFlying(true);

        if (forceLand) {
            beginLanding();
        } else if (alreadyHigh) {
            phase = Phase.CRUISE;
            pickCruiseWaypoint(false, WildAirspaceGuard.isHeadingIntoBorder(hippo, WildAirspaceGuard.HIPPO_LOOKAHEAD));
        } else {
            phase = Phase.TAKEOFF;
            modeHint = AerialKinematics.MODE_TAKEOFF;
            pickTakeoffWaypoint();
        }
    }

    @Override
    public void stop() {
        boolean finishedLanding = landed || phase == Phase.LANDING;
        active = false;
        landed = false;
        lastVelocity = null;
        modeHint = AerialKinematics.MODE_GROUND;
        forceLand = false;
        landingPos = null;
        stallTicks = 0;
        borderRetargetCooldown = 0;
        if (!hippo.isVehicle() && (finishedLanding || hippo.onGround() || LightMounts.isTouchingSolidGround(hippo))) {
            IafCompat.hippogryph(hippo).iaf$setFlying(false);
            IafCompat.hippogryph(hippo).iaf$setHovering(false);
            hippo.setNoGravity(false);
            Vec3 vel = hippo.getDeltaMovement();
            hippo.setDeltaMovement(vel.x * 0.25D, Math.min(vel.y, 0.0D), vel.z * 0.25D);
        }
        nextTakeoffTick = hippo.tickCount + 260 + hippo.getRandom().nextInt(200);
    }

    @Override
    public void tick() {
        phaseTicks++;
        waypointTicks++;
        if (borderRetargetCooldown > 0) {
            borderRetargetCooldown--;
        }
        hippo.setNoActionTime(0);
        hippo.getNavigation().stop();
        if (phase != Phase.LANDING) {
            if (IafCompat.hippogryph(hippo).iaf$isHovering()) {
                IafCompat.hippogryph(hippo).iaf$setHovering(false);
            }
            if (!IafCompat.hippogryph(hippo).iaf$isFlying()) {
                IafCompat.hippogryph(hippo).iaf$setFlying(true);
            }
        }

        switch (phase) {
            case TAKEOFF -> tickTakeoff();
            case CRUISE -> tickCruise();
            case LANDING -> tickLanding();
        }
    }

    private void tickTakeoff() {
        modeHint = AerialKinematics.MODE_TAKEOFF;
        Vec3 steerTarget = AerialKinematics.avoidForwardObstacle(hippo, waypoint, 8.0D);
        double speed = Mth.lerp(Mth.clamp(phaseTicks / 24.0D, 0.0D, 1.0D), 0.24D, 0.46D);
        Vec3 vel = AerialKinematics.steerFlight(hippo, steerTarget, speed, 0.30D, 5.5F, 0.20D);
        if (phaseTicks <= 10 && vel.y < 0.24D) {
            vel = new Vec3(vel.x, 0.26D, vel.z);
            hippo.setDeltaMovement(vel);
        }
        lastVelocity = vel;

        int surfY = AerialKinematics.surfaceY(hippo.level(), hippo.getBlockX(), hippo.getBlockZ());
        if (phaseTicks >= 32 || (phaseTicks >= 16 && hippo.getY() >= surfY + 10.0D)) {
            if (forceLand) {
                beginLanding();
            } else {
                phase = Phase.CRUISE;
                phaseTicks = 0;
                stallTicks = 0;
                pickCruiseWaypoint(false, WildAirspaceGuard.isHeadingIntoBorder(hippo, WildAirspaceGuard.HIPPO_LOOKAHEAD));
            }
        }
    }

    private void tickCruise() {
        if (forceLand || hippo.tickCount >= flightEndTick) {
            beginLanding();
            return;
        }

        Level level = hippo.level();
        int surfY = AerialKinematics.surfaceY(level, hippo.getBlockX(), hippo.getBlockZ());
        double alt = hippo.getY() - surfY;

        if (hippo.tickCount >= glideSwitchTick) {
            RandomSource rand = hippo.getRandom();
            if (gliding) {
                gliding = false;
                glideSwitchTick = hippo.tickCount + 55 + rand.nextInt(45);
            } else if (alt >= 13.0D) {
                gliding = true;
                glideSwitchTick = hippo.tickCount + 85 + rand.nextInt(70);
            } else {
                glideSwitchTick = hippo.tickCount + 35;
            }
        }
        if (gliding && alt < 10.5D) {
            gliding = false;
            glideSwitchTick = hippo.tickCount + 60 + hippo.getRandom().nextInt(35);
        }

        double realHoriz = Math.hypot(hippo.getX() - hippo.xo, hippo.getZ() - hippo.zo);
        if (realHoriz < 0.10D) {
            stallTicks++;
        } else {
            stallTicks = Math.max(0, stallTicks - 2);
        }

        boolean outsideMargin = !WildAirspaceGuard.hasSafeMargin(level, hippo.getX(), hippo.getZ());
        boolean borderTurn = WildAirspaceGuard.shouldCheckThisTick(hippo)
                && WildAirspaceGuard.isHeadingIntoBorder(hippo, WildAirspaceGuard.HIPPO_LOOKAHEAD)
                && !WildAirspaceGuard.isTargetSafeInward(hippo, waypoint, WildAirspaceGuard.HIPPO_LOOKAHEAD);
        boolean stalled = stallTicks >= 5;

        double horizDist = Math.hypot(waypoint.x - hippo.getX(), waypoint.z - hippo.getZ());
        boolean waypointInvalid = horizDist < 12.0D
                || waypointTicks > 140
                || hippo.horizontalCollision
                || !WildAirspaceGuard.isTicking(level, waypoint.x, waypoint.z)
                || (borderRetargetCooldown <= 0 && !WildAirspaceGuard.hasSafeMargin(level, waypoint.x, waypoint.z))
                || !AerialKinematics.isAirClear(level, BlockPos.containing(waypoint.x, waypoint.y, waypoint.z));

        if (borderTurn || stalled || waypointInvalid) {
            boolean curveInward = borderTurn || outsideMargin;
            pickCruiseWaypoint(hippo.horizontalCollision || stalled, curveInward);
            if (curveInward) {
                borderRetargetCooldown = 16;
            }
            if (stalled) {
                stallTicks = 0;
                gliding = false;
            }
        }

        Vec3 target = waypoint;
        if (gliding) {
            double glideY = Math.max(surfY + 11.0D, hippo.getY() - 1.2D);
            target = new Vec3(waypoint.x, Math.min(waypoint.y, glideY), waypoint.z);
            modeHint = AerialKinematics.MODE_GLIDE;
        } else {
            double climbFloor = surfY + 18.0D;
            if (target.y < climbFloor) {
                target = new Vec3(target.x, climbFloor, target.z);
            }
            modeHint = AerialKinematics.MODE_FLAP;
        }

        Vec3 steerTarget = AerialKinematics.avoidForwardObstacle(hippo, target, 10.0D);
        if (steerTarget != target) {
            gliding = false;
            modeHint = AerialKinematics.MODE_FLAP;
        }

        double speed = gliding ? 0.58D : 0.50D;
        double maxVert = gliding ? 0.14D : 0.26D;
        float turnRate = (outsideMargin || borderTurn) ? 6.5F : (gliding ? 3.8F : 4.8F);
        double accel = (stalled || outsideMargin) ? 0.28D : (gliding ? 0.12D : 0.18D);
        lastVelocity = AerialKinematics.steerFlight(hippo, steerTarget, speed, maxVert, turnRate, accel);

        if ((stalled || outsideMargin) && Math.hypot(lastVelocity.x, lastVelocity.z) < 0.24D) {
            double dx = waypoint.x - hippo.getX();
            double dz = waypoint.z - hippo.getZ();
            double len = Math.hypot(dx, dz);
            if (len > 0.5D) {
                double boostVy = Mth.clamp((target.y - hippo.getY()) * 0.08D, -0.10D, 0.14D);
                lastVelocity = new Vec3((dx / len) * 0.34D, boostVy, (dz / len) * 0.34D);
                hippo.setDeltaMovement(lastVelocity);
                hippo.hasImpulse = true;
            }
        }
    }

    private void tickLanding() {
        if (landingPos == null) {
            landingPos = findLandingSpot();
            if (landingPos == null) {
                if (forceLand) {
                    modeHint = AerialKinematics.MODE_LANDING;
                    lastVelocity = AerialKinematics.steerFlight(hippo, hippo.position().add(0.0D, -6.0D, 0.0D), 0.12D, 0.16D, 4.0F, 0.18D);
                    return;
                }
                phase = Phase.CRUISE;
                phaseTicks = 0;
                stallTicks = 0;
                flightEndTick = hippo.tickCount + 120;
                pickCruiseWaypoint(false, WildAirspaceGuard.isHeadingIntoBorder(hippo, WildAirspaceGuard.HIPPO_LOOKAHEAD));
                return;
            }
        }

        double lx = landingPos.getX() + 0.5D;
        double ly = landingPos.getY();
        double lz = landingPos.getZ() + 0.5D;
        double horizDist = Math.hypot(lx - hippo.getX(), lz - hippo.getZ());
        double heightAbove = hippo.getY() - ly;

        if (hippo.onGround() || LightMounts.isTouchingSolidGround(hippo) || (horizDist < 1.8D && heightAbove <= 0.65D)) {
            IafCompat.hippogryph(hippo).iaf$setFlying(false);
            IafCompat.hippogryph(hippo).iaf$setHovering(false);
            hippo.setNoGravity(false);
            Vec3 vel = hippo.getDeltaMovement();
            hippo.setDeltaMovement(vel.x * 0.25D, Math.min(vel.y, -0.15D), vel.z * 0.25D);
            lastVelocity = null;
            modeHint = AerialKinematics.MODE_GROUND;
            landed = true;
            return;
        }

        double realHoriz = Math.hypot(hippo.getX() - hippo.xo, hippo.getZ() - hippo.zo);
        if (realHoriz < 0.06D && Math.abs(hippo.getY() - hippo.yo) < 0.04D) {
            stallTicks++;
        } else {
            stallTicks = Math.max(0, stallTicks - 2);
        }

        if (stallTicks >= 24 && phaseTicks < 180) {
            BlockPos retry = findLandingSpot();
            if (retry != null) {
                landingPos = retry;
                stallTicks = 0;
                return;
            }
        }

        boolean landingInvalid = !forceLand && (!WildAirspaceGuard.isTicking(hippo.level(), lx, lz)
                || stallTicks >= 24
                || phaseTicks > 240);
        if (landingInvalid || phaseTicks > 280) {
            landingPos = null;
            phaseTicks = 0;
            stallTicks = 0;
            if (!forceLand) {
                phase = Phase.CRUISE;
                flightEndTick = hippo.tickCount + 120;
                pickCruiseWaypoint(true, !WildAirspaceGuard.hasSafeMargin(hippo.level(), hippo.getX(), hippo.getZ()));
            }
            return;
        }

        boolean flaring = horizDist < 11.0D && heightAbove < 7.0D;
        modeHint = flaring ? AerialKinematics.MODE_LANDING : AerialKinematics.MODE_GLIDE;

        double targetY = horizDist > 8.0D ? ly + Math.min(8.0D, 2.5D + horizDist * 0.25D) : ly;
        Vec3 approach = new Vec3(lx, targetY, lz);
        if (!flaring) {
            approach = AerialKinematics.avoidForwardObstacle(hippo, approach, 8.0D);
        }

        double speed = flaring ? Mth.clamp(horizDist * 0.045D, 0.09D, 0.34D) : 0.48D;
        double maxVert = flaring ? 0.16D : 0.22D;
        lastVelocity = AerialKinematics.steerFlight(hippo, approach, speed, maxVert, flaring ? 6.5F : 4.5F, flaring ? 0.22D : 0.15D);
    }

    private void beginLanding() {
        phase = Phase.LANDING;
        phaseTicks = 0;
        stallTicks = 0;
        gliding = false;
        landingPos = findLandingSpot();
        modeHint = AerialKinematics.MODE_GLIDE;
    }

    @Nullable
    private BlockPos findLandingSpot() {
        BlockPos pos = AerialKinematics.findLandingPos(hippo, anchorPos(), 6, 28, false, true);
        if (pos != null) {
            return pos;
        }
        return AerialKinematics.findLandingPos(hippo, hippo.blockPosition(), 4, 24, false, false);
    }

    private void pickTakeoffWaypoint() {
        Level level = hippo.level();
        float yaw = hippo.getYRot();
        if (!WildAirspaceGuard.hasSafeMargin(level, hippo.getX(), hippo.getZ())) {
            double inward = WildAirspaceGuard.computeInteriorCurveHeading(hippo, Math.toRadians(yaw + 90.0F));
            yaw = (float) Math.toDegrees(inward) - 90.0F;
        }
        for (int attempt = 0; attempt < 5; attempt++) {
            float tryYaw = yaw + (attempt == 0 ? 0.0F : ((attempt & 1) == 0 ? 1 : -1) * attempt * 35.0F);
            float rad = tryYaw * Mth.DEG_TO_RAD;
            double tx = hippo.getX() - Mth.sin(rad) * 16.0D;
            double tz = hippo.getZ() + Mth.cos(rad) * 16.0D;
            if (!WildAirspaceGuard.isTicking(level, tx, tz)) {
                continue;
            }
            int sy = AerialKinematics.surfaceY(level, Mth.floor(tx), Mth.floor(tz));
            Vec3 cand = new Vec3(tx, Math.max(hippo.getY() + 10.0D, sy + 14.0D), tz);
            if (AerialKinematics.isPathClear(level, hippo.getEyePosition().add(0.0D, 1.5D, 0.0D), cand, hippo)) {
                waypoint = cand;
                cruiseHeading = tryYaw;
                waypointTicks = 0;
                return;
            }
        }
        float rad = yaw * Mth.DEG_TO_RAD;
        waypoint = hippo.position().add(-Mth.sin(rad) * 14.0D, 10.0D, Mth.cos(rad) * 14.0D);
        cruiseHeading = yaw;
        waypointTicks = 0;
    }

    private void pickCruiseWaypoint(boolean turnHard, boolean borderReturn) {
        Level level = hippo.level();
        RandomSource rand = hippo.getRandom();

        double baseHeadingRad;
        if (borderReturn) {
            baseHeadingRad = WildAirspaceGuard.computeInteriorCurveHeading(hippo, WildAirspaceGuard.currentHeadingRad(hippo));
            cruiseHeading = (float) Math.toDegrees(baseHeadingRad) - 90.0F;
        } else {
            BlockPos home = IafCompat.hippogryph(hippo).iaf$hasHomePosition()
                    ? IafCompat.hippogryph(hippo).iaf$getHomePos()
                    : null;
            if (home != null && WildAirspaceGuard.hasSafeMargin(level, home.getX() + 0.5D, home.getZ() + 0.5D)) {
                double hdx = home.getX() + 0.5D - hippo.getX();
                double hdz = home.getZ() + 0.5D - hippo.getZ();
                if (hdx * hdx + hdz * hdz > 44.0D * 44.0D) {
                    float homeYaw = (float) (Mth.atan2(hdz, hdx) * Mth.RAD_TO_DEG) - 90.0F;
                    cruiseHeading = homeYaw + (rand.nextFloat() - 0.5F) * 50.0F;
                } else {
                    cruiseHeading += (rand.nextFloat() - 0.5F) * (turnHard ? 140.0F : 90.0F);
                }
            } else {
                cruiseHeading += (rand.nextFloat() - 0.5F) * (turnHard ? 150.0F : 100.0F);
            }
            baseHeadingRad = Math.toRadians(cruiseHeading + 90.0F);
        }

        double[] distances = borderReturn
                ? new double[]{
                        30.0D + rand.nextDouble() * 14.0D,
                        22.0D + rand.nextDouble() * 8.0D,
                        16.0D + rand.nextDouble() * 4.0D
                }
                : new double[]{
                        32.0D + rand.nextDouble() * 22.0D,
                        22.0D + rand.nextDouble() * 10.0D,
                        16.0D + rand.nextDouble() * 6.0D
                };

        Vec3 picked = WildAirspaceGuard.pickSafeAirPoint(
                hippo,
                baseHeadingRad,
                distances,
                borderReturn,
                (tx, tz, ticking) -> {
                    int surf = AerialKinematics.surfaceY(level, Mth.floor(tx), Mth.floor(tz));
                    int minY = Math.max(level.getMinBuildHeight() + 12, surf + (gliding ? 14 : 18));
                    return Mth.clamp(minY + rand.nextDouble() * 11.0D, level.getMinBuildHeight() + 12, level.getMaxBuildHeight() - 12);
                }
        );

        if (picked != null && AerialKinematics.isAirClear(level, BlockPos.containing(picked.x, picked.y, picked.z))) {
            waypoint = picked;
            cruiseHeading = (float) (Mth.atan2(picked.z - hippo.getZ(), picked.x - hippo.getX()) * Mth.RAD_TO_DEG) - 90.0F;
            waypointTicks = 0;
            return;
        }

        double fx = hippo.getX() + Math.cos(baseHeadingRad) * 18.0D;
        double fz = hippo.getZ() + Math.sin(baseHeadingRad) * 18.0D;
        int surf = AerialKinematics.surfaceY(level, hippo.getBlockX(), hippo.getBlockZ());
        waypoint = new Vec3(fx, Math.max(hippo.getY() + 2.0D, surf + 18.0D), fz);
        waypointTicks = 0;
    }

    private BlockPos anchorPos() {
        if (IafCompat.hippogryph(hippo).iaf$hasHomePosition() && IafCompat.hippogryph(hippo).iaf$getHomePos() != null && !forceLand) {
            return IafCompat.hippogryph(hippo).iaf$getHomePos();
        }
        return hippo.blockPosition();
    }

    private boolean canAutonomouslyFly() {
        return hippo.isAlive()
                && !hippo.isVehicle()
                && !hippo.isBaby()
                && !hippo.isOrderedToSit()
                && !hippo.isInLove()
                && !hippo.isInWater()
                && !hippo.isInLava()
                && IafCompat.hippogryph(hippo).iaf$canMove()
                && hippo.getTarget() == null;
    }
}
