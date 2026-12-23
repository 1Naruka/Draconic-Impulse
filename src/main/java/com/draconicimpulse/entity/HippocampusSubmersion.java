package com.draconicimpulse.entity;

import com.draconicimpulse.compat.iaf.IafCompat;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

public final class HippocampusSubmersion {
    private static final double SURFACE_MARGIN = 1.0D;
    private static final double CUSHION_ZONE = 1.35D;

    private HippocampusSubmersion() {
    }

    public static void applySubmergedControl(TamableAnimal hippo) {
        if (!hippo.isInWater() || !hippo.isControlledByLocalInstance()) {
            return;
        }
        if (hippo.getControllingPassenger() != null && IafCompat.hippocampus(hippo).iaf$isGoingUp() && hippo.horizontalCollision) {
            return;
        }
        Vec3 vel = hippo.getDeltaMovement();
        if (hippo.onGround() && vel.y <= 0.0D) {
            return;
        }

        double surfaceY = findWaterSurfaceY(hippo.level(), hippo.getX(), hippo.getY(), hippo.getBoundingBox().maxY, hippo.getZ());
        if (Double.isNaN(surfaceY)) {
            return;
        }

        double clearance = surfaceY - hippo.getBoundingBox().maxY;
        double vy = vel.y;

        if (clearance < CUSHION_ZONE && vy > 0.0D) {
            double t = Mth.clamp((CUSHION_ZONE - clearance) / (CUSHION_ZONE - 0.45D), 0.0D, 1.0D);
            double damp = t * t * (3.0D - 2.0D * t);
            vy *= (1.0D - damp * 0.94D);
            if (clearance < 0.50D) {
                vy = Math.min(vy, 0.0D);
            }
        }

        if (clearance < SURFACE_MARGIN) {
            if (!hippo.onGround()) {
                double deficit = Mth.clamp(SURFACE_MARGIN - clearance, 0.0D, 1.6D);
                double smooth = (deficit * deficit) / (deficit * deficit + 0.22D);
                double targetVy = -0.055D * smooth - (clearance < 0.0D ? 0.045D : 0.0D);
                vy = Mth.lerp(0.30D, vy, Math.min(vy, targetVy));
            } else {
                vy = Math.min(vy, 0.0D);
            }
        }

        if (vy != vel.y) {
            hippo.setDeltaMovement(vel.x, vy, vel.z);
        }
    }

    public static double clampSubmergedTargetY(TamableAnimal hippo, double x, double wantedY, double z) {
        Level level = hippo.level();
        double maxY = wantedY + hippo.getBbHeight();
        double surfaceY = findWaterSurfaceY(level, x, wantedY, maxY, z);
        if (Double.isNaN(surfaceY)) {
            return wantedY;
        }
        double maxAllowedY = surfaceY - hippo.getBbHeight() - SURFACE_MARGIN;
        if (wantedY <= maxAllowedY) {
            return wantedY;
        }
        BlockPos deeper = BlockPos.containing(x, maxAllowedY, z);
        if (level.getFluidState(deeper).is(FluidTags.WATER)) {
            return maxAllowedY;
        }
        return wantedY;
    }

    public static BlockPos adjustWaterTarget(TamableAnimal hippo, BlockPos pos) {
        if (pos == null) {
            return null;
        }
        Level level = hippo.level();
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos(x, y, z);
        for (int i = 0; i < 3; i++) {
            probe.setY(y + 1);
            boolean waterAbove1 = level.getFluidState(probe).is(FluidTags.WATER);
            if (waterAbove1) {
                probe.setY(y + 2);
                if (level.getFluidState(probe).is(FluidTags.WATER)) {
                    break;
                }
            }
            probe.setY(y - 1);
            if (level.getFluidState(probe).is(FluidTags.WATER) && level.getBlockState(probe).getCollisionShape(level, probe).isEmpty()) {
                y--;
            } else {
                break;
            }
        }
        return y == pos.getY() ? pos : new BlockPos(x, y, z);
    }

    private static double findWaterSurfaceY(Level level, double x, double minY, double maxY, double z) {
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        int startY = Mth.floor(minY);
        int endY = Mth.floor(maxY) + 3;

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(bx, startY, bz);
        FluidState currFluid = level.getFluidState(cursor);
        boolean currWater = currFluid.is(FluidTags.WATER);
        for (int y = startY; y <= endY; y++) {
            cursor.setY(y + 1);
            FluidState nextFluid = level.getFluidState(cursor);
            boolean nextWater = nextFluid.is(FluidTags.WATER);
            if (currWater && !nextWater) {
                cursor.setY(y);
                return y + currFluid.getHeight(level, cursor);
            }
            currFluid = nextFluid;
            currWater = nextWater;
        }
        return Double.NaN;
    }

    public static void tickSubmergedComfort(TamableAnimal hippo) {
        if (hippo.level().isClientSide || ((hippo.tickCount + hippo.getId()) % 60) != 0) {
            return;
        }
        if (!hippo.isAlive()
                || hippo.getHealth() >= hippo.getMaxHealth()
                || !hippo.isInWater()
                || !hippo.isEyeInFluid(FluidTags.WATER)) {
            return;
        }
        boolean calm = hippo.getTarget() == null
                && hippo.hurtTime <= 0
                && (hippo.isOrderedToSit() || hippo.getDeltaMovement().lengthSqr() < 0.015D);
        if (calm) {
            hippo.heal(1.0F);
        }
    }
}
