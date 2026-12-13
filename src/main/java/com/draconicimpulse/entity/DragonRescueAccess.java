package com.draconicimpulse.entity;

import net.minecraft.world.entity.player.Player;

public interface DragonRescueAccess {
    byte RESCUE_MODE_NONE = 0;
    byte RESCUE_MODE_DIVING = 1;
    byte RESCUE_MODE_CAUGHT = 2;

    boolean draconicimpulse$isAerialRescueDiving();

    boolean draconicimpulse$isRescueCatchActive();

    void draconicimpulse$startAerialRescue(Player fallingPlayer);

    void draconicimpulse$cancelAerialRescue();

    void draconicimpulse$applyClientRescueState(byte mode, int rescuedPlayerId, float initialSeatOffsetY);

    float draconicimpulse$getInterpolatedRescueCatchProgress(float partialTicks);

    float draconicimpulse$getInterpolatedRescueFlare(float partialTicks);

    float draconicimpulse$getInterpolatedRescueWindBurst(float partialTicks);

    boolean draconicimpulse$isRescueSeatingActive();

    float draconicimpulse$getInterpolatedRescueSeatOffsetY(float partialTicks);

    float draconicimpulse$getInterpolatedRescueCatchDip(float partialTicks);
}
