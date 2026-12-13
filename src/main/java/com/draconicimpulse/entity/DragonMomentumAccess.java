package com.draconicimpulse.entity;

public interface DragonMomentumAccess {
    float draconicimpulse$getDiveMomentum();

    float draconicimpulse$getSpeedIntensity();

    float draconicimpulse$getPrevSpeedIntensity();

    float draconicimpulse$getInterpolatedSpeedIntensity(float partialTicks);

    boolean draconicimpulse$isDiving();

    float draconicimpulse$getWingFold();

    float draconicimpulse$getInterpolatedWingFold(float partialTicks);

    float draconicimpulse$getGlideFactor();

    float draconicimpulse$getInterpolatedGlideFactor(float partialTicks);

    boolean draconicimpulse$isAerialSprinting();

    void draconicimpulse$setAerialSprinting(boolean active);

    float draconicimpulse$getBoostFactor();

    float draconicimpulse$getInterpolatedBoostFactor(float partialTicks);

    double draconicimpulse$getRealSpeed();

    double draconicimpulse$getRealHorizSpeed();

    double draconicimpulse$getRealVerticalSpeed();
}
