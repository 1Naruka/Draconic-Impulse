package com.draconicimpulse.network;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.client.DragonBreathVfxRenderer;
import com.draconicimpulse.client.DragonCameraDynamics;
import com.draconicimpulse.client.DragonWindTrailRenderer;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.DragonDeathCrashAccess;
import com.draconicimpulse.entity.DragonPlatformAccess;
import com.draconicimpulse.entity.DragonRescueAccess;
import com.draconicimpulse.entity.DragonSacrificeAccess;

import org.joml.Vector3f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class ClientPacketHandlers {
    private ClientPacketHandlers() {
    }

    public static void handleDragonRescueState(S2CDragonRescueStatePacket msg) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        Entity entity = level.getEntity(msg.dragonEntityId);
        if (IafCompat.asDragonObj(entity) instanceof TamableAnimal dragon && dragon instanceof DragonRescueAccess rescue) {
            rescue.draconicimpulse$applyClientRescueState(msg.mode, msg.rescuedPlayerId, msg.initialSeatOffsetY);
        }
    }

    public static void handleDragonOrbitState(S2CDragonOrbitStatePacket msg) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        Entity entity = level.getEntity(msg.dragonEntityId);
        if (IafCompat.asDragonObj(entity) instanceof TamableAnimal dragon && dragon instanceof DragonPlatformAccess platform) {
            platform.draconicimpulse$applyClientOrbitState(
                    msg.active,
                    msg.centerX,
                    msg.centerZ,
                    msg.altitude,
                    msg.radius,
                    msg.angleRad,
                    msg.direction
            );
        }
    }

    public static void handleDragonSacrificeState(S2CDragonSacrificeStatePacket msg) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        Entity entity = level.getEntity(msg.dragonEntityId);
        if (IafCompat.asDragonObj(entity) instanceof TamableAnimal dragon && dragon instanceof DragonSacrificeAccess sacrifice) {
            sacrifice.draconicimpulse$applyClientSacrificeState(msg.sacrificing, msg.ticksElapsed);
        }
    }

    public static void handleCameraShake(S2CCameraShakePacket msg) {
        DragonCameraDynamics.triggerUltimateShake(msg.intensity);
    }

    public static void handleDragonSkillConfig(S2CDragonSkillConfigPacket msg) {
        DraconicImpulseConfig.applySyncedServerConfig(
                msg.dragonSpellsEnabled,
                msg.damageMultiplier,
                msg.manaCostMultiplier,
                msg.ultimateManaCost,
                msg.ultimateDamage,
                msg.ultimateEnabled,
                msg.ultimateKillsDragon,
                msg.breathRangeMultiplier
        );
    }

    public static void handleDragonDeathCrash(S2CDragonDeathCrashPacket msg) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        Entity entity = level.getEntity(msg.dragonEntityId);
        if (!msg.isImpact) {
            if (entity instanceof DragonDeathCrashAccess crash) {
                crash.draconicimpulse$applyClientCrashState(msg.falling, msg.y, msg.stage);
            }
            return;
        }
        if (entity instanceof DragonDeathCrashAccess crash) {
            crash.draconicimpulse$applyClientCrashState(false, msg.y, msg.stage);
        }
        if (entity != null && entity.distanceToSqr(msg.x, msg.y, msg.z) > 1.0D) {
            entity.lerpTo(msg.x, msg.y, msg.z, entity.getYRot(), entity.getXRot(), 3, false);
        }

        int stage = Mth.clamp(msg.stage, 1, 5);
        float stageFactor = (stage - 1) / 4.0F;
        float heightFactor = Mth.clamp((msg.dropHeight - 3.0F) / 45.0F, 0.0F, 1.0F);
        float power = Mth.clamp(0.32F + stageFactor * 0.48F + heightFactor * 0.45F, 0.32F, 1.30F);
        float scale = 0.75F + stage * 0.45F;

        Vec3 center = new Vec3(msg.x, msg.y + 0.12D, msg.z);
        DragonWindTrailRenderer.spawnDeathCrashShockwave(msg.dragonEntityId, center, scale, power, msg.waterImpact);

        RandomSource rng = level.random;
        int ringCount = 24 + stage * 12 + (int) (heightFactor * 20);
        if (msg.waterImpact) {
            for (int i = 0; i < ringCount; i++) {
                double angle = rng.nextDouble() * Math.PI * 2.0D;
                double r = rng.nextDouble() * (1.2D + scale * 1.4D);
                double speed = 0.25D + rng.nextDouble() * (0.45D * power);
                double vy = 0.35D + rng.nextDouble() * (0.65D * power);
                level.addParticle(ParticleTypes.SPLASH, true,
                        msg.x + Math.cos(angle) * r, msg.y + 0.2D, msg.z + Math.sin(angle) * r,
                        Math.cos(angle) * speed, vy, Math.sin(angle) * speed);
                if ((i & 1) == 0) {
                    level.addParticle(ParticleTypes.CLOUD, true,
                            msg.x + Math.cos(angle) * r * 0.7D, msg.y + 0.25D, msg.z + Math.sin(angle) * r * 0.7D,
                            Math.cos(angle) * speed * 0.5D, vy * 0.45D, Math.sin(angle) * speed * 0.5D);
                }
            }
        } else {
            BlockPos below = BlockPos.containing(msg.x, msg.y - 0.35D, msg.z);
            BlockState ground = level.getBlockState(below);
            if (ground.isAir()) {
                ground = Blocks.DIRT.defaultBlockState();
            }
            BlockParticleOption blockDust = new BlockParticleOption(ParticleTypes.BLOCK, ground);
            DustParticleOptions dustCloud = new DustParticleOptions(new Vector3f(0.58F, 0.54F, 0.48F), 1.6F + power * 0.6F);
            for (int i = 0; i < ringCount; i++) {
                double angle = rng.nextDouble() * Math.PI * 2.0D;
                double r = rng.nextDouble() * (1.0D + scale * 1.3D);
                double speed = 0.22D + rng.nextDouble() * (0.48D * power);
                double vy = 0.22D + rng.nextDouble() * (0.52D * power);
                level.addParticle(blockDust, true,
                        msg.x + Math.cos(angle) * r, msg.y + 0.25D, msg.z + Math.sin(angle) * r,
                        Math.cos(angle) * speed, vy, Math.sin(angle) * speed);
                if ((i & 1) == 0) {
                    level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true,
                            msg.x + Math.cos(angle) * r * 0.8D, msg.y + 0.2D, msg.z + Math.sin(angle) * r * 0.8D,
                            Math.cos(angle) * speed * 0.45D, 0.06D + rng.nextDouble() * 0.14D, Math.sin(angle) * speed * 0.45D);
                } else if ((i % 3) == 0) {
                    level.addParticle(dustCloud, true,
                            msg.x + Math.cos(angle) * r, msg.y + 0.3D, msg.z + Math.sin(angle) * r,
                            Math.cos(angle) * speed * 0.35D, 0.08D, Math.sin(angle) * speed * 0.35D);
                }
            }
        }

        if (mc.player != null) {
            double maxDist = 28.0D + stage * 12.0D + heightFactor * 20.0D;
            double dist = Math.sqrt(mc.player.distanceToSqr(msg.x, msg.y, msg.z));
            if (dist < maxDist) {
                float falloff = (float) (1.0D - dist / maxDist);
                float shake = Mth.clamp(power * 1.15F * falloff * falloff, 0.0F, 1.45F);
                if (shake > 0.04F) {
                    DragonCameraDynamics.triggerUltimateShake(shake);
                }
            }
        }
    }

    public static void handleLightningChain(S2CLightningChainPacket msg) {
        DragonBreathVfxRenderer.addChainArcs(msg.arcs);
    }
}
