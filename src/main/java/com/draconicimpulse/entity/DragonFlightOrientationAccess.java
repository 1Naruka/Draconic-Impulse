package com.draconicimpulse.entity;

import org.joml.Quaternionf;

import net.minecraft.world.phys.Vec3;

public interface DragonFlightOrientationAccess {
    boolean draconicimpulse$isFreeFlightOrientationActive();

    float draconicimpulse$getInterpolatedFreeFlightBlend(float partialTick);

    void draconicimpulse$applyMouseTurn(float deltaYawDeg, float deltaPitchDeg);

    void draconicimpulse$getInterpolatedFlightOrientation(float partialTick, Quaternionf out);

    void draconicimpulse$getInterpolatedBodyOrientation(float partialTick, Quaternionf out);

    void draconicimpulse$getRawFlightOrientation(Quaternionf out);

    void draconicimpulse$setSyncedFlightOrientation(Quaternionf orientation);

    Vec3 draconicimpulse$getFlightForward(float partialTick);

    Vec3 draconicimpulse$getFlightUp(float partialTick);

    Vec3 draconicimpulse$getFlightLeft(float partialTick);

    float draconicimpulse$getInversionFactor(float partialTick);

    void draconicimpulse$resetFlightOrientation(float yawDeg, float pitchDeg);
}
