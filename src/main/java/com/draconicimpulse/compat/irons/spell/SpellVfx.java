package com.draconicimpulse.compat.irons.spell;

import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.particle.ModParticles;
import io.redspace.ironsspellbooks.particle.SparkParticleOptions;
import io.redspace.ironsspellbooks.util.ParticleHelper;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class SpellVfx {
    public static final ParticleOptions VIOLET_SPARKS = new SparkParticleOptions(new Vector3f(0.66F, 0.42F, 1.00F));
    public static final ParticleOptions ICE_SPARKS = new SparkParticleOptions(new Vector3f(0.74F, 0.96F, 1.00F));
    public static final ParticleOptions PACKED_ICE_SHARDS = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState());
    public static final ParticleOptions BLUE_ICE_SHARDS = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLUE_ICE.defaultBlockState());

    private SpellVfx() {
    }

    public static void castFlash(ServerLevel level, Vec3 pos, DragonElement element, float scale) {
        double s = 0.28D * Math.max(0.6F, scale);
        switch (element) {
            case FIRE -> {
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.FIRE, pos.x, pos.y, pos.z, 4, s, s, s, 0.06D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.EMBERS, pos.x, pos.y, pos.z, 5, s, s, s, 0.09D);
            }
            case ICE -> {
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.SNOWFLAKE, pos.x, pos.y, pos.z, 5, s, s, s, 0.06D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ICE_SPARKS, pos.x, pos.y, pos.z, 4, s, s, s, 0.09D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ModParticles.DRAGON_ICE_MIST.get(), pos.x, pos.y, pos.z, 2, s * 0.8D, s * 0.8D, s * 0.8D, 0.03D);
            }
            case LIGHTNING -> {
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRICITY, pos.x, pos.y, pos.z, 4, s, s, s, 0.07D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRIC_SPARKS, pos.x, pos.y, pos.z, 5, s, s, s, 0.12D);
            }
        }
    }

    public static void fireTrail(ServerLevel level, Vec3 pos, double spread, int count) {
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.FIRE, pos.x, pos.y, pos.z, count, spread, spread, spread, 0.03D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.EMBERS, pos.x, pos.y, pos.z, Math.max(1, count - 1), spread * 0.8D, spread * 0.8D, spread * 0.8D, 0.05D);
    }

    public static void fireballTrail(ServerLevel level, Vec3 pos, double spread, boolean solar, int age) {
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.FIRE, pos.x, pos.y, pos.z, solar ? 2 : 3, spread, spread, spread, 0.025D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ModParticles.DRAGON_FIRE_SPARK.get(), pos.x, pos.y, pos.z, solar ? 2 : 3, spread * 0.85D, spread * 0.85D, spread * 0.85D, 0.055D);
        if ((age & 1) == 0) {
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ModParticles.DRAGON_FIRE_FLARE.get(), pos.x, pos.y, pos.z, 1, spread * 0.55D, spread * 0.55D, spread * 0.55D, 0.02D);
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.EMBERS, pos.x, pos.y, pos.z, solar ? 2 : 3, spread * 0.9D, spread * 0.9D, spread * 0.9D, 0.04D);
        }
        if (age % 3 == 0) {
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.SMOKE, pos.x, pos.y, pos.z, solar ? 1 : 2, spread * 0.55D, spread * 0.55D, spread * 0.55D, 0.015D);
        }
    }

    public static void flameCycloneTick(ServerLevel level, Vec3 basePos, double radius, double height, int age) {
        int layers = 4;
        double spin = age * 0.48D;
        for (int i = 0; i < layers; i++) {
            double frac = (i + 0.35D) / layers;
            double y = basePos.y + frac * height;
            double ringR = radius * (0.42D + 0.58D * frac);
            for (int arm = 0; arm < 2; arm++) {
                double a = spin + frac * 4.4D + arm * Math.PI;
                double px = basePos.x + Math.cos(a) * ringR;
                double pz = basePos.z + Math.sin(a) * ringR;
                double vx = -Math.sin(a) * 0.14D;
                double vz = Math.cos(a) * 0.14D;
                double vy = 0.16D + 0.08D * frac;
                ParticleOptions p = ((i + arm) & 1) == 0
                        ? ModParticles.DRAGON_FIRE_FLARE.get()
                        : ModParticles.DRAGON_FIRE_SPARK.get();
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, p, px, y, pz, 0, vx, vy, vz, 1.0D);
            }
        }
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.FIRE,
                basePos.x, basePos.y + height * 0.35D, basePos.z, 3, radius * 0.48D, height * 0.28D, radius * 0.48D, 0.04D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.EMBERS,
                basePos.x, basePos.y + height * 0.50D, basePos.z, 4, radius * 0.60D, height * 0.36D, radius * 0.60D, 0.06D);
        if (age % 4 == 0) {
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.SMOKE,
                    basePos.x, basePos.y + height * 0.72D, basePos.z, 2, radius * 0.45D, height * 0.22D, radius * 0.45D, 0.03D);
        }
    }

    public static void emberBrandTick(ServerLevel level, Vec3 center, double radius) {
        int pts = 4;
        double phase = (level.getGameTime() * 0.38D) % Mth.TWO_PI;
        for (int i = 0; i < pts; i++) {
            double a = phase + (Mth.TWO_PI * i) / pts;
            double px = center.x + Math.cos(a) * radius;
            double pz = center.z + Math.sin(a) * radius;
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.EMBERS, px, center.y, pz, 1, 0.06D, 0.14D, 0.06D, 0.02D);
        }
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ModParticles.DRAGON_FIRE_SPARK.get(),
                center.x, center.y + 0.15D, center.z, 2, radius * 0.55D, 0.28D, radius * 0.55D, 0.04D);
    }

    public static void fireImpact(ServerLevel level, Vec3 pos, double radius, float scale, boolean heavy) {
        double s = radius * 0.40D;
        int base = (int) ((heavy ? 18 : 10) + (heavy ? 5 : 3) * scale);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.FLASH, pos.x, pos.y + 0.35D, pos.z, heavy ? 2 : 1, 0.18D, 0.18D, 0.18D, 0.0D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ModParticles.DRAGON_FIRE_FLARE.get(), pos.x, pos.y + 0.35D, pos.z, heavy ? 12 : 6, s * 0.65D, 0.45D, s * 0.65D, heavy ? 0.16D : 0.11D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ModParticles.DRAGON_FIRE_SPARK.get(), pos.x, pos.y + 0.35D, pos.z, heavy ? 16 : 9, s * 0.72D, 0.50D, s * 0.72D, heavy ? 0.24D : 0.17D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.FIRE, pos.x, pos.y + 0.30D, pos.z, base, s, s * 0.55D, s, heavy ? 0.16D : 0.11D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.FIERY_SPARKS, pos.x, pos.y + 0.30D, pos.z, base, s * 0.80D, s * 0.50D, s * 0.80D, heavy ? 0.24D : 0.16D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.EMBERS, pos.x, pos.y + 0.40D, pos.z, base / 2 + 5, s, s * 0.60D, s, 0.14D);
        if (heavy) {
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.EXPLOSION_EMITTER, pos.x, pos.y + 0.50D, pos.z, 2, 0.45D * scale, 0.35D, 0.45D * scale, 0.0D);
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.LAVA, pos.x, pos.y + 0.40D, pos.z, (int) (10 + 4 * scale), s, 0.60D, s, 0.18D);
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.SMOKE, pos.x, pos.y + 0.55D, pos.z, 8, s * 0.75D, 0.45D, s * 0.75D, 0.06D);
        } else {
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.EXPLOSION, pos.x, pos.y + 0.20D, pos.z, 1, 0.25D * scale, 0.20D, 0.25D * scale, 0.0D);
        }
    }

    public static void iceTrail(ServerLevel level, Vec3 pos, double spread, int count) {
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.SNOWFLAKE, pos.x, pos.y, pos.z, count, spread, spread, spread, 0.025D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ICE_SPARKS, pos.x, pos.y, pos.z, Math.max(1, count / 2), spread * 0.65D, spread * 0.65D, spread * 0.65D, 0.04D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ModParticles.DRAGON_ICE_MIST.get(), pos.x, pos.y, pos.z, 1, spread * 0.45D, spread * 0.45D, spread * 0.45D, 0.012D);
    }

    public static void iceImpact(ServerLevel level, Vec3 pos, double radius, float scale, boolean heavy) {
        double s = radius * 0.42D;
        int shards = (int) ((heavy ? 20 : 12) + (heavy ? 6 : 3) * scale);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, PACKED_ICE_SHARDS, pos.x, pos.y + 0.35D, pos.z, shards, s * 0.72D, 0.42D, s * 0.72D, heavy ? 0.28D : 0.20D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, BLUE_ICE_SHARDS, pos.x, pos.y + 0.30D, pos.z, Math.max(5, shards / 2), s * 0.62D, 0.36D, s * 0.62D, heavy ? 0.25D : 0.17D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ICE_SPARKS, pos.x, pos.y + 0.35D, pos.z, heavy ? 14 : 8, s * 0.70D, 0.45D, s * 0.70D, heavy ? 0.22D : 0.15D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.SNOWFLAKE, pos.x, pos.y + 0.35D, pos.z, heavy ? 12 : 6, s * 0.72D, 0.38D, s * 0.72D, heavy ? 0.11D : 0.08D);
        if (heavy) {
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ModParticles.DRAGON_ICE_MIST.get(), pos.x, pos.y + 0.18D, pos.z, (int) (7 + 2 * scale), s * 0.85D, 0.14D, s * 0.85D, 0.07D);
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ICY_FOG, pos.x, pos.y + 0.22D, pos.z, (int) (4 + scale), s * 0.78D, 0.14D, s * 0.78D, 0.04D);
        } else {
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ModParticles.DRAGON_ICE_MIST.get(), pos.x, pos.y + 0.18D, pos.z, 3, s * 0.55D, 0.12D, s * 0.55D, 0.04D);
        }
    }

    public static void avalancheSlabImpact(ServerLevel level, Vec3 pos, double radius, float scale) {
        iceImpact(level, pos, radius, scale, true);
        int ringPts = 8;
        double fogR = radius * 0.76D;
        for (int i = 0; i < ringPts; i++) {
            double a = (Mth.TWO_PI * i) / ringPts + level.random.nextDouble() * 0.25D;
            double ox = Math.cos(a) * fogR;
            double oz = Math.sin(a) * fogR;
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ModParticles.DRAGON_ICE_MIST.get(),
                    pos.x + ox * 0.62D, pos.y + 0.14D, pos.z + oz * 0.62D, 1, 0.26D, 0.06D, 0.26D, 0.08D);
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, (i & 1) == 0 ? PACKED_ICE_SHARDS : BLUE_ICE_SHARDS,
                    pos.x + ox * 0.46D, pos.y + 0.36D, pos.z + oz * 0.46D, 3, 0.20D, 0.24D, 0.20D, 0.28D);
        }
    }

    public static void lightningTrail(ServerLevel level, Vec3 pos, double spread, int count) {
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRICITY, pos.x, pos.y, pos.z, count, spread, spread, spread, 0.06D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRIC_SPARKS, pos.x, pos.y, pos.z, Math.max(1, count - 1), spread * 0.9D, spread * 0.9D, spread * 0.9D, 0.10D);
    }

    public static void lightningImpact(ServerLevel level, Vec3 pos, double radius, float scale, boolean heavy) {
        double s = radius * 0.44D;
        int base = (int) ((heavy ? 18 : 10) + (heavy ? 6 : 3) * scale);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRICITY, pos.x, pos.y + 0.35D, pos.z, base, s, s * 0.55D, s, heavy ? 0.22D : 0.14D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRIC_SPARKS, pos.x, pos.y + 0.35D, pos.z, base, s * 0.9D, s * 0.5D, s * 0.9D, heavy ? 0.26D : 0.18D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, VIOLET_SPARKS, pos.x, pos.y + 0.35D, pos.z, base / 2 + 4, s * 0.85D, s * 0.5D, s * 0.85D, 0.20D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.FLASH, pos.x, pos.y + 0.45D, pos.z, heavy ? 2 : 1, 0.2D, 0.2D, 0.2D, 0.0D);
        if (heavy) {
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.EXPLOSION_EMITTER, pos.x, pos.y + 0.5D, pos.z, 1, 0.35D * scale, 0.35D, 0.35D * scale, 0.0D);
        }
    }

    public static void stormCloud(ServerLevel level, Vec3 pos, double spreadX, double spreadY, boolean dark) {
        ParticleOptions fog = dark ? ParticleHelper.FOG_THUNDER_DARK : ParticleHelper.FOG_THUNDER_LIGHT;
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, fog, pos.x, pos.y, pos.z, dark ? 14 : 10, spreadX, spreadY, spreadX, 0.02D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRIC_SPARKS, pos.x, pos.y - 0.8D, pos.z, 10, spreadX, spreadY * 0.8D, spreadX, 0.12D);
    }
}
