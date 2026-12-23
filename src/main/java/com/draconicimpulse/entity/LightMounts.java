package com.draconicimpulse.entity;

import com.draconicimpulse.compat.iaf.IafAmphithere;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafHippogryph;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;
import javax.annotation.Nullable;

public final class LightMounts {
    public static final float RIDDEN_STEP_HEIGHT = 1.25F;
    public static final float MOUNTED_PITCH_DESCENT_DEG = 25.0F;
    public static final float MOUNTED_FORWARD_THRESHOLD = 0.05F;

    private LightMounts() {
    }

    public static boolean isLightMount(@Nullable Entity entity) {
        return IafCompat.isAmphithere(entity) || IafCompat.isHippogryph(entity);
    }

    public static boolean isControlledLightMount(@Nullable Entity entity) {
        return isLightMount(entity) && entity.getControllingPassenger() instanceof Player;
    }

    public static boolean isRidingLightMount(@Nullable Entity entity) {
        return entity != null && entity.isPassenger() && isLightMount(entity.getRootVehicle());
    }

    public static boolean isTouchingSolidGround(LivingEntity mount) {
        if (mount.onGround()) {
            return true;
        }
        AABB box = mount.getBoundingBox();
        double insetX = Math.min(0.05D, box.getXsize() * 0.2D);
        double insetZ = Math.min(0.05D, box.getZsize() * 0.2D);
        AABB probe = new AABB(
                box.minX + insetX,
                box.minY - 0.10D,
                box.minZ + insetZ,
                box.maxX - insetX,
                box.minY,
                box.maxZ - insetZ
        );
        return mount.level().getBlockCollisions(mount, probe).iterator().hasNext();
    }

    public static int updateTakeoffGrace(int currentGrace, boolean goingUp, boolean goingDown) {
        if (goingDown) {
            return 0;
        }
        if (goingUp) {
            return 12;
        }
        return currentGrace > 0 ? currentGrace - 1 : 0;
    }

    public static boolean shouldSettleMountedOnGround(LivingEntity mount, boolean goingUp, int takeoffGraceTicks) {
        if (goingUp || takeoffGraceTicks > 0 || mount.isInWater() || mount.isInLava()) {
            return false;
        }
        if (mount.getY() - mount.yo > 0.08D) {
            return false;
        }
        return isTouchingSolidGround(mount);
    }

    public static boolean isLightMountAirborne(@Nullable LivingEntity mount) {
        if (mount == null || !mount.isAlive() || mount.onGround() || mount.isInWater() || mount.isInLava()) {
            return false;
        }
        boolean touchingGround = isTouchingSolidGround(mount);
        if (mount instanceof IafAmphithere amp) {
            if (touchingGround && !amp.iaf$isGoingUp()) {
                return false;
            }
            if (amp.iaf$isFlying()) {
                return true;
            }
            return !touchingGround && amp.iaf$getGroundProgress() < 10.0F && findSolidGroundDistance(mount, 2) < 0.0D;
        }
        if (mount instanceof IafHippogryph hippo) {
            if (touchingGround && !hippo.iaf$isGoingUp()) {
                return false;
            }
            if (hippo.iaf$isFlying() || hippo.iaf$isHovering()) {
                return true;
            }
            return !touchingGround && hippo.iaf$getAirBorneCounter() > 10 && findSolidGroundDistance(mount, 2) < 0.0D;
        }
        return false;
    }

    public static boolean shouldIgnoreSelfOrRiderPush(@Nullable Entity a, @Nullable Entity b) {
        if (a == null || b == null || a == b) {
            return false;
        }
        Entity rootA = a.getRootVehicle();
        return rootA == b.getRootVehicle() && isLightMount(rootA);
    }

