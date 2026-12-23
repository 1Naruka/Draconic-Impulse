package com.draconicimpulse.entity.ai;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.AerialKinematics;
import com.draconicimpulse.entity.LightMounts;
import com.draconicimpulse.entity.WildAirspaceGuard;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import javax.annotation.Nullable;

public final class HippogryphFlightGoal extends Goal {
    private static final double MIN_CRUISE_ALT = 14.0D;
    private static final double MAX_CRUISE_ALT = 28.0D;
    private static final double HARD_CEILING_ALT = 34.0D;
    private static final double MAX_BUILD_MARGIN = 12.0D;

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

    public static double maxAltitudeY(Level level, int x, int z) {
        int surf = AerialKinematics.surfaceY(level, x, z);
        double minY = level.getMinBuildHeight() + 24.0D;
        double maxY = level.getMaxBuildHeight() - MAX_BUILD_MARGIN;
        return Mth.clamp(surf + HARD_CEILING_ALT, minY, maxY);
    }

    public static double maxCruiseY(Level level, int x, int z) {
        int surf = AerialKinematics.surfaceY(level, x, z);
        double minY = level.getMinBuildHeight() + 18.0D;
        double maxY = level.getMaxBuildHeight() - (MAX_BUILD_MARGIN + 2.0D);
        return Mth.clamp(surf + MAX_CRUISE_ALT, minY, maxY);
    }

    public static double clampCruiseY(Level level, int x, int z, double y) {
        int surf = AerialKinematics.surfaceY(level, x, z);
        double maxY = maxCruiseY(level, x, z);
        double minY = Math.min(Math.max(level.getMinBuildHeight() + 12.0D, surf + MIN_CRUISE_ALT), maxY - 2.0D);
        return Mth.clamp(y, minY, maxY);
    }

