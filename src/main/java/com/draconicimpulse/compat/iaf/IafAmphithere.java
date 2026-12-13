package com.draconicimpulse.compat.iaf;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;

public interface IafAmphithere {
    boolean iaf$isFlying();
    void iaf$setFlying(boolean flying);
    boolean iaf$isGoingUp();
    boolean iaf$isGoingDown();
    boolean iaf$canMove();
    int iaf$getCommand();
    boolean iaf$isFallen();
    boolean iaf$hasHomePosition();
    @Nullable
    BlockPos iaf$getHomePos();
    float iaf$getDiveProgress();
    float iaf$getGroundProgress();
    float iaf$getSitProgress();
    void iaf$flapWings();
    boolean iaf$isFlapping();
    boolean iaf$isWingBlastAnim();
    boolean iaf$isBiteAnim();
    @Nullable
    LivingEntity iaf$getUntamedRider();
}