    public static void nudgeMobAside(@Nullable LivingEntity mount, @Nullable Entity mob) {
        if (mount == null
                || mob == null
                || mob == mount
                || mob instanceof Player
                || IafCompat.isDragon(mob)
                || IafCompat.isMultipart(mob)
                || isControlledLightMount(mob)
                || mob.isPassenger()
                || mob.noPhysics
                || mount.hasPassenger(mob)
                || mob.getRootVehicle() == mount) {
            return;
        }

        Vec3 vel = mount.getDeltaMovement();
        double velSq = vel.x * vel.x + vel.z * vel.z;
        double fwdX;
        double fwdZ;
        if (velSq > 1.0E-4D) {
            double inv = 1.0D / Math.sqrt(velSq);
            fwdX = vel.x * inv;
            fwdZ = vel.z * inv;
        } else {
            float yawRad = mount.yBodyRot * Mth.DEG_TO_RAD;
            fwdX = -Mth.sin(yawRad);
            fwdZ = Mth.cos(yawRad);
        }

        double rightX = -fwdZ;
        double rightZ = fwdX;
        double dx = mob.getX() - mount.getX();
        double dz = mob.getZ() - mount.getZ();
        double latDot = dx * rightX + dz * rightZ;
        double sideSign = Math.abs(latDot) > 0.05D
                ? (latDot >= 0.0D ? 1.0D : -1.0D)
                : ((mob.getId() & 1) == 0 ? 1.0D : -1.0D);

        double distSq = dx * dx + dz * dz;
        double outX = 0.0D;
        double outZ = 0.0D;
        if (distSq > 1.0E-4D) {
            double invDist = 1.0D / Math.sqrt(distSq);
            outX = dx * invDist;
            outZ = dz * invDist;
        }

        double pushX = rightX * sideSign * 0.85D + outX * 0.25D;
        double pushZ = rightZ * sideSign * 0.85D + outZ * 0.25D;
        double pushLen = Math.sqrt(pushX * pushX + pushZ * pushZ);
        if (pushLen > 1.0E-4D) {
            pushX /= pushLen;
            pushZ /= pushLen;
        }

        double strength = 0.18D;
        double liftY = mob.onGround() ? 0.025D : 0.0D;
        Vec3 curVel = mob.getDeltaMovement();
        double nextVx = Mth.clamp(curVel.x + pushX * strength, -0.45D, 0.45D);
        double nextVz = Mth.clamp(curVel.z + pushZ * strength, -0.45D, 0.45D);
        mob.setDeltaMovement(nextVx, Math.max(curVel.y, liftY), nextVz);
        if (!mob.level().isClientSide) {
            mob.hurtMarked = true;
        }
    }

    public static void nudgeOverlappingMobs(@Nullable LivingEntity mount) {
        if (mount == null || mount.level().isClientSide || !mount.isAlive()) {
            return;
        }
        AABB sweepBox = mount.getBoundingBox().inflate(0.40D, 0.20D, 0.40D);
        List<LivingEntity> overlapping = mount.level().getEntitiesOfClass(
                LivingEntity.class,
                sweepBox,
                e -> e != mount
                        && e.isAlive()
                        && !e.isSpectator()
                        && !e.isPassenger()
                        && !e.noPhysics
                        && !(e instanceof Player)
                        && !IafCompat.isDragon(e)
                        && !isControlledLightMount(e)
                        && !mount.hasPassenger(e)
        );
        for (LivingEntity mob : overlapping) {
            nudgeMobAside(mount, mob);
        }
    }

