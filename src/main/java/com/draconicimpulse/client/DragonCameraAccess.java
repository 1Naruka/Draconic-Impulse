package com.draconicimpulse.client;

import org.joml.Quaternionf;

public interface DragonCameraAccess {
    void draconicimpulse$applyQuaternion(Quaternionf quat);

    boolean draconicimpulse$isUsingQuaternionCamera();

    void draconicimpulse$setUsingQuaternionCamera(boolean active);
}
