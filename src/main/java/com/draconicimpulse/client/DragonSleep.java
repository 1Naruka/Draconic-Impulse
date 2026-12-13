package com.draconicimpulse.client;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.DragonKind;
import net.minecraft.world.entity.TamableAnimal;
import com.draconicimpulse.DraconicImpulseConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;

public final class DragonSleep {
    public static final float BREATH_CYCLE_TICKS = 80.0F;

    public static final float SLEEP_BODY_UPPER_YAW = 0.16F;
    public static final float SLEEP_NECK1_YAW = 0.36F;
    public static final float SLEEP_NECK2_YAW = 0.46F;
    public static final float SLEEP_NECK3_YAW = 0.44F;
    public static final float SLEEP_HEAD_YAW = 0.24F;

    private static final double PARTICLE_MAX_DIST_SQR = 48.0D * 48.0D;

    private DragonSleep() {
    }

    public static final class SleepRhythm {
        public final float chestBreath;
        public final float wingBreathLag;
        public final float breathSym;
        public final float sighJawOpen;
        public final float exhaleFlow;
        public final boolean sighCycle;
        public final float tailDreamTwitch;
        public final float leftWingDreamTwitch;
        public final float rightWingDreamTwitch;
        public final float tailBreathLag;

        SleepRhythm(
                float chestBreath,
                float wingBreathLag,
                float breathSym,
                float sighJawOpen,
                float exhaleFlow,
                boolean sighCycle,
                float tailDreamTwitch,
                float leftWingDreamTwitch,
                float rightWingDreamTwitch,
                float tailBreathLag
        ) {
            this.chestBreath = chestBreath;
            this.wingBreathLag = wingBreathLag;
            this.breathSym = breathSym;
            this.sighJawOpen = sighJawOpen;
            this.exhaleFlow = exhaleFlow;
            this.sighCycle = sighCycle;
            this.tailDreamTwitch = tailDreamTwitch;
            this.leftWingDreamTwitch = leftWingDreamTwitch;
            this.rightWingDreamTwitch = rightWingDreamTwitch;
            this.tailBreathLag = tailBreathLag;
        }
    }

    public static SleepRhythm evaluateRhythm(TamableAnimal dragon, float ageInTicks) {
        float idOffset = (dragon.getId() * 37) % 160;
        float t = ageInTicks + idOffset;

        int cycleIdx = Mth.floor(t / BREATH_CYCLE_TICKS);
        float phase = positiveMod(t, BREATH_CYCLE_TICKS) / BREATH_CYCLE_TICKS;
        boolean sighCycle = (cycleIdx & 1) == 0;

        float chestBreath = evaluateBreathEnvelope(phase) * (sighCycle ? 1.42F : 1.0F);

        float tLag = t - 6.0F;
        int lagIdx = Mth.floor(tLag / BREATH_CYCLE_TICKS);
        float lagPhase = positiveMod(tLag, BREATH_CYCLE_TICKS) / BREATH_CYCLE_TICKS;
        float wingBreathLag = evaluateBreathEnvelope(lagPhase) * ((lagIdx & 1) == 0 ? 1.38F : 1.0F);

        float breathSym = chestBreath - 0.5F;

        float sighJawOpen = 0.0F;
        if (sighCycle && phase > 0.40F && phase < 0.88F) {
            sighJawOpen = Mth.sin(((phase - 0.40F) / 0.48F) * Mth.PI);
        }

        float exhaleFlow = 0.0F;
        if (phase > 0.47F && phase < 0.86F) {
            exhaleFlow = Mth.sin(((phase - 0.47F) / 0.39F) * Mth.PI) * (sighCycle ? 1.35F : 1.0F);
        }

        float tailBreathLag = Mth.sin((t / BREATH_CYCLE_TICKS) * Mth.TWO_PI - 1.25F);

        float tailDreamTwitch = 0.0F;
        float tailWindow = positiveMod(t + 53.0F, 230.0F);
        if (tailWindow < 18.0F) {
            float u = tailWindow / 18.0F;
            tailDreamTwitch = Mth.sin(u * Mth.PI) * Mth.sin(u * Mth.TWO_PI * 1.5F);
        }

        float leftWingDreamTwitch = 0.0F;
        float rightWingDreamTwitch = 0.0F;
        float wingTime = t + 137.0F;
        int wingCycle = Mth.floor(wingTime / 290.0F);
        float wingWindow = positiveMod(wingTime, 290.0F);
        if (wingWindow < 16.0F) {
            float u = wingWindow / 16.0F;
            float twitch = Mth.sin(u * Mth.PI) * Mth.sin(u * Mth.TWO_PI);
            if ((wingCycle & 1) == 0) {
                leftWingDreamTwitch = twitch;
            } else {
                rightWingDreamTwitch = twitch;
            }
        }

        return new SleepRhythm(
                chestBreath,
                wingBreathLag,
                breathSym,
                sighJawOpen,
                exhaleFlow,
                sighCycle,
                tailDreamTwitch,
                leftWingDreamTwitch,
                rightWingDreamTwitch,
                tailBreathLag
        );
    }

