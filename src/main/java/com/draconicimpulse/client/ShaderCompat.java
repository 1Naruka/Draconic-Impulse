package com.draconicimpulse.client;

import java.lang.reflect.Method;

public final class ShaderCompat {
    private static boolean initialized = false;
    private static Object irisApi = null;
    private static Method isShaderPackInUse = null;
    private static Method isRenderingShadowPass = null;

    private ShaderCompat() {
    }

    private static void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        String[] candidates = {
                "net.irisshaders.iris.api.v0.IrisApi",
                "net.coderbot.iris.api.v0.IrisApi"
        };
        for (String name : candidates) {
            try {
                Class<?> apiClass = Class.forName(name);
                Method getInstance = apiClass.getMethod("getInstance");
                Object instance = getInstance.invoke(null);
                if (instance != null) {
                    irisApi = instance;
                    isShaderPackInUse = apiClass.getMethod("isShaderPackInUse");
                    isRenderingShadowPass = apiClass.getMethod("isRenderingShadowPass");
                    return;
                }
            } catch (Throwable ignored) {
            }
        }
    }

    public static boolean isShaderPackActive() {
        init();
        if (irisApi == null || isShaderPackInUse == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(isShaderPackInUse.invoke(irisApi));
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isRenderingShadowPass() {
        init();
        if (irisApi == null || isRenderingShadowPass == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(isRenderingShadowPass.invoke(irisApi));
        } catch (Throwable ignored) {
            return false;
        }
    }
}
