package com.draconicimpulse.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

public final class WildAirspaceGuard {
    public static final double INNER_MARGIN = 16.0D;
    public static final double DRAGON_LOOKAHEAD = 28.0D;
    public static final double HIPPO_LOOKAHEAD = 20.0D;
    public static final double PLAYER_AVOID_RADIUS_SQR = 24.0D * 24.0D;

    private static final double[] SEARCH_ANGLE_OFFSETS = {
            0.0D, 0.55D, -0.55D, 1.15D, -1.15D, 1.85D, -1.85D, 2.55D, -2.55D, Math.PI
    };

    @FunctionalInterface
    public interface AltitudeResolver {
        double resolve(double tx, double tz, boolean ticking);
    }

    private WildAirspaceGuard() {
    }

    public static boolean shouldCheckThisTick(Mob mob) {
        return ((mob.tickCount + mob.getId()) & 3) == 0;
    }

    public static boolean isTicking(Level level, double x, double z) {
        int probeY = Mth.clamp(level.getSeaLevel(), level.getMinBuildHeight() + 1, level.getMaxBuildHeight() - 1);
        BlockPos pos = BlockPos.containing(x, probeY, z);
        if (level instanceof ServerLevel serverLevel) {
            return serverLevel.isPositionEntityTicking(pos);
        }
        return level.hasChunkAt(pos);
    }

    public static boolean hasSafeMargin(Level level, double x, double z) {
        return isTicking(level, x, z)
                && isTicking(level, x + INNER_MARGIN, z)
                && isTicking(level, x - INNER_MARGIN, z)
                && isTicking(level, x, z + INNER_MARGIN)
                && isTicking(level, x, z - INNER_MARGIN);
    }

    public static boolean isSafeSegment(Level level, double fromX, double fromZ, double toX, double toZ) {
        return hasSafeMargin(level, toX, toZ)
                && isTicking(level, (fromX + toX) * 0.5D, (fromZ + toZ) * 0.5D);
    }

    public static double currentHeadingRad(Mob mob) {
        double sx = mob.getX() - mob.xo;
        double sz = mob.getZ() - mob.zo;
        if (sx * sx + sz * sz > 0.08D * 0.08D) {
            return Math.atan2(sz, sx);
        }
        Vec3 vel = mob.getDeltaMovement();
        if (vel.x * vel.x + vel.z * vel.z > 0.08D * 0.08D) {
            return Math.atan2(vel.z, vel.x);
        }
        return Math.toRadians(mob.getYRot() + 90.0F);
    }

    public static boolean isHeadingIntoBorder(Mob mob, double lookahead) {
        Level level = mob.level();
        double x = mob.getX();
        double z = mob.getZ();
        if (!hasSafeMargin(level, x, z)) {
            return true;
        }
        double heading = currentHeadingRad(mob);
        double cos = Math.cos(heading);
        double sin = Math.sin(heading);
        if (!isTicking(level, x + cos * (lookahead * 0.5D), z + sin * (lookahead * 0.5D))) {
            return true;
        }
        return !hasSafeMargin(level, x + cos * lookahead, z + sin * lookahead);
    }

    public static boolean isTargetSafeInward(Mob mob, @Nullable Vec3 target, double lookahead) {
        if (target == null) {
            return false;
        }
        Level level = mob.level();
        if (!hasSafeMargin(level, target.x, target.z)) {
            return false;
        }
        double dx = target.x - mob.getX();
        double dz = target.z - mob.getZ();
        double dist = Math.hypot(dx, dz);
        if (dist < 4.0D) {
            return false;
        }
        double step = Math.min(lookahead, dist * 0.5D);
        double probeX = mob.getX() + (dx / dist) * step;
        double probeZ = mob.getZ() + (dz / dist) * step;
        return isTicking(level, probeX, probeZ);
    }

