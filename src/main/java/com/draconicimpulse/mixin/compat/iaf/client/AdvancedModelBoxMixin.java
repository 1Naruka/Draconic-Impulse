package com.draconicimpulse.mixin.compat.iaf.client;

import com.draconicimpulse.compat.iaf.ModelBoxAccess;

import com.github.alexthe666.citadel.client.model.AdvancedModelBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AdvancedModelBox.class)
public abstract class AdvancedModelBoxMixin implements ModelBoxAccess {
    @Unique
    private AdvancedModelBox di$self() {
        return (AdvancedModelBox) (Object) this;
    }

    @Override public float di$getRotX() { return di$self().rotateAngleX; }
    @Override public void di$setRotX(float v) { di$self().rotateAngleX = v; }
    @Override public float di$getRotY() { return di$self().rotateAngleY; }
    @Override public void di$setRotY(float v) { di$self().rotateAngleY = v; }
    @Override public float di$getRotZ() { return di$self().rotateAngleZ; }
    @Override public void di$setRotZ(float v) { di$self().rotateAngleZ = v; }

    @Override public float di$getPosX() { return di$self().rotationPointX; }
    @Override public void di$setPosX(float v) { di$self().rotationPointX = v; }
    @Override public float di$getPosY() { return di$self().rotationPointY; }
    @Override public void di$setPosY(float v) { di$self().rotationPointY = v; }
    @Override public float di$getPosZ() { return di$self().rotationPointZ; }
    @Override public void di$setPosZ(float v) { di$self().rotationPointZ = v; }

    @Override public float di$getDefaultRotX() { return di$self().defaultRotationX; }
    @Override public float di$getDefaultRotY() { return di$self().defaultRotationY; }
    @Override public float di$getDefaultRotZ() { return di$self().defaultRotationZ; }
    @Override public float di$getDefaultPosX() { return di$self().defaultPositionX; }
    @Override public float di$getDefaultPosY() { return di$self().defaultPositionY; }
    @Override public float di$getDefaultPosZ() { return di$self().defaultPositionZ; }

    @Override public void di$setOffsetZ(float v) { di$self().offsetZ = v; }
    @Override public void di$setScale(float x, float y, float z) { di$self().setScale(x, y, z); }
    @Override public void di$setShouldScaleChildren(boolean scale) { di$self().setShouldScaleChildren(scale); }
    @Override public void di$setPos(float x, float y, float z) { di$self().setPos(x, y, z); }
}
