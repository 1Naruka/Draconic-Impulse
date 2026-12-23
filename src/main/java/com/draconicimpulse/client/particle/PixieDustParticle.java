package com.draconicimpulse.client.particle;

import com.draconicimpulse.particle.ModParticles;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

public final class PixieDustParticle extends TextureSheetParticle {
    private final float baseSize;
    private final float driftPhase;
    private final float driftFreq;
    private final float driftAmp;

    PixieDustParticle(
            ClientLevel level,
            double x, double y, double z,
            double vx, double vy, double vz,
            SpriteSet sprites,
            float r, float g, float b
    ) {
        super(level, x, y, z, vx, vy, vz);
        this.hasPhysics = true;
        this.friction = 0.91F;
        this.gravity = 0.018F;
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.lifetime = 24 + this.random.nextInt(18);
        this.baseSize = 0.085F + this.random.nextFloat() * 0.055F;
        this.quadSize = this.baseSize;
        this.roll = this.random.nextInt(4) * Mth.HALF_PI;
        this.oRoll = this.roll;
        this.driftPhase = this.random.nextFloat() * Mth.TWO_PI;
        this.driftFreq = 0.16F + this.random.nextFloat() * 0.12F;
        this.driftAmp = 0.0012F + this.random.nextFloat() * 0.0010F;
        this.setColor(r, g, b);
        this.setSprite(sprites.get(this.random));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.removed || this.onGround) {
            return;
        }
        float angle = this.driftPhase + this.age * this.driftFreq;
        this.xd += Mth.cos(angle) * this.driftAmp;
        this.zd += Mth.sin(angle) * this.driftAmp;
    }

    @Override
    public float getQuadSize(float partialTick) {
        float life = Mth.clamp((this.age + partialTick) / (float) Math.max(1, this.lifetime), 0.0F, 1.0F);
        float popIn = Mth.clamp(life / 0.10F, 0.0F, 1.0F);
        return this.baseSize * popIn * (1.0F - life * life);
    }

    @Override
    public int getLightColor(float partialTick) {
        int packed = super.getLightColor(partialTick);
        int block = Math.max((packed >> 4) & 0xF, 13);
        int sky = (packed >> 20) & 0xF;
        return (sky << 20) | (block << 4);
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
            return new PixieDustParticle(
                    level, x, y, z, vx, vy, vz, this.sprites,
                    ModParticles.pixieR(), ModParticles.pixieG(), ModParticles.pixieB()
            );
        }
    }
}
