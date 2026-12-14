package com.draconicimpulse.client;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.DragonKind;
import net.minecraft.world.entity.TamableAnimal;
import com.draconicimpulse.entity.DragonMath;
import com.draconicimpulse.entity.DragonSacrificeAccess;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class DragonSacrificeClientHandler {
    private static final double PARTICLE_MAX_DIST_SQR = 224.0D * 224.0D;

    private static final DustParticleOptions FIRE_GOLD = new DustParticleOptions(new Vector3f(1.00F, 0.80F, 0.28F), 1.65F);
    private static final DustParticleOptions FIRE_EMBER = new DustParticleOptions(new Vector3f(1.00F, 0.42F, 0.08F), 1.90F);
    private static final DustParticleOptions FIRE_ASH = new DustParticleOptions(new Vector3f(0.32F, 0.22F, 0.18F), 1.55F);

    private static final DustParticleOptions ICE_CRYSTAL = new DustParticleOptions(new Vector3f(0.86F, 0.98F, 1.00F), 1.65F);
    private static final DustParticleOptions ICE_FROST = new DustParticleOptions(new Vector3f(0.42F, 0.86F, 1.00F), 1.85F);
    private static final DustParticleOptions ICE_MIST = new DustParticleOptions(new Vector3f(0.68F, 0.84F, 0.96F), 1.50F);

    private static final DustParticleOptions LIGHTNING_STATIC = new DustParticleOptions(new Vector3f(0.46F, 0.90F, 1.00F), 1.65F);
    private static final DustParticleOptions LIGHTNING_PLASMA = new DustParticleOptions(new Vector3f(0.74F, 0.48F, 1.00F), 1.85F);
    private static final DustParticleOptions LIGHTNING_WHITE = new DustParticleOptions(new Vector3f(0.95F, 0.94F, 1.00F), 1.45F);

    private DragonSacrificeClientHandler() {
    }

    public static RenderType getSacrificeBodyRenderType(ResourceLocation texture) {
        return DraconicRenderTypes.sacrificeBody(texture);
    }

    public static RenderType getSacrificeSheenRenderType(ResourceLocation texture) {
        return DraconicRenderTypes.sacrificeSheen(texture);
    }

    public static float[] getBodyTint(DragonKind type, float progress) {
        float wash = Mth.clamp(progress * 0.65F, 0.0F, 0.65F);
        float tr;
        float tg;
        float tb;
        if (type == DragonKind.ICE) {
            tr = 0.82F;
            tg = 0.94F;
            tb = 1.00F;
        } else if (type == DragonKind.LIGHTNING) {
            tr = 0.86F;
            tg = 0.78F;
            tb = 1.00F;
        } else {
            tr = 1.00F;
            tg = 0.82F;
            tb = 0.62F;
        }
        return new float[]{
                Mth.lerp(wash, 1.0F, tr),
                Mth.lerp(wash, 1.0F, tg),
                Mth.lerp(wash, 1.0F, tb)
        };
    }

    public static float[] getSheenRgb(DragonKind type) {
        if (type == DragonKind.ICE) {
            return new float[]{0.56F, 0.94F, 1.00F};
        }
        if (type == DragonKind.LIGHTNING) {
            return new float[]{0.72F, 0.56F, 1.00F};
        }
        return new float[]{1.00F, 0.72F, 0.24F};
    }

    public static MultiBufferSource wrapEyesBuffer(MultiBufferSource delegate, float alpha) {
        return renderType -> new FadeEyesVertexConsumer(delegate.getBuffer(renderType), alpha);
    }

    public static MultiBufferSource wrapDissolveBuffer(MultiBufferSource delegate, float progress, int entitySeed) {
        return renderType -> new DissolveVertexConsumer(delegate.getBuffer(renderType), progress, entitySeed);
    }

    public static VertexConsumer wrapShadowDissolveConsumer(VertexConsumer parent, float progress, int entitySeed) {
        return new DissolveVertexConsumer(parent, progress, entitySeed);
    }

    public static VertexConsumer wrapTintFadeConsumer(VertexConsumer parent, float r, float g, float b, float a) {
        return new TintFadeVertexConsumer(parent, r, g, b, a);
    }

    public static void tickSacrificeParticles(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.isPaused()) {
            return;
        }

        RandomSource rand = level.random;
        for (Entity entity : level.entitiesForRendering()) {
            if (!(IafCompat.asDragonObj(entity) instanceof TamableAnimal dragon) || !dragon.isAlive() || dragon.isRemoved()) {
                continue;
            }
            if (!(dragon instanceof DragonSacrificeAccess sac) || !sac.draconicimpulse$isSacrificing()) {
                continue;
            }
            if (dragon.distanceToSqr(mc.player) > PARTICLE_MAX_DIST_SQR) {
                continue;
            }

            float progress = sac.draconicimpulse$getInterpolatedSacrificeProgress(1.0F);
            int sacTicks = sac.draconicimpulse$getSacrificeTicks();
            float scale = Mth.clamp(IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0F, 0.8F, 3.0F);

            Vec3 spine = DragonMath.computeSpinePivotPos(dragon, 1.0F);
            Quaternionf bodyQ = DragonMath.computeDragonBodyQuaternion(dragon, 1.0F, 0.3F, 0.0F);
            Vector3f fwd = new Vector3f(0.0F, 0.0F, 1.0F).rotate(bodyQ);
            Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F).rotate(bodyQ);
            Vector3f left = new Vector3f(1.0F, 0.0F, 0.0F).rotate(bodyQ);

            float breezeAngle = (dragon.getId() * 1.17F) + 0.55F;
            double windX = Math.cos(breezeAngle) * 0.058D;
            double windZ = Math.sin(breezeAngle) * 0.058D;

            int count = (int) Mth.lerp(Mth.sin(progress * Mth.PI), 12.0F, 30.0F);
            if (progress > 0.78F) {
                count = Math.max(8, (int) (count * (1.0F - (progress - 0.78F) * 2.2F)));
            }

            for (int i = 0; i < count; i++) {
                Vec3 p = sampleDragonSilhouettePoint(spine, fwd, up, left, scale, progress, rand);
                double vx = windX * (0.75D + rand.nextDouble() * 0.65D) + (rand.nextDouble() - 0.5D) * 0.025D;
                double vy = 0.028D + rand.nextDouble() * 0.052D + progress * 0.025D;
                double vz = windZ * (0.75D + rand.nextDouble() * 0.65D) + (rand.nextDouble() - 0.5D) * 0.025D;

                ParticleOptions particle = pickElementalAshParticle(IafCompat.dragon(dragon).iaf$getDragonKind(), rand, i);
                level.addParticle(particle, true, p.x, p.y, p.z, vx, vy, vz);
            }

            if (sacTicks > 80 && sacTicks % 55 == 0) {
                level.playLocalSound(
                        spine.x, spine.y, spine.z,
                        SoundEvents.AMETHYST_BLOCK_CHIME,
                        SoundSource.NEUTRAL,
                        0.45F * (1.0F - progress * 0.45F),
                        0.72F + progress * 0.25F,
                        false
                );
            }
        }
    }

    private static Vec3 sampleDragonSilhouettePoint(
            Vec3 spine,
            Vector3f fwd,
            Vector3f up,
            Vector3f left,
            float scale,
            float progress,
            RandomSource rand
    ) {
        float roll = rand.nextFloat();
        double localFwd;
        double localUp;
        double localLeft;

        if (roll < 0.36F) {
            double side = rand.nextBoolean() ? 1.0D : -1.0D;
            double wingFrac = Mth.clamp(rand.nextDouble() * (1.15D - progress * 0.45D), 0.15D, 1.0D);
            localLeft = side * (0.55D + wingFrac * 2.55D) * scale;
            localFwd = (-0.55D + (rand.nextDouble() - 0.5D) * 1.45D) * scale;
            localUp = (0.20D + wingFrac * 0.70D + (rand.nextDouble() - 0.5D) * 0.45D) * scale;
        } else if (roll < 0.62F) {
            localFwd = (rand.nextDouble() - 0.5D) * 2.40D * scale;
            localLeft = (rand.nextDouble() - 0.5D) * 1.35D * scale;
            localUp = (rand.nextDouble() - 0.42D) * 1.15D * scale;
        } else if (roll < 0.82F) {
            double neckT = rand.nextDouble();
            localFwd = (1.10D + neckT * 1.65D) * scale;
            localLeft = (rand.nextDouble() - 0.5D) * 0.55D * scale;
            localUp = (0.25D + neckT * 0.55D + (rand.nextDouble() - 0.5D) * 0.38D) * scale;
        } else {
            double tailT = rand.nextDouble();
            localFwd = (-1.15D - tailT * 2.45D) * scale;
            localLeft = (rand.nextDouble() - 0.5D) * (0.60D - tailT * 0.35D) * scale;
            localUp = (-0.08D + (rand.nextDouble() - 0.5D) * 0.40D) * scale;
        }

        return new Vec3(
                spine.x + fwd.x() * localFwd + up.x() * localUp + left.x() * localLeft,
                spine.y + fwd.y() * localFwd + up.y() * localUp + left.y() * localLeft,
                spine.z + fwd.z() * localFwd + up.z() * localUp + left.z() * localLeft
        );
    }

    private static ParticleOptions pickElementalAshParticle(DragonKind type, RandomSource rand, int idx) {
        float r = rand.nextFloat();
        if (type == DragonKind.ICE) {
            if (r < 0.36F) return ICE_CRYSTAL;
            if (r < 0.64F) return ICE_FROST;
            if (r < 0.80F) return ParticleTypes.SNOWFLAKE;
            if (r < 0.92F) return (idx % 2 == 0) ? ParticleTypes.WHITE_ASH : ICE_MIST;
            return ParticleTypes.END_ROD;
        }
        if (type == DragonKind.LIGHTNING) {
            if (r < 0.34F) return LIGHTNING_STATIC;
            if (r < 0.62F) return LIGHTNING_PLASMA;
            if (r < 0.78F) return ParticleTypes.ELECTRIC_SPARK;
            if (r < 0.92F) return (idx % 2 == 0) ? LIGHTNING_WHITE : ParticleTypes.ASH;
            return ParticleTypes.END_ROD;
        }
        if (r < 0.36F) return FIRE_GOLD;
        if (r < 0.64F) return FIRE_EMBER;
        if (r < 0.80F) return FIRE_ASH;
        if (r < 0.92F) return (idx % 2 == 0) ? ParticleTypes.FLAME : ParticleTypes.ASH;
        return ParticleTypes.END_ROD;
    }

    private static final class TintFadeVertexConsumer extends VertexConsumerWrapper {
        private final float tintR;
        private final float tintG;
        private final float tintB;
        private final float tintA;

        TintFadeVertexConsumer(VertexConsumer parent, float r, float g, float b, float a) {
            super(parent);
            this.tintR = r;
            this.tintG = g;
            this.tintB = b;
            this.tintA = a;
        }

        @Override
        public VertexConsumer color(int r, int g, int b, int a) {
            parent.color(
                    Mth.clamp((int) (r * tintR), 0, 255),
                    Mth.clamp((int) (g * tintG), 0, 255),
                    Mth.clamp((int) (b * tintB), 0, 255),
                    Mth.clamp((int) (a * tintA), 0, 255)
            );
            return this;
        }

        @Override
        public void vertex(float x, float y, float z, float r, float g, float b, float a,
                           float u, float v, int overlay, int light, float nx, float ny, float nz) {
            parent.vertex(x, y, z, r * tintR, g * tintG, b * tintB, a * tintA, u, v, overlay, light, nx, ny, nz);
        }
    }

    private static final class FadeEyesVertexConsumer extends VertexConsumerWrapper {
        private final float scale;
        private final boolean shaderActive;

        FadeEyesVertexConsumer(VertexConsumer parent, float scale) {
            super(parent);
            this.scale = Mth.clamp(scale, 0.0F, 1.0F);
            this.shaderActive = ShaderCompat.isShaderPackActive();
        }

        @Override
        public VertexConsumer color(int r, int g, int b, int a) {
            float rgbScale = shaderActive ? scale * 0.65F : scale;
            int outA = shaderActive ? a : Mth.clamp((int) (a * scale), 0, 255);
            parent.color(
                    Mth.clamp((int) (r * rgbScale), 0, 255),
                    Mth.clamp((int) (g * rgbScale), 0, 255),
                    Mth.clamp((int) (b * rgbScale), 0, 255),
                    outA
            );
            return this;
        }

        @Override
        public void vertex(float x, float y, float z, float r, float g, float b, float a,
                           float u, float v, int overlay, int light, float nx, float ny, float nz) {
            float rgbScale = shaderActive ? scale * 0.65F : scale;
            float outA = shaderActive ? a : a * scale;
            parent.vertex(x, y, z, r * rgbScale, g * rgbScale, b * rgbScale, outA, u, v, overlay, light, nx, ny, nz);
        }
    }

    // Cutout armor/male-spot layers ignore vertex alpha in vanilla cutout shaders; collapse quads deterministically as dissolve rises
    private static final class DissolveVertexConsumer extends VertexConsumerWrapper {
        private final float threshold;
        private final int seed;
        private int quadIndex = 0;
        private int vertInQuad = 0;

        DissolveVertexConsumer(VertexConsumer parent, float progress, int seed) {
            super(parent);
            this.threshold = Mth.clamp((progress - 0.04F) / 0.82F, 0.0F, 1.0F);
            this.seed = seed;
        }

        private boolean shouldDrop() {
            if (threshold <= 0.0F) {
                return false;
            }
            if (threshold >= 1.0F) {
                return true;
            }
            int h = (quadIndex * 374761393) ^ (seed * 668265263);
            h = (h ^ (h >>> 13)) * 1274126177;
            h ^= (h >>> 16);
            float rand01 = (h & 0xFFFF) / 65535.0F;
            return rand01 < threshold;
        }

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            if (shouldDrop()) {
                parent.vertex(0.0D, 0.0D, 0.0D);
            } else {
                parent.vertex(x, y, z);
            }
            return this;
        }

        @Override
        public void endVertex() {
            parent.endVertex();
            if (++vertInQuad >= 4) {
                vertInQuad = 0;
                quadIndex++;
            }
        }

        @Override
        public void vertex(float x, float y, float z, float r, float g, float b, float a,
                           float u, float v, int overlay, int light, float nx, float ny, float nz) {
            if (shouldDrop()) {
                parent.vertex(0.0F, 0.0F, 0.0F, r, g, b, 0.0F, u, v, overlay, light, nx, ny, nz);
            } else {
                parent.vertex(x, y, z, r, g, b, a, u, v, overlay, light, nx, ny, nz);
            }
            if (++vertInQuad >= 4) {
                vertInQuad = 0;
                quadIndex++;
            }
        }
    }
}
