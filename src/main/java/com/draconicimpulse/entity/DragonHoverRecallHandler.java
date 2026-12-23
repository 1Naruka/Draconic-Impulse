package com.draconicimpulse.entity;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.network.C2SCancelDragonOrbitPacket;
import com.draconicimpulse.network.ModNetworking;
import com.draconicimpulse.network.S2CDragonOrbitStatePacket;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.UUID;

public final class DragonHoverRecallHandler {
    private static final int HOVER_LEAVE_TOLERANCE_TICKS = 15;
    private static final double ORBIT_CRUISE_SPEED = 0.36D;

    private boolean hoverPlatformMode = false;
    private Vec3 hoverAnchorPos = null;
    private float hoverAnchorYaw = 0.0F;
    private double platformStableY = Double.NaN;
    private int hoverGraceTicks = 0;
    private int hoverNoPlayerTicks = 0;
    private int hoverExplicitReleaseTicks = 0;
    private float prevCarrierYaw = 0.0F;
    private boolean carrierYawInit = false;

    private boolean whistleRecallActive = false;
    private UUID whistleCallerUuid = null;
    private int whistleRecallTicks = 0;
    private boolean whistleLandingApproach = false;

    private boolean orbitMode = false;
    private double orbitCenterX = 0.0D;
    private double orbitCenterZ = 0.0D;
    private double orbitAltitude = 0.0D;
    private double orbitRadius = 20.0D;
    private double orbitAngleRad = 0.0D;
    private int orbitDirection = 1;
    private float orbitBodyYaw = 0.0F;
    private float orbitHeadYaw = 0.0F;
    private boolean orbitYawActive = false;

    public boolean isHoverPlatformMode() {
        return this.hoverPlatformMode;
    }

    public boolean isOrbitMode() {
        return this.orbitMode;
    }

    public int getOrbitDirection() {
        return this.orbitDirection;
    }

    public boolean isWhistleRecallActive() {
        return this.whistleRecallActive;
    }

    public boolean isWhistleCruising() {
        return this.whistleRecallActive && !this.whistleLandingApproach;
    }

    public double getPlatformStableY(TamableAnimal self) {
        return Double.isNaN(this.platformStableY) ? self.getY() : this.platformStableY;
    }

    public void setHoverPlatformMode(TamableAnimal self, boolean active) {
        this.hoverPlatformMode = active;
        if (active) {
            this.hoverAnchorPos = self.position();
            this.hoverAnchorYaw = self.yBodyRot;
            this.platformStableY = self.getY();
            this.hoverGraceTicks = 25;
            this.hoverNoPlayerTicks = 0;
        } else {
            this.hoverAnchorPos = null;
            this.hoverGraceTicks = 0;
            this.hoverNoPlayerTicks = 0;
        }
    }

    public void clearHoverPlatformState() {
        this.hoverPlatformMode = false;
        this.hoverAnchorPos = null;
        this.hoverNoPlayerTicks = 0;
    }

    public void releaseHoverPlatformWithGrace(int explicitReleaseTicks) {
        this.hoverPlatformMode = false;
        this.hoverAnchorPos = null;
        this.hoverGraceTicks = 0;
        this.hoverNoPlayerTicks = 0;
        this.hoverExplicitReleaseTicks = explicitReleaseTicks;
    }

    public void releaseForUrgentFlight(int explicitReleaseTicks) {
        this.releaseHoverPlatformWithGrace(explicitReleaseTicks);
        this.cancelWhistleRecall();
        this.orbitMode = false;
    }

    public void onDragonHearFlute(TamableAnimal self) {
        this.hoverPlatformMode = false;
        this.hoverAnchorPos = null;
        this.hoverNoPlayerTicks = 0;
        this.hoverExplicitReleaseTicks = 60;
        this.cancelWhistleRecall();
        this.cancelOrbitMode(self);
    }

    public void saveHoverPlatformData(CompoundTag tag) {
        tag.putBoolean("DraconicImpulseHoverPlatform", this.hoverPlatformMode);
        if (this.hoverPlatformMode && this.hoverAnchorPos != null) {
            tag.putDouble("DraconicImpulseHoverX", this.hoverAnchorPos.x);
            tag.putDouble("DraconicImpulseHoverY", this.hoverAnchorPos.y);
            tag.putDouble("DraconicImpulseHoverZ", this.hoverAnchorPos.z);
            tag.putFloat("DraconicImpulseHoverYaw", this.hoverAnchorYaw);
        }
        tag.putBoolean("DraconicImpulseOrbitMode", this.orbitMode);
        if (this.orbitMode) {
            tag.putDouble("DraconicImpulseOrbitCX", this.orbitCenterX);
            tag.putDouble("DraconicImpulseOrbitCZ", this.orbitCenterZ);
            tag.putDouble("DraconicImpulseOrbitAlt", this.orbitAltitude);
            tag.putDouble("DraconicImpulseOrbitRad", this.orbitRadius);
            tag.putDouble("DraconicImpulseOrbitAng", this.orbitAngleRad);
            tag.putInt("DraconicImpulseOrbitDir", this.orbitDirection);
        }
    }