    public static void tickSleepingDragonParticles(Minecraft mc) {
        if (!DraconicImpulseConfig.isSleepingParticlesEnabled()) {
            return;
        }
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.isPaused()) {
            return;
        }

        RandomSource rand = level.random;
        for (Entity entity : level.entitiesForRendering()) {
            if (!(IafCompat.asDragonObj(entity) instanceof TamableAnimal dragon)) {
                continue;
            }
            if (!dragon.isAlive() || dragon.isRemoved() || IafCompat.dragon(dragon).iaf$isModelDead()) {
                continue;
            }
            if (IafCompat.dragon(dragon).iaf$getSleepProgress() < 14.0F
                    || IafCompat.dragon(dragon).iaf$isFlying()
                    || IafCompat.dragon(dragon).iaf$isHovering()
                    || IafCompat.dragon(dragon).iaf$getFlyProgress() > 1.0F
                    || IafCompat.dragon(dragon).iaf$getHoverProgress() > 1.0F
                    || dragon.isInWater()
                    || dragon.isInLava()) {
                continue;
            }
            if (dragon.distanceToSqr(mc.player) > PARTICLE_MAX_DIST_SQR) {
                continue;
            }

            SleepRhythm rhythm = evaluateRhythm(dragon, (float) dragon.tickCount);
            if (rhythm.exhaleFlow <= 0.18F) {
                if (IafCompat.dragon(dragon).iaf$getDragonKind() == DragonKind.LIGHTNING && rand.nextInt(48) == 0) {
                    spawnSleepingNostrilParticles(level, dragon, rhythm, rand, true);
                }
                continue;
            }

            spawnSleepingNostrilParticles(level, dragon, rhythm, rand, false);
        }
    }

    private static void spawnSleepingNostrilParticles(
            ClientLevel level,
            TamableAnimal dragon,
            SleepRhythm rhythm,
            RandomSource rand,
            boolean idleLightningCrackle
    ) {
        float scale = Mth.clamp(IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0F, 0.35F, 2.8F);
        float yawRad = dragon.yBodyRot * Mth.DEG_TO_RAD;
        double bodyFwdX = -Mth.sin(yawRad);
        double bodyFwdZ = Mth.cos(yawRad);
        double bodyRightX = -Mth.cos(yawRad);
        double bodyRightZ = -Mth.sin(yawRad);

        // 2D forward kinematics matching the curled sleeping neck/head pose in DragonTabulaModelAnimatorMixin.
        double angle = SLEEP_BODY_UPPER_YAW;
        double localFwd = 0.51D;
        double localRight = 0.0D;

        angle += SLEEP_NECK1_YAW;
        localFwd += 0.294D * Math.cos(angle);
        localRight += 0.294D * Math.sin(angle);

        angle += SLEEP_NECK2_YAW;
        localFwd += 0.275D * Math.cos(angle);
        localRight += 0.275D * Math.sin(angle);

        angle += SLEEP_NECK3_YAW;
        localFwd += 0.344D * Math.cos(angle);
        localRight += 0.344D * Math.sin(angle);

        angle += SLEEP_HEAD_YAW;
        localFwd += 0.500D * Math.cos(angle);
        localRight += 0.500D * Math.sin(angle);

        double snoutUp = (0.24D + 0.035D * rhythm.chestBreath) * scale;
        double snoutX = dragon.getX() + (bodyFwdX * localFwd + bodyRightX * localRight) * scale;
        double snoutY = dragon.getY() + snoutUp;
        double snoutZ = dragon.getZ() + (bodyFwdZ * localFwd + bodyRightZ * localRight) * scale;

        double cosA = Math.cos(angle);
        double sinA = Math.sin(angle);
        double dirX = bodyFwdX * cosA + bodyRightX * sinA;
        double dirZ = bodyFwdZ * cosA + bodyRightZ * sinA;
        double latX = -dirZ;
        double latZ = dirX;

        double nostrilSep = 0.085D * scale;
        double sideSign = rand.nextBoolean() ? 1.0D : -1.0D;
        double nx = snoutX + latX * nostrilSep * sideSign + (rand.nextDouble() - 0.5D) * 0.05D * scale;
        double ny = snoutY + (rand.nextDouble() - 0.5D) * 0.04D * scale;
        double nz = snoutZ + latZ * nostrilSep * sideSign + (rand.nextDouble() - 0.5D) * 0.05D * scale;

        float flow = Mth.clamp(rhythm.exhaleFlow, 0.0F, 1.35F);

        if (IafCompat.dragon(dragon).iaf$getDragonKind() == DragonKind.FIRE) {
            if (rand.nextFloat() < Mth.clamp(0.26F * flow, 0.0F, 0.55F)) {
                double speed = (0.014D + rand.nextDouble() * 0.018D) * (0.75D + 0.35D * flow);
                level.addParticle(
                        ParticleTypes.SMOKE,
                        nx, ny, nz,
                        dirX * speed + (rand.nextDouble() - 0.5D) * 0.008D,
                        0.012D + rand.nextDouble() * 0.014D * flow,
                        dirZ * speed + (rand.nextDouble() - 0.5D) * 0.008D
                );
            }
            float emberChance = rhythm.sighCycle ? (0.14F * flow) : (0.045F * flow);
            if (rand.nextFloat() < emberChance) {
                double speed = (0.018D + rand.nextDouble() * 0.018D) * (0.8D + 0.3D * flow);
                level.addParticle(
                        ParticleTypes.SMALL_FLAME,
                        nx, ny, nz,
                        dirX * speed + (rand.nextDouble() - 0.5D) * 0.008D,
                        0.010D + rand.nextDouble() * 0.012D,
                        dirZ * speed + (rand.nextDouble() - 0.5D) * 0.008D
                );
            }
        } else if (IafCompat.dragon(dragon).iaf$getDragonKind() == DragonKind.ICE) {
            if (rand.nextFloat() < Mth.clamp(0.30F * flow, 0.0F, 0.60F)) {
                double speed = (0.016D + rand.nextDouble() * 0.018D) * (0.75D + 0.35D * flow);
                level.addParticle(
                        ParticleTypes.SNOWFLAKE,
                        nx, ny, nz,
                        dirX * speed + (rand.nextDouble() - 0.5D) * 0.010D,
                        -0.004D + rand.nextDouble() * 0.012D,
                        dirZ * speed + (rand.nextDouble() - 0.5D) * 0.010D
                );
            }
            if (rand.nextFloat() < 0.14F * flow) {
                double speed = 0.012D + rand.nextDouble() * 0.012D;
                level.addParticle(
                        ParticleTypes.WHITE_ASH,
                        nx, ny + 0.02D, nz,
                        dirX * speed,
                        0.004D + rand.nextDouble() * 0.006D,
                        dirZ * speed
                );
            }
        } else if (IafCompat.dragon(dragon).iaf$getDragonKind() == DragonKind.LIGHTNING) {
            float sparkChance = idleLightningCrackle ? 1.0F : Mth.clamp(0.24F * flow, 0.0F, 0.50F);
            if (rand.nextFloat() < sparkChance) {
                double jitter = 0.14D * scale;
                double sx = snoutX + (rand.nextDouble() - 0.5D) * jitter * 2.0D;
                double sy = snoutY + (rand.nextDouble() - 0.35D) * jitter;
                double sz = snoutZ + (rand.nextDouble() - 0.5D) * jitter * 2.0D;
                double speed = 0.018D + rand.nextDouble() * 0.024D;
                level.addParticle(
                        ParticleTypes.ELECTRIC_SPARK,
                        sx, sy, sz,
                        dirX * speed + (rand.nextDouble() - 0.5D) * 0.025D,
                        0.006D + rand.nextDouble() * 0.016D,
                        dirZ * speed + (rand.nextDouble() - 0.5D) * 0.025D
                );
            }
        }
    }

    private static float evaluateBreathEnvelope(float phase) {
        if (phase < 0.38F) {
            return smoothstep(phase / 0.38F);
        }
        if (phase < 0.46F) {
            return 1.0F - 0.04F * ((phase - 0.38F) / 0.08F);
        }
        if (phase < 0.88F) {
            return 0.96F * (1.0F - smoothstep((phase - 0.46F) / 0.42F));
        }
        return 0.0F;
    }

    private static float positiveMod(float value, float modulus) {
        float r = value % modulus;
        return r < 0.0F ? r + modulus : r;
    }

    private static float smoothstep(float x) {
        float c = Mth.clamp(x, 0.0F, 1.0F);
        return c * c * (3.0F - 2.0F * c);
    }
}
