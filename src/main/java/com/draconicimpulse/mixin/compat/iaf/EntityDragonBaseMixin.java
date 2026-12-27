package com.draconicimpulse.mixin.compat.iaf;

import com.draconicimpulse.compat.iaf.DragonKind;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafDragon;
import com.draconicimpulse.compat.irons.IronsCompat;
import com.draconicimpulse.entity.DragonBankingAccess;
import com.draconicimpulse.entity.DragonBoneDecay;
import com.draconicimpulse.entity.DragonBreathMath;
import com.draconicimpulse.entity.DragonBreathServerHandler;
import com.draconicimpulse.entity.DragonDeathCrashAccess;
import com.draconicimpulse.entity.DragonDeathCrashHandler;
import com.draconicimpulse.entity.DragonFlightAnimAccess;
import com.draconicimpulse.entity.DragonFlightAnimator;
import com.draconicimpulse.entity.DragonFlightOrientationAccess;
import com.draconicimpulse.entity.DragonFlightPhysics;
import com.draconicimpulse.entity.DragonFoliageBreaker;
import com.draconicimpulse.entity.DragonHoverRecallHandler;
import com.draconicimpulse.entity.DragonIntimidation;
import com.draconicimpulse.entity.DragonMath;
import com.draconicimpulse.entity.DragonMomentumAccess;
import com.draconicimpulse.entity.DragonPlatform;
import com.draconicimpulse.entity.DragonPlatformAccess;
import com.draconicimpulse.entity.DragonRemount;
import com.draconicimpulse.entity.DragonRescueAccess;
import com.draconicimpulse.entity.DragonRescueHandler;
import com.draconicimpulse.entity.DragonRollAccess;
import com.draconicimpulse.entity.DragonSacrificeAccess;
import com.draconicimpulse.entity.DragonSacrificeHandler;
import com.draconicimpulse.entity.DragonSeats;
import com.draconicimpulse.entity.DragonWaterPhysics;
import com.draconicimpulse.entity.ElementalFlight;
import com.draconicimpulse.entity.SkyDragonBehavior;

import com.github.alexthe666.citadel.animation.Animation;
import com.github.alexthe666.citadel.animation.IAnimatedEntity;
import com.github.alexthe666.iceandfire.entity.DragonType;
import com.github.alexthe666.iceandfire.entity.EntityDragonBase;
import com.github.alexthe666.iceandfire.entity.EntityIceDragon;
import com.github.alexthe666.iceandfire.entity.EntityLightningDragon;
import com.github.alexthe666.iceandfire.entity.IafDragonAttacks;
import com.github.alexthe666.iceandfire.misc.IafSoundRegistry;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