    public static double findSolidGroundDistance(LivingEntity mount, int maxBlocks) {
        Level level = mount.level();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int bx = Mth.floor(mount.getX());
        int bz = Mth.floor(mount.getZ());
        int startY = Mth.floor(mount.getY());
        for (int dy = 0; dy <= maxBlocks; dy++) {
            pos.set(bx, startY - dy, bz);
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && state.getFluidState().isEmpty()) {
                VoxelShape shape = state.getCollisionShape(level, pos);
                if (!shape.isEmpty()) {
                    double topY = pos.getY() + shape.max(Direction.Axis.Y);
                    if (topY <= mount.getY() + 0.05D) {
                        return Math.max(0.0D, mount.getY() - topY);
                    }
                }
            }
        }
        return -1.0D;
    }

    public static boolean isMountedPitchDescending(LivingEntity mount, boolean goingUp) {
        if (goingUp || mount.isInWater() || mount.isInLava()) {
            return false;
        }
        if (!(mount.getControllingPassenger() instanceof Player rider)) {
            return false;
        }
        return rider.zza > MOUNTED_FORWARD_THRESHOLD && rider.getXRot() > MOUNTED_PITCH_DESCENT_DEG;
    }

    public static void applyMountedPitchDescent(LivingEntity mount, boolean goingUp, boolean goingDown) {
        if (goingUp || goingDown || mount.isInWater() || mount.isInLava() || mount.onGround() || isTouchingSolidGround(mount)) {
            return;
        }
        if (!(mount.getControllingPassenger() instanceof Player rider) || !mount.isControlledByLocalInstance()) {
            return;
        }
        if (!isLightMountAirborne(mount) || rider.zza <= MOUNTED_FORWARD_THRESHOLD || rider.getXRot() <= MOUNTED_PITCH_DESCENT_DEG) {
            return;
        }
        Vec3 vel = mount.getDeltaMovement();
        if (vel.y > -1.0D) {
            double pitchFactor = Mth.clamp((rider.getXRot() - MOUNTED_PITCH_DESCENT_DEG) / 35.0F, 0.35F, 1.0F);
            double nextY = Math.max(-1.0D, vel.y - 0.1D * pitchFactor);
            mount.setDeltaMovement(vel.x, nextY, vel.z);
        }
    }

    public static void applyAgileLandingPhysics(
            LivingEntity mount,
            boolean goingUp,
            boolean goingDown,
            int recentAirborneTicks
    ) {
        if (!(mount.getControllingPassenger() instanceof Player rider) || !mount.isControlledByLocalInstance()) {
            return;
        }
        if (mount.isInWater() || mount.isInLava()) {
            return;
        }

        if (mount.onGround() || isTouchingSolidGround(mount)) {
            if (recentAirborneTicks > 0 && rider.zza <= 0.08F) {
                Vec3 vel = mount.getDeltaMovement();
                double nx = vel.x * 0.35D;
                double nz = vel.z * 0.35D;
                if (nx * nx + nz * nz < 4.0E-4D) {
                    nx = 0.0D;
                    nz = 0.0D;
                }
                mount.setDeltaMovement(nx, Math.min(vel.y, 0.0D), nz);
            }
            mount.fallDistance = 0.0F;
            return;
        }

        if (!isLightMountAirborne(mount) || goingUp) {
            return;
        }

        double groundDist = findSolidGroundDistance(mount, 5);
        if (groundDist < 0.0D || groundDist > 4.5D) {
            return;
        }

        Vec3 vel = mount.getDeltaMovement();
        boolean descending = vel.y < -0.02D || goingDown;
        boolean slowing = rider.zza <= 0.15F;
        if (!descending && !slowing) {
            return;
        }

        double prox = Mth.clamp(1.0D - (groundDist / 4.5D), 0.0D, 1.0D);
        double brakeBase = rider.zza < -0.05F ? 0.42D : (slowing ? 0.54D : 0.72D);
        double horizDamp = Mth.lerp(prox, 0.88D, brakeBase);

        double vx = vel.x * horizDamp;
        double vz = vel.z * horizDamp;
        if (vx * vx + vz * vz < 6.0E-4D && slowing) {
            vx = 0.0D;
            vz = 0.0D;
        }

        double vy = vel.y;
        if (!goingDown && groundDist > 0.35D && groundDist <= 2.4D && vy < -0.18D) {
            double cushion = Mth.clamp(1.0D - ((groundDist - 0.35D) / 2.05D), 0.0D, 1.0D);
            double maxDescent = Mth.lerp(cushion, -0.24D, -0.14D);
            vy = Mth.lerp(0.40D, vy, Math.max(vy, maxDescent));
        }

        mount.fallDistance = 0.0F;
        mount.setDeltaMovement(vx, vy, vz);
    }
}
