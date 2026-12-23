package com.draconicimpulse.compat.irons.spell;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.irons.entity.DragonLanceEntity;
import com.draconicimpulse.compat.irons.entity.DragonUltimateEntity;
import com.draconicimpulse.entity.DragonFriendlyFire;
import com.draconicimpulse.network.ModNetworking;
import com.draconicimpulse.network.S2CCameraShakePacket;

import io.redspace.ironsspellbooks.util.ParticleHelper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class UltimateSpellManager {
    private static final double SHAKE_RANGE = 190.0D;
    private static final int BULK_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int MAX_BLOCK_EDITS_PER_TICK = 880;

    private UltimateSpellManager() {
    }

    public static void start(Sequence sequence) {
        SpellEffects.add(sequence);
    }

    static void sendShake(ServerLevel level, Vec3 origin, float baseIntensity) {
        double maxDistSq = SHAKE_RANGE * SHAKE_RANGE;
        for (ServerPlayer player : level.players()) {
            double distSq = player.distanceToSqr(origin);
            if (distSq <= maxDistSq) {
                double norm = Math.max(0.0D, 1.0D - Math.sqrt(distSq) / SHAKE_RANGE);
                float falloff = (float) Math.pow(norm, 1.20D);
                float strength = baseIntensity * falloff;
                if (Float.isFinite(strength) && strength > 0.03F) {
                    ModNetworking.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new S2CCameraShakePacket(strength));
                }
            }
        }
    }

    static List<LivingEntity> collectTargets(
            ServerLevel level,
            UUID dragonId,
            UUID ownerId,
            Set<UUID> protectedIds,
            Vec3 center,
            double radius
    ) {
        Entity dragonEntity = level.getEntity(dragonId);
        TamableAnimal dragon = IafCompat.asDragonObj(dragonEntity) instanceof TamableAnimal d ? d : null;
        Player owner = level.getServer().getPlayerList().getPlayer(ownerId);

        AABB box = new AABB(center, center).inflate(radius + 2.0D);
        double radiusSq = radius * radius;
        List<LivingEntity> result = new ArrayList<>();

        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (!target.isAlive() || target.isRemoved() || target.isSpectator()) {
                continue;
            }
            if (protectedIds.contains(target.getUUID())) {
                continue;
            }
            if (target == dragon || target == owner) {
                continue;
            }
            if (dragon != null && (dragon.hasPassenger(target) || target.getVehicle() == dragon || target.isAlliedTo(dragon))) {
                continue;
            }
            if (owner != null && target.isAlliedTo(owner)) {
                continue;
            }
            if (target instanceof OwnableEntity ownable && ownerId.equals(ownable.getOwnerUUID())) {
                continue;
            }
            if (DragonFriendlyFire.isProtectedAlly(dragon, owner, ownerId, target)) {
                continue;
            }
            if (target.getBoundingBox().getCenter().distanceToSqr(center) <= radiusSq) {
                result.add(target);
            }
        }
        return result;
    }

    static DamageSource buildDamageSource(ServerLevel level, UUID dragonId, UUID ownerId) {
        Entity dragonEntity = level.getEntity(dragonId);
        Player owner = level.getServer().getPlayerList().getPlayer(ownerId);
        if (owner != null) {
            return level.damageSources().indirectMagic(dragonEntity != null ? dragonEntity : owner, owner);
        }
        if (dragonEntity instanceof LivingEntity living) {
            return level.damageSources().mobAttack(living);
        }
        return level.damageSources().magic();
    }

    private static void launchTerrainWave(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 center, int element) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return;
        }
        double scale = DraconicImpulseConfig.getSupremeTerrainDestructionScale();
        if (scale <= 0.01D) {
            return;
        }
        SpellEffects.add(new TerrainWave(level, dragonId, ownerId, center, element, scale));
    }

    private static boolean canDestroy(ServerLevel level, BlockPos pos, BlockState state) {
        return !state.isAir() && state.getDestroySpeed(level, pos) >= 0.0F;
    }

    private static double hash01(int x, int z, int seed) {
        int h = x * 374761393 ^ z * 668265263 ^ seed * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0x7FFFFFFF) / (double) 0x7FFFFFFF;
    }

    public abstract static class Sequence extends SpellEffects.ActiveEffect {
        protected final Set<UUID> protectedIds;
        protected final Vec3 center;
        protected final double radius;
        protected final float damage;

        protected Sequence(
                ServerLevel level,
                UUID dragonId,
                UUID ownerId,
                Set<UUID> protectedIds,
                Vec3 center,
                double radius,
                float damage
        ) {
            super(level, dragonId, ownerId);
            this.protectedIds = protectedIds;
            this.center = center;
            this.radius = radius;
            this.damage = damage;
        }
    }

    public static final class SupernovaSequence extends Sequence {
        private final Vec3 starPos;

        public SupernovaSequence(
                ServerLevel level,
                UUID dragonId,
                UUID ownerId,
                Set<UUID> protectedIds,
                Vec3 groundCenter,
                Vec3 starPos,
                double radius,
                float damage
        ) {
            super(level, dragonId, ownerId, protectedIds, groundCenter, radius, damage);
            this.starPos = starPos;
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            RandomSource rand = level.random;

            if (age < 60) {
                float progress = age / 60.0F;
                if (age % 4 == 0) {
                    sendShake(level, starPos, 0.24F + progress * 1.45F);
                }
                if (age % 10 == 1) {
                    level.playSound(null, starPos.x, starPos.y, starPos.z, SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 6.0F, 0.44F + progress * 0.72F);
                    level.playSound(null, starPos.x, starPos.y, starPos.z, SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 5.5F, 0.50F + progress * 0.42F);
                }
                if (age == 20 || age == 44) {
                    level.playSound(null, starPos.x, starPos.y, starPos.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 6.8F, 0.40F + progress * 0.22F);
                }
                if (age % 2 == 0) {
                    double ringR = radius * (0.88D - progress * 0.35D);
                    for (int i = 0; i < 8; i++) {
                        double a = rand.nextDouble() * Mth.TWO_PI;
                        double px = center.x + Math.cos(a) * ringR;
                        double pz = center.z + Math.sin(a) * ringR;
                        double py = center.y + 1.0D + rand.nextDouble() * 18.0D;
                        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, (i & 1) == 0 ? ParticleHelper.FIRE : ParticleHelper.EMBERS, px, py, pz, 2, 0.8D, 0.8D, 0.8D, 0.12D);
                    }
                    AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.FIERY_SPARKS, starPos.x, starPos.y, starPos.z, 10, 3.8D, 3.8D, 3.8D, 0.16D);
                    AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.FIRE, starPos.x, starPos.y, starPos.z, 8, 3.4D, 3.4D, 3.4D, 0.08D);
                }
                return true;
            }

            if (age == 60) {
                sendShake(level, starPos, 2.65F);
                level.playSound(null, starPos.x, starPos.y, starPos.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 9.5F, 0.28F);
                level.playSound(null, starPos.x, starPos.y, starPos.z, SoundEvents.DRAGON_FIREBALL_EXPLODE, SoundSource.PLAYERS, 9.5F, 0.32F);
                level.playSound(null, starPos.x, starPos.y, starPos.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 8.5F, 0.38F);
                level.playSound(null, starPos.x, starPos.y, starPos.z, SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 7.5F, 0.45F);

                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.FLASH, starPos.x, starPos.y, starPos.z, 14, 12.0D, 8.0D, 12.0D, 0.0D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.EXPLOSION_EMITTER, starPos.x, starPos.y, starPos.z, 24, 24.0D, 12.0D, 24.0D, 0.0D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.FIRE, center.x, center.y + 5.0D, center.z, 140, 34.0D, 12.0D, 34.0D, 0.50D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.FIERY_SPARKS, center.x, center.y + 4.0D, center.z, 120, 32.0D, 10.0D, 32.0D, 0.55D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.LAVA, center.x, center.y + 3.0D, center.z, 90, 32.0D, 8.0D, 32.0D, 0.42D);

                launchTerrainWave(level, dragonId, ownerId, center, DragonUltimateEntity.ELEMENT_FIRE);

                DamageSource source = buildDamageSource(level, dragonId, ownerId);
                for (LivingEntity target : collectTargets(level, dragonId, ownerId, protectedIds, center, radius)) {
                    target.invulnerableTime = 0;
                    target.hurt(source, damage);
                    target.setSecondsOnFire(28);
                    Vec3 push = target.getBoundingBox().getCenter().subtract(center);
                    Vec3 horiz = new Vec3(push.x, 0.0D, push.z);
                    horiz = horiz.lengthSqr() > 1.0E-4D ? horiz.normalize() : new Vec3(1.0D, 0.0D, 0.0D);
                    target.push(horiz.x * 3.1D, 1.35D, horiz.z * 3.1D);
                    target.hurtMarked = true;
                }
                return true;
            }

            if (age == 68 || age == 78 || age == 92) {
                float shockIntensity = age == 68 ? 1.75F : (age == 78 ? 1.25F : 0.85F);
                sendShake(level, center, shockIntensity);
                level.playSound(null, center.x, center.y + 4.0D, center.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 7.5F, 0.36F + (age - 68) * 0.004F);
                level.playSound(null, center.x, center.y + 4.0D, center.z, SoundEvents.BLAZE_BURN, SoundSource.PLAYERS, 6.5F, 0.45F);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.LAVA, center.x, center.y + 5.0D, center.z, 70, 40.0D, 14.0D, 40.0D, 0.30D);
                if (age == 78) {
                    DamageSource source = buildDamageSource(level, dragonId, ownerId);
                    for (LivingEntity target : collectTargets(level, dragonId, ownerId, protectedIds, center, radius * 1.05D)) {
                        target.hurt(source, damage * 0.18F);
                        target.setSecondsOnFire(16);
                    }
                }
            }

            if (age % 6 == 0 && age <= 185) {
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.FIRE, center.x, center.y + 6.0D, center.z, 28, 38.0D, 12.0D, 38.0D, 0.10D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.EMBERS, center.x, center.y + 12.0D, center.z, 22, 36.0D, 10.0D, 36.0D, 0.12D);
            }

            return age < 205;
        }
    }

    public static final class EternalWinterSequence extends Sequence {
        private final float skyHeight;

        public EternalWinterSequence(
                ServerLevel level,
                UUID dragonId,
                UUID ownerId,
                Set<UUID> protectedIds,
                Vec3 groundCenter,
                float skyHeight,
                double radius,
                float damage
        ) {
            super(level, dragonId, ownerId, protectedIds, groundCenter, radius, damage);
            this.skyHeight = skyHeight;
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;

            if (age < 58) {
                float progress = age / 58.0F;
                if (age % 5 == 0) {
                    sendShake(level, center, age >= 42 ? (0.65F + (age - 42) * 0.08F) : (0.18F + progress * 0.42F));
                }
                if (age % 12 == 1) {
                    level.playSound(null, center.x, center.y + 10.0D, center.z, SoundEvents.POWDER_SNOW_BREAK, SoundSource.PLAYERS, 6.2F, 0.42F);
                    level.playSound(null, center.x, center.y + 18.0D, center.z, SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 5.5F, 0.50F + progress * 0.45F);
                }
                if (age == 42) {
                    level.playSound(null, center.x, center.y + skyHeight * 0.6D, center.z, SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 7.2F, 0.40F);
                    level.playSound(null, center.x, center.y + skyHeight * 0.6D, center.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 6.8F, 0.35F);
                }
                if (age % 2 == 0) {
                    AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.SNOWFLAKE, center.x, center.y + 18.0D, center.z, 40, 42.0D, 16.0D, 42.0D, 0.16D);
                    AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ICY_FOG, center.x, center.y + skyHeight - 4.0D, center.z, 18, 42.0D, 6.0D, 42.0D, 0.06D);
                }
                return true;
            }

            if (age == 58) {
                sendShake(level, center, 2.55F);
                level.playSound(null, center.x, center.y + 2.0D, center.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 9.0F, 0.42F);
                level.playSound(null, center.x, center.y + 2.0D, center.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 9.5F, 0.30F);
                level.playSound(null, center.x, center.y + 2.0D, center.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 9.0F, 0.36F);
                level.playSound(null, center.x, center.y + 2.0D, center.z, SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 8.0F, 0.38F);

                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.FLASH, center.x, center.y + 3.0D, center.z, 14, 14.0D, 6.0D, 14.0D, 0.0D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.SNOWFLAKE, center.x, center.y + 5.0D, center.z, 160, 38.0D, 10.0D, 38.0D, 0.44D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.SNOW_DUST, center.x, center.y + 4.0D, center.z, 120, 36.0D, 8.0D, 36.0D, 0.42D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.ITEM_SNOWBALL, center.x, center.y + 4.0D, center.z, 100, 36.0D, 8.0D, 36.0D, 0.46D);

                launchTerrainWave(level, dragonId, ownerId, center, DragonUltimateEntity.ELEMENT_ICE);

                DamageSource source = buildDamageSource(level, dragonId, ownerId);
                for (LivingEntity target : collectTargets(level, dragonId, ownerId, protectedIds, center, radius)) {
                    target.invulnerableTime = 0;
                    target.hurt(source, damage);
                    if (target.canFreeze()) {
                        target.setTicksFrozen(target.getTicksRequiredToFreeze() + 500);
                    }
                    target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 700, 5));
                    target.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 500, 3));
                    target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 500, 2));
                    Vec3 push = target.getBoundingBox().getCenter().subtract(center);
                    Vec3 horiz = new Vec3(push.x, 0.0D, push.z);
                    horiz = horiz.lengthSqr() > 1.0E-4D ? horiz.normalize() : new Vec3(1.0D, 0.0D, 0.0D);
                    target.push(horiz.x * 2.2D, 0.85D, horiz.z * 2.2D);
                    target.hurtMarked = true;
                }
                return true;
            }

            if (age == 61) {
                eruptSpikeRing(radius * 0.22D, 10, 18.0F, 24.0F, 2.15F, 130);
            } else if (age == 69) {
                eruptSpikeRing(radius * 0.44D, 14, 22.0F, 29.0F, 2.50F, 125);
            } else if (age == 77) {
                eruptSpikeRing(radius * 0.66D, 18, 25.0F, 33.0F, 2.80F, 118);
            } else if (age == 86) {
                eruptSpikeRing(radius * 0.88D, 22, 28.0F, 38.0F, 3.10F, 110);
            }

            if (age % 5 == 0 && age <= 190) {
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.SNOWFLAKE, center.x, center.y + 12.0D, center.z, 36, 44.0D, 14.0D, 44.0D, 0.14D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.SNOW_DUST, center.x, center.y + 4.0D, center.z, 24, 42.0D, 6.0D, 42.0D, 0.08D);
            }

            return age < 210;
        }

        private void eruptSpikeRing(double ringRadius, int count, float minH, float maxH, float baseRad, int spireDuration) {
            RandomSource rand = level.random;
            sendShake(level, center, 1.05F);
            level.playSound(null, center.x, center.y + 2.0D, center.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 7.2F, 0.36F + rand.nextFloat() * 0.12F);
            level.playSound(null, center.x, center.y + 2.0D, center.z, SoundEvents.BASALT_BREAK, SoundSource.PLAYERS, 6.8F, 0.40F);

            double phaseOffset = rand.nextDouble() * Mth.TWO_PI;
            for (int i = 0; i < count; i++) {
                double a = phaseOffset + (Mth.TWO_PI * i) / count + (rand.nextDouble() - 0.5D) * 0.14D;
                double px = center.x + Math.cos(a) * ringRadius;
                double pz = center.z + Math.sin(a) * ringRadius;
                double py = SpellEffects.findSurfaceY(level, px, center.y, pz, 16, 22);
                float h = Mth.lerp(rand.nextFloat(), minH, maxH);
                float yaw = (float) (Math.toDegrees(Math.atan2(-Math.cos(a), Math.sin(a)))) + (rand.nextFloat() - 0.5F) * 24.0F;
                float tilt = 10.0F + rand.nextFloat() * 14.0F;

                AbstractPrimitiveDragonSpell.spawnGroundSpire(
                        level, new Vec3(px, py, pz), DragonLanceEntity.ELEMENT_ICE,
                        h, baseRad, yaw, tilt, spireDuration
                );
                if (i % 2 == 0) {
                    AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.ITEM_SNOWBALL, px, py + 1.4D, pz, 8, 1.8D, 1.4D, 1.8D, 0.25D);
                }
            }

            DamageSource source = buildDamageSource(level, dragonId, ownerId);
            for (LivingEntity target : collectTargets(level, dragonId, ownerId, protectedIds, center, ringRadius + 5.0D)) {
                Vec3 tc = target.getBoundingBox().getCenter();
                double horizDist = Math.hypot(tc.x - center.x, tc.z - center.z);
                if (Math.abs(horizDist - ringRadius) <= 5.5D) {
                    target.hurt(source, damage * 0.14F);
                    if (target.canFreeze()) {
                        target.setTicksFrozen(target.getTicksRequiredToFreeze() + 220);
                    }
                    target.push(0.0D, 0.75D, 0.0D);
                    target.hurtMarked = true;
                }
            }
        }
    }

    public static final class HeavensRuinSequence extends Sequence {
        private final float skyHeight;

        public HeavensRuinSequence(
                ServerLevel level,
                UUID dragonId,
                UUID ownerId,
                Set<UUID> protectedIds,
                Vec3 groundCenter,
                float skyHeight,
                double radius,
                float damage
        ) {
            super(level, dragonId, ownerId, protectedIds, groundCenter, radius, damage);
            this.skyHeight = skyHeight;
        }

        private void strikeVolumetricSkyBolt(Vec3 skyStart, Vec3 groundHit, float thickness, int duration, int branches, float boltDmg, double shaftRadius) {
            AbstractPrimitiveDragonSpell.spawnLightningBolt(level, skyStart, groundHit, thickness, duration, branches);
            DamageSource source = buildDamageSource(level, dragonId, ownerId);
            Set<UUID> hitSet = new HashSet<>(protectedIds);
            SpellEffects.dealSegmentDamage(
                    level, dragonId, ownerId, protectedIds, skyStart, groundHit, shaftRadius, boltDmg, source, hitSet,
                    target -> {
                        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
                        target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0));
                    }
            );
            SpellEffects.dealAoE(
                    level, dragonId, ownerId, groundHit, shaftRadius * 1.8D, boltDmg * 0.85F, 0.30D, 0.85D, 0.65D, source, hitSet,
                    target -> target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2))
            );
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            RandomSource rand = level.random;

            if (age < 64) {
                float progress = age / 64.0F;
                if (age % 4 == 0) {
                    sendShake(level, center, 0.25F + progress * 1.45F);
                }
                if (age % 6 == 2) {
                    double ringDist = radius * Mth.lerp(progress, 0.92D, 0.16D);
                    int bolts = progress > 0.55F ? 4 : 2;
                    for (int i = 0; i < bolts; i++) {
                        double a = rand.nextDouble() * Mth.TWO_PI;
                        double tx = center.x + Math.cos(a) * ringDist;
                        double tz = center.z + Math.sin(a) * ringDist;
                        double ty = SpellEffects.findSurfaceY(level, tx, center.y, tz, 14, 20);
                        Vec3 skyStart = new Vec3(
                                center.x + Math.cos(a + 0.35D) * (ringDist * 1.08D),
                                center.y + skyHeight,
                                center.z + Math.sin(a + 0.35D) * (ringDist * 1.08D)
                        );
                        strikeVolumetricSkyBolt(
                                skyStart, new Vec3(tx, ty, tz),
                                0.42F + progress * 0.28F, 12, 4,
                                damage * 0.08F, 2.4D + progress * 1.0D
                        );
                    }
                    level.playSound(null, center.x, center.y + 8.0D, center.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 6.2F, 0.66F + progress * 0.45F);
                    level.playSound(null, center.x, center.y + 4.0D, center.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 5.2F, 0.80F + progress * 0.35F);
                }
                if (age % 12 == 1) {
                    level.playSound(null, center.x, center.y + 20.0D, center.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 5.8F, 0.48F + progress * 0.85F);
                }
                if (age % 2 == 0) {
                    AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRICITY, center.x, center.y + 16.0D, center.z, 24, 34.0D, 16.0D, 34.0D, 0.20D);
                    AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRIC_SPARKS, center.x, center.y + 16.0D, center.z, 20, 34.0D, 16.0D, 34.0D, 0.24D);
                }
                return true;
            }

            if (age == 64) {
                sendShake(level, center, 2.75F);
                level.playSound(null, center.x, center.y + 6.0D, center.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 9.5F, 0.34F);
                level.playSound(null, center.x, center.y + 6.0D, center.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 10.0F, 0.40F);
                level.playSound(null, center.x, center.y + 6.0D, center.z, SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 9.0F, 0.36F);
                level.playSound(null, center.x, center.y + 6.0D, center.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 9.0F, 0.28F);

                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.FLASH, center.x, center.y + 6.0D, center.z, 16, 14.0D, 16.0D, 14.0D, 0.0D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 5.0D, center.z, 20, 22.0D, 12.0D, 22.0D, 0.0D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRICITY, center.x, center.y + 6.0D, center.z, 130, 38.0D, 14.0D, 38.0D, 0.48D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRIC_SPARKS, center.x, center.y + 6.0D, center.z, 120, 38.0D, 14.0D, 38.0D, 0.56D);

                launchTerrainWave(level, dragonId, ownerId, center, DragonUltimateEntity.ELEMENT_LIGHTNING);

                DamageSource source = buildDamageSource(level, dragonId, ownerId);
                Set<UUID> hitSet = new HashSet<>();
                Vec3 pillarTop = center.add(0.0D, skyHeight + 46.0D, 0.0D);
                List<LivingEntity> targets = new ArrayList<>(collectTargets(level, dragonId, ownerId, protectedIds, center, radius));
                targets.addAll(SpellEffects.collectTargetsAlongSegment(level, dragonId, ownerId, protectedIds, center, pillarTop, 13.0D));

                for (LivingEntity target : targets) {
                    if (!hitSet.add(target.getUUID())) {
                        continue;
                    }
                    target.invulnerableTime = 0;
                    target.hurt(source, damage);
                    target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 180, 4));
                    target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 260, 0));
                    Vec3 push = target.getBoundingBox().getCenter().subtract(center);
                    Vec3 horiz = new Vec3(push.x, 0.0D, push.z);
                    horiz = horiz.lengthSqr() > 1.0E-4D ? horiz.normalize() : new Vec3(1.0D, 0.0D, 0.0D);
                    target.push(horiz.x * 2.9D, 1.15D, horiz.z * 2.9D);
                    target.hurtMarked = true;
                }
                return true;
            }

            if (age == 76 || age == 88 || age == 100 || age == 114) {
                float waveFrac = (age - 76) / 38.0F;
                sendShake(level, center, 1.45F - waveFrac * 0.65F);
                level.playSound(null, center.x, center.y + 4.0D, center.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 7.5F, 0.52F + waveFrac * 0.22F);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRIC_SPARKS, center.x, center.y + 3.0D, center.z, 60, 42.0D, 8.0D, 42.0D, 0.34D);

                double ringDist = radius * Mth.lerp(waveFrac, 0.32D, 0.88D);
                for (int i = 0; i < 4; i++) {
                    double a = (Mth.TWO_PI * i) / 4.0D + rand.nextDouble() * 0.55D;
                    double tx = center.x + Math.cos(a) * ringDist;
                    double tz = center.z + Math.sin(a) * ringDist;
                    double ty = SpellEffects.findSurfaceY(level, tx, center.y, tz, 14, 24);
                    Vec3 skyStart = new Vec3(tx + (rand.nextDouble() - 0.5D) * 6.0D, center.y + skyHeight, tz + (rand.nextDouble() - 0.5D) * 6.0D);
                    strikeVolumetricSkyBolt(skyStart, new Vec3(tx, ty, tz), 0.46F, 12, 4, damage * 0.14F, 2.8D);
                }
            }

            if (age % 5 == 0 && age <= 190) {
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRICITY, center.x, center.y + 14.0D, center.z, 22, 28.0D, 22.0D, 28.0D, 0.18D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, SpellVfx.VIOLET_SPARKS, center.x, center.y + 6.0D, center.z, 18, 36.0D, 8.0D, 36.0D, 0.14D);
            }

            return age < 210;
        }
    }

    private static final class TerrainWave extends SpellEffects.ActiveEffect {
        private final int centerX;
        private final int centerY;
        private final int centerZ;
        private final int element;
        private final double scale;
        private final int coreRadius;
        private final int coreDepth;
        private final int outerRadius;
        private final int seed;
        private final long[] columns;
        private int cursor = 0;

        TerrainWave(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 center, int element, double scale) {
            super(level, dragonId, ownerId);
            this.centerX = Mth.floor(center.x);
            this.centerY = Mth.floor(center.y);
            this.centerZ = Mth.floor(center.z);
            this.element = element;
            this.scale = scale;
            this.seed = level.random.nextInt();

            if (element == DragonUltimateEntity.ELEMENT_FIRE) {
                this.coreRadius = Mth.clamp((int) Math.round(38.0D * scale), 4, 72);
                this.coreDepth = Mth.clamp((int) Math.round(20.0D * scale), 3, 36);
                this.outerRadius = Mth.clamp((int) Math.round(62.0D * scale), 6, 98);
            } else if (element == DragonUltimateEntity.ELEMENT_ICE) {
                this.coreRadius = Mth.clamp((int) Math.round(28.0D * scale), 4, 56);
                this.coreDepth = Mth.clamp((int) Math.round(12.0D * scale), 3, 24);
                this.outerRadius = Mth.clamp((int) Math.round(66.0D * scale), 6, 102);
            } else {
                this.coreRadius = Mth.clamp((int) Math.round(32.0D * scale), 4, 64);
                this.coreDepth = Mth.clamp((int) Math.round(24.0D * scale), 4, 42);
                this.outerRadius = Mth.clamp((int) Math.round(64.0D * scale), 6, 100);
            }

            int r = this.outerRadius;
            int rSq = r * r;
            int count = 0;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dz * dz <= rSq) {
                        count++;
                    }
                }
            }
            long[] packed = new long[count];
            int idx = 0;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    int dSq = dx * dx + dz * dz;
                    if (dSq <= rSq) {
                        packed[idx++] = ((long) dSq << 20) | ((long) (dx + 256) << 10) | (long) (dz + 256);
                    }
                }
            }
            Arrays.sort(packed);
            this.columns = packed;
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            if (cursor >= columns.length || !level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
                return false;
            }

            int edits = 0;
            int minY = level.getMinBuildHeight() + 2;
            int maxY = level.getMaxBuildHeight() - 2;
            BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
            double lastDist = 0.0D;

            while (cursor < columns.length && edits < MAX_BLOCK_EDITS_PER_TICK) {
                long key = columns[cursor++];
                int dx = (int) ((key >>> 10) & 0x3FFL) - 256;
                int dz = (int) (key & 0x3FFL) - 256;
                double dist = Math.sqrt((double) (key >>> 20));
                lastDist = dist;

                int bx = centerX + dx;
                int bz = centerZ + dz;
                mpos.set(bx, centerY, bz);
                if (!level.isLoaded(mpos)) {
                    continue;
                }

                if (element == DragonUltimateEntity.ELEMENT_FIRE) {
                    edits += processFireColumn(bx, bz, dist, minY, maxY, mpos);
                } else if (element == DragonUltimateEntity.ELEMENT_ICE) {
                    edits += processIceColumn(bx, bz, dist, minY, maxY, mpos);
                } else {
                    edits += processLightningColumn(bx, bz, dx, dz, dist, minY, maxY, mpos);
                }
            }

            if (age % 6 == 0 && edits > 0 && lastDist > 2.0D) {
                double frac = Mth.clamp(lastDist / Math.max(1.0D, outerRadius), 0.0D, 1.0D);
                sendShake(level, new Vec3(centerX, centerY, centerZ), (float) (0.75D * (1.0D - frac * 0.65D)));
                RandomSource rand = level.random;
                for (int i = 0; i < 6; i++) {
                    double a = rand.nextDouble() * Mth.TWO_PI;
                    double px = centerX + Math.cos(a) * lastDist;
                    double pz = centerZ + Math.sin(a) * lastDist;
                    double py = SpellEffects.findSurfaceY(level, px, centerY, pz, 12, 24);
                    if (element == DragonUltimateEntity.ELEMENT_FIRE) {
                        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.EMBERS, px, py + 0.6D, pz, 5, 1.2D, 1.0D, 1.2D, 0.20D);
                    } else if (element == DragonUltimateEntity.ELEMENT_ICE) {
                        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.SNOWFLAKE, px, py + 0.8D, pz, 6, 1.4D, 1.0D, 1.4D, 0.16D);
                    } else {
                        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRIC_SPARKS, px, py + 0.8D, pz, 6, 1.4D, 1.2D, 1.4D, 0.22D);
                    }
                }
            }

            return cursor < columns.length;
        }

        private int processFireColumn(int bx, int bz, double dist, int minY, int maxY, BlockPos.MutableBlockPos mpos) {
            int edits = 0;
            double n1 = hash01(bx, bz, seed);
            double n2 = hash01(bx >> 1, bz >> 1, seed ^ 0x51A7);
            double jitterR = coreRadius * (0.90D + 0.20D * n2);
            int surfY = Math.min(maxY, level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) - 1);

            if (dist <= jitterR) {
                double norm = dist / Math.max(1.0D, jitterR);
                double bowl = Math.max(0.0D, 1.0D - norm * norm);
                int depth = Math.max(1, (int) Math.round(coreDepth * bowl * (0.85D + 0.30D * n1)));
                int carveUp = (int) Math.round(24.0D * scale * Math.sqrt(bowl));
                int topY = Math.min(surfY, Math.min(maxY, centerY + carveUp));
                int floorY = Math.max(minY, centerY - depth);

                for (int y = topY; y >= floorY; y--) {
                    mpos.set(bx, y, bz);
                    BlockState state = level.getBlockState(mpos);
                    if (canDestroy(level, mpos, state)) {
                        level.setBlock(mpos, Blocks.AIR.defaultBlockState(), BULK_FLAGS);
                        edits++;
                    }
                }

                int bedY = floorY - 1;
                if (bedY >= minY) {
                    mpos.set(bx, bedY, bz);
                    BlockState bed = level.getBlockState(mpos);
                    if (!bed.isAir() && canDestroy(level, mpos, bed)) {
                        BlockState replacement;
                        if (norm < 0.30D && n1 > 0.56D) {
                            replacement = Blocks.LAVA.defaultBlockState();
                        } else if (norm < 0.58D && n1 > 0.32D) {
                            replacement = Blocks.MAGMA_BLOCK.defaultBlockState();
                        } else if (n1 > 0.55D) {
                            replacement = Blocks.BASALT.defaultBlockState();
                        } else if (n1 > 0.25D) {
                            replacement = Blocks.BLACKSTONE.defaultBlockState();
                        } else {
                            replacement = Blocks.NETHERRACK.defaultBlockState();
                        }
                        level.setBlock(mpos, replacement, BULK_FLAGS);
                        edits++;

                        if (!replacement.is(Blocks.LAVA) && n2 > 0.64D && floorY <= maxY) {
                            mpos.set(bx, floorY, bz);
                            if (level.getBlockState(mpos).isAir()) {
                                level.setBlock(mpos, Blocks.FIRE.defaultBlockState(), Block.UPDATE_CLIENTS);
                                edits++;
                            }
                        }
                    }
                }
                return edits;
            }

            double rimSpan = Math.max(1.0D, outerRadius - jitterR);
            double rimNorm = Mth.clamp((dist - jitterR) / rimSpan, 0.0D, 1.0D);
            if (n1 < rimNorm * 0.55D) {
                return 0;
            }

            int stopY = Math.max(minY, centerY - 18);
            int topSolidY = -1;
            for (int y = Math.min(surfY, centerY + 26); y >= stopY; y--) {
                mpos.set(bx, y, bz);
                BlockState state = level.getBlockState(mpos);
                if (state.isAir()) {
                    continue;
                }
                if (state.getDestroySpeed(level, mpos) < 0.0F) {
                    break;
                }
                if (state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS) || state.canBeReplaced()
                        || state.is(Blocks.WATER) || state.is(Blocks.SNOW) || (rimNorm < 0.45D && state.is(BlockTags.LOGS))) {
                    level.setBlock(mpos, Blocks.AIR.defaultBlockState(), BULK_FLAGS);
                    edits++;
                    continue;
                }
                topSolidY = y;
                break;
            }

            if (topSolidY >= minY) {
                mpos.set(bx, topSolidY, bz);
                BlockState topState = level.getBlockState(mpos);
                if (canDestroy(level, mpos, topState) && !topState.hasBlockEntity()) {
                    if (rimNorm < 0.48D) {
                        BlockState scorch = n2 > 0.68D ? Blocks.MAGMA_BLOCK.defaultBlockState()
                                : (n2 > 0.30D ? Blocks.BASALT.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState());
                        level.setBlock(mpos, scorch, BULK_FLAGS);
                        edits++;
                    } else if (n2 > 0.42D) {
                        level.setBlock(mpos, n1 > 0.60D ? Blocks.BASALT.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState(), BULK_FLAGS);
                        edits++;
                    }
                }
                int fireY = topSolidY + 1;
                if (fireY <= maxY && n2 > (0.58D + rimNorm * 0.28D)) {
                    mpos.set(bx, fireY, bz);
                    if (level.getBlockState(mpos).isAir() && BaseFireBlock.canBePlacedAt(level, mpos, Direction.UP)) {
                        level.setBlock(mpos, BaseFireBlock.getState(level, mpos), Block.UPDATE_CLIENTS);
                        edits++;
                    }
                }
            }
            return edits;
        }

        private int processIceColumn(int bx, int bz, double dist, int minY, int maxY, BlockPos.MutableBlockPos mpos) {
            int edits = 0;
            double n1 = hash01(bx, bz, seed);
            double n2 = hash01(bx >> 1, bz >> 1, seed ^ 0x3C9F);
            double shatterR = coreRadius * (0.90D + 0.20D * n2);
            int surfY = Math.min(maxY, level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) - 1);

            if (dist <= shatterR) {
                double norm = dist / Math.max(1.0D, shatterR);
                double bowl = Math.max(0.0D, 1.0D - norm * norm);
                int depth = Math.max(1, (int) Math.round(coreDepth * bowl * (0.85D + 0.30D * n1)));
                int carveUp = (int) Math.round(20.0D * scale * Math.sqrt(bowl));
                int topY = Math.min(surfY, Math.min(maxY, centerY + carveUp));
                int floorY = Math.max(minY, centerY - depth);

                for (int y = topY; y >= floorY; y--) {
                    mpos.set(bx, y, bz);
                    BlockState state = level.getBlockState(mpos);
                    if (canDestroy(level, mpos, state)) {
                        level.setBlock(mpos, Blocks.AIR.defaultBlockState(), BULK_FLAGS);
                        edits++;
                    }
                }

                int bedY = floorY - 1;
                if (bedY >= minY) {
                    mpos.set(bx, bedY, bz);
                    BlockState bed = level.getBlockState(mpos);
                    if (!bed.isAir() && canDestroy(level, mpos, bed)) {
                        BlockState iceBed = norm < 0.45D
                                ? (n1 > 0.38D ? Blocks.BLUE_ICE.defaultBlockState() : Blocks.PACKED_ICE.defaultBlockState())
                                : (n1 > 0.45D ? Blocks.PACKED_ICE.defaultBlockState() : Blocks.SNOW_BLOCK.defaultBlockState());
                        level.setBlock(mpos, iceBed, BULK_FLAGS);
                        edits++;

                        if (norm > 0.42D && n1 > 0.945D) {
                            int spireH = 3 + (int) (n2 * 6.0D * Math.min(1.6D, scale));
                            BlockState spireState = n2 > 0.50D ? Blocks.BLUE_ICE.defaultBlockState() : Blocks.PACKED_ICE.defaultBlockState();
                            for (int sy = 0; sy < spireH && floorY + sy <= maxY; sy++) {
                                mpos.set(bx, floorY + sy, bz);
                                BlockState cur = level.getBlockState(mpos);
                                if (cur.isAir() || cur.canBeReplaced()) {
                                    level.setBlock(mpos, spireState, BULK_FLAGS);
                                    edits++;
                                }
                            }
                        } else if (floorY <= maxY && n2 > 0.45D) {
                            mpos.set(bx, floorY, bz);
                            if (level.getBlockState(mpos).isAir()) {
                                int layers = 1 + (int) (n1 * 4.0D);
                                level.setBlock(mpos, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, Mth.clamp(layers, 1, 5)), BULK_FLAGS);
                                edits++;
                            }
                        }
                    }
                }
                return edits;
            }

            double outerNorm = Mth.clamp((dist - shatterR) / Math.max(1.0D, outerRadius - shatterR), 0.0D, 1.0D);
            if (n1 < outerNorm * 0.42D) {
                return 0;
            }

            int stopY = Math.max(minY, centerY - 24);
            int topSurfaceY = -1;
            for (int y = Math.min(surfY, centerY + 28); y >= stopY; y--) {
                mpos.set(bx, y, bz);
                BlockState state = level.getBlockState(mpos);
                if (state.isAir() || state.is(Blocks.SNOW)) {
                    continue;
                }
                if (state.is(Blocks.FIRE)) {
                    level.setBlock(mpos, Blocks.AIR.defaultBlockState(), BULK_FLAGS);
                    edits++;
                    continue;
                }
                if (state.is(Blocks.WATER)) {
                    int freezeDepth = outerNorm < 0.50D ? 3 : 2;
                    BlockState frozen = outerNorm < 0.45D ? Blocks.PACKED_ICE.defaultBlockState() : Blocks.ICE.defaultBlockState();
                    for (int fy = 0; fy < freezeDepth && y - fy >= minY; fy++) {
                        mpos.set(bx, y - fy, bz);
                        if (level.getBlockState(mpos).is(Blocks.WATER)) {
                            level.setBlock(mpos, frozen, BULK_FLAGS);
                            edits++;
                        } else {
                            break;
                        }
                    }
                    return edits;
                }
                if (state.is(Blocks.LAVA)) {
                    level.setBlock(mpos, state.getFluidState().isSource() ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.BASALT.defaultBlockState(), BULK_FLAGS);
                    return edits + 1;
                }
                if (state.getDestroySpeed(level, mpos) < 0.0F) {
                    break;
                }
                if (state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS) || state.canBeReplaced()) {
                    if (outerNorm < 0.55D) {
                        level.setBlock(mpos, n2 > 0.78D ? Blocks.PACKED_ICE.defaultBlockState() : Blocks.AIR.defaultBlockState(), BULK_FLAGS);
                        edits++;
                        if (n2 > 0.78D) {
                            return edits;
                        }
                        continue;
                    }
                }
                topSurfaceY = y;
                break;
            }

            if (topSurfaceY >= minY) {
                mpos.set(bx, topSurfaceY, bz);
                BlockState topState = level.getBlockState(mpos);
                if (canDestroy(level, mpos, topState) && !topState.hasBlockEntity() && !topState.is(BlockTags.LOGS)) {
                    if (outerNorm < 0.55D) {
                        BlockState frozen = n2 > 0.65D ? Blocks.BLUE_ICE.defaultBlockState()
                                : (n2 > 0.25D ? Blocks.PACKED_ICE.defaultBlockState() : Blocks.SNOW_BLOCK.defaultBlockState());
                        level.setBlock(mpos, frozen, BULK_FLAGS);
                        edits++;
                    } else if (n2 > 0.35D) {
                        level.setBlock(mpos, n1 > 0.62D ? Blocks.PACKED_ICE.defaultBlockState() : Blocks.SNOW_BLOCK.defaultBlockState(), BULK_FLAGS);
                        edits++;
                    }
                }
                int snowY = topSurfaceY + 1;
                if (snowY <= maxY) {
                    mpos.set(bx, snowY, bz);
                    BlockState above = level.getBlockState(mpos);
                    if (above.isAir() || above.is(Blocks.SNOW)) {
                        int layers = Mth.clamp(1 + (int) ((1.0D - outerNorm) * 4.0D * n1 + 0.5D), 1, 5);
                        level.setBlock(mpos, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers), BULK_FLAGS);
                        edits++;
                    }
                }
            }
            return edits;
        }

        private int processLightningColumn(int bx, int bz, int dx, int dz, double dist, int minY, int maxY, BlockPos.MutableBlockPos mpos) {
            int edits = 0;
            double n1 = hash01(bx, bz, seed);
            double n2 = hash01(bx >> 1, bz >> 1, seed ^ 0x7A21);
            double vapR = coreRadius * (0.90D + 0.20D * n2);
            int surfY = Math.min(maxY, level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) - 1);

            if (dist <= vapR) {
                double norm = dist / Math.max(1.0D, vapR);
                double shaft = Math.max(0.0D, 1.0D - norm * norm * norm);
                int depth = Math.max(2, (int) Math.round(coreDepth * shaft * (0.85D + 0.30D * n1)));
                int carveUp = (int) Math.round(34.0D * scale * Math.sqrt(Math.max(0.0D, 1.0D - norm * norm)));
                int topY = Math.min(surfY, Math.min(maxY, centerY + carveUp));
                int floorY = Math.max(minY, centerY - depth);

                for (int y = topY; y >= floorY; y--) {
                    mpos.set(bx, y, bz);
                    BlockState state = level.getBlockState(mpos);
                    if (canDestroy(level, mpos, state)) {
                        level.setBlock(mpos, Blocks.AIR.defaultBlockState(), BULK_FLAGS);
                        edits++;
                    }
                }

                int bedY = floorY - 1;
                if (bedY >= minY) {
                    mpos.set(bx, bedY, bz);
                    BlockState bed = level.getBlockState(mpos);
                    if (!bed.isAir() && canDestroy(level, mpos, bed)) {
                        BlockState fused;
                        if (norm < 0.36D && n1 > 0.58D) {
                            fused = Blocks.OBSIDIAN.defaultBlockState();
                        } else if (n1 > 0.52D) {
                            fused = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
                        } else if (n1 > 0.24D) {
                            fused = Blocks.BLACKSTONE.defaultBlockState();
                        } else {
                            fused = Blocks.TUFF.defaultBlockState();
                        }
                        level.setBlock(mpos, fused, BULK_FLAGS);
                        edits++;

                        if (n2 > 0.84D && floorY <= maxY) {
                            mpos.set(bx, floorY, bz);
                            if (level.getBlockState(mpos).isAir()) {
                                level.setBlock(mpos, Blocks.FIRE.defaultBlockState(), Block.UPDATE_CLIENTS);
                                edits++;
                            }
                        }
                    }
                }
                return edits;
            }

            double outerSpan = Math.max(1.0D, outerRadius - vapR);
            double outerNorm = Mth.clamp((dist - vapR) / outerSpan, 0.0D, 1.0D);
            double angle = Math.atan2(dz, dx) + Math.sin(dist * 0.24D + seed * 0.001D) * 0.20D;
            boolean inTrench = Math.abs(Math.sin(angle * 3.5D)) < 0.145D;

            if (!inTrench && n1 < outerNorm * 0.52D) {
                return 0;
            }

            int startY = Math.min(surfY, centerY + 28);
            int stopY = Math.max(minY, centerY - 22);
            int topSolidY = -1;
            for (int y = startY; y >= stopY; y--) {
                mpos.set(bx, y, bz);
                BlockState state = level.getBlockState(mpos);
                if (state.isAir()) {
                    continue;
                }
                if (state.getDestroySpeed(level, mpos) < 0.0F) {
                    break;
                }
                if (state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS) || state.canBeReplaced()
                        || state.is(Blocks.WATER) || state.is(Blocks.SNOW) || ((inTrench || outerNorm < 0.45D) && state.is(BlockTags.LOGS))) {
                    level.setBlock(mpos, Blocks.AIR.defaultBlockState(), BULK_FLAGS);
                    edits++;
                    continue;
                }
                topSolidY = y;
                break;
            }

            if (topSolidY < minY) {
                return edits;
            }

            int stripDepth = inTrench
                    ? Math.max(2, (int) Math.round((8.5D - 4.5D * outerNorm) * Math.min(1.6D, scale)))
                    : (outerNorm < 0.60D ? Math.max(1, (int) Math.round((3.0D * (1.0D - outerNorm)) * Math.min(1.5D, scale))) : 0);

            int floorY = Math.max(minY, topSolidY - stripDepth + 1);
            for (int y = topSolidY; y >= floorY && stripDepth > 0; y--) {
                mpos.set(bx, y, bz);
                BlockState state = level.getBlockState(mpos);
                if (canDestroy(level, mpos, state)) {
                    level.setBlock(mpos, Blocks.AIR.defaultBlockState(), BULK_FLAGS);
                    edits++;
                }
            }

            int scarY = stripDepth > 0 ? floorY - 1 : topSolidY;
            if (scarY >= minY) {
                mpos.set(bx, scarY, bz);
                BlockState scarState = level.getBlockState(mpos);
                if (canDestroy(level, mpos, scarState) && !scarState.hasBlockEntity()) {
                    BlockState replacement;
                    if (inTrench && n2 > 0.62D) {
                        replacement = Blocks.OBSIDIAN.defaultBlockState();
                    } else if (n2 > 0.55D) {
                        replacement = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
                    } else if (n2 > 0.25D) {
                        replacement = Blocks.BLACKSTONE.defaultBlockState();
                    } else {
                        replacement = Blocks.GRAVEL.defaultBlockState();
                    }
                    level.setBlock(mpos, replacement, BULK_FLAGS);
                    edits++;
                }
                int fireY = scarY + 1;
                if (fireY <= maxY && (inTrench ? n1 > 0.72D : n1 > 0.86D)) {
                    mpos.set(bx, fireY, bz);
                    if (level.getBlockState(mpos).isAir() && BaseFireBlock.canBePlacedAt(level, mpos, Direction.UP)) {
                        level.setBlock(mpos, BaseFireBlock.getState(level, mpos), Block.UPDATE_CLIENTS);
                        edits++;
                    }
                }
            }
            return edits;
        }
    }
}
