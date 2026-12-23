package com.draconicimpulse.entity;

import com.draconicimpulse.compat.iaf.DragonKind;
import com.draconicimpulse.compat.iaf.IafCompat;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

public final class DragonWaterPhysics {
    private static final int FIRE_WARN_COOLDOWN_TICKS = 60;
    private static final int WATER_EXIT_GRACE_TICKS = 9;
    private static final int WATER_ENTRY_PLUNGE_TICKS = 14;

    private int fireWarnCooldown = 0;
    private int waterExitGraceTicks = 0;
    private int waterEntryPlungeTicks = 0;
    private boolean wasInWater = false;
    private boolean handledWaterTravelThisTick = false;

    public boolean isWaterExitGraceActive() {
        return this.waterExitGraceTicks > 0;
    }

    public void preTickGuard(TamableAnimal self, DragonFlightPhysics flightPhysics) {
        if (this.fireWarnCooldown > 0) {
            this.fireWarnCooldown--;
        }
        if (this.waterExitGraceTicks > 0) {
            this.waterExitGraceTicks--;
        }
        if (this.waterEntryPlungeTicks > 0) {
            this.waterEntryPlungeTicks--;
        }
        this.handledWaterTravelThisTick = false;

        if (IafCompat.dragon(self).iaf$isModelDead()) {
            this.wasInWater = false;
            return;
        }
        Player rider = DragonSeats.getPlayerRider(self);
        if (rider == null) {
            this.wasInWater = self.isInWater();
            return;
        }

        if (IafCompat.dragon(self).iaf$getDragonKind() == DragonKind.FIRE) {
            enforceFireDragonSurfaceGuard(self, rider, flightPhysics);
            this.wasInWater = self.isInWater();
            return;
        }

        if (!self.isInWater()) {
            this.wasInWater = false;
            this.waterEntryPlungeTicks = 0;
            return;
        }

        if (this.waterExitGraceTicks > 0) {
            IafCompat.dragon(self).iaf$setFlying(true);
            IafCompat.dragon(self).iaf$setHovering(false);
            this.wasInWater = true;
            return;
        }

        if (!this.wasInWater) {
            this.wasInWater = true;
            double entrySpeed = Math.max(flightPhysics.getRealSpeed(), self.getDeltaMovement().length());
            if (entrySpeed > 0.35D) {
                this.waterEntryPlungeTicks = WATER_ENTRY_PLUNGE_TICKS;
                if (self.isControlledByLocalInstance() || !self.level().isClientSide) {
                    Vec3 motion = self.getDeltaMovement();
                    double carry = Mth.clamp(0.72D + flightPhysics.getDiveMomentum() * 0.16D, 0.72D, 0.88D);
                    self.setDeltaMovement(motion.scale(carry));
                }
                if (!self.level().isClientSide) {
                    float vol = Mth.clamp((float) (entrySpeed * 0.85D), 0.45F, 1.35F);
                    float pitch = Mth.clamp(0.92F - (float) (entrySpeed * 0.12D), 0.65F, 1.05F);
                    self.level().playSound(null, self.getX(), self.getY(), self.getZ(),
                            SoundEvents.GENERIC_SPLASH, SoundSource.NEUTRAL, vol, pitch);
                }
            }
        }

        flightPhysics.handoffFreeFlightToWater(self, rider);

        boolean wantsTakeoff = isAtWaterSurface(self)
                && (IafCompat.dragon(self).iaf$isGoingUp() || (rider.zza > DragonFlightPhysics.FORWARD_INPUT_THRESHOLD && rider.getXRot() < -20.0F));
        if (wantsTakeoff) {
            IafCompat.dragon(self).iaf$setFlying(true);
            IafCompat.dragon(self).iaf$setHovering(false);
            this.waterExitGraceTicks = WATER_EXIT_GRACE_TICKS;
            this.waterEntryPlungeTicks = 0;
            if (self.isControlledByLocalInstance() || !self.level().isClientSide) {
                Vec3 motion = self.getDeltaMovement();
                Vec3 look = rider.getLookAngle().normalize();
                double swimSpeed = motion.length();
                double boostedY = Mth.clamp(Math.max(motion.y + 0.32D, 0.56D + swimSpeed * 0.28D), 0.54D, 0.86D);
                double fwdBoost = rider.zza > DragonFlightPhysics.FORWARD_INPUT_THRESHOLD ? 0.16D : 0.04D;
                self.setDeltaMovement(
                        motion.x + look.x * fwdBoost,
                        boostedY,
                        motion.z + look.z * fwdBoost
                );
                IafCompat.dragon(self).iaf$setDragonPitch(Mth.clamp(rider.getXRot() * 0.75F, -48.0F, -12.0F));
            }
            if (!self.level().isClientSide) {
                self.level().playSound(null, self.getX(), self.getY(), self.getZ(),
                        SoundEvents.GENERIC_SPLASH, SoundSource.NEUTRAL, 0.95F, 1.12F);
            }
            return;
        }

        if (IafCompat.dragon(self).iaf$isFlying()) {
            IafCompat.dragon(self).iaf$setFlying(false);
        }
        if (IafCompat.dragon(self).iaf$isHovering()) {
            IafCompat.dragon(self).iaf$setHovering(false);
        }
    }

