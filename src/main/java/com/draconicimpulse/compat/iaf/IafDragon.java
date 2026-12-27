package com.draconicimpulse.compat.iaf;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

public interface IafDragon {
    DragonKind iaf$getDragonKind();
    boolean iaf$isPiscivore();

    boolean iaf$isFlying();
    void iaf$setFlying(boolean flying);
    boolean iaf$isHovering();
    void iaf$setHovering(boolean hovering);
    boolean iaf$isModelDead();
    boolean iaf$isSkeletal();
    int iaf$getDeathStage();
    boolean iaf$isSleeping();
    void iaf$setInSittingPose(boolean sleeping);
    boolean iaf$isBreathingFire();
    void iaf$setBreathingFire(boolean breathing);
    void iaf$riderShootFire(Entity controller);
    void iaf$stimulateFire(double burnX, double burnY, double burnZ, int syncType);

    boolean iaf$isGoingUp();
    boolean iaf$isGoingDown();
    boolean iaf$isStriking();
    void iaf$strike(boolean strike);
    void iaf$dismount(boolean dismount);

    int iaf$getDragonStage();
    int iaf$getAgeInDays();
    float iaf$getRenderSize();
    Vec3 iaf$getHeadPosition();
    @Nullable Vec3 iaf$getLightningTarget();
    float iaf$getDragonPitch();
    void iaf$setDragonPitch(float pitch);
    float iaf$getPrevDragonPitch();
    int iaf$getCommand();
    void iaf$setCommand(int command);

    float iaf$getFlyProgress();
    void iaf$setFlyProgress(float v);
    float iaf$getHoverProgress();
    void iaf$setHoverProgress(float v);
    float iaf$getSitProgress();
    void iaf$setSitProgress(float v);
    float iaf$getSleepProgress();
    void iaf$setSleepProgress(float v);
    float iaf$getModelDeadProgress();
    float iaf$getFireBreathProgress();
    float iaf$getPrevFireBreathProgress();
    int iaf$getBurnProgress();
    float iaf$getPrevAnimProgress(int index, float fallback);
    void iaf$setPrevAnimProgress(int index, float v);

    int iaf$getFireStopTicks();
    void iaf$setFireStopTicks(int ticks);
    int iaf$getFlyTicks();
    void iaf$setFlyTicks(int ticks);
    int iaf$getHoverTicks();
    void iaf$setHoverTicks(int ticks);
    int iaf$getTicksStill();
    void iaf$setTicksStill(int ticks);
    void iaf$setLookingForRoost(boolean flag);
    boolean iaf$isLookingForRoost();
    boolean iaf$doesWantToLand();
    @Nullable BlockPos iaf$getHomePos();
    void iaf$clearHomePosition();
    void iaf$ensureFlightNavigator();
    @Nullable Vec3 iaf$getFlightTarget();
    void iaf$setFlightTarget(@Nullable Vec3 target);

    boolean iaf$isSkyRoamer();
    boolean iaf$isSkyProvoked();
    void iaf$setSkyRoamer(boolean roamer, boolean provoked);
    void iaf$markSkyProvoked();
    void iaf$forceAirAttackState();

    boolean iaf$isChained();
    boolean iaf$hasActiveAnimation();
    boolean iaf$isMajorBodyAnim();
    int iaf$getRoarDuration();
    boolean iaf$isFirechargeAnim();
    boolean iaf$isShakePreyAnim();
    void iaf$triggerEpicRoar();
    int iaf$getAnimationTick();
}