@Mixin(EntityDragonBase.class)
public abstract class EntityDragonBaseMixin
        implements DragonBankingAccess, DragonMomentumAccess, DragonRollAccess,
        DragonFlightAnimAccess, DragonFlightOrientationAccess, DragonPlatformAccess,
        DragonRescueAccess, DragonSacrificeAccess, DragonDeathCrashAccess, IafDragon {
    @Unique
    private static final EntityDataAccessor<Byte> DRACONICIMPULSE_AIR_STATE =
            SynchedEntityData.defineId(EntityDragonBase.class, EntityDataSerializers.BYTE);
    @Unique
    private static final EntityDataAccessor<Quaternionf> DRACONICIMPULSE_FLIGHT =
            SynchedEntityData.defineId(EntityDragonBase.class, EntityDataSerializers.QUATERNION);

    @Unique
    private static final byte DRACONICIMPULSE_FLAG_AIRBORNE_HOVERING = 1;
    @Unique
    private static final byte DRACONICIMPULSE_FLAG_HOVER_PLATFORM = 2;
    @Unique
    private static final byte DRACONICIMPULSE_FLAG_ORBIT = 4;
    @Unique
    private static final byte DRACONICIMPULSE_FLAG_FALLING_CRASH = 8;

    @Unique
    private final DragonFlightPhysics draconicimpulse$flightPhysics = new DragonFlightPhysics();
    @Unique
    private boolean draconicimpulse$clearingStrike;
    @Unique
    private boolean draconicimpulse$adjustingSound;
    @Unique
    private long draconicimpulse$lastRoarGameTime = -10000L;
    @Unique
    private int draconicimpulse$mouthGrabTicks;

    @Unique
    private final DragonFlightAnimator draconicimpulse$flightAnimator = new DragonFlightAnimator();

    @Unique
    private final DragonHoverRecallHandler draconicimpulse$hoverRecall = new DragonHoverRecallHandler();

    @Unique
    private final DragonRescueHandler draconicimpulse$rescueHandler = new DragonRescueHandler();

    @Unique
    private final DragonWaterPhysics draconicimpulse$waterPhysics = new DragonWaterPhysics();

    @Unique
    private final DragonSacrificeHandler draconicimpulse$sacrificeHandler = new DragonSacrificeHandler();

    @Unique
    private final SkyDragonBehavior draconicimpulse$skyBehavior = new SkyDragonBehavior();

    @Unique
    private final DragonDeathCrashHandler draconicimpulse$deathCrash = new DragonDeathCrashHandler();

    @Unique
    private final DragonBoneDecay draconicimpulse$boneDecay = new DragonBoneDecay();

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void draconicimpulse$defineSyncedAirState(CallbackInfo ci) {
        ((EntityDragonBase) (Object) this).getEntityData().define(DRACONICIMPULSE_AIR_STATE, (byte) 0);
        ((EntityDragonBase) (Object) this).getEntityData().define(DRACONICIMPULSE_FLIGHT, new Quaternionf(0.0F, 0.0F, 0.0F, 0.0F));
    }

    @Inject(method = "canAddPassenger(Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
    private void draconicimpulse$allowThreeRidersWhenOwnerPiloting(Entity passenger, CallbackInfoReturnable<Boolean> cir) {
        if (this.draconicimpulse$sacrificeHandler.isSacrificing()) {
            cir.setReturnValue(false);
            return;
        }
        Boolean allowed = DragonSeats.canAddPassenger((EntityDragonBase) (Object) this, passenger);
        if (allowed != null) {
            cir.setReturnValue(allowed);
        }
    }

    @Inject(method = "getControllingPassenger()Lnet/minecraft/world/entity/LivingEntity;", at = @At("RETURN"), cancellable = true)
    private void draconicimpulse$enforceOwnerOnlyControl(CallbackInfoReturnable<LivingEntity> cir) {
        if (DragonSeats.shouldRejectController((EntityDragonBase) (Object) this, cir.getReturnValue())) {
            cir.setReturnValue(null);
        }
    }

    @Inject(
            method = "mobInteract(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void draconicimpulse$mountExtraPassengerOnInteract(
            Player player,
            InteractionHand hand,
            CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (this.draconicimpulse$sacrificeHandler.isSacrificing()) {
            cir.setReturnValue(InteractionResult.CONSUME);
            return;
        }
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        InteractionResult ownerMount = DragonRemount.tryMountOwnerOnMobInteract(self, player, hand);
        if (ownerMount != null) {
            cir.setReturnValue(ownerMount);
            return;
        }
        InteractionResult result = DragonSeats.tryMountExtraPassengerOnInteract(self, player, hand);
        if (result != null) {
            cir.setReturnValue(result);
        }
    }

    @Inject(
            method = "positionRider(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity$MoveFunction;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void draconicimpulse$positionMultiRiderSeats(
            Entity passenger,
            Entity.MoveFunction moveFunction,
            CallbackInfo ci
    ) {
        if (DragonSeats.positionMultiRiderSeats((EntityDragonBase) (Object) this, passenger, moveFunction)) {
            ci.cancel();
        }
    }

    @Inject(method = "setAnimation(Lcom/github/alexthe666/citadel/animation/Animation;)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void draconicimpulse$blockFirechargeAnimation(Animation animation, CallbackInfo ci) {
        // Blocks charge-shot state machine in shootFireAtMob/shootIceAtMob/riderShootFire/stimulateFire
        if (animation != EntityDragonBase.ANIMATION_FIRECHARGE) {
            return;
        }
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (self.airAttack == IafDragonAttacks.Air.HOVER_BLAST) {
            self.airAttack = IafDragonAttacks.Air.SCORCH_STREAM;
        }
        if (!self.level().isClientSide && !self.isModelDead()) {
            if (!self.isBreathingFire()) {
                self.setBreathingFire(true);
            }
            LivingEntity target = self.getTarget();
            if (self.getControllingPassenger() == null && target != null && target.isAlive() && self.isActuallyBreathingFire()) {
                double maxRange = DragonBreathMath.getBreathRange(self);
                if (self.distanceToSqr(target) <= maxRange * maxRange) {
                    self.stimulateFire(target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(), 1);
                }
            }
        }
        ci.cancel();
    }

    @Inject(method = "isStriking()Z", at = @At("RETURN"), cancellable = true, remap = false)
    private void draconicimpulse$disableVanillaRiderBreathWhenIronsLoaded(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()) {
            return;
        }
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (self.getControllingPassenger() instanceof Player rider
                && IronsCompat.shouldDisableVanillaDragonBreathKey(rider)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "setControlState(B)V", at = @At("TAIL"), remap = false)
    private void draconicimpulse$clearSuppressedStrikeControlState(byte state, CallbackInfo ci) {
        if (this.draconicimpulse$clearingStrike) {
            return;
        }
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (!self.level().isClientSide
                && self.getControllingPassenger() instanceof Player rider
                && IronsCompat.shouldDisableVanillaDragonBreathKey(rider)) {
            this.draconicimpulse$clearingStrike = true;
            try {
                self.strike(false);
            } finally {
                this.draconicimpulse$clearingStrike = false;
            }
        }
    }

    @Inject(method = "setBreathingFire(Z)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void draconicimpulse$blockNativeBreathDuringNonBreathSpell(boolean breathing, CallbackInfo ci) {
        if (!breathing) {
            return;
        }
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (self.getControllingPassenger() instanceof Player rider
                && IronsCompat.shouldBlockNonBreathDragonFire(rider)) {
            ci.cancel();
        }
    }

    @Inject(method = "getHeadPosition", at = @At("HEAD"), cancellable = true, remap = false)
    private void draconicimpulse$alignMountedMouthPosition(CallbackInfoReturnable<Vec3> cir) {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (!self.isModelDead() && self.getControllingPassenger() instanceof Player rider) {
            cir.setReturnValue(DragonMath.computeMountedMouthPosition(self, rider, 1.0F));
        }
    }

    @Inject(
            method = "rayTraceRider(Lnet/minecraft/world/entity/Entity;DF)Lnet/minecraft/world/phys/HitResult;",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void draconicimpulse$alignRiderBreathAim(
            Entity rider,
            double distance,
            float partialTicks,
            CallbackInfoReturnable<HitResult> cir
    ) {
        HitResult hit = this.draconicimpulse$flightPhysics.computeAlignedRiderBreathAim(
                (EntityDragonBase) (Object) this, rider, distance, partialTicks);
        if (hit != null) {
            cir.setReturnValue(hit);
        }
    }

    @Inject(method = "updatePitch(D)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void draconicimpulse$syncDragonPitchInFreeFlight(double yDelta, CallbackInfo ci) {
        if (this.draconicimpulse$flightPhysics.syncDragonPitchInFreeFlight((EntityDragonBase) (Object) this)) {
            ci.cancel();
        }
    }

    @Inject(
            method = "getDismountLocationForPassenger(Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/phys/Vec3;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void draconicimpulse$dismountOntoBackInAir(LivingEntity passenger, CallbackInfoReturnable<Vec3> cir) {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (DragonSeats.isPreyPassenger(self, passenger)) {
            cir.setReturnValue(DragonSeats.computePreyMouthReleasePos(self, passenger));
            return;
        }
        Vec3 pos = this.draconicimpulse$hoverRecall.computeDismountOntoBackInAir(self, passenger);
        if (pos != null) {
            cir.setReturnValue(pos);
        }
    }

    @Inject(method = "canMove()Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void draconicimpulse$blockAiMovementDuringHoverPlatform(CallbackInfoReturnable<Boolean> cir) {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (this.draconicimpulse$sacrificeHandler.isSacrificing()
                || this.draconicimpulse$hoverRecall.isHoverPlatformMode()
                || this.draconicimpulse$hoverRecall.isOrbitMode()
                || DragonSeats.hasUncontrolledPassengers(self)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "setTarget(Lnet/minecraft/world/entity/LivingEntity;)V", at = @At("HEAD"), cancellable = true)
    private void draconicimpulse$preventTargetAcquisitionDuringHoverPlatform(LivingEntity target, CallbackInfo ci) {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if ((this.draconicimpulse$sacrificeHandler.isSacrificing()
                || self.getControllingPassenger() instanceof Player
                || this.draconicimpulse$hoverRecall.isHoverPlatformMode()
                || this.draconicimpulse$hoverRecall.isOrbitMode()
                || this.draconicimpulse$rescueHandler.isAnyRescueActive()
                || DragonSeats.hasUncontrolledPassengers(self)) && target != null) {
            ci.cancel();
            return;
        }
        if (this.draconicimpulse$skyBehavior.shouldBlockTarget(self, target)) {
            ci.cancel();
        }
    }

    @Inject(method = "canAttack(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true)
    private void draconicimpulse$allowAirFightTargets(LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (SkyDragonBehavior.shouldAllowAirFightAttack(self, target)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z", at = @At("RETURN"))
    private void draconicimpulse$provokeSkyRoamerOnDamage(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (cir.getReturnValue() && !self.level().isClientSide && amount > 0.0F) {
            this.draconicimpulse$skyBehavior.onDamaged(self, source);
        }
    }

    @Inject(method = "doesWantToLand()Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void draconicimpulse$preventAutoLandingDuringHoverOrRecall(CallbackInfoReturnable<Boolean> cir) {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (this.draconicimpulse$sacrificeHandler.isSacrificing()
                || self.getControllingPassenger() instanceof Player
                || this.draconicimpulse$hoverRecall.isHoverPlatformMode()
                || this.draconicimpulse$hoverRecall.isOrbitMode()
                || this.draconicimpulse$rescueHandler.isAnyRescueActive()
                || DragonSeats.hasUncontrolledPassengers(self)
                || this.draconicimpulse$hoverRecall.isWhistleCruising()
                || this.draconicimpulse$skyBehavior.shouldPreventLanding(self)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "isBeyondHeight()Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void draconicimpulse$allowHighAltitudeFlight(CallbackInfoReturnable<Boolean> cir) {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (this.draconicimpulse$skyBehavior.shouldIgnoreMaxFlightHeight(self)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "setHovering(Z)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void draconicimpulse$preventWildCruiseHovering(boolean hovering, CallbackInfo ci) {
        if (hovering && !this.draconicimpulse$deathCrash.isFallingCrash()
                && this.draconicimpulse$skyBehavior.shouldBlockHovering((EntityDragonBase) (Object) this)) {
            ci.cancel();
        }
    }

    @Inject(method = "shouldTPtoOwner()Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void draconicimpulse$neverTeleportDuringHoverOrRecall(CallbackInfoReturnable<Boolean> cir) {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (this.draconicimpulse$sacrificeHandler.isSacrificing()
                || self.getControllingPassenger() instanceof Player
                || this.draconicimpulse$hoverRecall.isHoverPlatformMode()
                || this.draconicimpulse$hoverRecall.isOrbitMode()
                || this.draconicimpulse$hoverRecall.isWhistleRecallActive()
                || this.draconicimpulse$rescueHandler.isAnyRescueActive()
                || DragonSeats.hasUncontrolledPassengers(self)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "setCommand(I)V", at = @At("TAIL"), remap = false)
    private void draconicimpulse$onDragonCommandChanged(int command, CallbackInfo ci) {
        if (this.draconicimpulse$sacrificeHandler.isSacrificing()) {
            return;
        }
        if (command == 1) {
            EntityDragonBase self = (EntityDragonBase) (Object) this;
            this.draconicimpulse$hoverRecall.clearHoverPlatformState();
            this.draconicimpulse$hoverRecall.cancelWhistleRecall();
            this.draconicimpulse$hoverRecall.cancelOrbitMode(self);
            this.draconicimpulse$rescueHandler.cancelAerialRescue(self);
        }
    }

    @Inject(method = "setOrderedToSit(Z)V", at = @At("TAIL"))
    private void draconicimpulse$onDragonOrderedToSit(boolean sit, CallbackInfo ci) {
        if (this.draconicimpulse$sacrificeHandler.isSacrificing()) {
            return;
        }
        if (sit) {
            EntityDragonBase self = (EntityDragonBase) (Object) this;
            this.draconicimpulse$hoverRecall.clearHoverPlatformState();
            this.draconicimpulse$hoverRecall.cancelWhistleRecall();
            this.draconicimpulse$hoverRecall.cancelOrbitMode(self);
            this.draconicimpulse$rescueHandler.cancelAerialRescue(self);
        }
    }

    @Inject(method = "onHearFlute(Lnet/minecraft/world/entity/player/Player;)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void draconicimpulse$onDragonHearFlute(Player player, CallbackInfo ci) {
        if (this.draconicimpulse$sacrificeHandler.isSacrificing()) {
            ci.cancel();
            return;
        }
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        this.draconicimpulse$hoverRecall.onDragonHearFlute(self);
        this.draconicimpulse$rescueHandler.cancelAerialRescue(self);
    }

    @Inject(method = "addAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("TAIL"))
    private void draconicimpulse$saveHoverPlatformData(CompoundTag tag, CallbackInfo ci) {
        this.draconicimpulse$hoverRecall.saveHoverPlatformData(tag);
        this.draconicimpulse$sacrificeHandler.saveData(tag);
        this.draconicimpulse$skyBehavior.saveData(tag);
        this.draconicimpulse$deathCrash.saveData(tag);
        this.draconicimpulse$boneDecay.saveData(tag);
    }

    @Inject(method = "readAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("TAIL"))
    private void draconicimpulse$loadHoverPlatformData(CompoundTag tag, CallbackInfo ci) {
        this.draconicimpulse$hoverRecall.loadHoverPlatformData(tag);
        this.draconicimpulse$sacrificeHandler.loadData(tag);
        this.draconicimpulse$skyBehavior.loadData(tag);
        this.draconicimpulse$deathCrash.loadData(tag);
        this.draconicimpulse$boneDecay.loadData(tag);
    }

    @Inject(method = "playSound(Lnet/minecraft/sounds/SoundEvent;FF)V", at = @At("HEAD"), cancellable = true)
    private void draconicimpulse$filterAndClampDragonSounds(SoundEvent sound, float volume, float pitch, CallbackInfo ci) {
        if (this.draconicimpulse$adjustingSound || sound == null) {
            return;
        }
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (sound == IafSoundRegistry.FIREDRAGON_BREATH
                || sound == IafSoundRegistry.ICEDRAGON_BREATH
                || sound == IafSoundRegistry.LIGHTNINGDRAGON_BREATH
                || sound == IafSoundRegistry.LIGHTNINGDRAGON_BREATH_CRACKLE) {
            if (!DragonSeats.isOwnerPiloting(self)) {
                ci.cancel();
            }
            return;
        }
        if (sound == IafSoundRegistry.DRAGON_FLIGHT) {
            if (!this.draconicimpulse$flightAnimator.shouldPlayWingFlapSound(
                    self, this.draconicimpulse$flightPhysics, this.draconicimpulse$hoverRecall,
                    this.draconicimpulse$rescueHandler, this.draconicimpulse$deathCrash)) {
                ci.cancel();
                return;
            }
            float clamped = DragonFlightAnimator.clampWingFlapVolume(self, volume);
            if (!self.isSilent() && !self.level().isClientSide) {
                self.level().playSound(
                        null,
                        self.getX(),
                        DragonFlightAnimator.wingSoundY(self),
                        self.getZ(),
                        sound,
                        self.getSoundSource(),
                        clamped,
                        pitch
                );
            }
            ci.cancel();
            return;
        }
        if (sound == self.getRoarSound()) {
            if (!self.isAlive() || self.isRemoved() || self.isModelDead() || self.isSleeping()) {
                ci.cancel();
                return;
            }
            float clamped = DragonFlightAnimator.clampRoarVolume(self, volume);
            if (clamped < volume - 0.001F) {
                this.draconicimpulse$adjustingSound = true;
                try {
                    self.playSound(sound, clamped, pitch);
                } finally {
                    this.draconicimpulse$adjustingSound = false;
                }
                ci.cancel();
            }
        }
    }

    @Inject(method = "roar()V", at = @At("HEAD"), cancellable = true, remap = false)
    private void draconicimpulse$limitPassiveRoarSpam(CallbackInfo ci) {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (!self.isAlive() || self.isRemoved() || self.isModelDead() || self.isSleeping()) {
            ci.cancel();
            return;
        }
        boolean combatOrHurt = self.hurtTime > 0 || self.getTarget() != null;
        if (self.isOrderedToSit() && !combatOrHurt) {
            ci.cancel();
            return;
        }
        long now = self.level().getGameTime();
        long minCooldown = combatOrHurt ? 120L : 1200L;
        if (now >= this.draconicimpulse$lastRoarGameTime
                && (now - this.draconicimpulse$lastRoarGameTime) < minCooldown) {
            ci.cancel();
            return;
        }
        this.draconicimpulse$lastRoarGameTime = now;
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void draconicimpulse$preTickHoverAndRecallGuard(CallbackInfo ci) {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (self.isModelDead() || this.draconicimpulse$sacrificeHandler.isSacrificing()) {
            return;
        }
        if (self.getDragonStage() <= 4 && self.maxUpStep() < 1.25F) {
            self.setMaxUpStep(1.25F);
        }
        DragonSeats.scrubMountedAiAndStaleInput(self);
        this.draconicimpulse$waterPhysics.preTickGuard(self, this.draconicimpulse$flightPhysics);
        this.draconicimpulse$hoverRecall.preTickGuard(self, this.draconicimpulse$rescueHandler);
        if (!self.level().isClientSide && !this.draconicimpulse$deathCrash.isFallingCrash()) {
            if (self.isOrderedToSit() || self.isSleeping() || self.isPassenger()) {
                if (self.isFlying()) {
                    self.setFlying(false);
                }
                if (self.isHovering()) {
                    self.setHovering(false);
                }
            }
            this.draconicimpulse$skyBehavior.preTickServer(self);
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void draconicimpulse$updateFlightPhysics(CallbackInfo ci) {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (this.draconicimpulse$sacrificeHandler.isSacrificing()) {
            DragonPlatform.untrackDragon(self);
            if (!self.level().isClientSide) {
                this.draconicimpulse$sacrificeHandler.tickServer(self);
            } else {
                this.draconicimpulse$sacrificeHandler.tickClient(self);
            }
            return;
        }
        if (self.getDragonStage() <= 4 && self.maxUpStep() < 1.25F) {
            self.setMaxUpStep(1.25F);
        }
        DragonSeats.stabilizeUncontrolledPassengerState(self, this.draconicimpulse$hoverRecall.isHoverPlatformMode());
        this.draconicimpulse$flightPhysics.updateRealVelocity(self);
        this.draconicimpulse$waterPhysics.postTickGuard(self, this.draconicimpulse$flightPhysics);
        this.draconicimpulse$rescueHandler.updateRescueCatchAnimation(self);
        this.draconicimpulse$flightPhysics.updateFreeFlightOrientation(
                self, this.draconicimpulse$rescueHandler, self.getEntityData().get(DRACONICIMPULSE_FLIGHT));
        this.draconicimpulse$flightPhysics.updateAerialSprint(self);
        this.draconicimpulse$flightPhysics.updateDiveMomentum(self);
        this.draconicimpulse$flightAnimator.updateTouchdownAndGroundWalk(
                self, this.draconicimpulse$flightPhysics, this.draconicimpulse$hoverRecall, this.draconicimpulse$rescueHandler);

        this.draconicimpulse$hoverRecall.updateHoverPlatformMode(self, this.draconicimpulse$rescueHandler);
        this.draconicimpulse$flightPhysics.updateBarrelRoll(self, self.getEntityData().get(DRACONICIMPULSE_AIR_STATE));

        if (!self.level().isClientSide) {
            this.draconicimpulse$rescueHandler.updateAerialRescueDive(self);
            this.draconicimpulse$hoverRecall.updateWhistleRecall(self);
            DragonFoliageBreaker.tickSprintFoliageBreak(self, this.draconicimpulse$flightPhysics);
            DragonIntimidation.tickTamedDragonIntimidation(self);
            this.draconicimpulse$mouthGrabTicks = DragonSeats.tickWildMouthPreyDamage(self, this.draconicimpulse$mouthGrabTicks);
            ElementalFlight.tickServerElementalComfort(self);
            if (self.airAttack == IafDragonAttacks.Air.HOVER_BLAST) {
                self.airAttack = IafDragonAttacks.Air.SCORCH_STREAM;
            }
            if (self.isBreathingFire() && self.burnProgress > 0 && self.burnProgress < 40) {
                self.burnProgress = Math.min(40, self.burnProgress + 1);
            }
            DragonBreathServerHandler.tickDragonBreath(self);
            if (!this.draconicimpulse$deathCrash.isFallingCrash()) {
                this.draconicimpulse$skyBehavior.tickServer(self);
            }
            this.draconicimpulse$deathCrash.tickServer(self);
            this.draconicimpulse$boneDecay.tickServer(self, this.draconicimpulse$deathCrash.isFallingCrash());
            this.draconicimpulse$syncAirborneStateData(self);
        } else {
            this.draconicimpulse$flightPhysics.updateBanking(self, this.draconicimpulse$flightAnimator.getHoverFactor());
            this.draconicimpulse$flightPhysics.updateClientSpeedIntensity(self);
            this.draconicimpulse$flightAnimator.updateFlightAnimationState(
                    self, this.draconicimpulse$flightPhysics, this.draconicimpulse$rescueHandler);
            ElementalFlight.tickClientLightningWingSparks(self);
            boolean syncedCrash = (self.getEntityData().get(DRACONICIMPULSE_AIR_STATE) & DRACONICIMPULSE_FLAG_FALLING_CRASH) != 0;
            this.draconicimpulse$deathCrash.tickClient(self, syncedCrash);
        }

        this.draconicimpulse$hoverRecall.enforceOrbitLookOrientation(self);
        this.draconicimpulse$hoverRecall.updatePlatformCarrier(self);
    }

    @ModifyVariable(method = "travel(Lnet/minecraft/world/phys/Vec3;)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Vec3 draconicimpulse$sanitizeZeroInputMountedTravelVector(Vec3 travelVector) {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        return this.draconicimpulse$flightPhysics.sanitizeMountedTravelVector(
                self, travelVector, this.draconicimpulse$rescueHandler);
    }

    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void draconicimpulse$holdSteadyHoverPlatformTravel(Vec3 travelVector, CallbackInfo ci) {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (self.getDragonStage() <= 4 && self.maxUpStep() < 1.25F) {
            self.setMaxUpStep(1.25F);
        }
        if (this.draconicimpulse$sacrificeHandler.handleTravel(self)
                || this.draconicimpulse$deathCrash.isFallingCrash()
                || this.draconicimpulse$rescueHandler.handleRescueDiveTravel(self)
                || this.draconicimpulse$hoverRecall.handleOrbitFlightTravel(self)
                || this.draconicimpulse$hoverRecall.handleHoverPlatformTravel(self)
                || DragonSeats.handleUncontrolledPassengerTravel(self)
                || this.draconicimpulse$waterPhysics.handleMountedWaterTravel(self, this.draconicimpulse$flightPhysics)) {
            ci.cancel();
            return;
        }
        this.draconicimpulse$flightPhysics.dampMountedGroundDriftBeforeTravel(self, this.draconicimpulse$rescueHandler);
    }

    @ModifyArg(
            method = "travel",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/github/alexthe666/iceandfire/entity/EntityDragonBase;setSpeed(F)V",
                    ordinal = 0
            ),
            index = 0
    )
    private float draconicimpulse$applyFlightMomentumToSetSpeed(float speed) {
        return this.draconicimpulse$flightPhysics.applyFlightMomentumSpeed((EntityDragonBase) (Object) this, speed);
    }

    @ModifyArg(
            method = "travel",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/github/alexthe666/iceandfire/entity/EntityDragonBase;moveRelative(FLnet/minecraft/world/phys/Vec3;)V"
            ),
            index = 0
    )
    private float draconicimpulse$applyFlightMomentumSpeedToMoveRelative(float speed) {
        return this.draconicimpulse$flightPhysics.applyFlightMomentumSpeed((EntityDragonBase) (Object) this, speed);
    }

    @ModifyArg(
            method = "travel",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/github/alexthe666/iceandfire/entity/EntityDragonBase;moveRelative(FLnet/minecraft/world/phys/Vec3;)V"
            ),
            index = 1
    )
    private Vec3 draconicimpulse$applyPitchDiveAndPullUpToMoveRelative(Vec3 movementInput) {
        return this.draconicimpulse$flightPhysics.applyPitchDiveAndPullUpToMoveRelative(
                (EntityDragonBase) (Object) this, movementInput);
    }

    @Inject(
            method = "travel",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/github/alexthe666/iceandfire/entity/EntityDragonBase;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V",
                    ordinal = 0
            )
    )
    private void draconicimpulse$applyDirectThrustAndManeuvers(Vec3 travelVector, CallbackInfo ci) {
        this.draconicimpulse$flightPhysics.applyDirectThrustAndManeuvers(
                (EntityDragonBase) (Object) this, this.draconicimpulse$rescueHandler);
    }

    @Inject(method = "travel", at = @At("TAIL"))
    private void draconicimpulse$stabilizeMountedHoverAfterTravel(Vec3 travelVector, CallbackInfo ci) {
        this.draconicimpulse$flightPhysics.stabilizeMountedHoverAfterTravel(
                (EntityDragonBase) (Object) this, this.draconicimpulse$rescueHandler);
    }

    @Override
    public boolean draconicimpulse$tryStartBarrelRoll(int direction) {
        return this.draconicimpulse$flightPhysics.tryStartBarrelRoll((EntityDragonBase) (Object) this, direction);
    }

    @Override
    public boolean draconicimpulse$isBarrelRolling() {
        return this.draconicimpulse$flightPhysics.isBarrelRolling();
    }

    @Override
    public float draconicimpulse$getInterpolatedRollAngle(float partialTicks) {
        return this.draconicimpulse$flightPhysics.getInterpolatedRollAngle(partialTicks);
    }

    @Override
    public float draconicimpulse$getCameraRollImpact(float partialTicks) {
        return this.draconicimpulse$flightPhysics.getCameraRollImpact(partialTicks);
    }

    @Override
    public boolean draconicimpulse$isFreeFlightOrientationActive() {
        return this.draconicimpulse$flightPhysics.isFreeFlightOrientationActive();
    }

    @Override
    public float draconicimpulse$getInterpolatedFreeFlightBlend(float partialTick) {
        return this.draconicimpulse$flightPhysics.getInterpolatedFreeFlightBlend(partialTick);
    }

    @Override
    public void draconicimpulse$applyMouseTurn(float deltaYawDeg, float deltaPitchDeg) {
        this.draconicimpulse$flightPhysics.applyMouseTurn((EntityDragonBase) (Object) this, deltaYawDeg, deltaPitchDeg);
    }

    @Override
    public void draconicimpulse$getInterpolatedFlightOrientation(float partialTick, Quaternionf out) {
        this.draconicimpulse$flightPhysics.getInterpolatedFlightOrientation(partialTick, out);
    }

    @Override
    public void draconicimpulse$getInterpolatedBodyOrientation(float partialTick, Quaternionf out) {
        this.draconicimpulse$flightPhysics.getInterpolatedBodyOrientation(partialTick, out);
    }

    @Override
    public void draconicimpulse$getRawFlightOrientation(Quaternionf out) {
        this.draconicimpulse$flightPhysics.getRawFlightOrientation(out);
    }

    @Override
    public void draconicimpulse$setSyncedFlightOrientation(Quaternionf orientation) {
        ((EntityDragonBase) (Object) this).getEntityData().set(DRACONICIMPULSE_FLIGHT, orientation);
    }

    @Override
    public Vec3 draconicimpulse$getFlightForward(float partialTick) {
        return this.draconicimpulse$flightPhysics.getFlightForward(partialTick);
    }

    @Override
    public Vec3 draconicimpulse$getFlightUp(float partialTick) {
        return this.draconicimpulse$flightPhysics.getFlightUp(partialTick);
    }

    @Override
    public Vec3 draconicimpulse$getFlightLeft(float partialTick) {
        return this.draconicimpulse$flightPhysics.getFlightLeft(partialTick);
    }

    @Override
    public float draconicimpulse$getInversionFactor(float partialTick) {
        return this.draconicimpulse$flightPhysics.getInversionFactor(partialTick);
    }

    @Override
    public void draconicimpulse$resetFlightOrientation(float yawDeg, float pitchDeg) {
        this.draconicimpulse$flightPhysics.resetFlightOrientation(yawDeg, pitchDeg);
    }

    @Override
    public float draconicimpulse$getBankAngle() {
        return this.draconicimpulse$flightPhysics.getBankAngle();
    }

    @Override
    public float draconicimpulse$getPrevBankAngle() {
        return this.draconicimpulse$flightPhysics.getPrevBankAngle();
    }

    @Override
    public float draconicimpulse$getInterpolatedBankAngle(float partialTicks) {
        return this.draconicimpulse$flightPhysics.getInterpolatedBankAngle(partialTicks);
    }

    @Override
    public float draconicimpulse$getDiveMomentum() {
        return this.draconicimpulse$flightPhysics.getDiveMomentum();
    }

    @Override
    public float draconicimpulse$getSpeedIntensity() {
        return this.draconicimpulse$flightPhysics.getSpeedIntensity();
    }

    @Override
    public float draconicimpulse$getPrevSpeedIntensity() {
        return this.draconicimpulse$flightPhysics.getPrevSpeedIntensity();
    }

    @Override
    public float draconicimpulse$getInterpolatedSpeedIntensity(float partialTicks) {
        return this.draconicimpulse$flightPhysics.getInterpolatedSpeedIntensity(partialTicks);
    }

    @Override
    public boolean draconicimpulse$isDiving() {
        return this.draconicimpulse$flightPhysics.isDiving();
    }

    @Override
    public float draconicimpulse$getWingFold() {
        return this.draconicimpulse$flightAnimator.getWingFold();
    }

    @Override
    public float draconicimpulse$getInterpolatedWingFold(float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedWingFold(partialTicks);
    }

    @Override
    public float draconicimpulse$getGlideFactor() {
        return this.draconicimpulse$flightAnimator.getGlideFactor();
    }

    @Override
    public float draconicimpulse$getInterpolatedGlideFactor(float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedGlideFactor(partialTicks);
    }

    @Override
    public boolean draconicimpulse$isAerialSprinting() {
        return this.draconicimpulse$flightPhysics.isAerialSprinting();
    }

    @Override
    public void draconicimpulse$setAerialSprinting(boolean active) {
        this.draconicimpulse$flightPhysics.setAerialSprinting(active);
    }

    @Override
    public float draconicimpulse$getBoostFactor() {
        return this.draconicimpulse$flightPhysics.getBoostFactor();
    }

    @Override
    public float draconicimpulse$getInterpolatedBoostFactor(float partialTicks) {
        return this.draconicimpulse$flightPhysics.getInterpolatedBoostFactor(partialTicks);
    }

    @Override
    public double draconicimpulse$getRealSpeed() {
        return this.draconicimpulse$flightPhysics.getRealSpeed();
    }

    @Override
    public double draconicimpulse$getRealHorizSpeed() {
        return this.draconicimpulse$flightPhysics.getRealHorizSpeed();
    }

    @Override
    public double draconicimpulse$getRealVerticalSpeed() {
        return this.draconicimpulse$flightPhysics.getRealVerticalSpeed();
    }

    @Override
    public float draconicimpulse$getInterpolatedHoverFactor(float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedHoverFactor(partialTicks);
    }

    @Override
    public float draconicimpulse$getInterpolatedFlareFactor(float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedFlareFactor(partialTicks);
    }

    @Override
    public float draconicimpulse$getInterpolatedClimbFactor(float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedClimbFactor(partialTicks);
    }

    @Override
    public float draconicimpulse$getInterpolatedLandingFactor(float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedLandingFactor(partialTicks);
    }

    @Override
    public float draconicimpulse$getInterpolatedBreathFactor(float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedBreathFactor(partialTicks);
    }

    @Override
    public float draconicimpulse$getInterpolatedLookYaw(float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedLookYaw(partialTicks);
    }

    @Override
    public float draconicimpulse$getInterpolatedLookPitch(float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedLookPitch(partialTicks);
    }

    @Override
    public float draconicimpulse$getInterpolatedNeckTurn(float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedNeckTurn(partialTicks);
    }

    @Override
    public float draconicimpulse$getInterpolatedTailTurn(float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedTailTurn(partialTicks);
    }

    @Override
    public float draconicimpulse$getInterpolatedTailSegYaw(int segment, float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedTailSegYaw(segment, partialTicks);
    }

    @Override
    public float draconicimpulse$getInterpolatedTailSegPitch(int segment, float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedTailSegPitch(segment, partialTicks);
    }

    @Override
    public float draconicimpulse$getInterpolatedTailSegRoll(int segment, float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedTailSegRoll(segment, partialTicks);
    }

    @Override
    public float draconicimpulse$getInterpolatedWingPhase(float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedWingPhase(partialTicks);
    }

    @Override
    public float draconicimpulse$getInterpolatedTailWindPhase(float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedTailWindPhase(partialTicks);
    }

    @Override
    public float draconicimpulse$getInterpolatedFlapAmplitude(float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedFlapAmplitude(partialTicks);
    }

    @Override
    public float draconicimpulse$getInterpolatedPitchRate(float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedPitchRate(partialTicks);
    }

    @Override
    public boolean draconicimpulse$isTouchingDown() {
        return this.draconicimpulse$flightAnimator.isTouchingDown();
    }

    @Override
    public float draconicimpulse$getInterpolatedTouchdownProgress(float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedTouchdownProgress(partialTicks);
    }

    @Override
    public float draconicimpulse$getTouchdownStrength() {
        return this.draconicimpulse$flightAnimator.getTouchdownStrength();
    }

    @Override
    public float draconicimpulse$getInterpolatedWalkWeight(float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedWalkWeight(partialTicks);
    }

    @Override
    public float draconicimpulse$getInterpolatedWalkPhase(float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedWalkPhase(partialTicks);
    }

    @Override
    public float draconicimpulse$getInterpolatedGroundBodyBlend(float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedGroundBodyBlend(partialTicks);
    }

    @Override
    public float draconicimpulse$getInterpolatedAirBlend(float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedAirBlend(partialTicks);
    }

    @Override
    public boolean draconicimpulse$isGroundedWithGrace() {
        return this.draconicimpulse$flightAnimator.isGroundedWithGrace();
    }

    @Override
    public int draconicimpulse$getHeavyLandingSeq() {
        return this.draconicimpulse$flightAnimator.getHeavyLandingSeq();
    }

    @Override
    public float draconicimpulse$getLastHeavyLandingStrength() {
        return this.draconicimpulse$flightAnimator.getLastHeavyLandingStrength();
    }

    @Override
    public double draconicimpulse$getLastHeavyLandingX() {
        return this.draconicimpulse$flightAnimator.getLastHeavyLandingX();
    }

    @Override
    public double draconicimpulse$getLastHeavyLandingY() {
        return this.draconicimpulse$flightAnimator.getLastHeavyLandingY();
    }

    @Override
    public double draconicimpulse$getLastHeavyLandingZ() {
        return this.draconicimpulse$flightAnimator.getLastHeavyLandingZ();
    }

    @Override
    public void draconicimpulse$recordModelHeadOffset(float yawDeg, float pitchDeg, float rollDeg, long gameTime) {
        this.draconicimpulse$flightAnimator.recordModelHeadOffset(yawDeg, pitchDeg, rollDeg, gameTime);
    }

    @Override
    public float draconicimpulse$getModelHeadYawDeg() {
        return this.draconicimpulse$flightAnimator.getModelHeadYawDeg();
    }

    @Override
    public float draconicimpulse$getModelHeadPitchDeg() {
        return this.draconicimpulse$flightAnimator.getModelHeadPitchDeg();
    }

    @Override
    public float draconicimpulse$getModelHeadRollDeg() {
        return this.draconicimpulse$flightAnimator.getModelHeadRollDeg();
    }

    @Override
    public long draconicimpulse$getModelHeadSampleTime() {
        return this.draconicimpulse$flightAnimator.getModelHeadSampleTime();
    }

    @Override
    public float draconicimpulse$getInterpolatedHeadYawOffset(float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedHeadYawOffset(partialTicks);
    }

    @Override
    public float draconicimpulse$getInterpolatedHeadPitchOffset(float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedHeadPitchOffset(partialTicks);
    }

    @Override
    public float draconicimpulse$getInterpolatedHeadRollOffset(float partialTicks) {
        return this.draconicimpulse$flightAnimator.getInterpolatedHeadRollOffset(partialTicks);
    }

    @Override
    public double draconicimpulse$getPlatformStableY() {
        return this.draconicimpulse$hoverRecall.getPlatformStableY((EntityDragonBase) (Object) this);
    }

    @Unique
    private void draconicimpulse$syncAirborneStateData(EntityDragonBase self) {
        boolean groundedOrResting = self.isModelDead()
                || !self.isAlive()
                || self.isInWater()
                || self.isInLava()
                || self.onGround()
                || self.isOrderedToSit()
                || self.isSleeping()
                || self.isPassenger();
        boolean hoverPlatform = !groundedOrResting && this.draconicimpulse$hoverRecall.isHoverPlatformMode();
        boolean orbit = !groundedOrResting && this.draconicimpulse$hoverRecall.isOrbitMode();
        boolean airborneHovering = false;
        if (!groundedOrResting) {
            if (hoverPlatform || orbit || self.isFlying() || self.isHovering()
                    || self.flyProgress > 1.0F || self.hoverProgress > 1.0F) {
                airborneHovering = true;
            } else {
                double groundDist = DragonPlatform.findSolidGroundDistance(self, 2);
                if (groundDist < 0.0D || groundDist > 1.15D) {
                    airborneHovering = true;
                }
            }
        }
        byte mask = this.draconicimpulse$flightPhysics.getRollFlags();
        if ((!airborneHovering || orbit || !(self.getControllingPassenger() instanceof Player))
                && self.getEntityData().get(DRACONICIMPULSE_FLIGHT).lengthSquared() > 0.0F) {
            this.draconicimpulse$setSyncedFlightOrientation(new Quaternionf(0.0F, 0.0F, 0.0F, 0.0F));
        }
        if (airborneHovering) mask |= DRACONICIMPULSE_FLAG_AIRBORNE_HOVERING;
        if (hoverPlatform) mask |= DRACONICIMPULSE_FLAG_HOVER_PLATFORM;
        if (orbit) mask |= DRACONICIMPULSE_FLAG_ORBIT;
        if (this.draconicimpulse$deathCrash.isFallingCrash()) mask |= DRACONICIMPULSE_FLAG_FALLING_CRASH;
        if (self.getEntityData().get(DRACONICIMPULSE_AIR_STATE) != mask) {
            self.getEntityData().set(DRACONICIMPULSE_AIR_STATE, mask);
        }
    }

    @Override
    public boolean draconicimpulse$isHoverPlatformMode() {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (self.level().isClientSide
                && (self.getEntityData().get(DRACONICIMPULSE_AIR_STATE) & DRACONICIMPULSE_FLAG_HOVER_PLATFORM) != 0) {
            return true;
        }
        return this.draconicimpulse$hoverRecall.isHoverPlatformMode();
    }

    @Override
    public boolean draconicimpulse$isAirborneHovering() {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        return (self.getEntityData().get(DRACONICIMPULSE_AIR_STATE) & DRACONICIMPULSE_FLAG_AIRBORNE_HOVERING) != 0;
    }

    @Override
    public void draconicimpulse$setHoverPlatformMode(boolean active) {
        this.draconicimpulse$hoverRecall.setHoverPlatformMode((EntityDragonBase) (Object) this, active);
    }

    @Override
    public boolean draconicimpulse$tryActivateHoverPlatformOnDismount(Player dismountingPlayer) {
        return this.draconicimpulse$hoverRecall.tryActivateHoverPlatformOnDismount(
                (EntityDragonBase) (Object) this, dismountingPlayer);
    }

    @Override
    public boolean draconicimpulse$isWhistleRecallActive() {
        return this.draconicimpulse$hoverRecall.isWhistleRecallActive();
    }

    @Override
    public void draconicimpulse$startWhistleRecall(Player caller) {
        this.draconicimpulse$hoverRecall.startWhistleRecall((EntityDragonBase) (Object) this, caller);
    }

    @Override
    public void draconicimpulse$cancelWhistleRecall() {
        this.draconicimpulse$hoverRecall.cancelWhistleRecall();
    }

    @Override
    public boolean draconicimpulse$isOrbitMode() {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (self.level().isClientSide
                && (self.getEntityData().get(DRACONICIMPULSE_AIR_STATE) & DRACONICIMPULSE_FLAG_ORBIT) != 0) {
            return true;
        }
        return this.draconicimpulse$hoverRecall.isOrbitMode();
    }

    @Override
    public int draconicimpulse$getOrbitDirection() {
        return this.draconicimpulse$hoverRecall.getOrbitDirection();
    }

    @Override
    public boolean draconicimpulse$toggleOrbitMode(Player owner) {
        return this.draconicimpulse$hoverRecall.toggleOrbitMode((EntityDragonBase) (Object) this, owner);
    }

    @Override
    public void draconicimpulse$cancelOrbitMode() {
        this.draconicimpulse$hoverRecall.cancelOrbitMode((EntityDragonBase) (Object) this);
    }

    @Override
    public void draconicimpulse$applyClientOrbitState(
            boolean active,
            double centerX,
            double centerZ,
            double altitude,
            double radius,
            double angleRad,
            int direction
    ) {
        this.draconicimpulse$hoverRecall.applyClientOrbitState(
                (EntityDragonBase) (Object) this,
                active,
                centerX,
                centerZ,
                altitude,
                radius,
                angleRad,
                direction
        );
    }

    @Override
    public void draconicimpulse$syncOrbitStateToPlayer(ServerPlayer player) {
        this.draconicimpulse$hoverRecall.syncOrbitStateToPlayer((EntityDragonBase) (Object) this, player);
    }

    @Override
    public boolean draconicimpulse$isAerialRescueDiving() {
        return this.draconicimpulse$rescueHandler.isAerialRescueDiving();
    }

    @Override
    public boolean draconicimpulse$isRescueCatchActive() {
        return this.draconicimpulse$rescueHandler.isRescueCatchActive();
    }

    @Override
    public void draconicimpulse$startAerialRescue(Player fallingPlayer) {
        this.draconicimpulse$rescueHandler.startAerialRescue(
                (EntityDragonBase) (Object) this, fallingPlayer, this.draconicimpulse$hoverRecall);
    }

    @Override
    public void draconicimpulse$cancelAerialRescue() {
        this.draconicimpulse$rescueHandler.cancelAerialRescue((EntityDragonBase) (Object) this);
    }

    @Override
    public void draconicimpulse$applyClientRescueState(byte mode, int rescuedPlayerId, float initialSeatOffsetY) {
        this.draconicimpulse$rescueHandler.applyClientRescueState(
                (EntityDragonBase) (Object) this,
                mode,
                rescuedPlayerId,
                initialSeatOffsetY,
                this.draconicimpulse$hoverRecall,
                this.draconicimpulse$flightPhysics
        );
    }

    @Override
    public float draconicimpulse$getInterpolatedRescueCatchProgress(float partialTicks) {
        return this.draconicimpulse$rescueHandler.getInterpolatedRescueCatchProgress(partialTicks);
    }

    @Override
    public float draconicimpulse$getInterpolatedRescueFlare(float partialTicks) {
        return this.draconicimpulse$rescueHandler.getInterpolatedRescueFlare(partialTicks);
    }

    @Override
    public float draconicimpulse$getInterpolatedRescueWindBurst(float partialTicks) {
        return this.draconicimpulse$rescueHandler.getInterpolatedRescueWindBurst(partialTicks);
    }

    @Override
    public boolean draconicimpulse$isRescueSeatingActive() {
        return this.draconicimpulse$rescueHandler.isRescueSeatingActive();
    }

    @Override
    public float draconicimpulse$getInterpolatedRescueSeatOffsetY(float partialTicks) {
        return this.draconicimpulse$rescueHandler.getInterpolatedRescueSeatOffsetY(partialTicks);
    }

    @Override
    public float draconicimpulse$getInterpolatedRescueCatchDip(float partialTicks) {
        return this.draconicimpulse$rescueHandler.getInterpolatedRescueCatchDip(partialTicks);
    }

    @Override
    public boolean draconicimpulse$isSacrificing() {
        return this.draconicimpulse$sacrificeHandler.isSacrificing();
    }

    @Override
    public int draconicimpulse$getSacrificeTicks() {
        return this.draconicimpulse$sacrificeHandler.getSacrificeTicks();
    }

    @Override
    public float draconicimpulse$getInterpolatedSacrificeProgress(float partialTick) {
        return this.draconicimpulse$sacrificeHandler.getInterpolatedProgress(partialTick);
    }

    @Override
    public void draconicimpulse$beginSacrifice(Player owner) {
        this.draconicimpulse$sacrificeHandler.beginSacrifice(
                (EntityDragonBase) (Object) this, owner, this.draconicimpulse$hoverRecall, this.draconicimpulse$rescueHandler);
    }

    @Override
    public void draconicimpulse$applyClientSacrificeState(boolean sacrificing, int ticksElapsed) {
        this.draconicimpulse$sacrificeHandler.applyClientState(sacrificing, ticksElapsed);
    }

    @Override
    public void draconicimpulse$syncSacrificeTo(ServerPlayer player) {
        this.draconicimpulse$sacrificeHandler.syncToPlayer((EntityDragonBase) (Object) this, player);
    }

    @Override
    public boolean draconicimpulse$isFallingCrash() {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (self.level().isClientSide
                && (self.getEntityData().get(DRACONICIMPULSE_AIR_STATE) & DRACONICIMPULSE_FLAG_FALLING_CRASH) != 0) {
            return true;
        }
        return this.draconicimpulse$deathCrash.isFallingCrash();
    }

    @Override
    public float draconicimpulse$getCrashProgress(float partialTick) {
        return this.draconicimpulse$deathCrash.getCrashProgress(partialTick);
    }

    @Override
    public float draconicimpulse$getCrashPitchDeg(float partialTick) {
        return this.draconicimpulse$deathCrash.getCrashPitchDeg(partialTick);
    }

    @Override
    public float draconicimpulse$getCrashRollDeg(float partialTick) {
        return this.draconicimpulse$deathCrash.getCrashRollDeg(partialTick);
    }

    @Override
    public void draconicimpulse$applyClientCrashState(boolean falling, double crashStartY, int stage) {
        this.draconicimpulse$deathCrash.applyClientState(falling, crashStartY, stage);
    }

    @Override
    public void draconicimpulse$releaseCrashTicket() {
        this.draconicimpulse$deathCrash.releaseCrashTicket((EntityDragonBase) (Object) this);
    }

    @Override
    public DragonKind iaf$getDragonKind() {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (self.dragonType == DragonType.ICE || self instanceof EntityIceDragon) {
            return DragonKind.ICE;
        }
        if (self.dragonType == DragonType.LIGHTNING || self instanceof EntityLightningDragon) {
            return DragonKind.LIGHTNING;
        }
        return DragonKind.FIRE;
    }

    @Override
    public boolean iaf$isPiscivore() {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        return self.dragonType != null && self.dragonType.isPiscivore();
    }

    @Override public boolean iaf$isFlying() { return ((EntityDragonBase) (Object) this).isFlying(); }
    @Override public void iaf$setFlying(boolean flying) { ((EntityDragonBase) (Object) this).setFlying(flying); }
    @Override public boolean iaf$isHovering() { return ((EntityDragonBase) (Object) this).isHovering(); }
    @Override public void iaf$setHovering(boolean hovering) { ((EntityDragonBase) (Object) this).setHovering(hovering); }
    @Override public boolean iaf$isModelDead() { return ((EntityDragonBase) (Object) this).isModelDead(); }
    @Override public boolean iaf$isSkeletal() { return ((EntityDragonBase) (Object) this).isSkeletal(); }
    @Override public int iaf$getDeathStage() { return ((EntityDragonBase) (Object) this).getDeathStage(); }
    @Override public boolean iaf$isSleeping() { return ((EntityDragonBase) (Object) this).isSleeping(); }
    @Override public void iaf$setInSittingPose(boolean sleeping) { ((EntityDragonBase) (Object) this).setInSittingPose(sleeping); }
    @Override public boolean iaf$isBreathingFire() { return ((EntityDragonBase) (Object) this).isBreathingFire(); }
    @Override public void iaf$setBreathingFire(boolean breathing) { ((EntityDragonBase) (Object) this).setBreathingFire(breathing); }
    @Override public void iaf$riderShootFire(Entity controller) { ((EntityDragonBase) (Object) this).riderShootFire(controller); }
    @Override public void iaf$stimulateFire(double burnX, double burnY, double burnZ, int syncType) { ((EntityDragonBase) (Object) this).stimulateFire(burnX, burnY, burnZ, syncType); }
    @Override public boolean iaf$isGoingUp() { return ((EntityDragonBase) (Object) this).isGoingUp(); }
    @Override public boolean iaf$isGoingDown() { return ((EntityDragonBase) (Object) this).isGoingDown(); }
    @Override public boolean iaf$isStriking() { return ((EntityDragonBase) (Object) this).isStriking(); }
    @Override public void iaf$strike(boolean strike) { ((EntityDragonBase) (Object) this).strike(strike); }
    @Override public void iaf$dismount(boolean dismount) { ((EntityDragonBase) (Object) this).dismount(dismount); }
    @Override public int iaf$getDragonStage() { return ((EntityDragonBase) (Object) this).getDragonStage(); }
    @Override public int iaf$getAgeInDays() { return ((EntityDragonBase) (Object) this).getAgeInDays(); }
    @Override public float iaf$getRenderSize() { return ((EntityDragonBase) (Object) this).getRenderSize(); }
    @Override public Vec3 iaf$getHeadPosition() { return ((EntityDragonBase) (Object) this).getHeadPosition(); }
    @Override public float iaf$getDragonPitch() { return ((EntityDragonBase) (Object) this).getDragonPitch(); }
    @Override public void iaf$setDragonPitch(float pitch) { ((EntityDragonBase) (Object) this).setDragonPitch(pitch); }
    @Override public float iaf$getPrevDragonPitch() { return ((EntityDragonBase) (Object) this).prevDragonPitch; }
    @Override public int iaf$getCommand() { return ((EntityDragonBase) (Object) this).getCommand(); }
    @Override public void iaf$setCommand(int command) { ((EntityDragonBase) (Object) this).setCommand(command); }
    @Override public float iaf$getFlyProgress() { return ((EntityDragonBase) (Object) this).flyProgress; }
    @Override public void iaf$setFlyProgress(float v) { ((EntityDragonBase) (Object) this).flyProgress = v; }
    @Override public float iaf$getHoverProgress() { return ((EntityDragonBase) (Object) this).hoverProgress; }
    @Override public void iaf$setHoverProgress(float v) { ((EntityDragonBase) (Object) this).hoverProgress = v; }
    @Override public float iaf$getSitProgress() { return ((EntityDragonBase) (Object) this).sitProgress; }
    @Override public void iaf$setSitProgress(float v) { ((EntityDragonBase) (Object) this).sitProgress = v; }
    @Override public float iaf$getSleepProgress() { return ((EntityDragonBase) (Object) this).sleepProgress; }
    @Override public void iaf$setSleepProgress(float v) { ((EntityDragonBase) (Object) this).sleepProgress = v; }
    @Override public float iaf$getModelDeadProgress() { return ((EntityDragonBase) (Object) this).modelDeadProgress; }
    @Override public float iaf$getFireBreathProgress() { return ((EntityDragonBase) (Object) this).fireBreathProgress; }
    @Override public float iaf$getPrevFireBreathProgress() { return ((EntityDragonBase) (Object) this).prevFireBreathProgress; }
    @Override public int iaf$getBurnProgress() { return ((EntityDragonBase) (Object) this).burnProgress; }

    @Override
    public float iaf$getPrevAnimProgress(int index, float fallback) {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        return (self.prevAnimationProgresses != null && self.prevAnimationProgresses.length > index)
                ? self.prevAnimationProgresses[index]
                : fallback;
    }

    @Override
    public void iaf$setPrevAnimProgress(int index, float v) {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (self.prevAnimationProgresses != null && self.prevAnimationProgresses.length > index) {
            self.prevAnimationProgresses[index] = v;
        }
    }

    @Override public int iaf$getFireStopTicks() { return ((EntityDragonBase) (Object) this).fireStopTicks; }
    @Override public void iaf$setFireStopTicks(int ticks) { ((EntityDragonBase) (Object) this).fireStopTicks = ticks; }
    @Override public int iaf$getFlyTicks() { return ((EntityDragonBase) (Object) this).flyTicks; }
    @Override public void iaf$setFlyTicks(int ticks) { ((EntityDragonBase) (Object) this).flyTicks = ticks; }
    @Override public int iaf$getHoverTicks() { return ((EntityDragonBase) (Object) this).hoverTicks; }
    @Override public void iaf$setHoverTicks(int ticks) { ((EntityDragonBase) (Object) this).hoverTicks = ticks; }
    @Override public int iaf$getTicksStill() { return ((EntityDragonBase) (Object) this).ticksStill; }
    @Override public void iaf$setTicksStill(int ticks) { ((EntityDragonBase) (Object) this).ticksStill = ticks; }
    @Override public void iaf$setLookingForRoost(boolean flag) { ((EntityDragonBase) (Object) this).lookingForRoostAIFlag = flag; }
    @Override public boolean iaf$isLookingForRoost() { return ((EntityDragonBase) (Object) this).lookingForRoostAIFlag; }
    @Override public boolean iaf$doesWantToLand() { return ((EntityDragonBase) (Object) this).doesWantToLand(); }

    @Override
    @Nullable
    public BlockPos iaf$getHomePos() {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        return (self.hasHomePosition && self.homePos != null) ? self.homePos.getPosition() : null;
    }

    @Override
    public void iaf$clearHomePosition() {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        self.hasHomePosition = false;
        self.homePos = null;
    }

    @Shadow(remap = false)
    protected abstract void switchNavigator(int navigatorType);

    @Override
    public void iaf$ensureFlightNavigator() {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (self.navigatorType != 1) {
            this.switchNavigator(1);
        }
    }

    @Override
    @Nullable
    public Vec3 iaf$getFlightTarget() {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        return self.flightManager != null ? self.flightManager.getFlightTarget() : null;
    }

    @Override
    public void iaf$setFlightTarget(@Nullable Vec3 target) {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (self.flightManager != null) {
            self.flightManager.setFlightTarget(target);
        }
    }

    @Override
    public boolean iaf$isSkyRoamer() {
        return this.draconicimpulse$skyBehavior.isSkyRoamer();
    }

    @Override
    public boolean iaf$isSkyProvoked() {
        return this.draconicimpulse$skyBehavior.isSkyProvoked();
    }

    @Override
    public void iaf$setSkyRoamer(boolean roamer, boolean provoked) {
        this.draconicimpulse$skyBehavior.setSkyRoamer(roamer, provoked, ((EntityDragonBase) (Object) this).getY());
    }

    @Override
    public void iaf$markSkyProvoked() {
        this.draconicimpulse$skyBehavior.markProvoked();
    }

    @Override
    public void iaf$forceAirAttackState() {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        self.usingGroundAttack = false;
        self.setInSittingPose(false);
        self.setHovering(false);
        self.setFlying(true);
    }

    @Override
    public boolean iaf$isChained() {
        return IafCompat.isChainedInEntityData((EntityDragonBase) (Object) this);
    }

    @Override
    public boolean iaf$hasActiveAnimation() {
        Animation anim = ((EntityDragonBase) (Object) this).getAnimation();
        return anim != null && anim != IAnimatedEntity.NO_ANIMATION;
    }

    @Override
    public boolean iaf$isMajorBodyAnim() {
        Animation anim = ((EntityDragonBase) (Object) this).getAnimation();
        return anim == EntityDragonBase.ANIMATION_BITE
                || anim == EntityDragonBase.ANIMATION_SHAKEPREY
                || anim == EntityDragonBase.ANIMATION_WINGBLAST
                || anim == EntityDragonBase.ANIMATION_TAILWHACK
                || anim == EntityDragonBase.ANIMATION_ROAR
                || anim == EntityDragonBase.ANIMATION_EPIC_ROAR;
    }

    @Override
    public int iaf$getRoarDuration() {
        Animation anim = ((EntityDragonBase) (Object) this).getAnimation();
        return anim == EntityDragonBase.ANIMATION_ROAR || anim == EntityDragonBase.ANIMATION_EPIC_ROAR
                ? anim.getDuration() : 0;
    }

    @Override
    public boolean iaf$isFirechargeAnim() {
        return ((EntityDragonBase) (Object) this).getAnimation() == EntityDragonBase.ANIMATION_FIRECHARGE;
    }

    @Override
    public boolean iaf$isShakePreyAnim() {
        return ((EntityDragonBase) (Object) this).getAnimation() == EntityDragonBase.ANIMATION_SHAKEPREY;
    }

    @Override
    public void iaf$triggerEpicRoar() {
        ((EntityDragonBase) (Object) this).setAnimation(EntityDragonBase.ANIMATION_EPIC_ROAR);
    }

    @Override
    public int iaf$getAnimationTick() {
        return ((EntityDragonBase) (Object) this).getAnimationTick();
    }

    @Override
    @Nullable
    public Vec3 iaf$getLightningTarget() {
        if ((Object) this instanceof EntityLightningDragon ld && ld.hasLightningTarget()) {
            return new Vec3(ld.getLightningTargetX(), ld.getLightningTargetY(), ld.getLightningTargetZ());
        }
        return null;
    }
}
