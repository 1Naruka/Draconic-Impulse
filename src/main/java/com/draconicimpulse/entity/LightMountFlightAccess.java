package com.draconicimpulse.entity;

public interface LightMountFlightAccess {
    float draconicimpulse$getAirBlend(float partialTick);

    float draconicimpulse$getSitBlend(float partialTick);

    float draconicimpulse$getWingPhase(float partialTick);

    float draconicimpulse$getFlapAmp(float partialTick);

    float draconicimpulse$getGlideFactor(float partialTick);

    float draconicimpulse$getDiveFactor(float partialTick);

    float draconicimpulse$getTakeoffFactor(float partialTick);

    float draconicimpulse$getBankAngle(float partialTick);

    float draconicimpulse$getPitchAngle(float partialTick);

    float draconicimpulse$getTurnLag(int delayTicks, float partialTick);

    float draconicimpulse$getHorizSpeed(float partialTick);

    float draconicimpulse$getVertSpeed(float partialTick);

    float draconicimpulse$getSpeedIntensity(float partialTick);

    float draconicimpulse$getGaitPhase(float partialTick);

    float draconicimpulse$getWalkWeight(float partialTick);

    float draconicimpulse$getBodyWavePhase(float partialTick);

    float draconicimpulse$getLandingFlare(float partialTick);

    float draconicimpulse$getTouchdownSettle(float partialTick);
}
