package com.draconicimpulse.mixin.compat.iaf;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafCyclops;
import com.draconicimpulse.entity.CyclopsEyeLaser;
import com.draconicimpulse.entity.CyclopsGrab;
import com.draconicimpulse.entity.CyclopsLaserAccess;

import com.github.alexthe666.citadel.animation.Animation;
import com.github.alexthe666.citadel.animation.AnimationHandler;
import com.github.alexthe666.citadel.animation.IAnimatedEntity;
import com.github.alexthe666.iceandfire.entity.EntityCyclops;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

@Mixin(EntityCyclops.class)
public abstract class EntityCyclopsMixin implements CyclopsLaserAccess, IafCyclops {
    @Unique
    private static final EntityDataAccessor<Integer> DRACONIC_LASER_STATE =
            SynchedEntityData.defineId(EntityCyclops.class, EntityDataSerializers.INT);
    @Unique
    private static final EntityDataAccessor<Float> DRACONIC_LASER_X =
            SynchedEntityData.defineId(EntityCyclops.class, EntityDataSerializers.FLOAT);
    @Unique
    private static final EntityDataAccessor<Float> DRACONIC_LASER_Y =
            SynchedEntityData.defineId(EntityCyclops.class, EntityDataSerializers.FLOAT);
    @Unique
    private static final EntityDataAccessor<Float> DRACONIC_LASER_Z =
            SynchedEntityData.defineId(EntityCyclops.class, EntityDataSerializers.FLOAT);

    @Unique private final CyclopsEyeLaser.ServerState draconicimpulse$laserState = new CyclopsEyeLaser.ServerState();
    @Unique private final CyclopsGrab.State draconicimpulse$grabState = new CyclopsGrab.State();
    @Unique private int draconicimpulse$clientPrevState;
    @Unique private int draconicimpulse$clientPhaseTicks;
    @Unique private Vec3 draconicimpulse$clientPrevEnd = Vec3.ZERO;
    @Unique private Vec3 draconicimpulse$clientCurrEnd = Vec3.ZERO;

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void draconicimpulse$defineLaserData(CallbackInfo ci) {
        SynchedEntityData data = ((Entity) (Object) this).getEntityData();
        data.define(DRACONIC_LASER_STATE, CyclopsEyeLaser.STATE_IDLE);
        data.define(DRACONIC_LASER_X, 0.0F);
        data.define(DRACONIC_LASER_Y, 0.0F);
        data.define(DRACONIC_LASER_Z, 0.0F);
    }

    @Inject(method = "setConfigurableAttributes", at = @At("TAIL"), remap = false)
    private void draconicimpulse$applySpeedBoost(CallbackInfo ci) {
        CyclopsEyeLaser.ensureSpeedModifier((EntityCyclops) (Object) this);
    }

    @Inject(method = "aiStep", at = @At("TAIL"))
    private void draconicimpulse$tickCyclopsOverhaul(CallbackInfo ci) {
        EntityCyclops self = (EntityCyclops) (Object) this;
        if (!self.level().isClientSide) {
            CyclopsEyeLaser.ensureSpeedModifier(self);
            this.draconicimpulse$grabState.tick(self, this);
            this.draconicimpulse$laserState.tick(self, this);
            return;
        }

        int state = draconicimpulse$getLaserState();
        SynchedEntityData data = self.getEntityData();
        Vec3 syncedEnd = new Vec3(data.get(DRACONIC_LASER_X), data.get(DRACONIC_LASER_Y), data.get(DRACONIC_LASER_Z));

        if (state != this.draconicimpulse$clientPrevState) {
            this.draconicimpulse$clientPrevState = state;
            this.draconicimpulse$clientPhaseTicks = 0;
            this.draconicimpulse$clientPrevEnd = syncedEnd;
            this.draconicimpulse$clientCurrEnd = syncedEnd;
        } else if (state != CyclopsEyeLaser.STATE_IDLE) {
            this.draconicimpulse$clientPhaseTicks++;
            this.draconicimpulse$clientPrevEnd = this.draconicimpulse$clientCurrEnd;
            this.draconicimpulse$clientCurrEnd = syncedEnd;
        }

        if (state != CyclopsEyeLaser.STATE_IDLE) {
            CyclopsEyeLaser.spawnClientParticles(self, state, syncedEnd);
        }
    }

