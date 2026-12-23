package com.draconicimpulse.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

public final class DragonIceMistParticle extends TextureSheetParticle {
    private final float baseSize;
    private final float baseAlpha;
    private final float spinSpeed;
    private boolean spreadOnImpact;

    DragonIceMistParticle(
            ClientLevel level,
            double x, double y, double z,
            double vx, double vy, double vz,
            SpriteSet sprites,
            float breathScale,
            float alphaScale
    ) {
        super(level, x, y, z, vx, vy, vz);
        float scale = Mth.clamp(breathScale, 0.35F, 2.4F);
        this.hasPhysics = true;
        this.friction = 0.93F;
        this.gravity = 0.006F;
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.lifetime = 24 + this.random.nextInt(14);
        int maxLife = ModParticleProviders.consumeMaxLifetime();
        if (maxLife > 0) {
            this.lifetime = Math.min(this.lifetime, maxLife);
        }
        this.baseSize = (0.28F + this.random.nextFloat() * 0.22F) * scale;
        this.baseAlpha = 0.90F * Mth.clamp(alphaScale, 0.15F, 1.0F);
        this.quadSize = this.baseSize * 0.72F;
        this.alpha = this.baseAlpha;
        this.roll = this.random.nextFloat() * Mth.TWO_PI;
        this.oRoll = this.roll;
        this.spinSpeed = (this.random.nextFloat() - 0.5F) * 0.08F;
        this.setColor(1.0F, 1.0F, 1.0F);
        this.setSprite(sprites.get(this.random));
    }

    @Override
    public void tick() {
        this.oRoll = this.roll;
        this.roll += this.spinSpeed;
        super.tick();
        if (this.removed) {
            return;
        }
        if (this.onGround && !this.spreadOnImpact) {
            this.spreadOnImpact = true;
            double angle = this.random.nextDouble() * Mth.TWO_PI;
            double speed = 0.08D + this.random.nextDouble() * 0.12D;
            this.xd += Math.cos(angle) * speed;
            this.zd += Math.sin(angle) * speed;
            this.yd = 0.015D + this.random.nextDouble() * 0.025D;
        }
        float progress = this.age / (float) Math.max(1, this.lifetime);
        this.quadSize = this.baseSize * Mth.lerp(progress, 0.72F, 1.65F);
        this.alpha = progress < 0.55F ? this.baseAlpha : Mth.lerp((progress - 0.55F) / 0.45F, this.baseAlpha, 0.0F);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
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
            float alphaScale = ModParticleProviders.consumeAlpha();
            return new DragonIceMistParticle(level, x, y, z, vx, vy, vz, this.sprites, scale, alphaScale);
        }
    }
}
