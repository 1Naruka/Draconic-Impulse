package com.draconicimpulse.entity;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.network.ModNetworking;
import com.draconicimpulse.network.S2CDragonRescueStatePacket;

import org.joml.Quaternionf;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.UUID;

public final class DragonRescueHandler {
    private static final int RESCUE_CATCH_DURATION = 18;
    private static final int RESCUE_SEAT_DURATION = 10;

    private boolean aerialRescueDiving = false;
    private UUID rescueTargetUuid = null;
    private int rescueDiveTicks = 0;
    private int rescueCatchTicks = 0;
    private float rescueCatchProgress = 0.0F;
    private float prevRescueCatchProgress = 0.0F;
    private int rescueSeatTicks = 0;
    private float rescueSeatProgress = 1.0F;
    private float prevRescueSeatProgress = 1.0F;
    private float rescueInitialSeatOffsetY = 0.0F;
    private float rescueFlare = 0.0F;
    private float prevRescueFlare = 0.0F;
    private float rescueWindBurst = 0.0F;
    private float prevRescueWindBurst = 0.0F;
    private double rescueSweepDirX = 0.0D;
    private double rescueSweepDirZ = 1.0D;

    public boolean isAerialRescueDiving() {
        return this.aerialRescueDiving;
    }

    public boolean isRescueCatchActive() {
        return this.rescueCatchTicks > 0;
    }

    public boolean isAnyRescueActive() {
        return this.aerialRescueDiving || this.rescueCatchTicks > 0;
    }

    public float getRescueCatchProgress() {
        return this.rescueCatchProgress;
    }

    public double getRescueSweepDirX() {
        return this.rescueSweepDirX;
    }

    public double getRescueSweepDirZ() {
        return this.rescueSweepDirZ;
    }

    public void handlePreTickGuard(TamableAnimal self) {
        IafCompat.dragon(self).iaf$setHoverTicks(0);
        IafCompat.dragon(self).iaf$setTicksStill(0);
        IafCompat.dragon(self).iaf$setFlyTicks(40);
        self.fallDistance = 0.0F;
        IafCompat.dragon(self).iaf$setLookingForRoost(false);
        IafCompat.dragon(self).iaf$setFlying(true);
        IafCompat.dragon(self).iaf$setHovering(false);
        if (self.getTarget() != null) {
            self.setTarget(null);
        }
        self.getNavigation().stop();
    }

    public boolean handleRescueDiveTravel(TamableAnimal self) {
        if (this.aerialRescueDiving
                && !self.level().isClientSide
                && self.getControllingPassenger() == null
                && !IafCompat.dragon(self).iaf$isModelDead()) {
            Vec3 vel = self.getDeltaMovement();
            if (vel.lengthSqr() > 1.0E-7D) {
                self.move(MoverType.SELF, vel);
            }
            self.calculateEntityAnimation(false);
            return true;
        }
        return false;
    }

    public Vec3 applyRescuePullUpVelocity(TamableAnimal self, Vec3 vel) {
        if (this.rescueCatchTicks > 0 && !self.onGround()) {
            float p = this.rescueCatchProgress;
            double pullUpY;
            double fwdSpeed;
            if (p < 0.22F) {
                float u = p / 0.22F;
                pullUpY = Mth.lerp(u, -0.24D, 0.06D);
                fwdSpeed = Mth.lerp(u, 1.32D, 1.18D);
            } else if (p < 0.68F) {
                float u = (p - 0.22F) / 0.46F;
                pullUpY = 0.06D + Mth.sin(u * Mth.PI) * 0.36D;
                fwdSpeed = Mth.lerp(u, 1.18D, 0.85D);
            } else {
                float u = (p - 0.68F) / 0.32F;
                pullUpY = Mth.lerp(u, 0.08D, 0.0D);
                fwdSpeed = Mth.lerp(u, 0.85D, 0.52D);
            }

            double desiredVx = this.rescueSweepDirX * fwdSpeed;
            double desiredVz = this.rescueSweepDirZ * fwdSpeed;
            double blend = p < 0.72F ? 0.55D : Mth.lerp((p - 0.72F) / 0.28F, 0.55D, 0.15D);
            return new Vec3(
                    Mth.lerp(blend, vel.x, desiredVx),
                    Mth.lerp(blend, vel.y, pullUpY),
                    Mth.lerp(blend, vel.z, desiredVz)
            );
        }
        return vel;
    }