    @Inject(method = "doHurtTarget", at = @At("HEAD"), cancellable = true)
    private void draconicimpulse$forceStompOnGrabCooldown(Entity target, CallbackInfoReturnable<Boolean> cir) {
        EntityCyclops self = (EntityCyclops) (Object) this;
        if (!self.level().isClientSide && this.draconicimpulse$grabState.isOnCooldown()) {
            if (self.getAnimation() == IAnimatedEntity.NO_ANIMATION) {
                self.setAnimation(EntityCyclops.ANIMATION_STOMP);
                self.setAnimationTick(0);
            }
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "setAnimation", at = @At("HEAD"), cancellable = true, remap = false)
    private void draconicimpulse$blockEatAnimOnCooldown(Animation animation, CallbackInfo ci) {
        EntityCyclops self = (EntityCyclops) (Object) this;
        if (!self.level().isClientSide
                && animation == EntityCyclops.ANIMATION_EATPLAYER
                && this.draconicimpulse$grabState.isOnCooldown()) {
            if (self.getAnimation() == IAnimatedEntity.NO_ANIMATION) {
                self.setAnimation(EntityCyclops.ANIMATION_STOMP);
                self.setAnimationTick(0);
            }
            ci.cancel();
        }
    }

    @Inject(method = "positionRider", at = @At("HEAD"))
    private void draconicimpulse$allowBiteEndRelease(Entity passenger, Entity.MoveFunction callback, CallbackInfo ci) {
        EntityCyclops self = (EntityCyclops) (Object) this;
        if (!self.level().isClientSide
                && self.getAnimation() == EntityCyclops.ANIMATION_EATPLAYER
                && self.getAnimationTick() == 32) {
            this.draconicimpulse$grabState.setAllowingRelease(true);
        }
    }

    @Inject(method = "positionRider", at = @At("RETURN"))
    private void draconicimpulse$resetBiteEndRelease(Entity passenger, Entity.MoveFunction callback, CallbackInfo ci) {
        this.draconicimpulse$grabState.setAllowingRelease(false);
    }

    public boolean canRiderInteract() {
        return true;
    }

    @Inject(method = "positionRider", at = @At("TAIL"))
    private void draconicimpulse$smoothEatGrabPosition(Entity passenger, Entity.MoveFunction callback, CallbackInfo ci) {
        if (!DraconicImpulseConfig.isCyclopsEatGrabSmoothingEnabled()) {
            return;
        }
        EntityCyclops self = (EntityCyclops) (Object) this;
        if (!self.hasPassenger(passenger) || self.getAnimation() != EntityCyclops.ANIMATION_EATPLAYER) {
            return;
        }

        float tick = self.getAnimationTick();
        float liftT = Mth.clamp((tick - 8.5F) / 14.5F, 0.0F, 1.0F);
        float liftSmooth = liftT * liftT * (3.0F - 2.0F * liftT);
        float pullT = Mth.clamp((tick - 12.5F) / 14.0F, 0.0F, 1.0F);
        float pullSmooth = pullT * pullT * (3.0F - 2.0F * pullT);

        double raiseUp = liftSmooth * 5.25D + Mth.sin(liftSmooth * Mth.PI) * 0.22D;
        float radius = -2.75F + pullSmooth * 0.85F;
        float angle = (0.01745329251F * self.yBodyRot) + 3.15F;
        double extraX = radius * Mth.sin((float) (Math.PI + angle));
        double extraZ = radius * Mth.cos(angle);
        passenger.setPos(self.getX() + extraX, self.getY() + raiseUp, self.getZ() + extraZ);
    }

    @Override
    public int draconicimpulse$getLaserState() {
        return ((Entity) (Object) this).getEntityData().get(DRACONIC_LASER_STATE);
    }

    @Override
    public float draconicimpulse$getLaserProgress(float partialTick) {
        int state = draconicimpulse$getLaserState();
        float max = state == CyclopsEyeLaser.STATE_CHARGING ? CyclopsEyeLaser.CHARGE_TICKS : CyclopsEyeLaser.FIRE_TICKS;
        return Mth.clamp((this.draconicimpulse$clientPhaseTicks + partialTick) / max, 0.0F, 1.0F);
    }

    @Override
    public Vec3 draconicimpulse$getLaserEnd(float partialTick) {
        return new Vec3(
                Mth.lerp(partialTick, this.draconicimpulse$clientPrevEnd.x, this.draconicimpulse$clientCurrEnd.x),
                Mth.lerp(partialTick, this.draconicimpulse$clientPrevEnd.y, this.draconicimpulse$clientCurrEnd.y),
                Mth.lerp(partialTick, this.draconicimpulse$clientPrevEnd.z, this.draconicimpulse$clientCurrEnd.z)
        );
    }

    @Override
    public void draconicimpulse$setLaserSync(int state, double x, double y, double z) {
        SynchedEntityData data = ((Entity) (Object) this).getEntityData();
        data.set(DRACONIC_LASER_STATE, state);
        data.set(DRACONIC_LASER_X, (float) x);
        data.set(DRACONIC_LASER_Y, (float) y);
        data.set(DRACONIC_LASER_Z, (float) z);
    }

    @Override
    public boolean iaf$isBlinded() {
        return ((EntityCyclops) (Object) this).isBlinded();
    }

    @Override
    public int iaf$getAnimationKind() {
        Animation anim = ((EntityCyclops) (Object) this).getAnimation();
        if (anim == null || anim == IAnimatedEntity.NO_ANIMATION) return ANIM_NONE;
        if (anim == EntityCyclops.ANIMATION_STOMP) return ANIM_STOMP;
        if (anim == EntityCyclops.ANIMATION_EATPLAYER) return ANIM_EATPLAYER;
        if (anim == EntityCyclops.ANIMATION_KICK) return ANIM_KICK;
        if (anim == EntityCyclops.ANIMATION_ROAR) return ANIM_ROAR;
        return ANIM_OTHER;
    }

    @Override
    public int iaf$getAnimationTick() {
        return ((EntityCyclops) (Object) this).getAnimationTick();
    }

    @Override
    public void iaf$clearAnimation() {
        EntityCyclops self = (EntityCyclops) (Object) this;
        self.setAnimation(IAnimatedEntity.NO_ANIMATION);
        self.setAnimationTick(0);
        if (!self.level().isClientSide) {
            AnimationHandler.INSTANCE.sendAnimationMessage(self, IAnimatedEntity.NO_ANIMATION);
        }
    }

    @Override
    public void iaf$startStompAnimation() {
        EntityCyclops self = (EntityCyclops) (Object) this;
        self.setAnimation(EntityCyclops.ANIMATION_STOMP);
        self.setAnimationTick(0);
    }

    @Override
    public CyclopsGrab.State di$grabState() {
        return this.draconicimpulse$grabState;
    }
}