    public static double computeInteriorCurveHeading(Mob mob, double currentHeading) {
        if (!(mob.level() instanceof ServerLevel serverLevel)) {
            return currentHeading + Math.PI;
        }
        ServerPlayer nearest = null;
        double bestDistSq = Double.MAX_VALUE;
        for (ServerPlayer player : serverLevel.players()) {
            if (!player.isAlive() || player.isSpectator()) {
                continue;
            }
            double dx = player.getX() - mob.getX();
            double dz = player.getZ() - mob.getZ();
            double d2 = dx * dx + dz * dz;
            if (d2 < bestDistSq) {
                bestDistSq = d2;
                nearest = player;
            }
        }
        if (nearest == null || bestDistSq < 1.0D) {
            return currentHeading + Math.PI;
        }

        // Blend inward vector with tangent matching current heading so the mob curves back into active airspace
        // without flying directly over the player.
        double dist = Math.sqrt(bestDistSq);
        double inX = (nearest.getX() - mob.getX()) / dist;
        double inZ = (nearest.getZ() - mob.getZ()) / dist;
        double curX = Math.cos(currentHeading);
        double curZ = Math.sin(currentHeading);

        double t1x = -inZ;
        double t1z = inX;
        double dot = curX * t1x + curZ * t1z;
        double side = Math.abs(dot) > 0.12D ? (dot >= 0.0D ? 1.0D : -1.0D) : ((mob.getId() & 1) == 0 ? 1.0D : -1.0D);
        double tangX = t1x * side;
        double tangZ = t1z * side;

        double mixX = inX * 0.68D + tangX * 0.73D;
        double mixZ = inZ * 0.68D + tangZ * 0.73D;
        return Math.atan2(mixZ, mixX);
    }

    public static boolean isNearAnyPlayerXZ(Level level, double x, double z, double minDistSq) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return false;
        }
        for (ServerPlayer player : serverLevel.players()) {
            if (!player.isAlive() || player.isSpectator()) {
                continue;
            }
            double dx = player.getX() - x;
            double dz = player.getZ() - z;
            if (dx * dx + dz * dz < minDistSq) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    public static Vec3 pickSafeAirPoint(
            Mob mob,
            double baseHeading,
            double[] distances,
            boolean avoidPlayers,
            AltitudeResolver yResolver
    ) {
        Level level = mob.level();
        Vec3 safeNearPlayer = null;
        Vec3 tickingFallback = null;

        for (double dist : distances) {
            for (double offset : SEARCH_ANGLE_OFFSETS) {
                double angle = baseHeading + offset;
                double tx = mob.getX() + Math.cos(angle) * dist;
                double tz = mob.getZ() + Math.sin(angle) * dist;
                boolean ticking = isTicking(level, tx, tz);
                if (!ticking) {
                    continue;
                }
                double ty = yResolver.resolve(tx, tz, true);
                BlockPos targetPos = BlockPos.containing(tx, ty, tz);
                if (!level.isInWorldBounds(targetPos) || !level.getBlockState(targetPos).isAir()) {
                    continue;
                }
                Vec3 candidate = new Vec3(tx, ty, tz);
                if (isSafeSegment(level, mob.getX(), mob.getZ(), tx, tz)) {
                    if (!avoidPlayers || !isNearAnyPlayerXZ(level, tx, tz, PLAYER_AVOID_RADIUS_SQR)) {
                        return candidate;
                    }
                    if (safeNearPlayer == null) {
                        safeNearPlayer = candidate;
                    }
                } else if (tickingFallback == null && isTicking(level, (mob.getX() + tx) * 0.5D, (mob.getZ() + tz) * 0.5D)) {
                    tickingFallback = candidate;
                }
            }
        }
        if (safeNearPlayer != null) {
            return safeNearPlayer;
        }
        if (tickingFallback != null) {
            return tickingFallback;
        }

        for (double dist : new double[]{22.0D, 16.0D}) {
            for (int i = 0; i < 12; i++) {
                double angle = baseHeading + i * (Math.PI / 6.0D);
                double tx = mob.getX() + Math.cos(angle) * dist;
                double tz = mob.getZ() + Math.sin(angle) * dist;
                if (!isTicking(level, tx, tz)) {
                    continue;
                }
                double ty = yResolver.resolve(tx, tz, true);
                BlockPos targetPos = BlockPos.containing(tx, ty, tz);
                if (level.isInWorldBounds(targetPos) && level.getBlockState(targetPos).isAir()) {
                    return new Vec3(tx, ty, tz);
                }
            }
        }
        return null;
    }
}
