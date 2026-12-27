package com.draconicimpulse.client.particle;

import com.draconicimpulse.client.ShaderCompat;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

public final class DragonIceSparkParticle extends TextureSheetParticle {
    private final float baseSize;
    private final float baseAlpha;
    private final float spinSpeed;

    DragonIceSparkParticle(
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
        this.friction = 0.94F;
        this.gravity = 0.004F;
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.lifetime = 16 + this.random.nextInt(12);
        int maxLife = ModParticleProviders.consumeMaxLifetime();
        if (maxLife > 0) {
            this.lifetime = Math.min(this.lifetime, maxLife);
        }
        this.baseSize = (0.12F + this.random.nextFloat() * 0.12F) * scale;
        this.baseAlpha = 0.92F * Mth.clamp(alphaScale, 0.15F, 1.0F);
        this.quadSize = this.baseSize * 0.65F;
        this.alpha = this.baseAlpha;
        this.roll = this.random.nextFloat() * Mth.TWO_PI;
        this.oRoll = this.roll;
        this.spinSpeed = (this.random.nextBoolean() ? 1.0F : -1.0F) * (0.045F + this.random.nextFloat() * 0.085F);
        this.setColor(1.0F, 1.0F, 1.0F);
        this.setSprite(sprites.get(this.random));
    }

    @Override
    public void tick() {
        float progress = this.age / (float) Math.max(1, this.lifetime);
        this.oRoll = this.roll;
        if (!this.onGround) {
            this.roll += this.spinSpeed * (1.0F - progress * 0.35F);
        }

        super.tick();
        if (this.removed) {
            return;
        }

        if (this.onGround) {
            this.xd *= 0.65D;
            this.zd *= 0.65D;
        } else if (progress > 0.50F) {
            float fall = (progress - 0.50F) / 0.50F;
            this.yd -= 0.004D + 0.008D * fall;
        }

        float sizeFactor;
        if (progress < 0.12F) {
            sizeFactor = Mth.lerp(progress / 0.12F, 0.65F, 1.0F);
        } else if (progress > 0.65F) {
            sizeFactor = Mth.lerp((progress - 0.65F) / 0.35F, 1.0F, 0.58F);
        } else {
            sizeFactor = 1.0F;
        }
        this.quadSize = this.baseSize * sizeFactor;
        this.alpha = progress < 0.60F ? this.baseAlpha : Mth.lerp((progress - 0.60F) / 0.40F, this.baseAlpha, 0.0F);
    }

    @Override
    public int getLightColor(float partialTick) {
        int packed = super.getLightColor(partialTick);
        int minBlock = ShaderCompat.isShaderPackActive() ? 8 : 10;
        int block = Math.max((packed >> 4) & 0xF, minBlock);
        int sky = (packed >> 20) & 0xF;
        return (sky << 20) | (block << 4);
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
            return new DragonIceSparkParticle(level, x, y, z, vx, vy, vz, this.sprites, scale, alphaScale);
        }
    }
}
