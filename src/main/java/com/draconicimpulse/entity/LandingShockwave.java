package com.draconicimpulse.entity;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafCompat;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.UUID;

public final class LandingShockwave {
    public static final double MIN_DROP_HEIGHT = 4.0D;
    private static final double MIN_SCALING_HEIGHT = 5.0D;
    private static final float BASE_LOW_DAMAGE = 1.0F;
    private static final float MAX_IMPACT_DAMAGE = 80.0F;

    private boolean trackingDescent = false;
    private double diveStartY = Double.NaN;

    public void updateAirborneDescent(TamableAnimal self, DragonFlightPhysics physics) {
        double topY = Math.max(self.yo, self.getY());
        double deltaY = self.getY() - self.yo;
        double verticalSpeed = Math.min(Math.min(physics.getRealVerticalSpeed(), self.getDeltaMovement().y), deltaY);
        if (!this.trackingDescent || Double.isNaN(this.diveStartY)) {
            this.trackingDescent = true;
            this.diveStartY = topY;
        } else if (verticalSpeed > 0.12D) {
            this.diveStartY = topY;
        } else if (topY > this.diveStartY) {
            this.diveStartY = topY;
        }
    }

    public double getCurrentDropHeight(TamableAnimal self) {
        if (!this.trackingDescent || Double.isNaN(this.diveStartY)) {
            return 0.0D;
        }
        return Math.max(0.0D, this.diveStartY - self.getY());
    }

    public void reset() {
        this.trackingDescent = false;
        this.diveStartY = Double.NaN;
    }

    public void applyServerLandingImpactDamage(TamableAnimal self, float heavyFactor) {
        if (self.level().isClientSide || !DraconicImpulseConfig.isLandingImpactDamageEnabled()) {
            return;
        }

        double altura = getCurrentDropHeight(self);
        if (altura < MIN_DROP_HEIGHT) {
            return;
        }

        float damage = altura < MIN_SCALING_HEIGHT
                ? BASE_LOW_DAMAGE
                : Math.min(MAX_IMPACT_DAMAGE, (float) altura);

        float scale = Mth.clamp(IafCompat.dragon(self).iaf$getRenderSize() / 3.0F, 0.55F, 2.8F);
        double radius = Mth.clamp(scale * (3.5D + 2.5D * heavyFactor), 3.8D, 10.5D);
        AABB area = self.getBoundingBox().inflate(radius, 2.8D, radius);

        UUID ownerUuid = self.getOwnerUUID();
        LivingEntity owner = self.getOwner();

        List<LivingEntity> targets = self.level().getEntitiesOfClass(LivingEntity.class, area, target -> {
            if (target == self || !target.isAlive()
                    || self.hasPassenger(target)
                    || target.getRootVehicle() == self) {
                return false;
            }
            if (target == owner || (ownerUuid != null && ownerUuid.equals(target.getUUID()))) {
                return false;
            }
            if (target instanceof Player p && (p.isCreative() || p.isSpectator())) {
                return false;
            }
            if (target instanceof TamableAnimal pet
                    && pet.getOwnerUUID() != null
                    && ownerUuid != null
                    && pet.getOwnerUUID().equals(ownerUuid)) {
                return false;
            }
            if (DragonFriendlyFire.isProtectedAlly(self, owner, ownerUuid, target)) {
                return false;
            }
            return true;
        });

        float slamStrength = Mth.clamp(Math.max(heavyFactor, (float) (altura / 25.0D)), 0.25F, 1.0F);
        self.level().playSound(
                null,
                self.getX(),
                self.getY(),
                self.getZ(),
                SoundEvents.ANVIL_LAND,
                SoundSource.HOSTILE,
                0.75F + slamStrength * 0.85F,
                0.55F - slamStrength * 0.15F
        );

        if (targets.isEmpty()) {
            return;
        }

        DamageSource damageSource = self.damageSources().mobAttack(self);
        double radiusSqr = radius * radius;
        double kbBase = 0.55D + slamStrength * 0.95D;
        double liftBase = 0.22D + slamStrength * 0.36D;

        for (LivingEntity target : targets) {
            double dx = target.getX() - self.getX();
            double dz = target.getZ() - self.getZ();
            double distSqr = dx * dx + dz * dz;
            if (distSqr <= radiusSqr) {
                target.hurt(damageSource, damage);
                double dist = Math.max(0.25D, Math.sqrt(distSqr));
                double falloff = 1.0D - (dist / radius) * 0.55D;
                target.push((dx / dist) * kbBase * falloff, liftBase * falloff, (dz / dist) * kbBase * falloff);
                target.hurtMarked = true;
            }
        }
    }
}