    public static boolean enforceWildCeiling(TamableAnimal hippo, boolean hovering) {
        Level level = hippo.level();
        BlockPos pos = hippo.blockPosition();
        double ceilingY = maxAltitudeY(level, pos.getX(), pos.getZ());
        Vec3 vel = hippo.getDeltaMovement();
        if (hippo.getY() > ceilingY) {
            if (hovering) {
                IafCompat.hippogryph(hippo).iaf$setHovering(false);
            }
            double excess = hippo.getY() - ceilingY;
            double desiredVy = -Mth.clamp(0.14D + excess * 0.025D, 0.14D, 0.36D);
            if (vel.y > desiredVy) {
                double nextY = Math.min(-0.06D, Mth.lerp(0.35D, vel.y, desiredVy));
                hippo.setDeltaMovement(vel.x, nextY, vel.z);
                hippo.hasImpulse = true;
            }
            return true;
        }
        if (hippo.getY() > ceilingY - 2.0D && vel.y > 0.0D) {
            double damp = Mth.clamp((ceilingY - hippo.getY()) * 0.5D, 0.0D, 1.0D);
            hippo.setDeltaMovement(vel.x, vel.y * damp, vel.z);
        }
        return false;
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
        if (phase == Phase.LANDING && (hippo.onGround() || LightMounts.isTouchingSolidGround(hippo)) && phaseTicks > 3) {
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
        if (flightEndTick <= 0 || !alreadyHigh) {
            flightEndTick = hippo.tickCount + (alreadyHigh ? 240 + rand.nextInt(260) : 420 + rand.nextInt(320));
        }
        gliding = false;
        glideSwitchTick = hippo.tickCount + 50 + rand.nextInt(45);

        IafCompat.hippogryph(hippo).iaf$setHovering(false);
        IafCompat.hippogryph(hippo).iaf$setFlying(true);

        if (forceLand || (alreadyHigh && hippo.tickCount >= flightEndTick)) {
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
        boolean finishedLanding = landed || hippo.onGround() || LightMounts.isTouchingSolidGround(hippo);
        active = false;
        landed = false;
        lastVelocity = null;
        modeHint = AerialKinematics.MODE_GROUND;
        forceLand = false;
        landingPos = null;
        stallTicks = 0;
        borderRetargetCooldown = 0;
        if (!hippo.isVehicle() && finishedLanding) {
            IafCompat.hippogryph(hippo).iaf$clearFlightState();
            Vec3 vel = hippo.getDeltaMovement();
            hippo.setDeltaMovement(vel.x * 0.20D, Math.min(vel.y, 0.0D), vel.z * 0.20D);
        }
        if (finishedLanding) {
            flightEndTick = 0;
            nextTakeoffTick = hippo.tickCount + 360 + hippo.getRandom().nextInt(320);
        } else {
            nextTakeoffTick = hippo.tickCount + 260 + hippo.getRandom().nextInt(200);
        }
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
        if (IafCompat.hippogryph(hippo).iaf$isHovering()) {
            IafCompat.hippogryph(hippo).iaf$setHovering(false);
        }
        if (phase != Phase.LANDING && !IafCompat.hippogryph(hippo).iaf$isFlying()) {
            IafCompat.hippogryph(hippo).iaf$setFlying(true);
        }

        switch (phase) {
            case TAKEOFF -> tickTakeoff();
            case CRUISE -> tickCruise();
            case LANDING -> tickLanding();
        }
    }

    private void tickTakeoff() {
        modeHint = AerialKinematics.MODE_TAKEOFF;
        Level level = hippo.level();
        int bx = hippo.getBlockX();
        int bz = hippo.getBlockZ();
        int surfY = AerialKinematics.surfaceY(level, bx, bz);
        double cruiseMaxY = maxCruiseY(level, bx, bz);

        Vec3 steerTarget = AerialKinematics.avoidForwardObstacle(hippo, waypoint, 8.0D);
        if (steerTarget.y > cruiseMaxY) {
            steerTarget = new Vec3(steerTarget.x, cruiseMaxY, steerTarget.z);
        }
        double speed = Mth.lerp(Mth.clamp(phaseTicks / 24.0D, 0.0D, 1.0D), 0.24D, 0.46D);
        Vec3 vel = AerialKinematics.steerFlight(hippo, steerTarget, speed, 0.30D, 5.5F, 0.20D);
        if (phaseTicks <= 10 && vel.y < 0.24D && hippo.getY() < Math.min(surfY + 12.0D, cruiseMaxY - 2.0D)) {
            vel = new Vec3(vel.x, 0.26D, vel.z);
            hippo.setDeltaMovement(vel);
        }
        lastVelocity = vel;

        if (hippo.getY() >= cruiseMaxY - 2.0D || phaseTicks >= 32 || (phaseTicks >= 16 && hippo.getY() >= surfY + 10.0D)) {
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
        int bx = hippo.getBlockX();
        int bz = hippo.getBlockZ();
        int surfY = AerialKinematics.surfaceY(level, bx, bz);
        double cruiseMaxY = maxCruiseY(level, bx, bz);
        double ceilingY = maxAltitudeY(level, bx, bz);
        double alt = hippo.getY() - surfY;
        boolean overCeiling = hippo.getY() > ceilingY;

        if (overCeiling) {
            gliding = true;
        } else if (hippo.tickCount >= glideSwitchTick) {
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
        if (!overCeiling && gliding && alt < 10.5D) {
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
                gliding = overCeiling;
            }
        }

        Vec3 target = waypoint;
        if (overCeiling) {
            double descentY = Math.min(cruiseMaxY - 4.0D, hippo.getY() - 6.0D);
            target = new Vec3(waypoint.x, Math.min(waypoint.y, descentY), waypoint.z);
            modeHint = AerialKinematics.MODE_GLIDE;
        } else if (gliding) {
            double glideY = Math.max(surfY + 11.0D, hippo.getY() - 1.2D);
            target = new Vec3(waypoint.x, Math.min(Math.min(waypoint.y, glideY), cruiseMaxY), waypoint.z);
            modeHint = AerialKinematics.MODE_GLIDE;
        } else {
            double climbFloor = Math.min(surfY + 16.0D, cruiseMaxY - 2.0D);
            double clampedY = Mth.clamp(target.y, climbFloor, cruiseMaxY);
            if (clampedY != target.y) {
                target = new Vec3(target.x, clampedY, target.z);
            }
            modeHint = AerialKinematics.MODE_FLAP;
        }

        Vec3 steerTarget = AerialKinematics.avoidForwardObstacle(hippo, target, 10.0D);
        if (steerTarget != target) {
            double steerMaxY = overCeiling ? Math.min(cruiseMaxY - 2.0D, hippo.getY() - 2.0D) : ceilingY - 1.0D;
            if (steerTarget.y > steerMaxY) {
                steerTarget = new Vec3(steerTarget.x, steerMaxY, steerTarget.z);
            }
            if (!overCeiling) {
                gliding = false;
                modeHint = AerialKinematics.MODE_FLAP;
            }
        }

        double speed = gliding ? 0.58D : 0.50D;
        double maxVert = overCeiling ? 0.34D : (gliding ? 0.14D : 0.26D);
        float turnRate = (outsideMargin || borderTurn) ? 6.5F : (gliding ? 3.8F : 4.8F);
        double accel = (stalled || outsideMargin) ? 0.28D : (gliding ? 0.12D : 0.18D);
        lastVelocity = AerialKinematics.steerFlight(hippo, steerTarget, speed, maxVert, turnRate, accel);

        if ((stalled || outsideMargin) && Math.hypot(lastVelocity.x, lastVelocity.z) < 0.24D) {
            double dx = waypoint.x - hippo.getX();
            double dz = waypoint.z - hippo.getZ();
            double len = Math.hypot(dx, dz);
            if (len > 0.5D) {
                double maxBoostVy = overCeiling ? -0.06D : (hippo.getY() >= cruiseMaxY ? 0.0D : 0.14D);
                double boostVy = Mth.clamp((target.y - hippo.getY()) * 0.08D, -0.24D, maxBoostVy);
                lastVelocity = new Vec3((dx / len) * 0.34D, boostVy, (dz / len) * 0.34D);
                hippo.setDeltaMovement(lastVelocity);
                hippo.hasImpulse = true;
            }
        }
    }

    private void tickLanding() {
        Level level = hippo.level();
        double ceilingY = maxAltitudeY(level, hippo.getBlockX(), hippo.getBlockZ());
        if (landingPos == null) {
            if (phaseTicks == 1 || phaseTicks % 10 == 0) {
                landingPos = findLandingSpot();
            }
            if (landingPos == null) {
                if (forceLand || hippo.getY() > ceilingY || phaseTicks < 40) {
                    modeHint = forceLand ? AerialKinematics.MODE_LANDING : AerialKinematics.MODE_GLIDE;
                    float rad = hippo.getYRot() * Mth.DEG_TO_RAD;
                    Vec3 descentTarget = forceLand
                            ? hippo.position().add(0.0D, -6.0D, 0.0D)
                            : hippo.position().add(-Mth.sin(rad) * 10.0D, -4.0D, Mth.cos(rad) * 10.0D);
                    lastVelocity = AerialKinematics.steerFlight(hippo, descentTarget, forceLand ? 0.12D : 0.40D, 0.26D, 4.5F, 0.18D);
                    return;
                }
                phase = Phase.CRUISE;
                phaseTicks = 0;
                stallTicks = 0;
                flightEndTick = hippo.tickCount + 80;
                pickCruiseWaypoint(false, WildAirspaceGuard.isHeadingIntoBorder(hippo, WildAirspaceGuard.HIPPO_LOOKAHEAD));
                return;
            }
        }

        double lx = landingPos.getX() + 0.5D;
        double ly = landingPos.getY();
        double lz = landingPos.getZ() + 0.5D;
        double horizDist = Math.hypot(lx - hippo.getX(), lz - hippo.getZ());
        double heightAbove = hippo.getY() - ly;

        boolean touchingGround = hippo.onGround() || LightMounts.isTouchingSolidGround(hippo);
        boolean nearSpotGround = horizDist < 2.2D && heightAbove <= 0.75D
                && LightMounts.findSolidGroundDistance(hippo, 2) >= 0.0D;
        if (touchingGround || nearSpotGround) {
            IafCompat.hippogryph(hippo).iaf$clearFlightState();
            Vec3 vel = hippo.getDeltaMovement();
            hippo.setDeltaMovement(vel.x * 0.20D, Math.min(vel.y, -0.15D), vel.z * 0.20D);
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

        if (stallTicks >= 20 && phaseTicks < 220) {
            BlockPos retry = findLandingSpot();
            if (retry != null) {
                landingPos = retry;
                stallTicks = 0;
                return;
            }
        }

        boolean activelyDescending = hippo.yo - hippo.getY() > 0.05D;
        boolean landingInvalid = !forceLand && (!WildAirspaceGuard.isTicking(level, lx, lz)
                || stallTicks >= 24
                || (phaseTicks > 240 && (!activelyDescending || phaseTicks > 360)));
        if (landingInvalid || phaseTicks > 400) {
            landingPos = null;
            phaseTicks = 0;
            stallTicks = 0;
            if (!forceLand) {
                phase = Phase.CRUISE;
                flightEndTick = hippo.tickCount + 80;
                pickCruiseWaypoint(true, !WildAirspaceGuard.hasSafeMargin(level, hippo.getX(), hippo.getZ()));
            }
            return;
        }

        boolean closeColumn = horizDist < 10.0D;
        boolean flaring = horizDist < 11.0D && heightAbove < 8.0D;
        modeHint = flaring ? AerialKinematics.MODE_LANDING : AerialKinematics.MODE_GLIDE;

        double targetY = horizDist > 10.0D
                ? ly + Math.min(6.0D, 1.5D + (horizDist - 10.0D) * 0.22D)
                : ly - 0.35D;
        Vec3 approach = new Vec3(lx, targetY, lz);
        if (!flaring && !closeColumn && heightAbove > 5.0D) {
            approach = AerialKinematics.avoidForwardObstacle(hippo, approach, 8.0D);
            double maxApproachY = Math.min(hippo.getY(), ceilingY - 1.0D);
            if (approach.y > maxApproachY) {
                approach = new Vec3(approach.x, maxApproachY, approach.z);
            }
        }

        double speed;
        if (horizDist < 2.2D) {
            speed = Mth.clamp(horizDist * 0.04D, 0.0D, 0.10D);
        } else if (flaring || closeColumn) {
            speed = Mth.clamp(horizDist * 0.042D, 0.08D, 0.32D);
        } else {
            speed = 0.46D;
        }
        double maxVert = heightAbove > 16.0D ? 0.34D : (flaring ? 0.20D : 0.26D);
        float turnRate = (flaring || closeColumn) ? 7.5F : 5.0F;
        double accel = (flaring || closeColumn) ? 0.24D : 0.16D;
        Vec3 vel = AerialKinematics.steerFlight(hippo, approach, speed, maxVert, turnRate, accel);
        if (closeColumn && heightAbove > 0.4D && vel.y > -0.14D) {
            vel = new Vec3(vel.x, Math.min(vel.y, -0.14D), vel.z);
            hippo.setDeltaMovement(vel);
        }
        lastVelocity = vel;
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
        BlockPos pos = AerialKinematics.findLandingPos(hippo, anchorPos(), 4, 28, false, true);
        if (pos != null) {
            return pos;
        }
        pos = AerialKinematics.findLandingPos(hippo, hippo.blockPosition(), 0, 24, false, true);
        if (pos != null) {
            return pos;
        }
        return AerialKinematics.findLandingPos(hippo, hippo.blockPosition(), 0, 24, false, false);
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
            int txFloor = Mth.floor(tx);
            int tzFloor = Mth.floor(tz);
            int sy = AerialKinematics.surfaceY(level, txFloor, tzFloor);
            double candY = Math.min(Math.max(hippo.getY() + 8.0D, sy + 14.0D), maxCruiseY(level, txFloor, tzFloor));
            Vec3 cand = new Vec3(tx, candY, tz);
            if (AerialKinematics.isPathClear(level, hippo.getEyePosition().add(0.0D, 1.5D, 0.0D), cand, hippo)) {
                waypoint = cand;
                cruiseHeading = tryYaw;
                waypointTicks = 0;
                return;
            }
        }
        float rad = yaw * Mth.DEG_TO_RAD;
        double fx = hippo.getX() - Mth.sin(rad) * 14.0D;
        double fz = hippo.getZ() + Mth.cos(rad) * 14.0D;
        int fxFloor = Mth.floor(fx);
        int fzFloor = Mth.floor(fz);
        int sy = AerialKinematics.surfaceY(level, fxFloor, fzFloor);
        double fallbackY = Math.min(Math.max(hippo.getY() + 8.0D, sy + 14.0D), maxCruiseY(level, fxFloor, fzFloor));
        waypoint = new Vec3(fx, fallbackY, fz);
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
                    int ix = Mth.floor(tx);
                    int iz = Mth.floor(tz);
                    int surf = AerialKinematics.surfaceY(level, ix, iz);
                    double maxY = maxCruiseY(level, ix, iz);
                    double minY = Math.min(Math.max(level.getMinBuildHeight() + 12.0D, surf + (gliding ? MIN_CRUISE_ALT : 16.0D)), maxY - 2.0D);
                    return Mth.clamp(minY + rand.nextDouble() * Math.max(1.0D, maxY - minY), minY, maxY);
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
        waypoint = new Vec3(fx, clampCruiseY(level, Mth.floor(fx), Mth.floor(fz), hippo.getY()), fz);
        waypointTicks = 0;
    }

    private BlockPos anchorPos() {
        if (IafCompat.hippogryph(hippo).iaf$hasHomePosition() && !forceLand) {
            BlockPos home = IafCompat.hippogryph(hippo).iaf$getHomePos();
            if (home != null && home.distSqr(hippo.blockPosition()) <= 48.0D * 48.0D
                    && WildAirspaceGuard.isTicking(hippo.level(), home.getX() + 0.5D, home.getZ() + 0.5D)) {
                return home;
            }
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
