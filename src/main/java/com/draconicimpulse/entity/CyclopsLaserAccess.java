package com.draconicimpulse.entity;

import net.minecraft.world.phys.Vec3;

public interface CyclopsLaserAccess {
    int draconicimpulse$getLaserState();
    float draconicimpulse$getLaserProgress(float partialTick);
    Vec3 draconicimpulse$getLaserEnd(float partialTick);
    void draconicimpulse$setLaserSync(int state, double x, double y, double z);
}
