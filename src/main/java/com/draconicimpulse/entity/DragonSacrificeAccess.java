package com.draconicimpulse.entity;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;

public interface DragonSacrificeAccess {
    int SACRIFICE_DURATION_TICKS = 600;

    boolean draconicimpulse$isSacrificing();

    int draconicimpulse$getSacrificeTicks();

    float draconicimpulse$getInterpolatedSacrificeProgress(float partialTick);

    void draconicimpulse$beginSacrifice(@Nullable Player owner);

    void draconicimpulse$applyClientSacrificeState(boolean sacrificing, int ticksElapsed);

    void draconicimpulse$syncSacrificeTo(ServerPlayer player);

    static boolean isSacrificing(@Nullable Object entity) {
        return entity instanceof DragonSacrificeAccess sac && sac.draconicimpulse$isSacrificing();
    }
}
