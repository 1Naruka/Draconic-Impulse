package com.draconicimpulse.compat.irons.spell;

import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.compat.irons.entity.DragonWaveEntity;
import com.draconicimpulse.entity.DragonMagicBeamEntity;
import com.draconicimpulse.entity.DragonMagicCircleEntity;
import com.draconicimpulse.entity.DragonMath;
import com.draconicimpulse.entity.DragonSpellEntity;
import com.draconicimpulse.network.S2CSpellAreaPacket;
import com.draconicimpulse.network.S2CSpellAreaPacket.Shape;
import com.draconicimpulse.particle.ModParticles;

import io.redspace.ironsspellbooks.util.ParticleHelper;

import java.util.List;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class SpellVfx {
    public static final ParticleOptions PACKED_ICE_SHARDS = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState());
    public static final ParticleOptions BLUE_ICE_SHARDS = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLUE_ICE.defaultBlockState());

    private SpellVfx() {
    }

    public static void tickParticles(DragonSpellEntity entity, boolean moving) {
        int remaining = entity.getDuration() - entity.tickCount;
        boolean burst = remaining == 2;
        if (!burst && (!moving || remaining <= 0)) {
            return;
        }
        Vec3 pos = entity.position();
        Vec3 direction = pos.subtract(entity.xo, entity.yo, entity.zo).normalize();
        if (entity instanceof DragonWaveEntity wave && wave.getStyle() == DragonWaveEntity.STYLE_GUST_ARC) {
            direction = DragonMagicCircleEntity.directionFromYawPitch(wave.getWaveYaw(), wave.getWavePitch());
            pos = pos.add(direction.scale(wave.gustDistance(wave.tickCount)));
        } else if (entity instanceof DragonMagicBeamEntity beam) {
            direction = DragonMagicCircleEntity.directionFromYawPitch(beam.getBeamYaw(), beam.getBeamPitch());
            pos = pos.add(direction.scale(beam.getBeamLength()));
        }
        if (!burst && direction.lengthSqr() < 0.001D) {
            return;
        }
        ParticleOptions particle = switch (entity.getElement()) {
            case DragonSpellEntity.ELEMENT_ICE -> burst ? PACKED_ICE_SHARDS : ModParticles.DRAGON_ICE_SPARK.get();
            case DragonSpellEntity.ELEMENT_LIGHTNING -> ParticleTypes.ELECTRIC_SPARK;
            default -> ModParticles.DRAGON_FIRE_SPARK.get();
        };
        RandomSource random = entity.level().random;
        Vec3 tail = pos.subtract(direction.scale(0.3D));
        for (int i = 0; i < (burst ? 4 : 1); i++) {
            Vec3 velocity = burst ? Vec3.ZERO.offsetRandom(random, 0.45F) : direction.scale(-0.16D);
            entity.level().addParticle(particle, tail.x, tail.y, tail.z, velocity.x, velocity.y, velocity.z);
        }
    }

    public static void castFlash(ServerLevel level, Vec3 pos, DragonElement element, float scale) {
        double s = 0.28D * Math.max(0.6F, scale);
        switch (element) {
            case FIRE -> {
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ModParticles.DRAGON_FIRE_SPARK.get(), pos.x, pos.y, pos.z, 4, s, s, s, 0.09D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.EMBERS, pos.x, pos.y, pos.z, 4, s, s, s, 0.08D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.SMOKE, pos.x, pos.y, pos.z, 3, s * 0.85D, s * 0.85D, s * 0.85D, 0.03D);
            }
            case ICE -> {
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, PACKED_ICE_SHARDS, pos.x, pos.y, pos.z, 5, s * 0.9D, s * 0.9D, s * 0.9D, 0.14D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.SNOWFLAKE, pos.x, pos.y, pos.z, 4, s, s, s, 0.05D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ModParticles.DRAGON_ICE_MIST.get(), pos.x, pos.y, pos.z, 2, s * 0.8D, s * 0.8D, s * 0.8D, 0.03D);
            }
            case LIGHTNING -> lightningImpact(level, pos, s * 3.0D, scale, false);
        }
    }

    public static void fireTrail(ServerLevel level, Vec3 pos, double spread, int count) {
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.FIRE, pos.x, pos.y, pos.z, Math.max(1, count - 1), spread, spread, spread, 0.03D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.EMBERS, pos.x, pos.y, pos.z, Math.max(1, count - 1), spread * 0.8D, spread * 0.8D, spread * 0.8D, 0.05D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.SMOKE, pos.x, pos.y, pos.z, 1, spread * 0.65D, spread * 0.65D, spread * 0.65D, 0.015D);
    }

    public static void fireballTrail(ServerLevel level, Vec3 pos, double spread, boolean solar, int age) {
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ModParticles.DRAGON_FIRE_SPARK.get(), pos.x, pos.y, pos.z, solar ? 2 : 3, spread * 0.85D, spread * 0.85D, spread * 0.85D, 0.055D);
        if ((age & 1) == 0) {
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.FIRE, pos.x, pos.y, pos.z, solar ? 1 : 2, spread, spread, spread, 0.025D);
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.SMOKE, pos.x, pos.y, pos.z, solar ? 1 : 2, spread * 0.60D, spread * 0.60D, spread * 0.60D, 0.02D);
        }
        if (age % 3 == 0) {
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ModParticles.DRAGON_FIRE_FLARE.get(), pos.x, pos.y, pos.z, 1, spread * 0.55D, spread * 0.55D, spread * 0.55D, 0.02D);
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.EMBERS, pos.x, pos.y, pos.z, 2, spread * 0.9D, spread * 0.9D, spread * 0.9D, 0.04D);
        }
    }

    public static void flameCycloneTick(ServerLevel level, Vec3 basePos, double radius, double height, int age) {
        RandomSource rand = level.random;
        if ((age & 1) == 0) {
            int layers = 3;
            double spin = age * 0.44D;
            for (int i = 0; i < layers; i++) {
                double frac = (i + 0.25D + rand.nextDouble() * 0.45D) / layers;
                double y = basePos.y + frac * height;
                double ringR = radius * (0.35D + 0.65D * frac) * (0.82D + rand.nextDouble() * 0.36D);
                double a = spin + frac * 4.1D + (rand.nextDouble() - 0.5D) * 0.85D + ((age >> 1) + i) * 2.1D;
                double px = basePos.x + Math.cos(a) * ringR;
                double pz = basePos.z + Math.sin(a) * ringR;
                double tang = 0.11D + rand.nextDouble() * 0.08D;
                double vx = -Math.sin(a) * tang;
                double vz = Math.cos(a) * tang;
                double vy = 0.13D + 0.09D * frac + rand.nextDouble() * 0.05D;
                ParticleOptions p = (i & 1) == 0
                        ? ModParticles.DRAGON_FIRE_SPARK.get()
                        : ModParticles.DRAGON_FIRE_FLARE.get();
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, p, px, y, pz, 0, vx, vy, vz, 1.0D);
            }
        }
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.EMBERS,
                basePos.x, basePos.y + height * 0.45D, basePos.z, 3, radius * 0.58D, height * 0.34D, radius * 0.58D, 0.06D);
        if (age % 3 == 0) {
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.LARGE_SMOKE,
                    basePos.x, basePos.y + height * 0.65D, basePos.z, 2, radius * 0.48D, height * 0.25D, radius * 0.48D, 0.03D);
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.FLAME,
                    basePos.x, basePos.y + height * 0.30D, basePos.z, 2, radius * 0.42D, height * 0.22D, radius * 0.42D, 0.04D);
        }
    }

    public static void emberBrandTick(ServerLevel level, Vec3 center, double radius) {
        RandomSource rand = level.random;
        double a = rand.nextDouble() * Mth.TWO_PI;
        double r = radius * (0.45D + rand.nextDouble() * 0.55D);
        double px = center.x + Math.cos(a) * r;
        double pz = center.z + Math.sin(a) * r;
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.EMBERS,
                px, center.y + rand.nextDouble() * 0.35D, pz, 2, 0.16D, 0.18D, 0.16D, 0.03D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ModParticles.DRAGON_FIRE_SPARK.get(),
                center.x, center.y + 0.18D, center.z, 2, radius * 0.52D, 0.26D, radius * 0.52D, 0.04D);
        if ((level.getGameTime() & 3L) == 0L) {
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.SMOKE,
                    center.x, center.y + 0.25D, center.z, 1, radius * 0.45D, 0.20D, radius * 0.45D, 0.02D);
        }
    }

    public static void impact(ServerLevel level, DragonElement element, Vec3 center, double radius) {
        area(level, element, Shape.IMPACT, center, center, radius, 0.0D, List.of());
    }

    public static void area(ServerLevel level, DragonElement element, Shape shape, Vec3 start, Vec3 end,
                            double radius, double innerRadius, List<Vec3> targets) {
        S2CSpellAreaPacket.send(level, element.ordinal(), shape, start, end, radius, innerRadius, targets);
    }

    public static void iceTrail(ServerLevel level, Vec3 pos, double spread, int count) {
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.SNOWFLAKE, pos.x, pos.y, pos.z, count, spread, spread, spread, 0.025D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, PACKED_ICE_SHARDS, pos.x, pos.y, pos.z, Math.max(1, count / 2), spread * 0.65D, spread * 0.65D, spread * 0.65D, 0.06D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ModParticles.DRAGON_ICE_MIST.get(), pos.x, pos.y, pos.z, 1, spread * 0.45D, spread * 0.45D, spread * 0.45D, 0.012D);
    }

    public static void iceImpact(ServerLevel level, Vec3 pos, double radius, float scale, boolean heavy) {
        double spread = radius * 0.26D;
        int shards = (heavy ? 14 : 6) + Math.round(DragonMath.smoothstep(0.5F, 3.0F, scale) * (heavy ? 8.0F : 4.0F));
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, PACKED_ICE_SHARDS, pos.x, pos.y + 0.28D, pos.z,
                shards, spread, 0.22D, spread, heavy ? 0.28D : 0.18D);
        if (heavy) {
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, BLUE_ICE_SHARDS, pos.x, pos.y + 0.38D, pos.z,
                    shards / 2, spread * 0.55D, 0.28D, spread * 0.55D, 0.32D);
        }
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.ITEM_SNOWBALL, pos.x, pos.y + 0.18D, pos.z,
                shards / 2, spread, 0.12D, spread, heavy ? 0.14D : 0.09D);
    }

    public static void lightningTrail(ServerLevel level, Vec3 pos, double spread, int count) {
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y, pos.z, count, spread, spread, spread, 0.10D);
    }

    public static void lightningImpact(ServerLevel level, Vec3 pos, double radius, float scale, boolean heavy) {
        double spread = radius * 0.25D;
        int sparks = (heavy ? 10 : 4) + Math.round(DragonMath.smoothstep(0.5F, 3.0F, scale) * (heavy ? 6.0F : 3.0F));
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y + 0.24D, pos.z,
                sparks, spread, 0.22D, spread, heavy ? 0.18D : 0.12D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.SMOKE, pos.x, pos.y + 0.16D, pos.z,
                sparks / 2, spread * 0.65D, 0.10D, spread * 0.65D, heavy ? 0.045D : 0.025D);
    }

    public static void stormCloud(ServerLevel level, Vec3 pos, double spreadX, double spreadY, boolean dark) {
        ParticleOptions fog = dark ? ParticleHelper.FOG_THUNDER_DARK : ParticleHelper.FOG_THUNDER_LIGHT;
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, fog, pos.x, pos.y, pos.z, dark ? 10 : 7, spreadX, spreadY, spreadX, 0.02D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.LARGE_SMOKE, pos.x, pos.y, pos.z, dark ? 6 : 4, spreadX * 0.90D, spreadY * 0.85D, spreadX * 0.90D, 0.02D);
        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y - 0.8D, pos.z, 7, spreadX, spreadY * 0.8D, spreadX, 0.12D);
    }
}
