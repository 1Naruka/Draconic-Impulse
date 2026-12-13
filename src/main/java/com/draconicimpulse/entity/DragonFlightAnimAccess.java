package com.draconicimpulse.entity;

public interface DragonFlightAnimAccess {
    float draconicimpulse$getInterpolatedHoverFactor(float partialTicks);

    float draconicimpulse$getInterpolatedFlareFactor(float partialTicks);

    float draconicimpulse$getInterpolatedClimbFactor(float partialTicks);

    float draconicimpulse$getInterpolatedLandingFactor(float partialTicks);

    float draconicimpulse$getInterpolatedBreathFactor(float partialTicks);

    float draconicimpulse$getInterpolatedLookYaw(float partialTicks);

    float draconicimpulse$getInterpolatedLookPitch(float partialTicks);

    float draconicimpulse$getInterpolatedNeckTurn(float partialTicks);

    float draconicimpulse$getInterpolatedTailTurn(float partialTicks);

    float draconicimpulse$getInterpolatedTailSegYaw(int segment, float partialTicks);

    float draconicimpulse$getInterpolatedTailSegPitch(int segment, float partialTicks);

    float draconicimpulse$getInterpolatedTailSegRoll(int segment, float partialTicks);

    float draconicimpulse$getInterpolatedWingPhase(float partialTicks);

    float draconicimpulse$getInterpolatedTailWindPhase(float partialTicks);

    float draconicimpulse$getInterpolatedFlapAmplitude(float partialTicks);

    float draconicimpulse$getInterpolatedPitchRate(float partialTicks);

    boolean draconicimpulse$isTouchingDown();

    float draconicimpulse$getInterpolatedTouchdownProgress(float partialTicks);

    float draconicimpulse$getTouchdownStrength();

    float draconicimpulse$getInterpolatedWalkWeight(float partialTicks);

    float draconicimpulse$getInterpolatedWalkPhase(float partialTicks);

    float draconicimpulse$getInterpolatedGroundBodyBlend(float partialTicks);

    float draconicimpulse$getInterpolatedAirBlend(float partialTicks);

    boolean draconicimpulse$isGroundedWithGrace();

    int draconicimpulse$getHeavyLandingSeq();

    float draconicimpulse$getLastHeavyLandingStrength();

    double draconicimpulse$getLastHeavyLandingX();

    double draconicimpulse$getLastHeavyLandingY();

    double draconicimpulse$getLastHeavyLandingZ();

    void draconicimpulse$recordModelHeadOffset(float yawDeg, float pitchDeg, float rollDeg, long gameTime);

    float draconicimpulse$getModelHeadYawDeg();

    float draconicimpulse$getModelHeadPitchDeg();

    float draconicimpulse$getModelHeadRollDeg();

    long draconicimpulse$getModelHeadSampleTime();

    float draconicimpulse$getInterpolatedHeadYawOffset(float partialTicks);

    float draconicimpulse$getInterpolatedHeadPitchOffset(float partialTicks);

    float draconicimpulse$getInterpolatedHeadRollOffset(float partialTicks);
}
