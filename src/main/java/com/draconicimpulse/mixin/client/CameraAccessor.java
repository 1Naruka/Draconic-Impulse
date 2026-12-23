package com.draconicimpulse.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.client.Camera;
import net.minecraft.world.level.BlockGetter;

@Mixin(Camera.class)
public interface CameraAccessor {
    @Accessor("level")
    BlockGetter draconicimpulse$getLevel();

    @Invoker("setPosition")
    void draconicimpulse$setPosition(double x, double y, double z);

    @Invoker("move")
    void draconicimpulse$move(double distanceOffset, double verticalOffset, double horizontalOffset);

    @Invoker("getMaxZoom")
    double draconicimpulse$getMaxZoom(double startingDistance);
}