    public void loadHoverPlatformData(CompoundTag tag) {
        if (tag.getBoolean("DraconicImpulseHoverPlatform")) {
            this.hoverPlatformMode = true;
            this.hoverAnchorPos = new Vec3(
                    tag.getDouble("DraconicImpulseHoverX"),
                    tag.getDouble("DraconicImpulseHoverY"),
                    tag.getDouble("DraconicImpulseHoverZ")
            );
            this.hoverAnchorYaw = tag.getFloat("DraconicImpulseHoverYaw");
            this.hoverGraceTicks = 40;
            this.hoverNoPlayerTicks = 0;
        }
        if (tag.getBoolean("DraconicImpulseOrbitMode")) {
            this.orbitMode = true;
            this.orbitCenterX = tag.getDouble("DraconicImpulseOrbitCX");
            this.orbitCenterZ = tag.getDouble("DraconicImpulseOrbitCZ");
            this.orbitAltitude = tag.getDouble("DraconicImpulseOrbitAlt");
            this.orbitRadius = Math.max(14.0D, tag.getDouble("DraconicImpulseOrbitRad"));
            this.orbitAngleRad = tag.getDouble("DraconicImpulseOrbitAng");
            int dir = tag.getInt("DraconicImpulseOrbitDir");
            this.orbitDirection = dir < 0 ? -1 : 1;
        }
    }

