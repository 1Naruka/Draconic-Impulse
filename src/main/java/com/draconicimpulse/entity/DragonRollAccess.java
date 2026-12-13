package com.draconicimpulse.entity;

public interface DragonRollAccess {
    boolean draconicimpulse$tryStartBarrelRoll(int direction);

    boolean draconicimpulse$isBarrelRolling();

    float draconicimpulse$getInterpolatedRollAngle(float partialTicks);

    float draconicimpulse$getCameraRollImpact(float partialTicks);
}
