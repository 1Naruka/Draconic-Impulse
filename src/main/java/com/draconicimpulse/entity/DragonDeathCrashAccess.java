package com.draconicimpulse.entity;

public interface DragonDeathCrashAccess {
    boolean draconicimpulse$isFallingCrash();

    float draconicimpulse$getCrashProgress(float partialTick);

    float draconicimpulse$getCrashPitchDeg(float partialTick);

    float draconicimpulse$getCrashRollDeg(float partialTick);

    void draconicimpulse$applyClientCrashState(boolean falling, double crashStartY, int stage);

    void draconicimpulse$releaseCrashTicket();
}
