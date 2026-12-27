package com.draconicimpulse.particle;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.iaf.IafCompat;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, DraconicImpulse.MODID);

    public static final RegistryObject<SimpleParticleType> DRAGON_FIRE_SPARK =
            PARTICLES.register("dragon_fire_spark", () -> new SimpleParticleType(true));

    public static final RegistryObject<SimpleParticleType> DRAGON_FIRE_FLARE =
            PARTICLES.register("dragon_fire_flare", () -> new SimpleParticleType(true));

    public static final RegistryObject<SimpleParticleType> DRAGON_ICE_MIST =
            PARTICLES.register("dragon_ice_mist", () -> new SimpleParticleType(true));

    public static final RegistryObject<SimpleParticleType> DRAGON_ICE_SPARK =
            PARTICLES.register("dragon_ice_spark", () -> new SimpleParticleType(true));

    public static final RegistryObject<SimpleParticleType> PIXIE_DUST =
            PARTICLES.register("pixie_dust", () -> new SimpleParticleType(false));

    private static float nextPixieR = 1.0F;
    private static float nextPixieG = 1.0F;
    private static float nextPixieB = 1.0F;

    private ModParticles() {
    }

    public static void register(IEventBus modEventBus) {
        PARTICLES.register(modEventBus);
    }

    public static float pixieR() {
        return nextPixieR;
    }

    public static float pixieG() {
        return nextPixieG;
    }

    public static float pixieB() {
        return nextPixieB;
    }

    public static void spawnPixieDustTrail(
            Level level,
            double xo, double yo, double zo,
            double x, double y, double z,
            int colorIndex,
            RandomSource rng
    ) {
        if (!level.isClientSide) {
            return;
        }
        double dx = x - xo;
        double dy = y - yo;
        double dz = z - zo;
        double distSq = dx * dx + dy * dy + dz * dz;
        if (distSq > 9.0D) {
            xo = x;
            yo = y;
            zo = z;
            dx = 0.0D;
            dy = 0.0D;
            dz = 0.0D;
            distSq = 0.0D;
        }

        double speed = Math.sqrt(distSq);
        boolean hovering = speed < 0.035D;
        int count = hovering
                ? (rng.nextFloat() < 0.65F ? 1 : 2)
                : 2 + (int) Mth.clamp(speed * 13.0D, 0.0D, 4.0D) + (rng.nextFloat() < 0.35F ? 1 : 0);

        float[] rgb = IafCompat.getPixieColorRgb(colorIndex);
        double spread = hovering ? 0.30D : 0.24D;

        try {
            for (int i = 0; i < count; i++) {
                double t = (i + rng.nextDouble()) / count;
                double px = Mth.lerp(t, xo, x) + (rng.nextDouble() - 0.5D) * spread;
                double py = Mth.lerp(t, yo, y) + 0.26D + (rng.nextDouble() - 0.5D) * 0.26D;
                double pz = Mth.lerp(t, zo, z) + (rng.nextDouble() - 0.5D) * spread;

                double drag = 0.14D + rng.nextDouble() * 0.12D;
                double vx = Mth.clamp(-dx * drag, -0.07D, 0.07D) + (rng.nextDouble() - 0.5D) * 0.018D;
                double vy = Mth.clamp(-dy * 0.10D, -0.03D, 0.03D) - 0.006D - rng.nextDouble() * 0.010D;
                double vz = Mth.clamp(-dz * drag, -0.07D, 0.07D) + (rng.nextDouble() - 0.5D) * 0.018D;

                float shade = 0.80F + rng.nextFloat() * 0.32F;
                float lift = rng.nextFloat() < 0.22F ? 0.28F : 0.0F;
                nextPixieR = Mth.clamp(Mth.lerp(lift, rgb[0] * shade, 1.0F), 0.0F, 1.0F);
                nextPixieG = Mth.clamp(Mth.lerp(lift, rgb[1] * shade, 1.0F), 0.0F, 1.0F);
                nextPixieB = Mth.clamp(Mth.lerp(lift, rgb[2] * shade, 1.0F), 0.0F, 1.0F);

                level.addParticle(PIXIE_DUST.get(), px, py, pz, vx, vy, vz);
            }
        } finally {
            nextPixieR = 1.0F;
            nextPixieG = 1.0F;
            nextPixieB = 1.0F;
        }
    }
}