    public void syncOrbitStateToPlayer(TamableAnimal self, ServerPlayer player) {
        if (self == null || player == null || !this.orbitMode || self.level().isClientSide) {
            return;
        }
        ModNetworking.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new S2CDragonOrbitStatePacket(
                        self.getId(),
                        true,
                        this.orbitCenterX,
                        this.orbitCenterZ,
                        this.orbitAltitude,
                        this.orbitRadius,
                        this.orbitAngleRad,
                        this.orbitDirection
                )
        );
    }

    private void syncOrbitStateToClients(TamableAnimal self) {
        if (self == null || self.level().isClientSide) {
            return;
        }
        ModNetworking.CHANNEL.send(
                PacketDistributor.TRACKING_ENTITY.with(() -> self),
                new S2CDragonOrbitStatePacket(
                        self.getId(),
                        this.orbitMode,
                        this.orbitCenterX,
                        this.orbitCenterZ,
                        this.orbitAltitude,
                        this.orbitRadius,
                        this.orbitAngleRad,
                        this.orbitDirection
                )
        );
    }

    public boolean toggleOrbitMode(TamableAnimal self, Player owner) {
        if (this.orbitMode) {
            this.orbitMode = false;
            this.syncOrbitStateToClients(self);
            if (self.getControllingPassenger() == null
                    && DragonPlatform.hasWalkablePlatform(self)
                    && DragonPlatform.isAirborneForHoverPlatform(self)) {
                this.setHoverPlatformMode(self, true);
                IafCompat.dragon(self).iaf$setHovering(true);
                IafCompat.dragon(self).iaf$setFlying(false);
                self.setDeltaMovement(Vec3.ZERO);
            }
            return false;
        }

        this.hoverPlatformMode = false;
        this.hoverAnchorPos = null;
        this.hoverGraceTicks = 0;
        this.hoverNoPlayerTicks = 0;
        this.cancelWhistleRecall();

        double radius = Mth.clamp(16.0D + IafCompat.dragon(self).iaf$getRenderSize() * 0.65D, 18.0D, 26.0D);
        float yawRad = self.yBodyRot * Mth.DEG_TO_RAD;
        double rightX = -Math.cos(yawRad);
        double rightZ = -Math.sin(yawRad);

        this.orbitDirection = 1;
        this.orbitRadius = radius;
        this.orbitCenterX = self.getX() + rightX * radius;
        this.orbitCenterZ = self.getZ() + rightZ * radius;
        this.orbitAltitude = self.getY();
        this.orbitAngleRad = Math.atan2(self.getZ() - this.orbitCenterZ, self.getX() - this.orbitCenterX);
        this.platformStableY = self.getY();
        this.orbitBodyYaw = self.yBodyRot;
        this.orbitHeadYaw = self.yHeadRot;
        this.orbitYawActive = true;
        this.orbitMode = true;

        self.setOrderedToSit(false);
        IafCompat.dragon(self).iaf$setInSittingPose(false);
        IafCompat.dragon(self).iaf$setFlying(true);
        IafCompat.dragon(self).iaf$setHovering(false);
        IafCompat.dragon(self).iaf$setLookingForRoost(false);
        self.fallDistance = 0.0F;
        IafCompat.dragon(self).iaf$setHoverTicks(0);
        IafCompat.dragon(self).iaf$setFlyTicks(40);
        IafCompat.dragon(self).iaf$setTicksStill(0);
        if (!self.level().isClientSide) {
            if (self.getTarget() != null) {
                self.setTarget(null);
            }
            self.getNavigation().stop();
            IafCompat.dragon(self).iaf$setFlightTarget(null);
        }
        this.syncOrbitStateToClients(self);
        return true;
    }

    public void cancelOrbitMode(TamableAnimal self) {
        if (!this.orbitMode) {
            return;
        }
        this.orbitMode = false;
        this.orbitYawActive = false;
        this.syncOrbitStateToClients(self);
    }

    public void applyClientOrbitState(
            TamableAnimal self,
            boolean active,
            double centerX,
            double centerZ,
            double altitude,
            double radius,
            double angleRad,
            int direction
    ) {
        this.orbitMode = active;
        if (active) {
            this.orbitCenterX = centerX;
            this.orbitCenterZ = centerZ;
            this.orbitAltitude = altitude;
            this.orbitRadius = Math.max(14.0D, radius);
            this.orbitAngleRad = angleRad;
            this.orbitDirection = direction < 0 ? -1 : 1;
            this.hoverPlatformMode = false;
            this.hoverAnchorPos = null;
            this.platformStableY = self.getY();
            this.orbitBodyYaw = self.yBodyRot;
            this.orbitHeadYaw = self.yHeadRot;
            this.orbitYawActive = true;
        } else {
            this.orbitYawActive = false;
        }
    }

    public boolean handleOrbitFlightTravel(TamableAnimal self) {
        if (!this.orbitMode) {
            return false;
        }
        if (!self.isAlive()
                || IafCompat.dragon(self).iaf$isModelDead()
                || self.isOrderedToSit()
                || IafCompat.dragon(self).iaf$isSleeping()
                || self.onGround()
                || self.isInWater()
                || self.isInLava()) {
            this.cancelOrbitMode(self);
            return false;
        }

        LivingEntity controller = self.getControllingPassenger();
        if (controller instanceof Player rider) {
            boolean manualInput = Math.abs(rider.zza) > 0.05F
                    || Math.abs(rider.xxa) > 0.05F
                    || IafCompat.dragon(self).iaf$isGoingUp()
                    || IafCompat.dragon(self).iaf$isGoingDown();
            if (manualInput) {
                if (self.level().isClientSide) {
                    if (self.isControlledByLocalInstance()) {
                        this.orbitMode = false;
                        ModNetworking.CHANNEL.sendToServer(new C2SCancelDragonOrbitPacket(self.getId()));
                    }
                } else {
                    this.cancelOrbitMode(self);
                }
                return false;
            }

            if (!self.isControlledByLocalInstance()) {
                IafCompat.dragon(self).iaf$setFlying(true);
                IafCompat.dragon(self).iaf$setHovering(false);
                self.fallDistance = 0.0F;
                IafCompat.dragon(self).iaf$setFlyTicks(40);
                IafCompat.dragon(self).iaf$setHoverTicks(0);
                IafCompat.dragon(self).iaf$setTicksStill(0);
                return true;
            }
        } else if (self.level().isClientSide) {
            return false;
        }

        double omega = (ORBIT_CRUISE_SPEED / Math.max(12.0D, this.orbitRadius)) * this.orbitDirection;
        this.orbitAngleRad += omega;
        if (this.orbitAngleRad > Math.PI) {
            this.orbitAngleRad -= Math.PI * 2.0D;
        } else if (this.orbitAngleRad < -Math.PI) {
            this.orbitAngleRad += Math.PI * 2.0D;
        }

        double targetX = this.orbitCenterX + Math.cos(this.orbitAngleRad) * this.orbitRadius;
        double targetZ = this.orbitCenterZ + Math.sin(this.orbitAngleRad) * this.orbitRadius;
        double errX = targetX - self.getX();
        double errZ = targetZ - self.getZ();
        double errY = this.orbitAltitude - self.getY();

        double vx = Mth.clamp(errX * 0.65D, -0.55D, 0.55D);
        double vz = Mth.clamp(errZ * 0.65D, -0.55D, 0.55D);
        double vy = Math.abs(errY) > 0.015D ? Mth.clamp(errY * 0.25D, -0.18D, 0.18D) : 0.0D;

        Vec3 vel = new Vec3(vx, vy, vz);
        self.setDeltaMovement(vel);
        self.move(MoverType.SELF, vel);

        if (self.horizontalCollision) {
            this.orbitAltitude += 0.35D;
        }

        double tx = -Math.sin(this.orbitAngleRad) * this.orbitDirection;
        double tz = Math.cos(this.orbitAngleRad) * this.orbitDirection;
        double horizSq = vx * vx + vz * vz;
        double dirX = tx;
        double dirZ = tz;
        if (horizSq > 1.0E-4D) {
            double invLen = 1.0D / Math.sqrt(horizSq);
            dirX = Mth.lerp(0.65D, tx, vx * invLen);
            dirZ = Mth.lerp(0.65D, tz, vz * invLen);
        }
        float targetYaw = (float) (Mth.atan2(-dirX, dirZ) * Mth.RAD_TO_DEG);
        float yawDiff = Mth.wrapDegrees(targetYaw - self.yBodyRot);
        float yawStep = Mth.clamp(yawDiff * 0.35F, -5.0F, 5.0F);
        float newYaw = self.yBodyRot + yawStep;

        float targetHeadYaw = newYaw + this.orbitDirection * 7.5F;
        float headDiff = Mth.wrapDegrees(targetHeadYaw - self.yHeadRot);
        float newHeadYaw = self.yHeadRot + Mth.clamp(headDiff * 0.35F, -6.5F, 6.5F);

        this.orbitBodyYaw = newYaw;
        this.orbitHeadYaw = newHeadYaw;
        this.orbitYawActive = true;

        self.yBodyRot = newYaw;
        self.setYRot(newYaw);
        self.yHeadRot = newHeadYaw;

        float nextPitch = Mth.lerp(0.22F, IafCompat.dragon(self).iaf$getDragonPitch(), 0.0F);
        if (Math.abs(nextPitch) < 0.08F) {
            nextPitch = 0.0F;
        }
        IafCompat.dragon(self).iaf$setDragonPitch(nextPitch);
        self.setXRot(Mth.lerp(0.22F, self.getXRot(), 0.0F));

        IafCompat.dragon(self).iaf$setFlying(true);
        IafCompat.dragon(self).iaf$setHovering(false);
        self.fallDistance = 0.0F;
        IafCompat.dragon(self).iaf$setLookingForRoost(false);
        IafCompat.dragon(self).iaf$setFlyTicks(40);
        IafCompat.dragon(self).iaf$setHoverTicks(0);
        IafCompat.dragon(self).iaf$setTicksStill(0);
        self.calculateEntityAnimation(false);
        return true;
    }

    // Runs at tick@TAIL after vanilla BodyRotationControl/LookControl so orbit heading never crabs or snaps sideways
    public void enforceOrbitLookOrientation(TamableAnimal self) {
        boolean active = this.orbitMode
                || (self instanceof DragonPlatformAccess p && p.draconicimpulse$isOrbitMode());
        if (!active || !self.isAlive() || IafCompat.dragon(self).iaf$isModelDead()) {
            this.orbitYawActive = false;
            return;
        }

        boolean localOrbitAuthority = self.isControlledByLocalInstance()
                || (!self.level().isClientSide && self.getControllingPassenger() == null);
        if (localOrbitAuthority) {
            if (this.orbitYawActive) {
                self.yBodyRot = this.orbitBodyYaw;
                self.setYRot(this.orbitBodyYaw);
                self.yHeadRot = this.orbitHeadYaw;
                self.setXRot(Mth.lerp(0.22F, self.getXRot(), 0.0F));
            }
            return;
        }

        double dx = self.getX() - self.xo;
        double dz = self.getZ() - self.zo;
        double dispSq = dx * dx + dz * dz;
        double dirX;
        double dirZ;
        if (dispSq > 1.0E-4D && dispSq < 16.0D) {
            double inv = 1.0D / Math.sqrt(dispSq);
            dirX = dx * inv;
            dirZ = dz * inv;
        } else if (this.orbitMode && this.orbitRadius > 1.0D) {
            double ang = Math.atan2(self.getZ() - this.orbitCenterZ, self.getX() - this.orbitCenterX);
            dirX = -Math.sin(ang) * this.orbitDirection;
            dirZ = Math.cos(ang) * this.orbitDirection;
        } else {
            return;
        }

        float targetYaw = (float) (Mth.atan2(-dirX, dirZ) * Mth.RAD_TO_DEG);
        float bodyDiff = Mth.wrapDegrees(targetYaw - self.yBodyRot);
        float newBodyYaw = self.yBodyRot + Mth.clamp(bodyDiff * 0.35F, -6.0F, 6.0F);
        float targetHeadYaw = newBodyYaw + this.orbitDirection * 7.5F;
        float headDiff = Mth.wrapDegrees(targetHeadYaw - self.yHeadRot);
        float newHeadYaw = self.yHeadRot + Mth.clamp(headDiff * 0.35F, -7.5F, 7.5F);

        self.yBodyRot = newBodyYaw;
        self.setYRot(newBodyYaw);
        self.yHeadRot = newHeadYaw;
        self.setXRot(Mth.lerp(0.22F, self.getXRot(), 0.0F));
    }

    public Vec3 computeDismountOntoBackInAir(TamableAnimal self, LivingEntity passenger) {
        if (passenger instanceof Player player
                && self.isTame()
                && DragonSeats.isPlayerSeatPassenger(self, player)
                && DragonPlatform.hasWalkablePlatform(self)
                && (this.hoverPlatformMode || this.orbitMode || DragonPlatform.isAirborneForHoverPlatform(self))) {
            boolean ownerStillPiloting = DragonSeats.isOwnerPiloting(self)
                    && self.getControllingPassenger() != player;

            if (!ownerStillPiloting && !this.orbitMode) {
                if (!this.hoverPlatformMode) {
                    this.tryActivateHoverPlatformOnDismount(self, player);
                } else {
                    IafCompat.dragon(self).iaf$setDragonPitch(0.0F);
                    self.setDeltaMovement(Vec3.ZERO);
                    this.platformStableY = self.getY();
                    this.hoverGraceTicks = Math.max(this.hoverGraceTicks, 25);
                    this.hoverNoPlayerTicks = 0;
                }
            }

            player.resetFallDistance();
            player.fallDistance = 0.0F;
            player.setDeltaMovement(Vec3.ZERO);
            player.setOnGround(true);
            if (!self.level().isClientSide) {
                player.hurtMarked = true;
            }

            Vec3 standPos = DragonPlatform.computeDismountStandPos(self);
            AABB playerAtStand = player.getDimensions(player.getPose()).makeBoundingBox(standPos);
            if (self.level().noCollision(player, playerAtStand)) {
                return standPos;
            }

            Vec3 elevated = standPos.add(0.0D, 0.35D, 0.0D);
            if (self.level().noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(elevated))) {
                return elevated;
            }

            return standPos;
        }
        return null;
    }

    public boolean tryActivateHoverPlatformOnDismount(TamableAnimal self, Player dismountingPlayer) {
        if (this.orbitMode || !self.isTame() || !DragonSeats.isPlayerSeatPassenger(self, dismountingPlayer)) {
            return false;
        }
        if (DragonSeats.isOwnerPiloting(self) && self.getControllingPassenger() != dismountingPlayer) {
            return false;
        }
        if (!DragonPlatform.hasWalkablePlatform(self)
                || !DragonPlatform.isAirborneForHoverPlatform(self)) {
            return false;
        }

        this.cancelWhistleRecall();
        this.hoverExplicitReleaseTicks = 0;
        this.hoverPlatformMode = true;
        this.hoverAnchorPos = self.position();
        this.hoverAnchorYaw = self.yBodyRot;
        this.platformStableY = self.getY();
        this.hoverGraceTicks = 25;
        this.hoverNoPlayerTicks = 0;

        IafCompat.dragon(self).iaf$setHovering(true);
        IafCompat.dragon(self).iaf$setFlying(false);
        self.setOrderedToSit(false);
        IafCompat.dragon(self).iaf$setInSittingPose(false);
        IafCompat.dragon(self).iaf$dismount(false);
        IafCompat.dragon(self).iaf$setLookingForRoost(false);
        IafCompat.dragon(self).iaf$setDragonPitch(0.0F);
        IafCompat.dragon(self).iaf$setHoverTicks(0);
        IafCompat.dragon(self).iaf$setFlyTicks(0);
        IafCompat.dragon(self).iaf$setTicksStill(0);
        self.fallDistance = 0.0F;
        self.setDeltaMovement(Vec3.ZERO);
        if (!self.level().isClientSide) {
            if (self.getTarget() != null) {
                self.setTarget(null);
            }
            self.getNavigation().stop();
            IafCompat.dragon(self).iaf$setFlightTarget(null);
        }
        return true;
    }

    public void preTickGuard(TamableAnimal self, DragonRescueHandler rescueHandler) {
        if (this.hoverExplicitReleaseTicks > 0) {
            this.hoverExplicitReleaseTicks--;
        }

        if (!self.isAlive()
                || IafCompat.dragon(self).iaf$isModelDead()
                || self.isOrderedToSit()
                || IafCompat.dragon(self).iaf$isSleeping()
                || self.onGround()
                || self.isInWater()
                || self.isInLava()
                || self.isPassenger()) {
            if (this.hoverPlatformMode) {
                this.clearHoverPlatformState();
            }
            if (this.orbitMode) {
                this.cancelOrbitMode(self);
            }
        }

        this.detectAndEngageStandingHoverLock(self, rescueHandler);

        if (self.level().isClientSide) {
            return;
        }

        if (this.orbitMode) {
            IafCompat.dragon(self).iaf$setHoverTicks(0);
            IafCompat.dragon(self).iaf$setTicksStill(0);
            if (IafCompat.dragon(self).iaf$getFlyTicks() > 200) {
                IafCompat.dragon(self).iaf$setFlyTicks(40);
            }
            self.fallDistance = 0.0F;
            IafCompat.dragon(self).iaf$setLookingForRoost(false);
            IafCompat.dragon(self).iaf$setFlying(true);
            IafCompat.dragon(self).iaf$setHovering(false);
            if (self.getTarget() != null) {
                self.setTarget(null);
            }
            self.getNavigation().stop();
            IafCompat.dragon(self).iaf$setFlightTarget(null);
        } else if (this.hoverPlatformMode) {
            if (!this.canMaintainAirbornePlatform(self, rescueHandler)) {
                this.hoverPlatformMode = false;
                this.hoverAnchorPos = null;
                this.hoverNoPlayerTicks = 0;
            } else {
                IafCompat.dragon(self).iaf$setHoverTicks(0);
                IafCompat.dragon(self).iaf$setFlyTicks(0);
                IafCompat.dragon(self).iaf$setTicksStill(0);
                self.fallDistance = 0.0F;
                IafCompat.dragon(self).iaf$setLookingForRoost(false);
                IafCompat.dragon(self).iaf$setHovering(true);
                IafCompat.dragon(self).iaf$setFlying(false);
                if (self.getTarget() != null) {
                    self.setTarget(null);
                }
                self.getNavigation().stop();
                IafCompat.dragon(self).iaf$setFlightTarget(null);
            }
        } else if (DragonSeats.hasUncontrolledPassengers(self)) {
            DragonSeats.handlePreTickUncontrolledPassengers(self);
        } else if (rescueHandler.isAnyRescueActive()) {
            rescueHandler.handlePreTickGuard(self);
        } else if (this.whistleRecallActive) {
            IafCompat.dragon(self).iaf$setHoverTicks(0);
            IafCompat.dragon(self).iaf$setTicksStill(0);
            if (IafCompat.dragon(self).iaf$getFlyTicks() > 200) {
                IafCompat.dragon(self).iaf$setFlyTicks(40);
            }
            self.getNavigation().stop();
        }
    }

    public boolean handleHoverPlatformTravel(TamableAnimal self) {
        if (this.hoverPlatformMode
                && !self.level().isClientSide
                && self.getControllingPassenger() == null
                && !IafCompat.dragon(self).iaf$isModelDead()
                && !self.onGround()
                && !self.isInWater()
                && !self.isInLava()) {
            Vec3 vel = self.getDeltaMovement();
            if (vel.lengthSqr() > 1.0E-7D) {
                self.move(MoverType.SELF, vel);
                Vec3 damped = vel.scale(0.45D);
                if (damped.lengthSqr() < 2.5E-5D) {
                    damped = Vec3.ZERO;
                }
                self.setDeltaMovement(damped);
            } else {
                self.setDeltaMovement(Vec3.ZERO);
            }
            self.calculateEntityAnimation(false);
            return true;
        }
        return false;
    }

    private boolean canMaintainAirbornePlatform(TamableAnimal self, DragonRescueHandler rescueHandler) {
        if (!self.isTame()
                || self.getControllingPassenger() != null
                || !self.isAlive()
                || IafCompat.dragon(self).iaf$isModelDead()
                || self.isOrderedToSit()
                || IafCompat.dragon(self).iaf$isSleeping()
                || self.onGround()
                || self.isInWater()
                || self.isInLava()
                || this.whistleRecallActive
                || this.orbitMode
                || rescueHandler.isAnyRescueActive()
                || this.hoverExplicitReleaseTicks > 0) {
            return false;
        }
        return DragonPlatform.hasWalkablePlatform(self)
                && (IafCompat.dragon(self).iaf$isFlying() || IafCompat.dragon(self).iaf$isHovering() || IafCompat.dragon(self).iaf$getFlyProgress() > 0.5F || IafCompat.dragon(self).iaf$getHoverProgress() > 0.5F);
    }

    private void detectAndEngageStandingHoverLock(TamableAnimal self, DragonRescueHandler rescueHandler) {
        if (!this.canMaintainAirbornePlatform(self, rescueHandler)) {
            return;
        }
        boolean playerOnDeck = this.hoverPlatformMode
                ? DragonPlatform.isAnyPlayerInBodyArea(self)
                : DragonPlatform.isAnyPlayerStandingOnPlatform(self);
        if (playerOnDeck) {
            if (!this.hoverPlatformMode) {
                this.hoverPlatformMode = true;
                this.hoverAnchorPos = self.position();
                this.hoverAnchorYaw = self.yBodyRot;
                this.platformStableY = self.getY();
            }
            this.hoverNoPlayerTicks = 0;
        }
    }

    public void updateHoverPlatformMode(TamableAnimal self, DragonRescueHandler rescueHandler) {
        if (!this.canMaintainAirbornePlatform(self, rescueHandler)) {
            if (this.hoverPlatformMode) {
                this.hoverPlatformMode = false;
                this.hoverAnchorPos = null;
                this.hoverNoPlayerTicks = 0;
            }
            return;
        }

        boolean playerOnDeck = this.hoverPlatformMode
                ? DragonPlatform.isAnyPlayerInBodyArea(self)
                : DragonPlatform.isAnyPlayerStandingOnPlatform(self);

        if (playerOnDeck) {
            if (!this.hoverPlatformMode) {
                this.hoverPlatformMode = true;
                this.hoverAnchorPos = self.position();
                this.hoverAnchorYaw = self.yBodyRot;
                this.platformStableY = self.getY();
            }
            this.hoverNoPlayerTicks = 0;
        } else if (!this.hoverPlatformMode) {
            return;
        } else if (this.hoverGraceTicks > 0) {
            this.hoverGraceTicks--;
        } else {
            this.hoverNoPlayerTicks++;
            if (this.hoverNoPlayerTicks >= HOVER_LEAVE_TOLERANCE_TICKS) {
                this.hoverPlatformMode = false;
                this.hoverAnchorPos = null;
                this.hoverNoPlayerTicks = 0;
                return;
            }
        }

        if (self.level().isClientSide) {
            Vec3 clientVel = self.getDeltaMovement();
            if (clientVel.lengthSqr() > 1.0E-6D) {
                Vec3 damped = clientVel.scale(0.35D);
                self.setDeltaMovement(damped.lengthSqr() < 1.0E-5D ? Vec3.ZERO : damped);
            }
            return;
        }

        if (this.hoverAnchorPos == null) {
            this.hoverAnchorPos = self.position();
            this.hoverAnchorYaw = self.yBodyRot;
        }

        double errX = this.hoverAnchorPos.x - self.getX();
        double errY = this.hoverAnchorPos.y - self.getY();
        double errZ = this.hoverAnchorPos.z - self.getZ();

        double vx = Math.abs(errX) > 0.012D ? Mth.clamp(errX * 0.22D, -0.14D, 0.14D) : 0.0D;
        double vy = Math.abs(errY) > 0.010D ? Mth.clamp(errY * 0.24D, -0.12D, 0.12D) : 0.0D;
        double vz = Math.abs(errZ) > 0.012D ? Mth.clamp(errZ * 0.22D, -0.14D, 0.14D) : 0.0D;

        self.setDeltaMovement(vx, vy, vz);
        self.fallDistance = 0.0F;
        IafCompat.dragon(self).iaf$setLookingForRoost(false);
        IafCompat.dragon(self).iaf$setHovering(true);
        IafCompat.dragon(self).iaf$setFlying(false);
        IafCompat.dragon(self).iaf$setHoverTicks(0);
        IafCompat.dragon(self).iaf$setFlyTicks(0);
        IafCompat.dragon(self).iaf$setTicksStill(0);
        if (self.getTarget() != null) {
            self.setTarget(null);
        }
        self.getNavigation().stop();
        IafCompat.dragon(self).iaf$setFlightTarget(null);

        float nextPitch = Mth.lerp(0.32F, IafCompat.dragon(self).iaf$getDragonPitch(), 0.0F);
        if (Math.abs(nextPitch) < 0.08F) {
            nextPitch = 0.0F;
        }
        IafCompat.dragon(self).iaf$setDragonPitch(nextPitch);
        float yawDiff = Mth.wrapDegrees(this.hoverAnchorYaw - self.yBodyRot);
        if (Math.abs(yawDiff) > 0.05F) {
            self.yBodyRot += Mth.clamp(yawDiff, -4.0F, 4.0F);
        } else {
            self.yBodyRot = this.hoverAnchorYaw;
        }
        self.setYRot(self.yBodyRot);
        if (playerOnDeck) {
            float headDiff = Mth.wrapDegrees(self.yBodyRot - self.yHeadRot);
            self.yHeadRot += Mth.clamp(headDiff * 0.14F, -2.0F, 2.0F);
            self.setXRot(Mth.lerp(0.22F, self.getXRot(), 0.0F));
        }
    }

    public void updateWhistleRecall(TamableAnimal self) {
        if (!this.whistleRecallActive) {
            return;
        }
        if (IafCompat.dragon(self).iaf$isModelDead()
                || self.getControllingPassenger() != null
                || self.isOrderedToSit()
                || this.whistleCallerUuid == null
                || !(self.level() instanceof ServerLevel serverLevel)) {
            this.cancelWhistleRecall();
            return;
        }

        this.whistleRecallTicks++;
        if (this.whistleRecallTicks > 900) {
            this.cancelWhistleRecall();
            return;
        }

        Player caller = serverLevel.getPlayerByUUID(this.whistleCallerUuid);
        if (caller == null || !caller.isAlive() || caller.level() != self.level()) {
            this.cancelWhistleRecall();
            return;
        }

        self.setOrderedToSit(false);
        IafCompat.dragon(self).iaf$setInSittingPose(false);
        self.setTarget(null);
        self.fallDistance = 0.0F;

        Vec3 callerPos = caller.position();
        Vec3 selfPos = self.position();
        double dx = callerPos.x - selfPos.x;
        double dz = callerPos.z - selfPos.z;
        double horizDist = Math.sqrt(dx * dx + dz * dz);
        double vertDiff = callerPos.y - selfPos.y;

        if (this.whistleLandingApproach) {
            double groundDist = DragonPlatform.findSolidGroundDistance(self, 8);
            if (self.onGround() || (groundDist >= 0.0D && groundDist <= 0.45D)) {
                IafCompat.dragon(self).iaf$setFlying(false);
                IafCompat.dragon(self).iaf$setHovering(false);
                self.setDeltaMovement(Vec3.ZERO);
                IafCompat.dragon(self).iaf$setDragonPitch(0.0F);
                this.cancelWhistleRecall();
                return;
            }
            if (groundDist < 0.0D || groundDist > 6.5D) {
                this.finishRecallInHover(self);
                return;
            }
            IafCompat.dragon(self).iaf$setHovering(true);
            IafCompat.dragon(self).iaf$setFlying(false);
            Vec3 curVel = self.getDeltaMovement();
            double slowDx = horizDist > 2.8D ? (dx / horizDist) * 0.14D : 0.0D;
            double slowDz = horizDist > 2.8D ? (dz / horizDist) * 0.14D : 0.0D;
            self.setDeltaMovement(
                    Mth.lerp(0.25D, curVel.x, slowDx),
                    Mth.lerp(0.25D, curVel.y, -0.17D),
                    Mth.lerp(0.25D, curVel.z, slowDz)
            );
            IafCompat.dragon(self).iaf$setDragonPitch(Mth.lerp(0.20F, IafCompat.dragon(self).iaf$getDragonPitch(), 0.0F));
            return;
        }

        if (horizDist <= 5.2D && Math.abs(vertDiff) <= 5.5D) {
            self.level().playSound(null, self.getX(), self.getY(), self.getZ(),
                    SoundEvents.ENDER_DRAGON_FLAP, SoundSource.NEUTRAL, 0.95F, 0.88F);
            double groundDist = DragonPlatform.findSolidGroundDistance(self, 5);
            if (caller.onGround() && groundDist >= 0.0D && groundDist <= 4.5D) {
                this.whistleLandingApproach = true;
                IafCompat.dragon(self).iaf$setHovering(true);
                IafCompat.dragon(self).iaf$setFlying(false);
            } else {
                this.finishRecallInHover(self);
            }
            return;
        }

        if (self.onGround() || this.whistleRecallTicks <= 8) {
            IafCompat.dragon(self).iaf$setHovering(true);
            IafCompat.dragon(self).iaf$setFlying(true);
            Vec3 vel = self.getDeltaMovement();
            self.setDeltaMovement(vel.x * 0.5D, Math.max(vel.y, 0.34D), vel.z * 0.5D);
            return;
        }

        double dirX = horizDist > 1.0E-4D ? dx / horizDist : 0.0D;
        double dirZ = horizDist > 1.0E-4D ? dz / horizDist : 0.0D;

        double targetY;
        if (horizDist > 14.0D) {
            targetY = Math.max(callerPos.y + 4.5D, selfPos.y);
            if (selfPos.y > callerPos.y + 12.0D) {
                targetY = callerPos.y + 9.0D;
            }
        } else {
            targetY = callerPos.y + Mth.clamp((horizDist - 4.0D) * 0.32D, 1.4D, 4.5D);
        }

        double highestObstacleY = Double.NEGATIVE_INFINITY;
        double probeMax = Math.min(horizDist, 9.0D);
        for (double distStep = 2.5D; distStep <= probeMax; distStep += 3.0D) {
            int px = Mth.floor(selfPos.x + dirX * distStep);
            int pz = Mth.floor(selfPos.z + dirZ * distStep);
            int baseY = Mth.floor(selfPos.y);
            for (int yOff = -1; yOff <= 7; yOff++) {
                BlockPos check = new BlockPos(px, baseY + yOff, pz);
                BlockState state = self.level().getBlockState(check);
                if (!state.isAir() && !state.getCollisionShape(self.level(), check).isEmpty()) {
                    highestObstacleY = Math.max(highestObstacleY, check.getY() + 1.0D);
                }
            }
        }

        if (highestObstacleY > Double.NEGATIVE_INFINITY) {
            targetY = Math.max(targetY, highestObstacleY + 3.5D);
        }
        if (self.horizontalCollision) {
            targetY = Math.max(targetY, selfPos.y + 4.5D);
        }

        double stopMargin = Math.min(3.5D, horizDist * 0.35D);
        double goalX = callerPos.x - dirX * stopMargin;
        double goalZ = callerPos.z - dirZ * stopMargin;
        Vec3 goalPos = new Vec3(goalX, targetY, goalZ);

        Vec3 toGoal = goalPos.subtract(selfPos);
        double goalDist = toGoal.length();
        Vec3 dir = goalDist > 1.0E-4D ? toGoal.scale(1.0D / goalDist) : new Vec3(dirX, 0.0D, dirZ);

        double desiredSpeed;
        if (horizDist > 40.0D) {
            desiredSpeed = 1.05D;
        } else if (horizDist > 16.0D) {
            desiredSpeed = Mth.lerp((horizDist - 16.0D) / 24.0D, 0.68D, 1.05D);
        } else {
            desiredSpeed = Mth.lerp(Mth.clamp((horizDist - 4.5D) / 11.5D, 0.0D, 1.0D), 0.24D, 0.68D);
        }

        Vec3 desiredVel = dir.scale(desiredSpeed);
        if (self.horizontalCollision && desiredVel.y < 0.35D) {
            desiredVel = new Vec3(desiredVel.x * 0.4D, 0.42D, desiredVel.z * 0.4D);
        }

        Vec3 currentVel = self.getDeltaMovement();
        Vec3 nextVel = new Vec3(
                Mth.lerp(0.18D, currentVel.x, desiredVel.x),
                Mth.lerp(0.22D, currentVel.y, desiredVel.y),
                Mth.lerp(0.18D, currentVel.z, desiredVel.z)
        );
        self.setDeltaMovement(nextVel);

        if (horizDist > 8.5D) {
            IafCompat.dragon(self).iaf$setFlying(true);
            IafCompat.dragon(self).iaf$setHovering(false);
        } else {
            IafCompat.dragon(self).iaf$setHovering(true);
            IafCompat.dragon(self).iaf$setFlying(false);
        }

        IafCompat.dragon(self).iaf$setFlightTarget(goalPos);

        if (horizDist > 0.6D) {
            float targetYaw = (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
            float yawStep = Mth.clamp(Mth.wrapDegrees(targetYaw - self.yBodyRot), -11.0F, 11.0F);
            float newYaw = self.yBodyRot + yawStep;
            self.yBodyRot = newYaw;
            self.setYRot(newYaw);
            self.yHeadRot = newYaw;
        }
        float targetPitch = Mth.clamp((float) (-Math.asin(Mth.clamp(dir.y, -0.75D, 0.75D)) * Mth.RAD_TO_DEG), -30.0F, 28.0F);
        IafCompat.dragon(self).iaf$setDragonPitch(Mth.lerp(0.18F, IafCompat.dragon(self).iaf$getDragonPitch(), targetPitch));
    }

    private void finishRecallInHover(TamableAnimal self) {
        this.cancelWhistleRecall();
        this.hoverPlatformMode = true;
        this.hoverAnchorPos = self.position();
        this.hoverAnchorYaw = self.yBodyRot;
        this.platformStableY = self.getY();
        this.hoverGraceTicks = 80;
        this.hoverNoPlayerTicks = 0;
        IafCompat.dragon(self).iaf$setHovering(true);
        IafCompat.dragon(self).iaf$setFlying(false);
        self.setDeltaMovement(Vec3.ZERO);
        self.fallDistance = 0.0F;
    }

    public void updatePlatformCarrier(TamableAnimal self) {
        double prevStableY = Double.isNaN(this.platformStableY) ? self.getY() : this.platformStableY;
        double curY = self.getY();
        if (Double.isNaN(this.platformStableY) || Math.abs(curY - this.platformStableY) > 1.5D) {
            this.platformStableY = curY;
            prevStableY = curY;
        } else {
            boolean unmountedHover = self.getControllingPassenger() == null
                    && !self.onGround()
                    && (this.hoverPlatformMode || this.orbitMode || (IafCompat.dragon(self).iaf$isHovering() && !IafCompat.dragon(self).iaf$isFlying()));
            double yErr = curY - this.platformStableY;
            if (unmountedHover) {
                if (Math.abs(yErr) > 0.045D) {
                    this.platformStableY = Mth.lerp(0.25D, this.platformStableY, curY);
                }
            } else if (Math.abs(yErr) > 0.015D) {
                this.platformStableY = curY;
            }
        }

        float dYaw = 0.0F;
        if (!this.carrierYawInit) {
            this.prevCarrierYaw = self.yBodyRot;
            this.carrierYawInit = true;
        } else {
            dYaw = Mth.wrapDegrees(self.yBodyRot - this.prevCarrierYaw);
            this.prevCarrierYaw = self.yBodyRot;
        }

        if (!DragonPlatform.updateTrackedDragon(self)) {
            return;
        }
        double dx = self.getX() - self.xo;
        double dy = this.platformStableY - prevStableY;
        double dz = self.getZ() - self.zo;
        DragonPlatform.carryStandingEntities(self, dx, dy, dz, dYaw);
    }

    public void startWhistleRecall(TamableAnimal self, Player caller) {
        if (caller == null || IafCompat.dragon(self).iaf$isModelDead() || !self.isAlive()) {
            return;
        }
        this.hoverPlatformMode = false;
        this.hoverAnchorPos = null;
        this.hoverGraceTicks = 0;
        this.hoverNoPlayerTicks = 0;
        this.hoverExplicitReleaseTicks = 40;
        this.cancelOrbitMode(self);

        this.whistleRecallActive = true;
        this.whistleCallerUuid = caller.getUUID();
        this.whistleRecallTicks = 0;
        this.whistleLandingApproach = false;

        if (IafCompat.dragon(self).iaf$getCommand() == 1) {
            IafCompat.dragon(self).iaf$setCommand(0);
        }
        self.setOrderedToSit(false);
        IafCompat.dragon(self).iaf$setInSittingPose(false);
        self.setTarget(null);
        self.getNavigation().stop();
        IafCompat.dragon(self).iaf$setHovering(true);
        IafCompat.dragon(self).iaf$setFlying(true);
        IafCompat.dragon(self).iaf$setFlyTicks(10);
        IafCompat.dragon(self).iaf$setHoverTicks(0);
        self.fallDistance = 0.0F;

        if (self.onGround()) {
            Vec3 vel = self.getDeltaMovement();
            self.setDeltaMovement(vel.x, Math.max(vel.y + 0.42D, 0.42D), vel.z);
        }
        self.level().playSound(null, self.getX(), self.getY(), self.getZ(),
                SoundEvents.ENDER_DRAGON_FLAP, SoundSource.NEUTRAL, 1.15F, 0.92F);
    }

    public void cancelWhistleRecall() {
        this.whistleRecallActive = false;
        this.whistleCallerUuid = null;
        this.whistleRecallTicks = 0;
        this.whistleLandingApproach = false;
    }
}