    public Quaternionf computeRescuePullUpTargetQuat() {
        float p = this.rescueCatchProgress;
        float arcPitchDeg;
        if (p < 0.22F) {
            arcPitchDeg = Mth.lerp(p / 0.22F, 24.0F, 6.0F);
        } else if (p < 0.65F) {
            arcPitchDeg = Mth.lerp((p - 0.22F) / 0.43F, 6.0F, -16.0F);
        } else {
            arcPitchDeg = Mth.lerp((p - 0.65F) / 0.35F, -16.0F, 0.0F);
        }
        float sweepYawDeg = (float) (Mth.atan2(-this.rescueSweepDirX, this.rescueSweepDirZ) * Mth.RAD_TO_DEG);
        return new Quaternionf().rotationYXZ(-sweepYawDeg * Mth.DEG_TO_RAD, arcPitchDeg * Mth.DEG_TO_RAD, 0.0F);
    }

    private void broadcastRescueState(
            TamableAnimal self,
            byte mode,
            int rescuedPlayerId,
            float initialSeatOffsetY,
            Player extraRecipient
    ) {
        if (self.level().isClientSide) {
            return;
        }
        S2CDragonRescueStatePacket packet = new S2CDragonRescueStatePacket(
                self.getId(), mode, rescuedPlayerId, initialSeatOffsetY
        );
        ModNetworking.CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> self), packet);
        if (extraRecipient instanceof ServerPlayer serverPlayer) {
            ModNetworking.CHANNEL.send(PacketDistributor.PLAYER.with(() -> serverPlayer), packet);
        }
    }

    public void updateAerialRescueDive(TamableAnimal self) {
        if (!this.aerialRescueDiving) {
            return;
        }
        if (IafCompat.dragon(self).iaf$isModelDead()
                || !self.isAlive()
                || self.getControllingPassenger() != null
                || self.isOrderedToSit()
                || this.rescueTargetUuid == null
                || !(self.level() instanceof ServerLevel serverLevel)) {
            this.cancelAerialRescue(self);
            return;
        }

        this.rescueDiveTicks++;
        if (this.rescueDiveTicks > 160) {
            this.cancelAerialRescue(self);
            return;
        }

        Player target = serverLevel.getPlayerByUUID(this.rescueTargetUuid);
        if (target == null
                || !target.isAlive()
                || target.level() != self.level()
                || target.isPassenger()
                || target.onGround()
                || target.isInWater()
                || target.isInLava()
                || target.isFallFlying()
                || target.getAbilities().flying) {
            this.cancelAerialRescue(self);
            return;
        }

        self.setOrderedToSit(false);
        IafCompat.dragon(self).iaf$setInSittingPose(false);
        self.setTarget(null);
        IafCompat.dragon(self).iaf$setFlying(true);
        IafCompat.dragon(self).iaf$setHovering(false);
        self.fallDistance = 0.0F;

        float scale = Mth.clamp(IafCompat.dragon(self).iaf$getRenderSize() / 3.0F, 0.55F, 2.8F);
        Vec3 targetPos = target.position();
        Vec3 targetVel = AerialRescue.getEffectivePlayerVelocity(target);

        double backHeight = 0.85D * scale;
        Vec3 prevBack = new Vec3(self.xo, self.yo + backHeight, self.zo);
        Vec3 currBack = new Vec3(self.getX(), self.getY() + backHeight, self.getZ());
        double captureDistSqr = AerialRescue.distancePointToSegmentSqr(targetPos, prevBack, currBack);
        double captureRadius = AerialRescue.RESCUE_CAPTURE_RADIUS;
        double groundY = AerialRescue.findSolidGroundYBelow(serverLevel, targetPos.x, targetPos.y, targetPos.z, 72);
        double groundClearance = Double.isNaN(groundY) ? 60.0D : Math.max(2.0D, targetPos.y - groundY);
        boolean allowImmediateCatch = this.rescueDiveTicks >= 3
                || groundClearance <= 9.0D
                || currBack.y <= targetPos.y + 0.8D;
        if (allowImmediateCatch
                && (captureDistSqr <= captureRadius * captureRadius
                || currBack.distanceToSqr(targetPos) <= captureRadius * captureRadius)) {
            this.executeAerialRescueCapture(self, target, scale);
            return;
        }

        if (self.onGround() && this.rescueDiveTicks <= 3) {
            Vec3 launchDir = targetPos.subtract(self.position());
            double hLen = Math.sqrt(launchDir.x * launchDir.x + launchDir.z * launchDir.z);
            double lx = hLen > 1.0E-4D ? (launchDir.x / hLen) * 1.1D : 0.0D;
            double lz = hLen > 1.0E-4D ? (launchDir.z / hLen) * 1.1D : 0.0D;
            self.setDeltaMovement(lx, 0.65D, lz);
            return;
        }

        Vec3 selfPos = self.position();
        double dist = selfPos.distanceTo(targetPos);
        double fallSpeed = Math.max(0.45D, -targetVel.y);

        double baseDiveSpeed = Math.max(1.85D, fallSpeed * 1.50D + 0.90D);
        double ticksToGround = Math.max(3.5D, groundClearance / fallSpeed);
        double urgencySpeed = dist / Math.max(2.5D, ticksToGround * 0.60D);
        double diveSpeed = Mth.clamp(Math.max(baseDiveSpeed, urgencySpeed), 1.75D, 4.65D);

        double leadTicks = Mth.clamp(dist / Math.max(diveSpeed, 1.0D), 0.75D, 12.0D);
        if (dist < 14.0D) {
            leadTicks *= 0.60D;
        }

        double predX = targetPos.x + targetVel.x * leadTicks;
        double predZ = targetPos.z + targetVel.z * leadTicks;
        double predY = targetPos.y + targetVel.y * leadTicks - 0.032D * leadTicks * leadTicks;

        double interceptY = predY - (1.15D * scale);
        if (!Double.isNaN(groundY)) {
            interceptY = Math.max(interceptY, groundY + 1.85D);
        }

        Vec3 interceptPos = new Vec3(predX, interceptY, predZ);
        Vec3 toIntercept = interceptPos.subtract(selfPos);
        double toLen = toIntercept.length();
        Vec3 dir = toLen > 1.0E-4D ? toIntercept.scale(1.0D / toLen) : new Vec3(0.0D, -1.0D, 0.0D);

        double stepSpeed = toLen < diveSpeed ? Math.max(toLen, 0.85D) : diveSpeed;
        Vec3 desiredVel = dir.scale(stepSpeed);
        Vec3 curVel = self.getDeltaMovement();
        Vec3 nextVel = new Vec3(
                Mth.lerp(0.55D, curVel.x, desiredVel.x),
                Mth.lerp(0.60D, curVel.y, desiredVel.y),
                Mth.lerp(0.55D, curVel.z, desiredVel.z)
        );
        self.setDeltaMovement(nextVel);

        IafCompat.dragon(self).iaf$setFlightTarget(interceptPos);

        double horizLen = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
        if (horizLen > 0.05D) {
            float targetYaw = (float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG);
            float yawStep = Mth.clamp(Mth.wrapDegrees(targetYaw - self.yBodyRot), -24.0F, 24.0F);
            float newYaw = self.yBodyRot + yawStep;
            self.yBodyRot = newYaw;
            self.setYRot(newYaw);
            self.yHeadRot = newYaw;
        }
        float targetPitch = Mth.clamp((float) (-Math.asin(Mth.clamp(dir.y, -0.92D, 0.85D)) * Mth.RAD_TO_DEG), -35.0F, 62.0F);
        IafCompat.dragon(self).iaf$setDragonPitch(Mth.lerp(0.38F, IafCompat.dragon(self).iaf$getDragonPitch(), targetPitch));

        if (this.rescueDiveTicks % 14 == 1) {
            serverLevel.playSound(null, self.getX(), self.getY(), self.getZ(),
                    SoundEvents.ENDER_DRAGON_FLAP, SoundSource.NEUTRAL, 1.15F, 1.25F);
        }
    }

    private void executeAerialRescueCapture(TamableAnimal self, Player target, float scale) {
        Level level = self.level();

        Vec3 curVel = self.getDeltaMovement();
        double hLen = Math.sqrt(curVel.x * curVel.x + curVel.z * curVel.z);
        double sweepX;
        double sweepZ;
        if (hLen > 0.12D) {
            sweepX = curVel.x / hLen;
            sweepZ = curVel.z / hLen;
        } else {
            float yawRad = self.yBodyRot * Mth.DEG_TO_RAD;
            sweepX = -Mth.sin(yawRad);
            sweepZ = Mth.cos(yawRad);
        }
        this.rescueSweepDirX = sweepX;
        this.rescueSweepDirZ = sweepZ;

        double targetYBefore = target.getY();
        double catchY = targetYBefore - (1.00D * scale);
        double groundY = AerialRescue.findSolidGroundYBelow(level, target.getX(), targetYBefore, target.getZ(), 16);
        if (!Double.isNaN(groundY)) {
            catchY = Math.max(catchY, groundY + 1.5D);
        }
        self.setPos(target.getX(), catchY, target.getZ());

        float sweepYaw = (float) (Mth.atan2(-sweepX, sweepZ) * Mth.RAD_TO_DEG);
        self.yBodyRot = sweepYaw;
        self.setYRot(sweepYaw);
        self.yHeadRot = sweepYaw;
        IafCompat.dragon(self).iaf$setDragonPitch(20.0F);
        IafCompat.dragon(self).iaf$setFlying(true);
        IafCompat.dragon(self).iaf$setHovering(false);
        self.setOrderedToSit(false);
        IafCompat.dragon(self).iaf$setInSittingPose(false);
        self.fallDistance = 0.0F;
        self.setDeltaMovement(sweepX * 1.25D, -0.20D, sweepZ * 1.25D);

        target.resetFallDistance();
        target.fallDistance = 0.0F;
        target.setDeltaMovement(Vec3.ZERO);
        target.setShiftKeyDown(false);
        target.hurtMarked = true;

        boolean mounted = target.startRiding(self, true);
        if (mounted) {
            IafCompat.broadcastStartRiding(self, true, false);
        }

        double expectedSaddleY = catchY + 1.05D * scale;
        float initialSeatOffsetY = Mth.clamp((float) Math.max(1.30D, targetYBefore - expectedSaddleY + 0.45D), 1.25F, 2.15F);

        this.aerialRescueDiving = false;
        this.rescueTargetUuid = null;
        this.rescueDiveTicks = 0;

        this.beginRescueCatchSequence(initialSeatOffsetY, sweepX, sweepZ);

        level.playSound(null, self.getX(), self.getY(), self.getZ(),
                SoundEvents.ENDER_DRAGON_FLAP, SoundSource.NEUTRAL, 1.55F, 0.78F);
        level.playSound(null, self.getX(), self.getY(), self.getZ(),
                SoundEvents.PHANTOM_FLAP, SoundSource.NEUTRAL, 1.35F, 0.70F);
        level.playSound(null, self.getX(), self.getY(), self.getZ(),
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.10F, 0.65F);

        this.broadcastRescueState(
                self,
                DragonRescueAccess.RESCUE_MODE_CAUGHT,
                target.getId(),
                initialSeatOffsetY,
                target
        );
    }

    private void beginRescueCatchSequence(float initialSeatOffsetY, double sweepX, double sweepZ) {
        this.rescueCatchTicks = RESCUE_CATCH_DURATION;
        this.rescueCatchProgress = 0.0F;
        this.prevRescueCatchProgress = 0.0F;

        this.rescueSeatTicks = RESCUE_SEAT_DURATION;
        this.rescueSeatProgress = 0.0F;
        this.prevRescueSeatProgress = 0.0F;
        this.rescueInitialSeatOffsetY = Mth.clamp(initialSeatOffsetY, 0.85F, 2.30F);

        this.rescueFlare = 0.85F;
        this.prevRescueFlare = 0.60F;
        this.rescueWindBurst = 1.0F;
        this.prevRescueWindBurst = 0.90F;
        this.rescueSweepDirX = sweepX;
        this.rescueSweepDirZ = sweepZ;
    }

    public void updateRescueCatchAnimation(TamableAnimal self) {
        this.prevRescueCatchProgress = this.rescueCatchProgress;
        this.prevRescueSeatProgress = this.rescueSeatProgress;
        this.prevRescueFlare = this.rescueFlare;
        this.prevRescueWindBurst = this.rescueWindBurst;

        if (this.aerialRescueDiving) {
            this.rescueWindBurst = approach(this.rescueWindBurst, 0.96F, 0.35F);
            this.rescueFlare = approach(this.rescueFlare, 0.0F, 0.30F);
            return;
        }

        if (this.rescueCatchTicks > 0) {
            if (IafCompat.dragon(self).iaf$isModelDead() || !self.isAlive() || self.onGround() || self.isInWater() || self.isInLava()) {
                this.rescueCatchTicks = 0;
                this.rescueSeatTicks = 0;
                this.rescueCatchProgress = 0.0F;
                this.rescueSeatProgress = 1.0F;
                this.rescueFlare = 0.0F;
                this.rescueWindBurst = 0.0F;
                return;
            }

            Player rider = DragonSeats.getPlayerRider(self);
            if (rider != null) {
                rider.resetFallDistance();
                rider.fallDistance = 0.0F;
            }

            this.rescueCatchTicks--;
            int elapsed = RESCUE_CATCH_DURATION - this.rescueCatchTicks;
            float p = Mth.clamp(elapsed / (float) RESCUE_CATCH_DURATION, 0.0F, 1.0F);
            this.rescueCatchProgress = p;

            float targetFlare;
            if (p < 0.18F) {
                targetFlare = Mth.lerp(p / 0.18F, 0.85F, 1.0F);
            } else if (p < 0.78F) {
                float u = (p - 0.18F) / 0.60F;
                targetFlare = 1.0F - u * u;
            } else {
                targetFlare = 0.0F;
            }
            this.rescueFlare = Mth.lerp(0.45F, this.rescueFlare, targetFlare);

            float targetBurst = Mth.clamp((1.0F - p) * 1.18F, 0.0F, 1.0F);
            this.rescueWindBurst = Mth.lerp(0.35F, this.rescueWindBurst, targetBurst);

            if (!self.level().isClientSide && elapsed == 6) {
                self.level().playSound(null, self.getX(), self.getY(), self.getZ(),
                        SoundEvents.ENDER_DRAGON_FLAP, SoundSource.NEUTRAL, 1.40F, 0.90F);
            }

            if (this.rescueSeatTicks > 0) {
                this.rescueSeatTicks--;
                int seatElapsed = RESCUE_SEAT_DURATION - this.rescueSeatTicks;
                this.rescueSeatProgress = Mth.clamp(
                        seatElapsed / (float) RESCUE_SEAT_DURATION,
                        0.0F,
                        1.0F
                );
            } else {
                this.rescueSeatProgress = 1.0F;
            }
        } else {
            this.rescueCatchProgress = 0.0F;
            this.rescueSeatTicks = 0;
            this.rescueSeatProgress = 1.0F;
            this.rescueFlare = approach(this.rescueFlare, 0.0F, 0.28F);
            this.rescueWindBurst = approach(this.rescueWindBurst, 0.0F, 0.24F);
        }
    }

    public void startAerialRescue(TamableAnimal self, Player fallingPlayer, DragonHoverRecallHandler hoverRecall) {
        if (fallingPlayer == null || IafCompat.dragon(self).iaf$isModelDead() || !self.isAlive()) {
            return;
        }
        hoverRecall.releaseForUrgentFlight(40);

        this.aerialRescueDiving = true;
        this.rescueTargetUuid = fallingPlayer.getUUID();
        this.rescueDiveTicks = 0;
        this.rescueCatchTicks = 0;
        this.rescueSeatTicks = 0;
        this.rescueSeatProgress = 1.0F;
        this.prevRescueSeatProgress = 1.0F;
        this.rescueWindBurst = 0.90F;
        this.prevRescueWindBurst = 0.80F;

        if (IafCompat.dragon(self).iaf$getCommand() == 1) {
            IafCompat.dragon(self).iaf$setCommand(0);
        }
        self.setOrderedToSit(false);
        IafCompat.dragon(self).iaf$setInSittingPose(false);
        IafCompat.dragon(self).iaf$setSleepProgress(0.0F);
        IafCompat.dragon(self).iaf$setSitProgress(0.0F);
        self.setTarget(null);
        self.getNavigation().stop();
        IafCompat.dragon(self).iaf$setHovering(false);
        IafCompat.dragon(self).iaf$setFlying(true);
        IafCompat.dragon(self).iaf$setFlyProgress(Math.max(IafCompat.dragon(self).iaf$getFlyProgress(), 12.0F));
        IafCompat.dragon(self).iaf$setFlyTicks(20);
        IafCompat.dragon(self).iaf$setHoverTicks(0);
        self.fallDistance = 0.0F;

        if (self.onGround()) {
            Vec3 vel = self.getDeltaMovement();
            self.setDeltaMovement(vel.x, Math.max(vel.y + 0.55D, 0.55D), vel.z);
        }

        this.broadcastRescueState(
                self,
                DragonRescueAccess.RESCUE_MODE_DIVING,
                fallingPlayer.getId(),
                0.0F,
                fallingPlayer
        );
    }

    public void cancelAerialRescue(TamableAnimal self) {
        boolean wasActive = this.aerialRescueDiving || this.rescueCatchTicks > 0;
        this.aerialRescueDiving = false;
        this.rescueTargetUuid = null;
        this.rescueDiveTicks = 0;
        this.rescueCatchTicks = 0;
        this.rescueSeatTicks = 0;
        this.rescueCatchProgress = 0.0F;
        this.prevRescueCatchProgress = 0.0F;
        this.rescueSeatProgress = 1.0F;
        this.prevRescueSeatProgress = 1.0F;
        this.rescueFlare = 0.0F;
        this.prevRescueFlare = 0.0F;
        this.rescueWindBurst = 0.0F;
        this.prevRescueWindBurst = 0.0F;

        if (wasActive && !self.level().isClientSide) {
            this.broadcastRescueState(self, DragonRescueAccess.RESCUE_MODE_NONE, -1, 0.0F, null);
        }
    }

    public void applyClientRescueState(
            TamableAnimal self,
            byte mode,
            int rescuedPlayerId,
            float initialSeatOffsetY,
            DragonHoverRecallHandler hoverRecall,
            DragonFlightPhysics flightPhysics
    ) {
        if (mode == DragonRescueAccess.RESCUE_MODE_DIVING) {
            hoverRecall.releaseHoverPlatformWithGrace(40);
            this.aerialRescueDiving = true;
            this.rescueCatchTicks = 0;
            this.rescueSeatTicks = 0;
            this.rescueSeatProgress = 1.0F;
            this.prevRescueSeatProgress = 1.0F;
            this.rescueWindBurst = 0.92F;
            this.prevRescueWindBurst = 0.82F;
            IafCompat.dragon(self).iaf$setSleepProgress(0.0F);
            IafCompat.dragon(self).iaf$setSitProgress(0.0F);
            IafCompat.dragon(self).iaf$setFlyProgress(Math.max(IafCompat.dragon(self).iaf$getFlyProgress(), 14.0F));
        } else if (mode == DragonRescueAccess.RESCUE_MODE_CAUGHT) {
            this.aerialRescueDiving = false;
            float yawRad = self.yBodyRot * Mth.DEG_TO_RAD;
            Vec3 vel = self.getDeltaMovement();
            double hLen = Math.sqrt(vel.x * vel.x + vel.z * vel.z);
            double sx = hLen > 0.12D ? vel.x / hLen : -Mth.sin(yawRad);
            double sz = hLen > 0.12D ? vel.z / hLen : Mth.cos(yawRad);
            this.beginRescueCatchSequence(initialSeatOffsetY, sx, sz);

            float sweepYaw = (float) (Mth.atan2(-sx, sz) * Mth.RAD_TO_DEG);
            flightPhysics.resetFlightOrientation(sweepYaw, 20.0F);
            IafCompat.dragon(self).iaf$setFlying(true);
            IafCompat.dragon(self).iaf$setHovering(false);
        } else {
            this.aerialRescueDiving = false;
            this.rescueCatchTicks = 0;
            this.rescueSeatTicks = 0;
            this.rescueCatchProgress = 0.0F;
            this.prevRescueCatchProgress = 0.0F;
            this.rescueSeatProgress = 1.0F;
            this.prevRescueSeatProgress = 1.0F;
        }
    }

    public float getInterpolatedRescueCatchProgress(float partialTicks) {
        if (this.rescueCatchTicks <= 0) {
            return 0.0F;
        }
        return Mth.lerp(partialTicks, this.prevRescueCatchProgress, this.rescueCatchProgress);
    }

    public float getInterpolatedRescueFlare(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevRescueFlare, this.rescueFlare);
    }

    public float getInterpolatedRescueWindBurst(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevRescueWindBurst, this.rescueWindBurst);
    }

    public boolean isRescueSeatingActive() {
        return this.rescueCatchTicks > 0
                && (this.rescueSeatTicks > 0 || this.prevRescueSeatProgress < 0.999F);
    }

    public float getInterpolatedRescueSeatOffsetY(float partialTicks) {
        if (!this.isRescueSeatingActive()) {
            return 0.0F;
        }
        float seatP = Mth.lerp(partialTicks, this.prevRescueSeatProgress, this.rescueSeatProgress);
        return AerialRescue.computeRescueSeatOffsetY(seatP, this.rescueInitialSeatOffsetY);
    }

    public float getInterpolatedRescueCatchDip(float partialTicks) {
        if (this.rescueCatchTicks <= 0) {
            return 0.0F;
        }
        float seatP = Mth.lerp(partialTicks, this.prevRescueSeatProgress, this.rescueSeatProgress);
        return AerialRescue.computeRescueCatchDip(seatP);
    }

    private static float approach(float current, float target, float rate) {
        float next = Mth.lerp(rate, current, target);
        if (target == 0.0F && Math.abs(next) < 0.004F) {
            return 0.0F;
        }
        return next;
    }
}
