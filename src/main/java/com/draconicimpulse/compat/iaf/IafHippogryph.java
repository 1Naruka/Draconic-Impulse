package com.draconicimpulse.compat.iaf;

import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

public interface IafHippogryph {
    boolean iaf$isFlying();
    void iaf$setFlying(boolean flying);
    boolean iaf$isHovering();
    void iaf$setHovering(boolean hovering);
    void iaf$clearFlightState();
    boolean iaf$isGoingUp();
    boolean iaf$isGoingDown();
    boolean iaf$canMove();
    int iaf$getCommand();
    boolean iaf$hasHomePosition();
    @Nullable
    BlockPos iaf$getHomePos();
    float iaf$getFlyProgress();
    float iaf$getHoverProgress();
    float iaf$getSitProgress();
    int iaf$getAirBorneCounter();
    boolean iaf$isDodo();
    boolean iaf$isAttackAnim();
    boolean iaf$isIdleForHuntAttack();
    void iaf$triggerHuntAttack(boolean scratch);
}
