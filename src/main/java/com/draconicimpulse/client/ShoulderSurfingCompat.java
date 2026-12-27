package com.draconicimpulse.client;

import com.draconicimpulse.DraconicImpulse;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;

public final class ShoulderSurfingCompat {
    private static final Object INSTANCE;
    private static Method isShoulderSurfing;

    static {
        Object instance = null;
        if (ModList.get().isLoaded("shouldersurfing")) {
            try {
                Class<?> api = Class.forName("com.github.exopandora.shouldersurfing.api.client.ShoulderSurfing");
                Method getter = api.getMethod("getInstance");
                instance = getter.invoke(null);
                isShoulderSurfing = getter.getReturnType().getMethod("isShoulderSurfing");
            } catch (ReflectiveOperationException | LinkageError e) {
                DraconicImpulse.LOGGER.warn("Shoulder Surfing API unavailable", e);
            }
        }
        INSTANCE = instance;
    }

    private ShoulderSurfingCompat() {
    }

    public static boolean isActive() {
        if (isShoulderSurfing == null || Minecraft.getInstance().options.getCameraType() != CameraType.THIRD_PERSON_BACK) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(isShoulderSurfing.invoke(INSTANCE));
        } catch (ReflectiveOperationException e) {
            isShoulderSurfing = null;
            DraconicImpulse.LOGGER.warn("Cannot read Shoulder Surfing perspective", e);
            return false;
        }
    }
}