    public boolean handleMountedWaterTravel(TamableAnimal self, DragonFlightPhysics flightPhysics) {
        if (IafCompat.dragon(self).iaf$isModelDead()) {
            return false;
        }
        Player rider = DragonSeats.getPlayerRider(self);
        if (rider == null) {
            return false;
        }

        if (IafCompat.dragon(self).iaf$getDragonKind() == DragonKind.FIRE) {
            enforceFireDragonSurfaceGuard(self, rider, flightPhysics);
            return false;
        }

        if (!self.isInWater() || this.waterExitGraceTicks > 0) {
            return false;
        }

        this.handledWaterTravelThisTick = true;

        if (self.isControlledByLocalInstance()) {
            Vec3 vel = computeUnderwaterVelocity(self, rider);
            applySwimOrientation(self, rider);
            self.setDeltaMovement(vel);
            self.move(MoverType.SELF, vel);
            self.calculateEntityAnimation(false);
        } else {
            self.calculateEntityAnimation(false);
        }
        return true;
    }

    public void postTickGuard(TamableAnimal self, DragonFlightPhysics flightPhysics) {
        if (IafCompat.dragon(self).iaf$isModelDead()) {
            return;
        }
        Player rider = DragonSeats.getPlayerRider(self);
        if (rider == null) {
            return;
        }

        if (IafCompat.dragon(self).iaf$getDragonKind() == DragonKind.FIRE) {
            enforceFireDragonSurfaceGuard(self, rider, flightPhysics);
            return;
        }

        if (!self.isInWater() || this.waterExitGraceTicks > 0 || this.handledWaterTravelThisTick) {
            return;
        }

        if (self.isControlledByLocalInstance()) {
            Vec3 vel = computeUnderwaterVelocity(self, rider);
            applySwimOrientation(self, rider);
            self.setDeltaMovement(vel);
        }
    }

