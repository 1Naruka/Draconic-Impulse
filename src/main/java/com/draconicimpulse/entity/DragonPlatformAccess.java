package com.draconicimpulse.entity;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public interface DragonPlatformAccess {
    boolean draconicimpulse$isHoverPlatformMode();

    boolean draconicimpulse$isAirborneHovering();

    void draconicimpulse$setHoverPlatformMode(boolean active);

    boolean draconicimpulse$tryActivateHoverPlatformOnDismount(Player dismountingPlayer);

    boolean draconicimpulse$isWhistleRecallActive();

    void draconicimpulse$startWhistleRecall(Player caller);

    void draconicimpulse$cancelWhistleRecall();

    double draconicimpulse$getPlatformStableY();

    boolean draconicimpulse$isOrbitMode();

    int draconicimpulse$getOrbitDirection();

    boolean draconicimpulse$toggleOrbitMode(Player owner);

    void draconicimpulse$cancelOrbitMode();

    void draconicimpulse$applyClientOrbitState(
            boolean active,
            double centerX,
            double centerZ,
            double altitude,
            double radius,
            double angleRad,
            int direction
    );

    void draconicimpulse$syncOrbitStateToPlayer(ServerPlayer player);
}
