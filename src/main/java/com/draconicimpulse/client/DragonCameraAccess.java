package com.draconicimpulse.client;

import org.joml.Quaternionf;

import net.minecraft.world.phys.Vec3;

public interface DragonCameraAccess {
    void draconicimpulse$applyQuaternion(Quaternionf quat);

    boolean draconicimpulse$isUsingQuaternionCamera();

    void draconicimpulse$setUsingQuaternionCamera(boolean active);

    Vec3 draconicimpulse$getExpectedDragonCameraPos();

    void draconicimpulse$setExpectedDragonCameraPos(Vec3 pos);
}
