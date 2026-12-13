package com.draconicimpulse.compat.iaf;

import com.draconicimpulse.entity.CyclopsGrab;

public interface IafCyclops {
    int ANIM_NONE = 0;
    int ANIM_STOMP = 1;
    int ANIM_EATPLAYER = 2;
    int ANIM_KICK = 3;
    int ANIM_ROAR = 4;
    int ANIM_OTHER = 5;

    boolean iaf$isBlinded();
    int iaf$getAnimationKind();
    int iaf$getAnimationTick();
    void iaf$clearAnimation();
    void iaf$startStompAnimation();
    CyclopsGrab.State di$grabState();
}
