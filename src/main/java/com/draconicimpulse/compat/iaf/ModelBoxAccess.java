package com.draconicimpulse.compat.iaf;

public interface ModelBoxAccess {
    float di$getRotX();
    void di$setRotX(float v);
    float di$getRotY();
    void di$setRotY(float v);
    float di$getRotZ();
    void di$setRotZ(float v);

    float di$getPosX();
    void di$setPosX(float v);
    float di$getPosY();
    void di$setPosY(float v);
    float di$getPosZ();
    void di$setPosZ(float v);

    float di$getDefaultRotX();
    float di$getDefaultRotY();
    float di$getDefaultRotZ();
    float di$getDefaultPosX();
    float di$getDefaultPosY();
    float di$getDefaultPosZ();

    void di$setOffsetZ(float v);
    void di$setScale(float x, float y, float z);
    void di$setShouldScaleChildren(boolean scale);
    void di$setPos(float x, float y, float z);

    default void di$addRotX(float d) { di$setRotX(di$getRotX() + d); }
    default void di$addRotY(float d) { di$setRotY(di$getRotY() + d); }
    default void di$addRotZ(float d) { di$setRotZ(di$getRotZ() + d); }
    default void di$addPosX(float d) { di$setPosX(di$getPosX() + d); }
    default void di$addPosY(float d) { di$setPosY(di$getPosY() + d); }
    default void di$addPosZ(float d) { di$setPosZ(di$getPosZ() + d); }
}
