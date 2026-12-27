package com.draconicimpulse.client.particle;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.particle.ModParticles;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DraconicImpulse.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ModParticleProviders {
    private static float nextScale = 1.0F;
    private static float nextAlpha = 1.0F;
    private static boolean nextTriggerFlare = true;
    private static int nextMaxLifetime = 0;
    private static long lastFlareTick = Long.MIN_VALUE;
    private static int flaresThisTick = 0;

    private ModParticleProviders() {
    }

    @SubscribeEvent
    public static void onRegisterParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.DRAGON_FIRE_SPARK.get(), DragonFireSparkParticle.Provider::new);
        event.registerSpriteSet(ModParticles.DRAGON_FIRE_FLARE.get(), DragonFireFlareParticle.Provider::new);
        event.registerSpriteSet(ModParticles.DRAGON_ICE_MIST.get(), DragonIceMistParticle.Provider::new);
        event.registerSpriteSet(ModParticles.DRAGON_ICE_SPARK.get(), DragonIceSparkParticle.Provider::new);
        event.registerSpriteSet(ModParticles.PIXIE_DUST.get(), PixieDustParticle.Provider::new);
    }

    static float consumeScale() {
        float s = nextScale;
        nextScale = 1.0F;
        return s;
    }

    static float consumeAlpha() {
        float a = nextAlpha;
        nextAlpha = 1.0F;
        return a;
    }

    static boolean consumeTriggerFlare() {
        boolean f = nextTriggerFlare;
        nextTriggerFlare = true;
        return f;
    }

    static int consumeMaxLifetime() {
        int m = nextMaxLifetime;
        nextMaxLifetime = 0;
        return m;
    }

    public static void setNextMaxLifetime(int maxTicks) {
        nextMaxLifetime = Math.max(0, maxTicks);
    }

    public static void setNextAlpha(float alphaScale) {
        nextAlpha = Mth.clamp(alphaScale, 0.15F, 1.0F);
    }

    public static void spawnFireSpark(
            ClientLevel level,
            double x, double y, double z,
            double vx, double vy, double vz,
            float scale,
            boolean triggerFlare
    ) {
        nextScale = scale;
        nextTriggerFlare = triggerFlare;
        level.addParticle(ModParticles.DRAGON_FIRE_SPARK.get(), true, x, y, z, vx, vy, vz);
        nextScale = 1.0F;
        nextTriggerFlare = true;
        nextMaxLifetime = 0;
    }

    public static void spawnFireFlare(
            ClientLevel level,
            double x, double y, double z,
            double vx, double vy, double vz,
            float scale
    ) {
        nextScale = scale;
        level.addParticle(ModParticles.DRAGON_FIRE_FLARE.get(), true, x, y, z, vx, vy, vz);
        nextScale = 1.0F;
    }

    public static void spawnIceMist(
            ClientLevel level,
            double x, double y, double z,
            double vx, double vy, double vz,
            float scale
    ) {
        nextScale = scale;
        level.addParticle(ModParticles.DRAGON_ICE_MIST.get(), true, x, y, z, vx, vy, vz);
        nextScale = 1.0F;
        nextAlpha = 1.0F;
        nextMaxLifetime = 0;
    }

    public static void spawnIceSpark(
            ClientLevel level,
            double x, double y, double z,
            double vx, double vy, double vz,
            float scale
    ) {
        nextScale = scale;
        level.addParticle(ModParticles.DRAGON_ICE_SPARK.get(), true, x, y, z, vx, vy, vz);
        nextScale = 1.0F;
        nextAlpha = 1.0F;
        nextMaxLifetime = 0;
    }

    public static void spawnFireFlareBurst(ClientLevel level, double x, double y, double z, float scale) {
        long tick = level.getGameTime();
        if (tick != lastFlareTick) {
            lastFlareTick = tick;
            flaresThisTick = 0;
        }
        if (flaresThisTick >= 10) {
            return;
        }
        flaresThisTick++;

        RandomSource rng = level.random;
        float clamped = Mth.clamp(scale, 0.45F, 2.2F);
        int flames = Mth.clamp((int) (2 + clamped * 2.0F), 2, 6);
        for (int i = 0; i < flames; i++) {
            double spread = 0.25D * clamped;
            double ox = (rng.nextDouble() - 0.5D) * spread;
            double oz = (rng.nextDouble() - 0.5D) * spread;
            double vx = (rng.nextDouble() - 0.5D) * 0.14D * clamped;
            double vy = 0.14D + rng.nextDouble() * 0.18D * clamped;
            double vz = (rng.nextDouble() - 0.5D) * 0.14D * clamped;
            spawnFireFlare(level, x + ox, y + 0.05D, z + oz, vx, vy, vz, clamped * (0.9F + rng.nextFloat() * 0.35F));
        }

        int embers = Mth.clamp((int) (2 + clamped * 1.5F), 2, 5);
        for (int i = 0; i < embers; i++) {
            double vx = (rng.nextDouble() - 0.5D) * 0.22D;
            double vy = 0.18D + rng.nextDouble() * 0.24D;
            double vz = (rng.nextDouble() - 0.5D) * 0.22D;
            spawnFireSpark(level, x, y + 0.1D, z, vx, vy, vz, clamped * 0.85F, false);
        }
    }
}
