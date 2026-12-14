package com.draconicimpulse.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

public final class DragonFireFlareParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final float baseSize;

    DragonFireFlareParticle(
            ClientLevel level,
            double x, double y, double z,
            double vx, double vy, double vz,
            SpriteSet sprites,
            float breathScale
    ) {
        super(level, x, y, z, vx, vy, vz);
        this.sprites = sprites;
        float scale = Mth.clamp(breathScale, 0.35F, 2.4F);
        this.hasPhysics = false;
        this.friction = 0.90F;
        this.gravity = 0.0F;
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.lifetime = 8 + this.random.nextInt(6);
        this.baseSize = (0.30F + this.random.nextFloat() * 0.22F) * scale;
        this.quadSize = this.baseSize * 0.65F;
        this.setColor(1.00F, 0.90F, 0.68F);
        this.setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.removed) {
            return;
        }
        float progress = this.age / (float) Math.max(1, this.lifetime);
        this.yd += 0.024D;
        this.xd += (this.random.nextDouble() - 0.5D) * 0.022D;
        this.zd += (this.random.nextDouble() - 0.5D) * 0.022D;

        float sizeCurve = progress < 0.35F
                ? Mth.lerp(progress / 0.35F, 0.65F, 1.55F)
                : Mth.lerp((progress - 0.35F) / 0.65F, 1.55F, 0.85F);
        this.quadSize = this.baseSize * sizeCurve;
        this.setColor(
                Mth.lerp(progress, 1.00F, 0.98F),
                Mth.lerp(progress, 0.90F, 0.64F),
                Mth.lerp(progress, 0.68F, 0.24F)
        );
        this.setSpriteFromAge(this.sprites);
    }

    @Override
    public int getLightColor(float partialTick) {
        return LightTexture.FULL_BRIGHT;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_LIT;
    }

    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(
                SimpleParticleType type, ClientLevel level,
                double x, double y, double z,
                double vx, double vy, double vz
        ) {
            float scale = ModParticleProviders.consumeScale();
            return new DragonFireFlareParticle(level, x, y, z, vx, vy, vz, this.sprites, scale);
        }
    }
}
