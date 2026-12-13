package com.draconicimpulse.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class SirenCharmPhysics {
    private SirenCharmPhysics() {
    }

    public static void applyCharmedMotionAndEffects(LivingEntity entity, LivingEntity charmedBy, int charmTime) {
        if (entity.level().isClientSide && entity.getRandom().nextInt(7) == 0) {
            for (int i = 0; i < 5; i++) {
                entity.level().addParticle(
                        ParticleTypes.HEART,
                        entity.getX() + (entity.getRandom().nextDouble() - 0.5D) * 3.0D,
                        entity.getY() + (entity.getRandom().nextDouble() - 0.5D) * 3.0D,
                        entity.getZ() + (entity.getRandom().nextDouble() - 0.5D) * 3.0D,
                        0.0D, 0.0D, 0.0D
                );
            }
        }

        if (entity.isPassenger()) {
            entity.stopRiding();
        }

        if (!(entity instanceof Player) || entity.level().isClientSide) {
            if (entity.horizontalCollision && (entity.onGround() || entity.isInWater())) {
                entity.setJumping(true);
            }

            double dx = charmedBy.getX() - entity.getX();
            double dy = (charmedBy.getY() + 0.5D) - entity.getY();
            double dz = charmedBy.getZ() - entity.getZ();
            double horizDist = Math.hypot(dx, dz);

            if (horizDist > 0.25D) {
                double nx = dx / horizDist;
                double nz = dz / horizDist;
                double ramp = Mth.clamp(charmTime / 18.0D, 0.18D, 1.0D);
                double distFactor = Mth.clamp(1.15D - horizDist / 96.0D, 0.72D, 1.15D);
                boolean inWater = entity.isInWater();
                double targetSpeed = (inWater ? 0.16D : (entity.onGround() ? 0.19D : 0.10D)) * ramp * distFactor;
                double accel = inWater ? 0.14D : (entity.onGround() ? 0.18D : 0.08D);
                double maxStep = 0.06D;

                Vec3 vel = entity.getDeltaMovement();
                double addX = Mth.clamp((nx * targetSpeed - vel.x) * accel, -maxStep, maxStep);
                double addZ = Mth.clamp((nz * targetSpeed - vel.z) * accel, -maxStep, maxStep);
                double addY = 0.0D;
                if (inWater) {
                    double targetY = Mth.clamp(dy * 0.08D, -0.05D, 0.07D) * ramp;
                    addY = Mth.clamp((targetY - vel.y) * 0.15D, -0.035D, 0.045D);
                }
                entity.setDeltaMovement(vel.add(addX, addY, addZ));
            }
        }

        if (!(entity instanceof Player)) {
            double rx = charmedBy.getX() - entity.getX();
            double ry = charmedBy.getY() - 1.0D - entity.getY();
            double rz = charmedBy.getZ() - entity.getZ();
            double rHoriz = Math.hypot(rx, rz);
            float pitch = (float) -(Mth.atan2(ry, rHoriz) * Mth.RAD_TO_DEG);
            float yaw = (float) (Mth.atan2(rz, rx) * Mth.RAD_TO_DEG) - 90.0F;
            entity.setXRot(stepRotation(entity.getXRot(), pitch, 12.0F));
            entity.setYRot(stepRotation(entity.getYRot(), yaw, 12.0F));
        }
    }

    public static float stepRotation(float angle, float targetAngle, float maxStep) {
        float diff = Mth.wrapDegrees(targetAngle - angle);
        if (diff > maxStep) diff = maxStep;
        if (diff < -maxStep) diff = -maxStep;
        return angle + diff;
    }
}