    private Vec3 computeUnderwaterVelocity(TamableAnimal self, Player rider) {
        double maxSpeed = IafCompat.dragon(self).iaf$getDragonKind() == DragonKind.ICE ? 0.62D : 0.48D;
        double accel = IafCompat.dragon(self).iaf$getDragonKind() == DragonKind.ICE ? 0.145D : 0.115D;

        double fwdInput = Math.abs(rider.zza) < DragonFlightPhysics.ZERO_INPUT_EPSILON ? 0.0D : rider.zza;
        double strafeInput = Math.abs(rider.xxa) < DragonFlightPhysics.ZERO_INPUT_EPSILON ? 0.0D : rider.xxa * 0.65D;
        double vertInput = 0.0D;
        if (IafCompat.dragon(self).iaf$isGoingUp() && !IafCompat.dragon(self).iaf$isGoingDown()) {
            vertInput = 0.85D;
        } else if (IafCompat.dragon(self).iaf$isGoingDown() && !IafCompat.dragon(self).iaf$isGoingUp()) {
            vertInput = -0.92D;
        }

        Vec3 look = rider.getLookAngle().normalize();
        float yawRad = rider.getYRot() * Mth.DEG_TO_RAD;
        Vec3 left = new Vec3(Mth.cos(yawRad), 0.0D, Mth.sin(yawRad));

        Vec3 wish = Vec3.ZERO;
        if (Math.abs(fwdInput) > 0.0D) {
            double fwdScale = fwdInput > 0.0D ? fwdInput : fwdInput * 0.55D;
            wish = wish.add(look.scale(fwdScale));
        }
        if (Math.abs(strafeInput) > 0.0D) {
            wish = wish.add(left.scale(strafeInput));
        }
        if (Math.abs(vertInput) > 0.0D) {
            wish = wish.add(0.0D, vertInput, 0.0D);
        }

        Vec3 vel = self.getDeltaMovement();
        double wishLenSqr = wish.lengthSqr();
        if (wishLenSqr > 1.0E-6D) {
            double wishLen = Math.sqrt(wishLenSqr);
            Vec3 targetVel = wish.scale((Math.min(wishLen, 1.0D) * maxSpeed) / wishLen);
            vel = new Vec3(
                    Mth.lerp(accel * 2.1D, vel.x, targetVel.x),
                    Mth.lerp(accel * 2.2D, vel.y, targetVel.y),
                    Mth.lerp(accel * 2.1D, vel.z, targetVel.z)
            );
            if (isAtWaterSurface(self) && vel.y > 0.0D && !IafCompat.dragon(self).iaf$isGoingUp() && rider.getXRot() > -16.0F) {
                vel = new Vec3(vel.x, Math.min(vel.y, 0.02D), vel.z);
            }
        } else {
            double vx = vel.x * 0.78D;
            double vy = vel.y * 0.68D;
            double vz = vel.z * 0.78D;
            if (Math.abs(vx) < 0.006D) {
                vx = 0.0D;
            }
            if (Math.abs(vy) < 0.006D) {
                vy = 0.0D;
            }
            if (Math.abs(vz) < 0.006D) {
                vz = 0.0D;
            }
            vel = new Vec3(vx, vy, vz);
        }

        double plungeT = this.waterEntryPlungeTicks > 0
                ? this.waterEntryPlungeTicks / (double) WATER_ENTRY_PLUNGE_TICKS
                : 0.0D;
        double speed = vel.length();
        double cap = maxSpeed * (1.15D + plungeT * 1.15D);
        if (speed > cap) {
            vel = vel.scale(cap / speed);
        }
        return vel;
    }

    private void applySwimOrientation(TamableAnimal self, Player rider) {
        float targetYaw = rider.getYRot();
        float yawDiff = Mth.wrapDegrees(targetYaw - self.getYRot());
        float nextYaw = self.getYRot() + yawDiff * 0.28F;
        self.setYRot(nextYaw);
        self.yBodyRot = nextYaw;
        self.yHeadRot = nextYaw;

        boolean movingVert = Math.abs(rider.zza) > DragonFlightPhysics.FORWARD_INPUT_THRESHOLD
                || IafCompat.dragon(self).iaf$isGoingUp()
                || IafCompat.dragon(self).iaf$isGoingDown();
        float targetPitch = 0.0F;
        if (movingVert) {
            float pitchFromLook = Math.abs(rider.zza) > DragonFlightPhysics.FORWARD_INPUT_THRESHOLD
                    ? rider.getXRot() * 0.75F
                    : 0.0F;
            float pitchFromKeys = IafCompat.dragon(self).iaf$isGoingDown() ? 24.0F : (IafCompat.dragon(self).iaf$isGoingUp() ? -24.0F : 0.0F);
            targetPitch = Mth.clamp(pitchFromLook + pitchFromKeys, -50.0F, 50.0F);
        }
        IafCompat.dragon(self).iaf$setDragonPitch(Mth.lerp(0.22F, IafCompat.dragon(self).iaf$getDragonPitch(), targetPitch));
    }

