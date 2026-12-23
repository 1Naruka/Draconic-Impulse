package com.draconicimpulse.compat.iaf.ce;

import com.iafenvoy.iceandfire.event.ClientEvents;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;

public final class CeDragonCamera {
    private static final VarHandle LEGACY_VIEW;

    static {
        // CE 1.3.3 replaced currentView with continuous zoom.
        VarHandle view;
        try {
            view = MethodHandles.publicLookup().findStaticVarHandle(ClientEvents.class, "currentView", int.class);
        } catch (NoSuchFieldException e) {
            view = null;
        } catch (IllegalAccessException e) {
            throw new ExceptionInInitializerError(e);
        }
        LEGACY_VIEW = view;
    }

    private CeDragonCamera() {
    }

    public static double baseDistance(boolean frontView, float scale) {
        int view = LEGACY_VIEW == null ? 2 : (int) LEGACY_VIEW.get();
        double zoom = LEGACY_VIEW == null ? ClientEvents.dragonCameraDistance(4.0D) - 4.0D : 0.0D;
        return switch (view) {
            case 0 -> frontView ? 4.2D + scale * 1.85D : 3.4D + scale * 0.92D;
            case 1 -> frontView ? 5.0D + scale * 2.15D : 4.2D + scale * 1.18D;
            case 3 -> frontView ? 6.8D + scale * 2.95D : 5.8D + scale * 1.90D;
            default -> (frontView ? 5.8D + scale * 2.50D : 4.8D + scale * 1.48D) + zoom;
        };
    }
}
