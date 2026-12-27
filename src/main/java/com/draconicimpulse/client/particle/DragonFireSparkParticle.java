package com.draconicimpulse.client.particle;

import com.draconicimpulse.compat.iaf.IafCompat;

import java.util.List;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public final class DragonFireSparkParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final float breathScale;
    private final boolean triggerFlare;
    private final float spinSpeed;

    DragonFireSparkParticle(
            ClientLevel level,
            double x, double y, double z,
            double vx, double vy, double vz,
            SpriteSet sprites,
            float breathScale,
            boolean triggerFlare
    ) {
        super(level, x, y, z, vx, vy, vz);
        this.sprites = sprites;
        this.breathScale = Mth.clamp(breathScale, 0.35F, 2.4F);
        this.triggerFlare = triggerFlare;
        this.hasPhysics = triggerFlare;
        this.friction = triggerFlare ? 0.975F : 0.92F;
        this.gravity = triggerFlare ? 0.012F : -0.025F;
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.lifetime = triggerFlare ? (16 + this.random.nextInt(12)) : (10 + this.random.nextInt(8));
        int maxLife = ModParticleProviders.consumeMaxLifetime();
        if (maxLife > 0) {
            this.lifetime = Math.min(this.lifetime, maxLife);
        }
        this.quadSize = (triggerFlare ? (0.14F + this.random.nextFloat() * 0.11F) : (0.10F + this.random.nextFloat() * 0.08F)) * this.breathScale;
        this.roll = this.random.nextFloat() * Mth.TWO_PI;
        this.oRoll = this.roll;
        this.spinSpeed = (this.random.nextFloat() - 0.5F) * 0.28F;
        this.setColor(1.00F, 0.92F, 0.72F);
        this.setSprite(sprites.get(this.random));
    }

    public void asEmber() {
        this.hasPhysics = true;
        this.gravity = 1.1F;
        this.friction = 0.97F;
    }

    @Override
    public void tick() {
        double preX = this.x;
        double preY = this.y;
        double preZ = this.z;
        double intendedX = this.xd;
        double intendedY = this.yd;
        double intendedZ = this.zd;

        this.oRoll = this.roll;
        this.roll += this.spinSpeed;

        super.tick();
        if (this.removed) {
            return;
        }

        if (!this.triggerFlare) {
            this.xd += (this.random.nextDouble() - 0.5D) * 0.018D;
            this.zd += (this.random.nextDouble() - 0.5D) * 0.018D;
            this.setSpriteFromAge(this.sprites);
            return;
        }

        double intendedSq = intendedX * intendedX + intendedY * intendedY + intendedZ * intendedZ;
        double movedX = this.x - preX;
        double movedY = this.y - preY;
        double movedZ = this.z - preZ;
        double movedSq = movedX * movedX + movedY * movedY + movedZ * movedZ;

        boolean hit = this.onGround || (intendedSq > 0.0025D && movedSq < intendedSq * 0.30D);
        if (!hit) {
            BlockPos pos = BlockPos.containing(this.x, this.y, this.z);
            BlockState state = this.level.getBlockState(pos);
            if (!state.isAir() && !state.getCollisionShape(this.level, pos).isEmpty()) {
                hit = true;
            }
        }
        if (!hit && this.age >= 2 && (this.age & 1) == 0) {
            double r = 0.28D + 0.14D * this.breathScale;
            AABB box = new AABB(this.x - r, this.y - r, this.z - r, this.x + r, this.y + r, this.z + r);
            List<LivingEntity> entities = this.level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e.isAlive() && !IafCompat.isDragon(e));
            if (!entities.isEmpty()) {
                hit = true;
            }
        }

        if (hit) {
            ModParticleProviders.spawnFireFlareBurst(this.level, this.x, this.y, this.z, this.breathScale);
            this.remove();
            return;
        }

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
            boolean flare = ModParticleProviders.consumeTriggerFlare();
            return new DragonFireSparkParticle(level, x, y, z, vx, vy, vz, this.sprites, scale, flare);
        }
    }
}
