package com.draconicimpulse.mixin.compat.iafce;

import com.draconicimpulse.compat.iaf.IafAmphithere;
import com.draconicimpulse.entity.AerialKinematics;
import com.draconicimpulse.entity.LightMountFlightAccess;
import com.draconicimpulse.entity.LightMounts;
import com.draconicimpulse.entity.ai.AmphithereFlightGoal;
import com.draconicimpulse.entity.ai.SmoothFlyMoveControl;

import com.iafenvoy.iceandfire.entity.EntityAmphithere;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

@Mixin(EntityAmphithere.class)
public abstract class CeEntityAmphithereMixin extends TamableAnimal implements LightMountFlightAccess, IafAmphithere {
    @Unique
    private static final EntityDataAccessor<Byte> DRACONICIMPULSE_FLIGHT_MODE =
            SynchedEntityData.defineId(EntityAmphithere.class, EntityDataSerializers.BYTE);

    @Shadow(remap = false) protected EntityAmphithere.FlightBehavior flightBehavior;
    @Shadow(remap = false) private int navigatorType;
    @Shadow(remap = false) private int flightCooldown;

    @Unique private final AerialKinematics draconicimpulse$kinematics =
            new AerialKinematics(AerialKinematics.Spec.AMPHITHERE);
    @Unique private AmphithereFlightGoal draconicimpulse$flightGoal;
    @Unique private int draconicimpulse$takeoffGraceTicks;
    @Unique private double draconicimpulse$travelEndY;
    @Unique private boolean draconicimpulse$travelTracked;

    protected CeEntityAmphithereMixin(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
    }

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void draconicimpulse$defineFlightMode(CallbackInfo ci) {
        ((EntityAmphithere) (Object) this).getEntityData().define(DRACONICIMPULSE_FLIGHT_MODE, AerialKinematics.MODE_GROUND);
    }

    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void draconicimpulse$replaceFlightGoals(CallbackInfo ci) {
        EntityAmphithere self = (EntityAmphithere) (Object) this;
        List<Goal> toRemove = new ArrayList<>();
        for (WrappedGoal wrapped : self.goalSelector.getAvailableGoals()) {
            String name = wrapped.getGoal().getClass().getSimpleName();
            if (name.contains("FlyWander") || name.contains("FlyCircle")) {
                toRemove.add(wrapped.getGoal());
            }
        }
        for (Goal goal : toRemove) {
            self.goalSelector.removeGoal(goal);
        }
        this.draconicimpulse$flightGoal = new AmphithereFlightGoal(self);
        self.goalSelector.addGoal(2, this.draconicimpulse$flightGoal);
    }

    @Inject(method = "switchNavigator", at = @At("TAIL"), remap = false)
    private void draconicimpulse$useSmoothFlyMoveControl(int navigatorType, CallbackInfo ci) {
        if (this.navigatorType == 1) {
            this.moveControl = new SmoothFlyMoveControl(this, this.draconicimpulse$flightGoal);
        }
    }

    @Inject(method = "setFlying", at = @At("HEAD"), cancellable = true, remap = false)
    private void draconicimpulse$preventCanopyFlightDrop(boolean flying, CallbackInfo ci) {
        if (flying) {
            return;
        }
        EntityAmphithere self = (EntityAmphithere) (Object) this;
        if (self.isAddedToWorld() && !((Entity) self).level().isClientSide
                && !(self.getControllingPassenger() instanceof Player)
                && !self.onGround()
                && !LightMounts.isTouchingSolidGround(self)
                && !self.isFallen
                && !self.isOrderedToSit()
                && !self.isInLove()
                && !self.isInWater()
                && !self.isInLava()
                && self.isFlying()
                && this.draconicimpulse$flightGoal != null
                && this.draconicimpulse$flightGoal.shouldHoldFlight()) {
            ci.cancel();
        }
    }