    private void enforceFireDragonSurfaceGuard(
            TamableAnimal self,
            Player rider,
            DragonFlightPhysics flightPhysics
    ) {
        Level level = self.level();
        WaterSurface surface = findWaterSurface(level, self);
        if (surface == null) {
            return;
        }

        boolean airborne = IafCompat.dragon(self).iaf$isFlying() || IafCompat.dragon(self).iaf$isHovering() || !self.onGround();
        if (!surface.deep && !airborne && !IafCompat.dragon(self).iaf$isGoingDown()) {
            return;
        }

        double velY = self.getDeltaMovement().y;
        double dispY = self.getY() - self.yo;
        float effPitch = flightPhysics.getEffectivePitchDegrees(rider);
        boolean tryingDive = IafCompat.dragon(self).iaf$isGoingDown()
                || (effPitch > 14.0F && (velY < -0.03D || dispY < -0.03D))
                || (self.isInWater() && self.getFluidHeight(FluidTags.WATER) > 0.35D);

        double minSafeY = surface.surfaceY + 0.35D;
        boolean touchingOrTooLow = self.isInWater() || self.getY() < minSafeY;
        boolean descendingIntoSurface = self.getY() <= surface.surfaceY + 1.55D && tryingDive;

        if (!touchingOrTooLow && !descendingIntoSurface) {
            return;
        }

        IafCompat.dragon(self).iaf$setFlying(true);
        IafCompat.dragon(self).iaf$setHovering(false);
        flightPhysics.levelOutDownwardPitchForWaterSurface(self, rider);

        if (self.isControlledByLocalInstance() || !level.isClientSide) {
            Vec3 vel = self.getDeltaMovement();
            double nextY = vel.y;
            if (self.getY() < minSafeY) {
                double lift = Mth.clamp((minSafeY - self.getY()) * 0.45D + 0.14D, 0.14D, 0.54D);
                nextY = Math.max(nextY, lift);
            } else if (nextY < 0.0D) {
                nextY = 0.0D;
            }
            self.setDeltaMovement(vel.x, nextY, vel.z);
        }

        if (!level.isClientSide && tryingDive && this.fireWarnCooldown <= 0) {
            rider.displayClientMessage(
                    Component.translatable("message.draconicimpulse.fire_dragon_no_dive").withStyle(ChatFormatting.GOLD),
                    true
            );
            this.fireWarnCooldown = FIRE_WARN_COOLDOWN_TICKS;
        }
    }

    private static boolean isAtWaterSurface(TamableAnimal self) {
        if (!self.isInWater()) {
            return false;
        }
        Level level = self.level();
        int x = Mth.floor(self.getX());
        int z = Mth.floor(self.getZ());
        int upperY = Mth.floor(self.getY() + Math.max(0.75D, self.getBbHeight() * 0.65D));
        BlockPos upperPos = new BlockPos(x, upperY, z);
        return !level.getFluidState(upperPos).is(FluidTags.WATER);
    }

    private static WaterSurface findWaterSurface(Level level, TamableAnimal self) {
        int x = Mth.floor(self.getX());
        int z = Mth.floor(self.getZ());
        int baseY = Mth.floor(self.getY());
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        int topWaterY = Integer.MIN_VALUE;
        for (int dy = 3; dy >= -2; dy--) {
            cursor.set(x, baseY + dy, z);
            FluidState fs = level.getFluidState(cursor);
            if (fs.is(FluidTags.WATER)) {
                topWaterY = baseY + dy;
                double surfaceY = topWaterY + Math.max(0.85D, fs.getHeight(level, cursor));
                cursor.set(x, topWaterY - 1, z);
                boolean deep = level.getFluidState(cursor).is(FluidTags.WATER);
                return new WaterSurface(surfaceY, deep);
            }
            if (dy < 0) {
                if (!level.getBlockState(cursor).getCollisionShape(level, cursor).isEmpty()) {
                    return null;
                }
            }
        }
        return null;
    }

    private record WaterSurface(double surfaceY, boolean deep) {
    }
}
