package com.draconicimpulse.mixin.compat.iafce;

import com.draconicimpulse.compat.iaf.IafHippogryph;
import com.draconicimpulse.entity.AerialKinematics;
import com.draconicimpulse.entity.LightMountFlightAccess;
import com.draconicimpulse.entity.LightMounts;
import com.draconicimpulse.entity.WildAirspaceGuard;
import com.draconicimpulse.entity.ai.HippogryphFlightGoal;
import com.draconicimpulse.entity.ai.HippogryphHuntDiveGoal;

import com.iafenvoy.iceandfire.data.HippogryphTypes;
import com.iafenvoy.iceandfire.entity.EntityHippogryph;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

@Mixin(EntityHippogryph.class)
public abstract class CeEntityHippogryphMixin implements LightMountFlightAccess, IafHippogryph {
    @Unique
    private static final EntityDataAccessor<Byte> DRACONICIMPULSE_FLIGHT_MODE =
            SynchedEntityData.defineId(EntityHippogryph.class, EntityDataSerializers.BYTE);

    @Shadow(remap = false) private int flyTicks;
    @Shadow(remap = false) private int hoverTicks;

    @Unique private final AerialKinematics draconicimpulse$kinematics =
            new AerialKinematics(AerialKinematics.Spec.HIPPOGRYPH);
    @Unique private HippogryphFlightGoal draconicimpulse$flightGoal;
    @Unique private HippogryphHuntDiveGoal draconicimpulse$huntGoal;
    @Unique private int draconicimpulse$wildAirStallTicks;
    @Unique private int draconicimpulse$takeoffGraceTicks;

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void draconicimpulse$defineFlightMode(CallbackInfo ci) {
        ((EntityHippogryph) (Object) this).getEntityData().define(DRACONICIMPULSE_FLIGHT_MODE, AerialKinematics.MODE_GROUND);
    }

    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void draconicimpulse$replaceFlightGoals(CallbackInfo ci) {
        EntityHippogryph self = (EntityHippogryph) (Object) this;
        List<Goal> toRemove = new ArrayList<>();
        for (WrappedGoal wrapped : self.goalSelector.getAvailableGoals()) {
            Goal goal = wrapped.getGoal();
            // IaF:CE replaces WaterAvoidingRandomFlyingGoal with HippogryphAIWander
            if (goal instanceof WaterAvoidingRandomFlyingGoal
                    || "HippogryphAIWander".equals(goal.getClass().getSimpleName())) {
                toRemove.add(goal);
            }
        }
        for (Goal goal : toRemove) {
            self.goalSelector.removeGoal(goal);
        }
        this.draconicimpulse$huntGoal = new HippogryphHuntDiveGoal(self);
        this.draconicimpulse$flightGoal = new HippogryphFlightGoal(self);
        self.goalSelector.addGoal(2, this.draconicimpulse$huntGoal);
        self.goalSelector.addGoal(3, this.draconicimpulse$flightGoal);
        self.goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(self, 1.0D) {
            @Override
            public boolean canUse() {
                return !self.isFlying() && !self.isHovering() && self.canMove() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !self.isFlying() && !self.isHovering() && self.canMove() && super.canContinueToUse();
            }
        });
    }

    @Inject(method = "doesWantToLand", at = @At("HEAD"), cancellable = true, remap = false)
    private void draconicimpulse$suppressVanillaDrop(CallbackInfoReturnable<Boolean> cir) {
        EntityHippogryph self = (EntityHippogryph) (Object) this;
        if (draconicimpulse$isAiControllingFlight() || draconicimpulse$isWildFreeAirborne(self)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "setHovering(Z)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void draconicimpulse$preventWildAirHoverLock(boolean hovering, CallbackInfo ci) {
        EntityHippogryph self = (EntityHippogryph) (Object) this;
        if (!hovering || !self.isAddedToWorld() || ((Entity) self).level().isClientSide || self.isVehicle()) {
            return;
        }
        BlockPos pos = self.blockPosition();
        if (draconicimpulse$isAiControllingFlight()
                || (self.isFlying() && draconicimpulse$isWildFreeAirborne(self))
                || (!self.isTame() && self.getY() >= HippogryphFlightGoal.maxAltitudeY(((Entity) self).level(), pos.getX(), pos.getZ()) - 2.0D)) {
            ci.cancel();
            return;
        }
        if (self.getTarget() == null
                && this.draconicimpulse$flightGoal != null
                && this.draconicimpulse$flightGoal.isRestingOnGround()) {
            ci.cancel();
        }
    }

    @Redirect(
            method = "aiStep",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/iafenvoy/iceandfire/entity/EntityHippogryph;playSound(Lnet/minecraft/sounds/SoundEvent;FF)V"
            )
    )
    private void draconicimpulse$guardWingFlapSound(EntityHippogryph self, SoundEvent sound, float volume, float pitch) {
        if (sound == SoundEvents.ENDER_DRAGON_FLAP) {
            boolean airborne = LightMounts.isLightMountAirborne(self);
            byte mode = self.getEntityData().get(DRACONICIMPULSE_FLIGHT_MODE);
            boolean landingAi = this.draconicimpulse$flightGoal != null && this.draconicimpulse$flightGoal.isLanding();
            if (!this.draconicimpulse$kinematics.shouldPlayWingFlap(
                    self, airborne, mode, self.isGoingUp(), self.isGoingDown(), landingAi)) {
                return;
            }
        }
        self.playSound(sound, volume, pitch);
    }

    @Inject(method = "aiStep", at = @At("HEAD"))
    private void draconicimpulse$preAiStepWildAirGuard(CallbackInfo ci) {
        EntityHippogryph self = (EntityHippogryph) (Object) this;
        if (self.getControllingPassenger() instanceof Player) {
            this.draconicimpulse$takeoffGraceTicks = LightMounts.updateTakeoffGrace(
                    this.draconicimpulse$takeoffGraceTicks, self.isGoingUp(), self.isGoingDown()
            );
            if (LightMounts.shouldSettleMountedOnGround(self, self.isGoingUp(), this.draconicimpulse$takeoffGraceTicks)) {
                draconicimpulse$settleOnGround(self);
            }
            return;
        }
        this.draconicimpulse$takeoffGraceTicks = 0;
        if (((Entity) self).level().isClientSide || self.isVehicle()) {
            return;
        }
        boolean wildAir = draconicimpulse$isWildFreeAirborne(self);
        boolean aiFlight = draconicimpulse$isAiControllingFlight();
        BlockPos pos = self.blockPosition();
        boolean aboveCeiling = !self.isTame()
                && self.getY() >= HippogryphFlightGoal.maxAltitudeY(((Entity) self).level(), pos.getX(), pos.getZ()) - 2.0D;
        if (wildAir) {
            self.setNoActionTime(0);
        }
        if (self.isHovering() && (wildAir || aiFlight || aboveCeiling)) {
            self.setHovering(false);
            if (!self.onGround() && (this.draconicimpulse$flightGoal == null || !this.draconicimpulse$flightGoal.isLanding())) {
                self.setFlying(true);
            }
            this.hoverTicks = 0;
        }
    }

    @Inject(method = "onHearFlute", at = @At("HEAD"), cancellable = true, remap = false)
    private void draconicimpulse$gracefulFluteLand(Player player, CallbackInfo ci) {
        EntityHippogryph self = (EntityHippogryph) (Object) this;
        if (self.isTame() && self.isOwnedBy(player) && (self.isFlying() || self.isHovering()) && this.draconicimpulse$flightGoal != null) {
            double groundDist = LightMounts.findSolidGroundDistance(self, 5);
            if (groundDist < 0.0D || groundDist > 3.0D) {
                this.draconicimpulse$flightGoal.requestLanding();
                ci.cancel();
            }
        }
    }

    @Inject(method = "aiStep", at = @At("TAIL"))
    private void draconicimpulse$updateHippogryphState(CallbackInfo ci) {
        EntityHippogryph self = (EntityHippogryph) (Object) this;
        boolean ridden = self.getControllingPassenger() instanceof Player;

        if (ridden) {
            if (self.maxUpStep() < LightMounts.RIDDEN_STEP_HEIGHT) {
                self.setMaxUpStep(LightMounts.RIDDEN_STEP_HEIGHT);
            }
            if (!((Entity) self).level().isClientSide) {
                if (!self.getNavigation().isDone()) {
                    self.getNavigation().stop();
                }
                if (this.draconicimpulse$flightGoal != null) {
                    this.draconicimpulse$flightGoal.deferTakeoff();
                }
            }
            LightMounts.applyMountedPitchDescent(self, self.isGoingUp(), self.isGoingDown());
            if (LightMounts.shouldSettleMountedOnGround(self, self.isGoingUp(), this.draconicimpulse$takeoffGraceTicks)) {
                draconicimpulse$settleOnGround(self);
            }
        } else if (self.maxUpStep() > 1.0F) {
            self.setMaxUpStep(1.0F);
        }

        boolean airborne = LightMounts.isLightMountAirborne(self);
        boolean dodo = self.getEnumVariant() == HippogryphTypes.DODO;

        if (!((Entity) self).level().isClientSide) {
            this.draconicimpulse$kinematics.trackLandingState(self, airborne);

            Vec3 aiVel = null;
            byte aiHint = AerialKinematics.MODE_GROUND;
            if (!ridden && this.draconicimpulse$huntGoal != null && this.draconicimpulse$huntGoal.isControllingFlight()) {
                aiVel = this.draconicimpulse$huntGoal.consumeLastVelocity();
                aiHint = this.draconicimpulse$huntGoal.getModeHint();
            } else if (!ridden && this.draconicimpulse$flightGoal != null && this.draconicimpulse$flightGoal.isControllingFlight()) {
                aiVel = this.draconicimpulse$flightGoal.consumeLastVelocity();
                aiHint = this.draconicimpulse$flightGoal.getModeHint();
            }

            if (aiVel != null) {
                self.setDeltaMovement(aiVel);
                if (draconicimpulse$isAiHoldingFlight()) {
                    this.flyTicks = Math.min(this.flyTicks, 160);
                    this.hoverTicks = 0;
                }
                this.draconicimpulse$wildAirStallTicks = 0;
            } else if (draconicimpulse$isWildFreeAirborne(self)) {
                self.setNoActionTime(0);
                this.flyTicks = Math.min(this.flyTicks, 160);
                this.hoverTicks = 0;
                double realHoriz = Math.hypot(self.getX() - self.xo, self.getZ() - self.zo);
                if (realHoriz < 0.10D) {
                    if (++this.draconicimpulse$wildAirStallTicks >= 4) {
                        double heading = WildAirspaceGuard.isHeadingIntoBorder(self, WildAirspaceGuard.HIPPO_LOOKAHEAD)
                                ? WildAirspaceGuard.computeInteriorCurveHeading(self, WildAirspaceGuard.currentHeadingRad(self))
                                : WildAirspaceGuard.currentHeadingRad(self);
                        BlockPos pos = self.blockPosition();
                        double targetY = HippogryphFlightGoal.clampCruiseY(((Entity) self).level(), pos.getX(), pos.getZ(), self.getY());
                        Vec3 nudgeTarget = new Vec3(
                                self.getX() + Math.cos(heading) * 20.0D,
                                targetY,
                                self.getZ() + Math.sin(heading) * 20.0D
                        );
                        AerialKinematics.steerFlight(self, nudgeTarget, 0.42D, 0.24D, 6.0F, 0.30D);
                        self.hasImpulse = true;
                        this.draconicimpulse$wildAirStallTicks = 0;
                    }
                } else {
                    this.draconicimpulse$wildAirStallTicks = 0;
                }
            } else {
                this.draconicimpulse$wildAirStallTicks = 0;
            }

            if (!ridden && !self.isVehicle() && !draconicimpulse$isAiHoldingFlight()
                    && (self.isFlying() || self.isHovering())
                    && (self.onGround() || LightMounts.isTouchingSolidGround(self))) {
                iaf$clearFlightState();
                airborne = false;
            }

            if (!ridden && !self.isVehicle() && airborne) {
                if (HippogryphFlightGoal.enforceWildCeiling(self, self.isHovering())) {
                    this.hoverTicks = 0;
                    if (!self.isTame() && !self.isFlying() && self.getTarget() == null) {
                        self.setFlying(true);
                    }
                }
            }

            byte nextMode = this.draconicimpulse$kinematics.resolveServerMode(
                    self, airborne, ridden, self.isGoingUp(), self.isGoingDown(), false, dodo, aiHint
            );
            SynchedEntityData data = self.getEntityData();
            if (data.get(DRACONICIMPULSE_FLIGHT_MODE) != nextMode) {
                data.set(DRACONICIMPULSE_FLIGHT_MODE, nextMode);
            }
            LightMounts.applyAgileLandingPhysics(self, self.isGoingUp(), self.isGoingDown(), this.draconicimpulse$kinematics.postLandingTicks());
            return;
        }

        byte mode = (ridden && self.isControlledByLocalInstance())
                ? this.draconicimpulse$kinematics.resolveServerMode(
                        self, airborne, true, self.isGoingUp(), self.isGoingDown(), false, dodo, AerialKinematics.MODE_GROUND)
                : self.getEntityData().get(DRACONICIMPULSE_FLIGHT_MODE);

        if (!ridden && !self.isFlying() && !self.isHovering() && mode == AerialKinematics.MODE_GROUND) {
            airborne = false;
            self.airBorneCounter = 0;
        }

        this.draconicimpulse$kinematics.tickClient(
                self, airborne, ridden, self.isOrderedToSit(), dodo, false, self.isHovering(), mode
        );
        LightMounts.applyAgileLandingPhysics(self, self.isGoingUp(), self.isGoingDown(), this.draconicimpulse$kinematics.postLandingTicks());
    }

    @Unique
    private void draconicimpulse$settleOnGround(EntityHippogryph self) {
        boolean wasFlying = self.isFlying() || self.isHovering();
        if (!((Entity) self).level().isClientSide) {
            self.setOnGround(true);
        }
        self.airBorneCounter = 0;
        self.spacebarTicks = 0;
        this.flyTicks = 0;
        this.hoverTicks = 0;
        self.setNoGravity(false);
        if (wasFlying) {
            self.setFlying(false);
            self.setHovering(false);
            Vec3 vel = self.getDeltaMovement();
            double settledY = Mth.clamp(vel.y, -0.08D, 0.0D);
            if (vel.y != settledY) {
                self.setDeltaMovement(vel.x, settledY, vel.z);
            }
        }
        self.fallDistance = 0.0F;
    }

    @Unique
    private boolean draconicimpulse$isWildFreeAirborne(EntityHippogryph self) {
        return !self.isTame()
                && self.isAlive()
                && !self.isVehicle()
                && !self.isPassenger()
                && self.getTarget() == null
                && !self.isOrderedToSit()
                && !self.isInWater()
                && !self.isInLava()
                && !self.onGround()
                && !LightMounts.isTouchingSolidGround(self)
                && (this.draconicimpulse$flightGoal == null || !this.draconicimpulse$flightGoal.isLanding())
                && (self.isFlying() || self.isHovering());
    }

    @Unique
    private boolean draconicimpulse$isAiControllingFlight() {
        return (this.draconicimpulse$flightGoal != null && this.draconicimpulse$flightGoal.isControllingFlight())
                || (this.draconicimpulse$huntGoal != null && this.draconicimpulse$huntGoal.isControllingFlight());
    }

    @Unique
    private boolean draconicimpulse$isAiHoldingFlight() {
        return (this.draconicimpulse$flightGoal != null && this.draconicimpulse$flightGoal.shouldHoldFlight())
                || (this.draconicimpulse$huntGoal != null && this.draconicimpulse$huntGoal.isControllingFlight());
    }

    @Override public float draconicimpulse$getAirBlend(float partialTick) { return this.draconicimpulse$kinematics.getAirBlend(partialTick); }
    @Override public float draconicimpulse$getSitBlend(float partialTick) { return this.draconicimpulse$kinematics.getSitBlend(partialTick); }
    @Override public float draconicimpulse$getWingPhase(float partialTick) { return this.draconicimpulse$kinematics.getWingPhase(partialTick); }
    @Override public float draconicimpulse$getFlapAmp(float partialTick) { return this.draconicimpulse$kinematics.getFlapAmp(partialTick); }
    @Override public float draconicimpulse$getGlideFactor(float partialTick) { return this.draconicimpulse$kinematics.getGlideFactor(partialTick); }
    @Override public float draconicimpulse$getDiveFactor(float partialTick) { return this.draconicimpulse$kinematics.getDiveFactor(partialTick); }
    @Override public float draconicimpulse$getTakeoffFactor(float partialTick) { return this.draconicimpulse$kinematics.getTakeoffFactor(partialTick); }
    @Override public float draconicimpulse$getBankAngle(float partialTick) { return this.draconicimpulse$kinematics.getBankAngle(partialTick); }
    @Override public float draconicimpulse$getPitchAngle(float partialTick) { return this.draconicimpulse$kinematics.getPitchAngle(partialTick); }
    @Override public float draconicimpulse$getTurnLag(int delayTicks, float partialTick) { return this.draconicimpulse$kinematics.getTurnLag(delayTicks, partialTick); }
    @Override public float draconicimpulse$getHorizSpeed(float partialTick) { return this.draconicimpulse$kinematics.getHorizSpeed(partialTick); }
    @Override public float draconicimpulse$getVertSpeed(float partialTick) { return this.draconicimpulse$kinematics.getVertSpeed(partialTick); }
    @Override public float draconicimpulse$getSpeedIntensity(float partialTick) { return this.draconicimpulse$kinematics.getSpeedIntensity(partialTick); }
    @Override public float draconicimpulse$getGaitPhase(float partialTick) { return this.draconicimpulse$kinematics.getGaitPhase(partialTick); }
    @Override public float draconicimpulse$getWalkWeight(float partialTick) { return this.draconicimpulse$kinematics.getWalkWeight(partialTick); }
    @Override public float draconicimpulse$getBodyWavePhase(float partialTick) { return this.draconicimpulse$kinematics.getBodyWavePhase(partialTick); }
    @Override public float draconicimpulse$getLandingFlare(float partialTick) { return this.draconicimpulse$kinematics.getLandingFlare(partialTick); }
    @Override public float draconicimpulse$getTouchdownSettle(float partialTick) { return this.draconicimpulse$kinematics.getTouchdownSettle(partialTick); }

    @Override public boolean iaf$isFlying() { return ((EntityHippogryph) (Object) this).isFlying(); }
    @Override public void iaf$setFlying(boolean flying) { ((EntityHippogryph) (Object) this).setFlying(flying); }
    @Override public boolean iaf$isHovering() { return ((EntityHippogryph) (Object) this).isHovering(); }
    @Override public void iaf$setHovering(boolean hovering) { ((EntityHippogryph) (Object) this).setHovering(hovering); }
    @Override
    public void iaf$clearFlightState() {
        EntityHippogryph self = (EntityHippogryph) (Object) this;
        self.getNavigation().stop();
        self.airBorneCounter = 0;
        this.flyTicks = 0;
        this.hoverTicks = 0;
        self.setNoGravity(false);
        self.setFlying(false);
        self.setHovering(false);
        self.fallDistance = 0.0F;
    }
    @Override public boolean iaf$isGoingUp() { return ((EntityHippogryph) (Object) this).isGoingUp(); }
    @Override public boolean iaf$isGoingDown() { return ((EntityHippogryph) (Object) this).isGoingDown(); }
    @Override public boolean iaf$canMove() { return ((EntityHippogryph) (Object) this).canMove(); }
    @Override public int iaf$getCommand() { return ((EntityHippogryph) (Object) this).getCommand(); }
    @Override public boolean iaf$hasHomePosition() { return ((EntityHippogryph) (Object) this).hasHomePosition; }
    @Override @Nullable public BlockPos iaf$getHomePos() { return ((EntityHippogryph) (Object) this).homePos; }
    @Override public float iaf$getFlyProgress() { return ((EntityHippogryph) (Object) this).flyProgress; }
    @Override public float iaf$getHoverProgress() { return ((EntityHippogryph) (Object) this).hoverProgress; }
    @Override public float iaf$getSitProgress() { return ((EntityHippogryph) (Object) this).sitProgress; }
    @Override public int iaf$getAirBorneCounter() { return ((EntityHippogryph) (Object) this).airBorneCounter; }
    @Override public boolean iaf$isDodo() { return ((EntityHippogryph) (Object) this).getEnumVariant() == HippogryphTypes.DODO; }
    @Override public boolean iaf$isAttackAnim() {
        EntityHippogryph s = (EntityHippogryph) (Object) this;
        return s.getAnimation() == EntityHippogryph.ANIMATION_SCRATCH
                || s.getAnimation() == EntityHippogryph.ANIMATION_BITE
                || s.getAnimation() == EntityHippogryph.ANIMATION_EAT;
    }
    @Override public boolean iaf$isIdleForHuntAttack() {
        EntityHippogryph s = (EntityHippogryph) (Object) this;
        return s.getAnimation() != EntityHippogryph.ANIMATION_SCRATCH && s.getAnimation() != EntityHippogryph.ANIMATION_BITE;
    }
    @Override public void iaf$triggerHuntAttack(boolean scratch) {
        ((EntityHippogryph) (Object) this).setAnimation(scratch ? EntityHippogryph.ANIMATION_SCRATCH : EntityHippogryph.ANIMATION_BITE);
    }
}