    @Inject(method = "flightReworkTravel", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void draconicimpulse$preserveWildFlight(CallbackInfo ci) {
        if (!this.level().isClientSide && this.draconicimpulse$flightGoal.isWildFlight()
                && !this.isInWater() && !this.isInLava()) {
            ci.cancel();
        }
    }

    @Inject(method = "travel", at = @At("TAIL"))
    private void draconicimpulse$recordTravelEndY(Vec3 travelVector, CallbackInfo ci) {
        EntityAmphithere self = (EntityAmphithere) (Object) this;
        this.draconicimpulse$travelEndY = self.getDeltaMovement().y;
        this.draconicimpulse$travelTracked = true;
    }

    @Inject(method = "aiStep", at = @At("HEAD"))
    private void draconicimpulse$preAiStepLanding(CallbackInfo ci) {
        this.draconicimpulse$travelTracked = false;
        EntityAmphithere self = (EntityAmphithere) (Object) this;
        if (!(self.getControllingPassenger() instanceof Player)) {
            this.draconicimpulse$takeoffGraceTicks = 0;
            return;
        }
        this.draconicimpulse$takeoffGraceTicks = LightMounts.updateTakeoffGrace(
                this.draconicimpulse$takeoffGraceTicks, self.isGoingUp(), self.isGoingDown()
        );
        if (LightMounts.shouldSettleMountedOnGround(self, self.isGoingUp(), this.draconicimpulse$takeoffGraceTicks)) {
            draconicimpulse$settleOnGround(self);
        }
    }

    @Inject(method = "onHearFlute", at = @At("HEAD"), cancellable = true, remap = false)
    private void draconicimpulse$gracefulFluteLand(Player player, CallbackInfo ci) {
        EntityAmphithere self = (EntityAmphithere) (Object) this;
        if (self.isTame() && self.isOwnedBy(player) && self.isFlying() && this.draconicimpulse$flightGoal != null) {
            double groundDist = LightMounts.findSolidGroundDistance(self, 5);
            if (groundDist < 0.0D || groundDist > 3.0D) {
                this.draconicimpulse$flightGoal.requestLanding();
                ci.cancel();
            }
        }
    }

    @Inject(method = "aiStep", at = @At("TAIL"))
    private void draconicimpulse$updateAmphithereState(CallbackInfo ci) {
        EntityAmphithere self = (EntityAmphithere) (Object) this;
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
            if (self.isFlying() && !self.onGround() && !self.isGoingUp() && !self.isGoingDown()
                    && self.getControllingPassenger() instanceof Player rider) {
                if (this.draconicimpulse$travelTracked && rider.getXRot() > LightMounts.MOUNTED_PITCH_DESCENT_DEG) {
                    Vec3 vel = self.getDeltaMovement();
                    self.setDeltaMovement(vel.x, this.draconicimpulse$travelEndY, vel.z);
                }
                LightMounts.applyMountedPitchDescent(self, self.isGoingUp(), self.isGoingDown());
            }
            if (LightMounts.shouldSettleMountedOnGround(self, self.isGoingUp(), this.draconicimpulse$takeoffGraceTicks)) {
                draconicimpulse$settleOnGround(self);
            }
        } else if (self.maxUpStep() > 1.0F) {
            self.setMaxUpStep(1.0F);
        }

        boolean airborne = LightMounts.isLightMountAirborne(self);

        if (!((Entity) self).level().isClientSide) {
            this.draconicimpulse$kinematics.trackLandingState(self, airborne);
            if (!airborne && (self.onGround() || LightMounts.isTouchingSolidGround(self))
                    && this.draconicimpulse$kinematics.postLandingTicks() == 6 && !ridden) {
                this.flightCooldown = Math.max(this.flightCooldown, 240);
            }

            if (!self.isFallen && !ridden && !self.isOrderedToSit()
                    && this.flightBehavior == EntityAmphithere.FlightBehavior.NONE) {
                this.flightBehavior = EntityAmphithere.FlightBehavior.WANDER;
            }

            byte aiHint = (!ridden && this.draconicimpulse$flightGoal != null && this.draconicimpulse$flightGoal.isControllingFlight())
                    ? this.draconicimpulse$flightGoal.getModeHint()
                    : AerialKinematics.MODE_GROUND;

            byte nextMode = this.draconicimpulse$kinematics.resolveServerMode(
                    self, airborne, ridden, self.isGoingUp(), self.isGoingDown(), self.isFallen, false, aiHint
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
                        self, airborne, true, self.isGoingUp(), self.isGoingDown(), self.isFallen, false, AerialKinematics.MODE_GROUND)
                : self.getEntityData().get(DRACONICIMPULSE_FLIGHT_MODE);

        boolean wingBlast = self.getAnimation() == EntityAmphithere.ANIMATION_WING_BLAST;
        this.draconicimpulse$kinematics.tickClient(
                self, airborne, ridden, self.isOrderedToSit(), false, wingBlast, self.isFlapping(), mode
        );
        LightMounts.applyAgileLandingPhysics(self, self.isGoingUp(), self.isGoingDown(), this.draconicimpulse$kinematics.postLandingTicks());
    }

    @Unique
    private void draconicimpulse$settleOnGround(EntityAmphithere self) {
        boolean wasFlying = self.isFlying();
        if (!((Entity) self).level().isClientSide) {
            self.setOnGround(true);
            this.flightCooldown = Math.max(this.flightCooldown, 240);
        }
        if (wasFlying) {
            self.setFlying(false);
            Vec3 vel = self.getDeltaMovement();
            double settledY = Mth.clamp(vel.y, -0.08D, 0.0D);
            if (vel.y != settledY) {
                self.setDeltaMovement(vel.x, settledY, vel.z);
            }
        }
        self.fallDistance = 0.0F;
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

    @Override public boolean iaf$isFlying() { return ((EntityAmphithere) (Object) this).isFlying(); }
    @Override public void iaf$setFlying(boolean flying) { ((EntityAmphithere) (Object) this).setFlying(flying); }
    @Override public boolean iaf$isGoingUp() { return ((EntityAmphithere) (Object) this).isGoingUp(); }
    @Override public boolean iaf$isGoingDown() { return ((EntityAmphithere) (Object) this).isGoingDown(); }
    @Override public boolean iaf$canMove() { return ((EntityAmphithere) (Object) this).canMove(); }
    @Override public int iaf$getCommand() { return ((EntityAmphithere) (Object) this).getCommand(); }
    @Override public boolean iaf$isFallen() { return ((EntityAmphithere) (Object) this).isFallen; }
    @Override public boolean iaf$hasHomePosition() { return ((EntityAmphithere) (Object) this).hasHomePosition; }
    @Override @Nullable public BlockPos iaf$getHomePos() { return ((EntityAmphithere) (Object) this).homePos; }
    @Override public float iaf$getDiveProgress() { return ((EntityAmphithere) (Object) this).diveProgress; }
    @Override public float iaf$getGroundProgress() { return ((EntityAmphithere) (Object) this).groundProgress; }
    @Override public float iaf$getSitProgress() { return ((EntityAmphithere) (Object) this).sitProgress; }
    @Override public void iaf$flapWings() { ((EntityAmphithere) (Object) this).flapWings(); }
    @Override public boolean iaf$isFlapping() { return ((EntityAmphithere) (Object) this).isFlapping(); }
    @Override public boolean iaf$isWingBlastAnim() { return ((EntityAmphithere) (Object) this).getAnimation() == EntityAmphithere.ANIMATION_WING_BLAST; }
    @Override public boolean iaf$isBiteAnim() {
        EntityAmphithere s = (EntityAmphithere) (Object) this;
        return s.getAnimation() == EntityAmphithere.ANIMATION_BITE || s.getAnimation() == EntityAmphithere.ANIMATION_BITE_RIDER;
    }
    @Override @Nullable public LivingEntity iaf$getUntamedRider() {
        return ((EntityAmphithere) (Object) this).getUntamedRider() instanceof LivingEntity le ? le : null;
    }
}
