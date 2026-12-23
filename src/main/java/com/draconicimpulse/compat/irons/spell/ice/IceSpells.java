package com.draconicimpulse.compat.irons.spell.ice;

import com.draconicimpulse.compat.irons.entity.DragonConstructEntity;
import com.draconicimpulse.compat.irons.entity.DragonLanceEntity;
import com.draconicimpulse.compat.irons.entity.DragonWaveEntity;
import com.draconicimpulse.compat.irons.spell.AbstractPrimitiveDragonSpell;
import com.draconicimpulse.compat.irons.spell.SpellEffects;
import com.draconicimpulse.compat.irons.spell.SpellVfx;
import com.draconicimpulse.entity.DragonMagicCircleEntity;
import com.draconicimpulse.particle.ModParticles;

import io.redspace.ironsspellbooks.util.ParticleHelper;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;

public final class IceSpells {
    private IceSpells() {
    }

    public static void add(SpellEffects.ActiveEffect effect) {
        SpellEffects.add(effect);
    }

    static DamageSource iceDamage(ServerLevel level, @Nullable TamableAnimal dragon, @Nullable Player owner) {
        return SpellEffects.buildDamage(level, dragon, owner, level.damageSources().freeze());
    }

    public static void applyFreeze(LivingEntity target, int addFreezeTicks, int extraFreezeCap, int slowTicks, int slowAmplifier) {
        if (addFreezeTicks > 0 && target.canFreeze()) {
            int maxFreeze = target.getTicksRequiredToFreeze() + extraFreezeCap;
            target.setTicksFrozen(Math.min(maxFreeze, target.getTicksFrozen() + addFreezeTicks));
        }
        if (slowTicks > 0) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slowTicks, slowAmplifier));
        }
    }

    public static void dealAoE(
            ServerLevel level,
            UUID dragonId,
            UUID ownerId,
            Vec3 center,
            double radius,
            float damage,
            int addFreezeTicks,
            int slowTicks,
            int slowAmplifier,
            double knockback
    ) {
        DamageSource source = iceDamage(level, SpellEffects.resolveDragon(level, dragonId), SpellEffects.resolveOwner(level, ownerId));
        SpellEffects.dealAoE(level, dragonId, ownerId, center, radius, damage, 0.30D, knockback, 0.85D, source,
                target -> applyFreeze(target, addFreezeTicks, 100, slowTicks, slowAmplifier));
    }

    public static final class FrostShard extends SpellEffects.ActiveEffect {
        private Vec3 pos;
        private final Vec3 vel;
        private final float scale;
        private final float damage;
        private final int spellLevel;
        private final Set<UUID> hitEntities = new HashSet<>();
        private int remainingPierces = 2;
        private final int lanceEntityId;

        public FrostShard(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 startPos, Vec3 vel,
                          float scale, float damage, int spellLevel) {
            super(level, dragonId, ownerId);
            this.pos = startPos;
            this.vel = vel;
            this.scale = scale;
            this.damage = damage;
            this.spellLevel = spellLevel;
            DragonLanceEntity stake = AbstractPrimitiveDragonSpell.spawnLanceProjectile(
                    level, startPos, vel,
                    DragonLanceEntity.ELEMENT_ICE, DragonLanceEntity.MODE_PROJECTILE,
                    2.0F + 0.85F * scale, 0.17F + 0.08F * scale, 16.0F, 30, false
            );
            this.lanceEntityId = stake.getId();
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            if (age > 26) {
                shatter(pos);
                return false;
            }

            Vec3 next = pos.add(vel);
            double hitRadius = 0.65D + 0.25D * scale;

            if (age % 2 == 0) {
                SpellVfx.iceTrail(level, pos, 0.12D * scale, 2);
            }

            BlockHitResult blockHit = clipBlock(pos, next);
            if (blockHit.getType() != HitResult.Type.MISS) {
                shatter(blockHit.getLocation());
                return false;
            }

            DamageSource source = iceDamage(level, dragon(), owner());
            AABB sweep = new AABB(pos, next).inflate(hitRadius + 0.5D);
            double hitRadiusSq = hitRadius * hitRadius;
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, sweep)) {
                if (!isTarget(target) || SpellEffects.distanceToAabbSegmentSq(target.getBoundingBox(), pos, next) > hitRadiusSq) {
                    continue;
                }
                if (!hitEntities.add(target.getUUID())) {
                    continue;
                }
                target.hurt(source, damage);
                applyFreeze(target, 70 + spellLevel * 12, 80, 70 + spellLevel * 15, 1);
                Vec3 pushDir = vel.normalize();
                target.push(pushDir.x * 0.35D, 0.12D, pushDir.z * 0.35D);
                target.hurtMarked = true;

                Vec3 tc = target.getBoundingBox().getCenter();
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, SpellVfx.PACKED_ICE_SHARDS, tc.x, tc.y, tc.z, 8, 0.32D, 0.32D, 0.32D, 0.18D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, SpellVfx.ICE_SPARKS, tc.x, tc.y, tc.z, 6, 0.30D, 0.30D, 0.30D, 0.14D);
                level.playSound(null, tc.x, tc.y, tc.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.9F, 1.35F);

                remainingPierces--;
                if (remainingPierces <= 0) {
                    shatter(tc);
                    return false;
                }
            }

            pos = next;
            return true;
        }

        private void shatter(Vec3 impact) {
            embedLance(lanceEntityId, impact, 5);
            level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.GLASS_BREAK,
                    ownerId != null ? SoundSource.PLAYERS : SoundSource.HOSTILE, 0.95F, 1.25F + level.random.nextFloat() * 0.2F);
            AbstractPrimitiveDragonSpell.spawnExpandingRing(
                    level, impact, DragonMagicCircleEntity.ELEMENT_ICE, 1.25F + 0.35F * scale, 9, -1
            );
            SpellVfx.iceImpact(level, impact, 1.35D + 0.35D * scale, scale * 0.72F, false);
        }
    }

    public static final class FrostPrison extends SpellEffects.ActiveEffect {
        private static final int TRAP_TICKS = 30;
        private final Vec3 center;
        private final float scale;
        private final float damage;
        private final int spellLevel;
        private final double radius;
        private final Set<UUID> preChilledIds = new HashSet<>();

        public FrostPrison(
                ServerLevel level, UUID dragonId, @Nullable UUID ownerId, Vec3 center,
                float scale, float damage, int spellLevel
        ) {
            super(level, dragonId, ownerId);
            this.center = center;
            this.scale = scale;
            this.damage = damage;
            this.spellLevel = spellLevel;
            this.radius = 3.5D + 0.95D * scale + 0.30D * spellLevel;
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            SoundSource soundSrc = ownerId != null ? SoundSource.PLAYERS : SoundSource.HOSTILE;

            if (age == 1) {
                AbstractPrimitiveDragonSpell.spawnGroundSeal(level, center, DragonMagicCircleEntity.ELEMENT_ICE, (float) (radius * 1.04D), TRAP_TICKS + 6, -1);
                AbstractPrimitiveDragonSpell.spawnExpandingRing(level, center.add(0.0D, 0.14D, 0.0D), DragonMagicCircleEntity.ELEMENT_ICE, (float) (radius * 1.12D), 12, -1);
                level.playSound(null, center.x, center.y + 0.8D, center.z, SoundEvents.GLASS_BREAK, soundSrc, 2.2F, 0.68F);
                level.playSound(null, center.x, center.y + 0.8D, center.z, SoundEvents.AMETHYST_CLUSTER_BREAK, soundSrc, 2.0F, 0.80F);

                int fangs = 8;
                float fangH = 3.2F + 1.1F * scale;
                float fangR = 0.42F + 0.14F * scale;
                for (int i = 0; i < fangs; i++) {
                    double a = (Mth.TWO_PI * i) / fangs;
                    double px = center.x + Math.cos(a) * radius;
                    double pz = center.z + Math.sin(a) * radius;
                    double py = SpellEffects.findSurfaceY(level, px, center.y, pz, 4, 6);
                    Vec3 inward = new Vec3(center.x - px, 0.0D, center.z - pz).normalize();
                    float yaw = DragonMagicCircleEntity.yawFromDirection(inward);
                    AbstractPrimitiveDragonSpell.spawnGroundSpire(
                            level, new Vec3(px, py, pz), DragonLanceEntity.ELEMENT_ICE,
                            fangH * (0.90F + (i % 2) * 0.18F), fangR, yaw, 26.0F, TRAP_TICKS + 2
                    );
                }

                AABB box = new AABB(center, center).inflate(radius + 0.8D, 4.5D, radius + 0.8D);
                double radSq = (radius + 0.4D) * (radius + 0.4D);
                DamageSource source = iceDamage(level, dragon(), owner());
                for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
                    if (!isTarget(target)) {
                        continue;
                    }
                    Vec3 tc = target.getBoundingBox().getCenter();
                    double dx = tc.x - center.x;
                    double dz = tc.z - center.z;
                    if (dx * dx + dz * dz > radSq) {
                        continue;
                    }
                    if (target.getTicksFrozen() >= 20 || target.isFullyFrozen() || target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) {
                        preChilledIds.add(target.getUUID());
                    }
                    target.hurt(source, damage * 0.22F);
                    applyFreeze(target, 95 + spellLevel * 12, 140, TRAP_TICKS + 15, 4);
                }
                SpellVfx.iceImpact(level, center, radius * 0.72D, scale * 0.75F, false);
                return true;
            }

            if (age < TRAP_TICKS) {
                if (age % 3 == 0) {
                    AABB box = new AABB(center, center).inflate(radius + 1.2D, 4.5D, radius + 1.2D);
                    for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
                        if (!isTarget(target)) {
                            continue;
                        }
                        Vec3 tc = target.getBoundingBox().getCenter();
                        double dx = tc.x - center.x;
                        double dz = tc.z - center.z;
                        double dist = Math.hypot(dx, dz);
                        if (dist <= radius + 0.75D) {
                            applyFreeze(target, 18, 140, 22, 4);
                            if (dist > radius * 0.62D) {
                                double pull = 0.48D + 0.08D * scale;
                                target.push((-dx / dist) * pull, 0.02D, (-dz / dist) * pull);
                                target.hurtMarked = true;
                            }
                        }
                    }
                    double a = age * 0.55D;
                    double ox = Math.cos(a) * radius * 0.78D;
                    double oz = Math.sin(a) * radius * 0.78D;
                    AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ModParticles.DRAGON_ICE_MIST.get(),
                            center.x + ox, center.y + 0.25D, center.z + oz, 2, 0.28D, 0.12D, 0.28D, 0.02D);
                    AbstractPrimitiveDragonSpell.sendDraconicParticles(level, SpellVfx.ICE_SPARKS,
                            center.x - ox, center.y + 0.85D, center.z - oz, 2, 0.25D, 0.35D, 0.25D, 0.04D);
                }
                if (age == TRAP_TICKS - 5) {
                    level.playSound(null, center.x, center.y + 0.8D, center.z, SoundEvents.AMETHYST_BLOCK_CHIME, soundSrc, 1.8F, 1.20F);
                }
                return true;
            }

            shatterInward(soundSrc);
            return false;
        }

        private void shatterInward(SoundSource soundSrc) {
            double hitRadius = radius + 0.75D;
            double hitRadiusSq = hitRadius * hitRadius;
            DamageSource source = iceDamage(level, dragon(), owner());
            AABB box = new AABB(center, center).inflate(hitRadius + 1.0D, 5.0D, hitRadius + 1.0D);

            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
                if (!isTarget(target)) {
                    continue;
                }
                Vec3 tc = target.getBoundingBox().getCenter();
                double dx = tc.x - center.x;
                double dz = tc.z - center.z;
                if (dx * dx + dz * dz > hitRadiusSq) {
                    continue;
                }
                boolean bonusChill = preChilledIds.contains(target.getUUID()) || target.isFullyFrozen();
                float finalDmg = damage * (bonusChill ? 1.40F : 1.00F);
                target.invulnerableTime = 0;
                target.hurt(source, finalDmg);
                applyFreeze(target, 140 + spellLevel * 18, 160, 80 + spellLevel * 15, 2);
                double dist = Math.hypot(dx, dz);
                if (dist > 0.35D) {
                    target.push((-dx / dist) * 0.45D, 0.22D, (-dz / dist) * 0.45D);
                    target.hurtMarked = true;
                }
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, SpellVfx.PACKED_ICE_SHARDS, tc.x, tc.y, tc.z, 10, 0.40D, 0.45D, 0.40D, 0.20D);
            }

            for (int i = 0; i < 8; i++) {
                double a = (Mth.TWO_PI * i) / 8.0D;
                double fx = center.x + Math.cos(a) * radius;
                double fz = center.z + Math.sin(a) * radius;
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, (i & 1) == 0 ? SpellVfx.PACKED_ICE_SHARDS : SpellVfx.BLUE_ICE_SHARDS,
                        fx, center.y + 1.1D, fz, 6, 0.28D, 0.65D, 0.28D, 0.24D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, SpellVfx.ICE_SPARKS,
                        fx, center.y + 1.3D, fz, 3, 0.22D, 0.50D, 0.22D, 0.16D);
            }
            level.playSound(null, center.x, center.y + 0.8D, center.z, SoundEvents.GLASS_BREAK, soundSrc, 2.6F, 0.52F);
            level.playSound(null, center.x, center.y + 0.8D, center.z, SoundEvents.AMETHYST_BLOCK_BREAK, soundSrc, 2.2F, 0.75F);
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.FLASH, center.x, center.y + 0.8D, center.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            AbstractPrimitiveDragonSpell.spawnSphereDome(level, center, DragonWaveEntity.ELEMENT_ICE, (float) (radius * 0.96D), 12, true);
            AbstractPrimitiveDragonSpell.spawnExpandingRing(level, center.add(0.0D, 0.16D, 0.0D), DragonMagicCircleEntity.ELEMENT_ICE, (float) (radius * 1.18D), 12, -1);
            SpellVfx.iceImpact(level, center, radius, scale, true);
        }
    }

    public static final class GlacialSpikeLine extends SpellEffects.ActiveEffect {
        private final Vec3 startPos;
        private final Vec3 horizDir;
        private final float scale;
        private final float damage;
        private final int spellLevel;
        private final int totalPillars;
        private int spawnedPillars = 0;
        private double lastY;

        public GlacialSpikeLine(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 startPos, Vec3 horizDir,
                                float scale, float damage, int spellLevel, int totalPillars) {
            super(level, dragonId, ownerId);
            this.startPos = startPos;
            this.horizDir = horizDir.normalize();
            this.scale = scale;
            this.damage = damage;
            this.spellLevel = spellLevel;
            this.totalPillars = totalPillars;
            this.lastY = startPos.y;
        }

        @Override
        public boolean tick(MinecraftServer server) {
            if (age % 2 == 0) {
                spawnedPillars++;
                double spacing = 2.3D + 0.55D * scale;
                double dist = spawnedPillars * spacing;
                double px = startPos.x + horizDir.x * dist;
                double pz = startPos.z + horizDir.z * dist;
                double py = SpellEffects.findSurfaceY(level, px, lastY, pz, 5, 10);
                lastY = py;

                double pillarRadius = 1.6D + 0.55D * scale;
                double pillarHeight = 3.8D + 1.5D * scale + 0.3D * spellLevel;

                level.playSound(null, px, py + 1.0D, pz, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.7F, 0.65F + spawnedPillars * 0.03F);
                level.playSound(null, px, py + 1.0D, pz, SoundEvents.POWDER_SNOW_BREAK, SoundSource.PLAYERS, 1.5F, 0.75F);

                Vec3 pillarBase = new Vec3(px, py, pz);
                float baseYaw = DragonMagicCircleEntity.yawFromDirection(horizDir)
                        + (level.random.nextFloat() - 0.5F) * 52.0F;
                float organicTilt = 8.0F + level.random.nextFloat() * 14.0F;
                AbstractPrimitiveDragonSpell.spawnGroundSpire(
                        level, pillarBase, DragonLanceEntity.ELEMENT_ICE,
                        (float) pillarHeight, (float) (pillarRadius * 0.46D),
                        baseYaw, organicTilt, 30
                );
                AbstractPrimitiveDragonSpell.spawnExpandingRing(
                        level, pillarBase.add(0.0D, 0.08D, 0.0D), DragonMagicCircleEntity.ELEMENT_ICE,
                        (float) (pillarRadius * 0.95D), 12, -1
                );

                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, SpellVfx.PACKED_ICE_SHARDS, px, py + 0.55D, pz, 10, pillarRadius * 0.42D, 0.55D, pillarRadius * 0.42D, 0.22D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, SpellVfx.BLUE_ICE_SHARDS, px, py + 0.45D, pz, 5, pillarRadius * 0.36D, 0.45D, pillarRadius * 0.36D, 0.18D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, SpellVfx.ICE_SPARKS, px, py + pillarHeight * 0.55D, pz, 7, pillarRadius * 0.35D, pillarHeight * 0.35D, pillarRadius * 0.35D, 0.10D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ModParticles.DRAGON_ICE_MIST.get(), px, py + 0.25D, pz, 4, pillarRadius * 0.45D, 0.18D, pillarRadius * 0.45D, 0.05D);

                DamageSource source = iceDamage(level, dragon(), owner());
                AABB hitBox = new AABB(
                        px - pillarRadius, py - 0.8D, pz - pillarRadius,
                        px + pillarRadius, py + pillarHeight + 1.0D, pz + pillarRadius
                );
                for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, hitBox)) {
                    if (!isTarget(target)) {
                        continue;
                    }
                    target.hurt(source, damage);
                    applyFreeze(target, 90 + spellLevel * 15, 100, 80 + spellLevel * 15, 1);
                    double launchY = 0.85D + 0.18D * scale;
                    target.push(horizDir.x * 0.35D, Math.min(1.55D, launchY), horizDir.z * 0.35D);
                    target.hurtMarked = true;
                }

                if (spawnedPillars >= totalPillars) {
                    return false;
                }
            }
            age++;
            return true;
        }
    }

    public static final class PermafrostArmor extends SpellEffects.ActiveEffect {
        private final int duration;

        public PermafrostArmor(ServerLevel level, UUID dragonId, UUID ownerId, int duration) {
            super(level, dragonId, ownerId);
            this.duration = duration;
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            if (age > duration) {
                return false;
            }
            TamableAnimal dragon = dragon();
            if (dragon == null) {
                return false;
            }
            if (age % 30 == 0) {
                float scale = AbstractPrimitiveDragonSpell.getDragonScale(dragon);
                Vec3 chest = AbstractPrimitiveDragonSpell.getDragonChestOrigin(dragon);
                AbstractPrimitiveDragonSpell.spawnExpandingRing(
                        level, chest, DragonMagicCircleEntity.ELEMENT_ICE, 2.4F + 1.1F * scale, 16, dragon.getId()
                );
            }
            if (age % 3 == 0) {
                float scale = AbstractPrimitiveDragonSpell.getDragonScale(dragon);
                Vec3 chest = AbstractPrimitiveDragonSpell.getDragonChestOrigin(dragon);
                double orbitR = 1.65D + 1.05D * scale;
                double baseAngle = age * 0.24D;

                for (int i = 0; i < 6; i++) {
                    double a = baseAngle + (Mth.TWO_PI * i) / 6.0D;
                    double ox = Math.cos(a) * orbitR;
                    double oz = Math.sin(a) * orbitR;
                    double oy = Math.sin(a * 2.0D) * (0.55D * scale);
                    AbstractPrimitiveDragonSpell.sendDraconicParticles(level, (i & 1) == 0 ? ParticleHelper.SNOWFLAKE : SpellVfx.ICE_SPARKS,
                            chest.x + ox, chest.y + oy, chest.z + oz, 1, 0.08D, 0.08D, 0.08D, 0.02D);
                }

                Player owner = owner();
                if (owner != null && owner.isAlive()) {
                    Vec3 op = owner.position().add(0.0D, 0.7D, 0.0D);
                    for (int i = 0; i < 3; i++) {
                        double a = -baseAngle * 1.4D + (Mth.TWO_PI * i) / 3.0D;
                        double rx = op.x + Math.cos(a) * 1.05D;
                        double rz = op.z + Math.sin(a) * 1.05D;
                        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.SNOWFLAKE, rx, op.y + Math.sin(a) * 0.25D, rz, 1, 0.05D, 0.05D, 0.05D, 0.01D);
                    }
                }
            }
            return true;
        }
    }

    public static final class CryoLance extends SpellEffects.ActiveEffect {
        private Vec3 pos;
        private final Vec3 dir;
        private final double speed;
        private final double maxRange;
        private double traveled = 0.0D;
        private final float scale;
        private final float pierceDamage;
        private final float shatterDamage;
        private final int spellLevel;
        private final Set<UUID> pierced = new HashSet<>();
        private final int lanceEntityId;

        public CryoLance(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 startPos, Vec3 dir,
                         float scale, float pierceDamage, float shatterDamage, int spellLevel) {
            super(level, dragonId, ownerId);
            this.pos = startPos;
            this.dir = dir.normalize();
            this.speed = 3.2D + 0.25D * scale;
            this.maxRange = 48.0D + 8.0D * scale + spellLevel * 3.0D;
            this.scale = scale;
            this.pierceDamage = pierceDamage;
            this.shatterDamage = shatterDamage;
            this.spellLevel = spellLevel;
            DragonLanceEntity lance = AbstractPrimitiveDragonSpell.spawnLanceProjectile(
                    level, startPos, this.dir.scale(this.speed),
                    DragonLanceEntity.ELEMENT_ICE, DragonLanceEntity.MODE_PROJECTILE,
                    5.2F + 2.2F * scale, 0.44F + 0.22F * scale, 14.0F, 48, false
            );
            this.lanceEntityId = lance.getId();
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            Vec3 next = pos.add(dir.scale(speed));
            double lanceRadius = 1.15D + 0.45D * scale;

            double sheathSpread = 0.22D * scale;
            Vec3 mid = pos.lerp(next, 0.5D);
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.SNOWFLAKE, pos.x, pos.y, pos.z, 2, sheathSpread, sheathSpread, sheathSpread, 0.02D);
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, SpellVfx.ICE_SPARKS, mid.x, mid.y, mid.z, 3, sheathSpread * 0.65D, sheathSpread * 0.65D, sheathSpread * 0.65D, 0.05D);
            if ((age & 1) == 0) {
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ModParticles.DRAGON_ICE_MIST.get(), pos.x, pos.y, pos.z, 1, sheathSpread * 0.55D, sheathSpread * 0.55D, sheathSpread * 0.55D, 0.015D);
            }

            DamageSource source = iceDamage(level, dragon(), owner());
            AABB sweep = new AABB(pos, next).inflate(lanceRadius + 0.5D);
            double lanceRadiusSq = lanceRadius * lanceRadius;
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, sweep)) {
                if (!isTarget(target) || SpellEffects.distanceToAabbSegmentSq(target.getBoundingBox(), pos, next) > lanceRadiusSq) {
                    continue;
                }
                if (!pierced.add(target.getUUID())) {
                    continue;
                }
                target.hurt(source, pierceDamage);
                applyFreeze(target, 160 + spellLevel * 20, 140, 120 + spellLevel * 20, 2);
                target.push(dir.x * 0.75D, 0.22D, dir.z * 0.75D);
                target.hurtMarked = true;

                Vec3 tc = target.getBoundingBox().getCenter();
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.FLASH, tc.x, tc.y, tc.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, SpellVfx.PACKED_ICE_SHARDS, tc.x, tc.y, tc.z, 14, 0.55D, 0.55D, 0.55D, 0.22D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, SpellVfx.BLUE_ICE_SHARDS, tc.x, tc.y, tc.z, 6, 0.45D, 0.45D, 0.45D, 0.18D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, SpellVfx.ICE_SPARKS, tc.x, tc.y, tc.z, 8, 0.50D, 0.50D, 0.50D, 0.16D);
                level.playSound(null, tc.x, tc.y, tc.z, SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 1.5F, 0.85F);
            }

            BlockHitResult blockHit = clipBlock(pos, next);
            if (blockHit.getType() != HitResult.Type.MISS) {
                shatterDetonate(blockHit.getLocation());
                return false;
            }

            traveled += speed;
            pos = next;
            if (traveled >= maxRange || age > 40) {
                shatterDetonate(pos);
                return false;
            }
            return true;
        }

        private void shatterDetonate(Vec3 impact) {
            embedLance(lanceEntityId, impact, 11);
            double blastRadius = 4.8D + 1.6D * scale + 0.4D * spellLevel;
            dealAoE(level, dragonId, ownerId, impact, blastRadius, shatterDamage,
                    180 + spellLevel * 20, 120 + spellLevel * 20, 2, 0.90D + 0.15D * scale);

            level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 2.8F, 0.55F);
            level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 2.2F, 1.15F);

            AbstractPrimitiveDragonSpell.spawnSphereDome(level, impact, DragonWaveEntity.ELEMENT_ICE, (float) (blastRadius * 0.95D), 16, false);
            AbstractPrimitiveDragonSpell.spawnExpandingRing(level, impact, DragonMagicCircleEntity.ELEMENT_ICE, (float) (blastRadius * 1.15D), 14, -1);

            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.FLASH, impact.x, impact.y, impact.z, 1, 0.2D, 0.2D, 0.2D, 0.0D);
            SpellVfx.iceImpact(level, impact, blastRadius, scale, true);
        }
    }

    public static final class HailstormCurtain extends SpellEffects.ActiveEffect {
        private final Vec3 center;
        private final float scale;
        private final float hailDamage;
        private final int spellLevel;
        private final int duration;

        public HailstormCurtain(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 center,
                                float scale, float hailDamage, int spellLevel, int duration) {
            super(level, dragonId, ownerId);
            this.center = center;
            this.scale = scale;
            this.hailDamage = hailDamage;
            this.spellLevel = spellLevel;
            this.duration = duration;
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            if (age > duration) {
                return false;
            }

            double areaRadius = 8.0D + 2.4D * scale;
            if (age == 1) {
                AbstractPrimitiveDragonSpell.spawnGroundSeal(
                        level, center.add(0.0D, 18.0D + 2.5D * scale, 0.0D),
                        DragonMagicCircleEntity.ELEMENT_ICE, (float) (areaRadius * 0.95D), duration, -1
                );
            }
            if (age % 4 == 0) {
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ICY_FOG,
                        center.x, center.y + 18.0D + 2.5D * scale, center.z, 7, areaRadius * 0.6D, 1.1D, areaRadius * 0.6D, 0.02D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.SNOWFLAKE,
                        center.x, center.y + 8.0D, center.z, 12, areaRadius * 0.65D, 6.0D, areaRadius * 0.65D, 0.06D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ModParticles.DRAGON_ICE_MIST.get(),
                        center.x, center.y + 0.28D, center.z, 6, areaRadius * 0.58D, 0.18D, areaRadius * 0.58D, 0.04D);
            }

            if (age % 4 == 1) {
                RandomSource rand = level.random;
                int count = scale >= 1.5F ? 3 : 2;
                for (int i = 0; i < count; i++) {
                    double angle = rand.nextDouble() * Mth.TWO_PI;
                    double dist = Math.sqrt(rand.nextDouble()) * areaRadius;
                    double tx = center.x + Math.cos(angle) * dist;
                    double tz = center.z + Math.sin(angle) * dist;
                    double spawnHeight = 18.0D + 3.5D * scale + rand.nextDouble() * 5.0D;
                    Vec3 start = new Vec3(tx - 2.5D + rand.nextDouble() * 5.0D, center.y + spawnHeight, tz - 2.5D + rand.nextDouble() * 5.0D);
                    Vec3 target = new Vec3(tx, center.y, tz);
                    Vec3 vel = target.subtract(start).normalize().scale(1.95D + 0.15D * scale);
                    add(new FallingHailstone(level, dragonId, ownerId, start, vel, scale, hailDamage, spellLevel));
                }
            }
            return true;
        }
    }

    public static final class FallingHailstone extends SpellEffects.ActiveEffect {
        private Vec3 pos;
        private final Vec3 vel;
        private final float scale;
        private final float damage;
        private final int spellLevel;
        private final int lanceEntityId;

        public FallingHailstone(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 start, Vec3 vel,
                                float scale, float damage, int spellLevel) {
            super(level, dragonId, ownerId);
            this.pos = start;
            this.vel = vel;
            this.scale = scale;
            this.damage = damage;
            this.spellLevel = spellLevel;
            DragonLanceEntity skySpear = AbstractPrimitiveDragonSpell.spawnLanceProjectile(
                    level, start, vel,
                    DragonLanceEntity.ELEMENT_ICE, DragonLanceEntity.MODE_SKY_FALL,
                    2.6F + 1.15F * scale, 0.24F + 0.11F * scale, 10.0F, 50, false
            );
            this.lanceEntityId = skySpear.getId();
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            if (age > 40) {
                impact(pos);
                return false;
            }
            Vec3 next = pos.add(vel);
            if (age % 2 == 0) {
                SpellVfx.iceTrail(level, pos, 0.18D + 0.10D * scale, 2);
            }

            BlockHitResult blockHit = clipBlock(pos, next);
            if (blockHit.getType() != HitResult.Type.MISS) {
                impact(blockHit.getLocation());
                return false;
            }

            LivingEntity hit = findFirstTarget(pos, next, 0.75D + 0.25D * scale);
            if (hit != null) {
                impact(hit.getBoundingBox().getCenter());
                return false;
            }

            pos = next;
            return true;
        }

        private void impact(Vec3 hitPos) {
            embedLance(lanceEntityId, hitPos, 11);
            double splashRadius = 2.8D + 0.95D * scale;
            dealAoE(level, dragonId, ownerId, hitPos, splashRadius, damage,
                    75 + spellLevel * 10, 70 + spellLevel * 10, 1, 0.45D);
            level.playSound(null, hitPos.x, hitPos.y, hitPos.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.4F, 0.75F + level.random.nextFloat() * 0.3F);
            AbstractPrimitiveDragonSpell.spawnExpandingRing(
                    level, hitPos.add(0.0D, 0.12D, 0.0D), DragonMagicCircleEntity.ELEMENT_ICE, (float) (splashRadius * 0.92D), 12, -1
            );
            SpellVfx.iceImpact(level, hitPos, splashRadius, scale * 0.8F, false);
        }
    }

    public static final class BlizzardWing extends SpellEffects.ActiveEffect {
        private final float tickDamage;
        private final int spellLevel;
        private final int duration;

        public BlizzardWing(ServerLevel level, UUID dragonId, UUID ownerId, float tickDamage, int spellLevel, int duration) {
            super(level, dragonId, ownerId);
            this.tickDamage = tickDamage;
            this.spellLevel = spellLevel;
            this.duration = duration;
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            if (age > duration) {
                return false;
            }
            TamableAnimal dragon = dragon();
            if (dragon == null) {
                return false;
            }

            float scale = AbstractPrimitiveDragonSpell.getDragonScale(dragon);
            Vec3 center = AbstractPrimitiveDragonSpell.getDragonChestOrigin(dragon);
            double radius = 7.0D + 2.4D * scale + 0.5D * spellLevel;
            double height = 5.5D + 1.8D * scale;

            if (age % 2 == 0) {
                double spin = age * 0.48D;
                int arms = 3;
                for (int layer = 0; layer < 3; layer++) {
                    double yOff = (layer - 1.0D) * (height * 0.35D);
                    double ringR = radius * (0.48D + 0.18D * layer);
                    for (int arm = 0; arm < arms; arm++) {
                        double angle = spin + layer * 0.9D + arm * (Mth.TWO_PI / arms);
                        double px = center.x + Math.cos(angle) * ringR;
                        double pz = center.z + Math.sin(angle) * ringR;
                        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, (arm & 1) == 0 ? ParticleHelper.SNOWFLAKE : SpellVfx.ICE_SPARKS, px, center.y + yOff, pz, 2, 0.35D, 0.25D, 0.35D, 0.06D);
                    }
                }
            }
            if (age % 4 == 0) {
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ModParticles.DRAGON_ICE_MIST.get(), center.x, center.y, center.z, 5, radius * 0.52D, height * 0.26D, radius * 0.52D, 0.04D);
            }
            if (age % 16 == 0) {
                AbstractPrimitiveDragonSpell.spawnExpandingRing(
                        level, center, DragonMagicCircleEntity.ELEMENT_ICE, (float) (radius * 0.92D), 16, dragon.getId()
                );
                level.playSound(null, center.x, center.y, center.z, SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 1.5F, 1.25F);
                level.playSound(null, center.x, center.y, center.z, SoundEvents.POWDER_SNOW_STEP, SoundSource.PLAYERS, 1.8F, 0.6F);
            }

            if (age % 10 == 0) {
                DamageSource source = iceDamage(level, dragon, owner());
                AABB box = new AABB(
                        center.x - radius, center.y - height * 0.65D, center.z - radius,
                        center.x + radius, center.y + height * 0.65D, center.z + radius
                );
                double radiusSq = radius * radius;
                for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
                    if (!isTarget(target)) {
                        continue;
                    }
                    Vec3 tc = target.getBoundingBox().getCenter();
                    double dx = tc.x - center.x;
                    double dz = tc.z - center.z;
                    double distSq = dx * dx + dz * dz;
                    if (distSq > radiusSq) {
                        continue;
                    }
                    target.hurt(source, tickDamage);
                    applyFreeze(target, 55 + spellLevel * 10, 120, 50, 2);
                    target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 45, 0, false, false));

                    double horizDist = Math.max(0.4D, Math.sqrt(distSq));
                    double swirlX = (-dz / horizDist) * 0.28D + (dx / horizDist) * 0.14D;
                    double swirlZ = (dx / horizDist) * 0.28D + (dz / horizDist) * 0.14D;
                    target.push(swirlX, 0.06D, swirlZ);
                    target.hurtMarked = true;
                }
            }
            return true;
        }
    }

    public static final class GlacierCrush extends SpellEffects.ActiveEffect {
        private final Vec3 groundTarget;
        private double currentY;
        private final float scale;
        private final float damage;
        private final int spellLevel;
        private final int hoverTicks = 16;
        private double fallSpeed = 0.0D;
        private final int glacierEntityId;
        private final double trapRadius;
        private final Set<UUID> fallHitSet = new HashSet<>();

        public GlacierCrush(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 groundTarget,
                            float scale, float damage, int spellLevel) {
            super(level, dragonId, ownerId);
            this.groundTarget = groundTarget;
            this.scale = scale;
            this.damage = damage;
            this.spellLevel = spellLevel;
            this.trapRadius = 4.6D + 1.5D * scale;
            double startY = groundTarget.y + 12.0D + 3.0D * scale;
            this.currentY = startY;
            DragonConstructEntity monolith = AbstractPrimitiveDragonSpell.spawnGlacierBlock(
                    level, new Vec3(groundTarget.x, startY, groundTarget.z),
                    groundTarget.y, 1.85F + 0.85F * scale, this.hoverTicks, 64
            );
            this.glacierEntityId = monolith.getId();
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            double blockHalf = 2.0D + 0.85D * scale;

            if (age <= hoverTicks) {
                if (age == 1) {
                    double blastRadius = 5.8D + 2.1D * scale + 0.45D * spellLevel;
                    AbstractPrimitiveDragonSpell.spawnGroundSeal(level, groundTarget, DragonMagicCircleEntity.ELEMENT_ICE, (float) (blastRadius * 0.90D), hoverTicks + 14, -1);
                    level.playSound(null, groundTarget.x, currentY, groundTarget.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 2.4F, 0.55F);
                    level.playSound(null, groundTarget.x, groundTarget.y + 1.0D, groundTarget.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 2.4F, 0.62F);

                    for (int i = 0; i < 6; i++) {
                        double a = (Mth.TWO_PI * i) / 6.0D;
                        double px = groundTarget.x + Math.cos(a) * trapRadius;
                        double pz = groundTarget.z + Math.sin(a) * trapRadius;
                        double py = SpellEffects.findSurfaceY(level, px, groundTarget.y, pz, 4, 6);
                        float yaw = (float) Math.toDegrees(Math.atan2(Math.cos(a), -Math.sin(a)));
                        AbstractPrimitiveDragonSpell.spawnGroundSpire(
                                level, new Vec3(px, py, pz), DragonLanceEntity.ELEMENT_ICE,
                                4.4F + 1.4F * scale, 0.55F + 0.18F * scale, yaw, 22.0F, hoverTicks + 7
                        );
                    }

                    DamageSource snareSource = iceDamage(level, dragon(), owner());
                    SpellEffects.dealAoE(
                            level, dragonId, ownerId, groundTarget, trapRadius + 0.8D, damage * 0.25F, 0.20D, 0.0D, 0.0D, snareSource,
                            target -> applyFreeze(target, 120 + spellLevel * 15, 140, 80, 3)
                    );
                }
                if (age % 3 == 0) {
                    AABB prisonBox = new AABB(groundTarget, groundTarget).inflate(trapRadius + 1.8D, 5.0D, trapRadius + 1.8D);
                    for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, prisonBox)) {
                        if (!isTarget(target)) {
                            continue;
                        }
                        Vec3 tc = target.getBoundingBox().getCenter();
                        double dx = tc.x - groundTarget.x;
                        double dz = tc.z - groundTarget.z;
                        double dist = Math.hypot(dx, dz);
                        if (dist > trapRadius * 0.55D && dist <= trapRadius + 1.5D) {
                            double pull = 0.52D + 0.10D * scale;
                            target.push((-dx / dist) * pull, 0.04D, (-dz / dist) * pull);
                            target.hurtMarked = true;
                            applyFreeze(target, 45, 120, 40, 3);
                        }
                    }
                }
                if (age % 2 == 0) {
                    AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.SNOWFLAKE, groundTarget.x, currentY, groundTarget.z, (int) (5 + 2 * scale), blockHalf * 0.78D, blockHalf * 0.65D, blockHalf * 0.78D, 0.04D);
                    AbstractPrimitiveDragonSpell.sendDraconicParticles(level, SpellVfx.ICE_SPARKS, groundTarget.x, currentY, groundTarget.z, 4, blockHalf * 0.72D, blockHalf * 0.58D, blockHalf * 0.72D, 0.06D);
                }
                return true;
            }

            double prevY = currentY;
            fallSpeed = Math.min(3.4D, fallSpeed + 0.52D);
            currentY -= fallSpeed;

            Vec3 segTop = new Vec3(groundTarget.x, prevY, groundTarget.z);
            Vec3 segBot = new Vec3(groundTarget.x, Math.max(groundTarget.y, currentY), groundTarget.z);
            DamageSource fallSource = iceDamage(level, dragon(), owner());
            SpellEffects.dealSegmentDamage(
                    level, dragonId, ownerId, null, segTop, segBot, blockHalf * 1.15D, damage * 0.65F, fallSource, fallHitSet,
                    target -> {
                        applyFreeze(target, 120, 140, 80, 2);
                        target.push(0.0D, -1.35D, 0.0D);
                        target.hurtMarked = true;
                    }
            );

            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.SNOWFLAKE, groundTarget.x, Math.max(groundTarget.y + 1.0D, currentY), groundTarget.z, (int) (8 + 3 * scale), blockHalf * 0.8D, blockHalf * 0.6D, blockHalf * 0.8D, 0.09D);

            if (currentY <= groundTarget.y + 0.8D || age > 60) {
                crushImpact();
                return false;
            }
            return true;
        }

        private void crushImpact() {
            finishConstruct(glacierEntityId, groundTarget);
            double blastRadius = 5.8D + 2.1D * scale + 0.45D * spellLevel;
            DamageSource source = iceDamage(level, dragon(), owner());
            AABB box = new AABB(groundTarget, groundTarget).inflate(blastRadius + 1.0D);
            double radiusSq = blastRadius * blastRadius;
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
                if (!isTarget(target)) {
                    continue;
                }
                double distSq = target.getBoundingBox().getCenter().distanceToSqr(groundTarget);
                if (distSq > radiusSq) {
                    continue;
                }
                boolean trappedOrFrozen = target.getTicksFrozen() >= 40 || target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN);
                double falloff = 1.0D - 0.25D * (Math.sqrt(distSq) / Math.max(0.5D, blastRadius));
                float finalDmg = (float) (damage * (trappedOrFrozen ? 1.35D : 1.0D) * falloff);
                target.hurt(source, finalDmg);
                applyFreeze(target, 200 + spellLevel * 20, 180, 120 + spellLevel * 15, 3);
                SpellEffects.pushAway(target, groundTarget, 1.15D + 0.2D * scale, 0.85D);
            }

            Vec3 shardOrigin = groundTarget.add(0.0D, 1.15D, 0.0D);
            double shardSpeed = 2.0D + 0.22D * scale;
            for (int i = 0; i < 6; i++) {
                double a = (Mth.TWO_PI * i) / 6.0D;
                Vec3 dir = new Vec3(Math.cos(a), 0.08D, Math.sin(a)).normalize();
                add(new FrostShard(level, dragonId, ownerId, shardOrigin.add(dir.scale(1.2D)), dir.scale(shardSpeed), scale * 0.9F, damage * 0.38F, spellLevel));
            }

            level.playSound(null, groundTarget.x, groundTarget.y, groundTarget.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 3.0F, 0.60F);
            level.playSound(null, groundTarget.x, groundTarget.y, groundTarget.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 3.2F, 0.45F);
            level.playSound(null, groundTarget.x, groundTarget.y, groundTarget.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 2.2F, 0.55F);

            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.EXPLOSION_EMITTER, groundTarget.x, groundTarget.y + 0.6D, groundTarget.z, 2, 0.9D * scale, 0.5D, 0.9D * scale, 0.0D);
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.FLASH, groundTarget.x, groundTarget.y + 1.0D, groundTarget.z, 2, 0.4D, 0.4D, 0.4D, 0.0D);
            AbstractPrimitiveDragonSpell.spawnSphereDome(level, groundTarget, DragonWaveEntity.ELEMENT_ICE, (float) (blastRadius * 1.05D), 18, true);
            AbstractPrimitiveDragonSpell.spawnExpandingRing(level, groundTarget, DragonMagicCircleEntity.ELEMENT_ICE, (float) (blastRadius * 1.25D), 16, -1);
            SpellVfx.iceImpact(level, groundTarget, blastRadius, scale, true);
        }
    }

    public static final class AbsoluteZeroPulse extends SpellEffects.ActiveEffect {
        private final Vec3 origin;
        private final float scale;
        private final float baseDamage;
        private final int spellLevel;
        private final double maxRadius;
        private final int freezeWaveTicks = 16;
        private final int shatterStartTick = 26;
        private final Set<UUID> hitTargets = new HashSet<>();
        private final List<UUID> encasedIds = new ArrayList<>();
        private final Set<UUID> preFrozenIds = new HashSet<>();
        private int shatterCursor = 0;

        public AbsoluteZeroPulse(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 origin,
                                 float scale, float baseDamage, int spellLevel) {
            super(level, dragonId, ownerId);
            this.origin = origin;
            this.scale = scale;
            this.baseDamage = baseDamage;
            this.spellLevel = spellLevel;
            this.maxRadius = 16.0D + 5.0D * scale + spellLevel * 1.6D;
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;

            if (age <= freezeWaveTicks) {
                double prevR = ((double) (age - 1) / freezeWaveTicks) * maxRadius;
                double currR = ((double) age / freezeWaveTicks) * maxRadius;

                if (age % 2 == 1) {
                    int azimuthSteps = 18;
                    for (int i = 0; i < azimuthSteps; i++) {
                        double a = (Mth.TWO_PI * i) / azimuthSteps + age * 0.14D;
                        double px = origin.x + Math.cos(a) * currR;
                        double pz = origin.z + Math.sin(a) * currR;
                        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.SNOWFLAKE, px, origin.y, pz, 2, 0.35D, 0.45D, 0.35D, 0.10D);
                        if (i % 3 == 0) {
                            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, SpellVfx.ICE_SPARKS, px, origin.y + 0.4D, pz, 2, 0.25D, 0.35D, 0.25D, 0.07D);
                        }
                    }
                }

                DamageSource source = iceDamage(level, dragon(), owner());
                AABB box = new AABB(origin, origin).inflate(currR + 1.5D);
                double minR = Math.max(0.0D, prevR - 2.0D);

                for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
                    if (!isTarget(target) || hitTargets.contains(target.getUUID())) {
                        continue;
                    }
                    Vec3 tc = target.getBoundingBox().getCenter();
                    double dist = tc.distanceTo(origin);
                    if (dist < minR || dist > currR + 1.2D) {
                        continue;
                    }
                    hitTargets.add(target.getUUID());
                    boolean wasFrozen = target.getTicksFrozen() >= 40
                            || target.isFullyFrozen()
                            || target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN);
                    if (wasFrozen) {
                        preFrozenIds.add(target.getUUID());
                    }
                    encasedIds.add(target.getUUID());

                    target.hurt(source, baseDamage * (wasFrozen ? 0.80F : 0.55F));
                    applyFreeze(target, 280 + spellLevel * 30, 240, 50, 5);
                    target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 140 + spellLevel * 20, 1));
                    target.setDeltaMovement(0.0D, Math.min(0.0D, target.getDeltaMovement().y), 0.0D);
                    target.hurtMarked = true;

                    int cageDur = Math.max(12, shatterStartTick - age + 6);
                    Vec3 basePos = target.position();
                    float cageH = Math.max(2.6F, target.getBbHeight() * 1.45F + 0.7F * scale);
                    for (int s = 0; s < 3; s++) {
                        float yaw = s * 120.0F + level.random.nextFloat() * 24.0F;
                        double rad = Math.max(0.65D, target.getBbWidth() * 0.75D);
                        double ox = Math.cos(Math.toRadians(yaw)) * rad;
                        double oz = Math.sin(Math.toRadians(yaw)) * rad;
                        AbstractPrimitiveDragonSpell.spawnGroundSpire(
                                level, basePos.add(ox, 0.0D, oz), DragonLanceEntity.ELEMENT_ICE,
                                cageH, 0.42F + 0.12F * scale, yaw + 90.0F, 18.0F, cageDur
                        );
                    }
                    AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.SNOWFLAKE, tc.x, tc.y, tc.z, 16, 0.6D, 0.7D, 0.6D, 0.12D);
                }
                return true;
            }

            if (encasedIds.isEmpty()) {
                return false;
            }

            if (age < shatterStartTick) {
                if (age == freezeWaveTicks + 3 || age == shatterStartTick - 3) {
                    level.playSound(null, origin.x, origin.y, origin.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 2.8F, age < shatterStartTick - 3 ? 0.75F : 1.15F);
                }
                for (UUID id : encasedIds) {
                    Entity e = level.getEntity(id);
                    if (e instanceof LivingEntity target && target.isAlive()) {
                        Vec3 tc = target.getBoundingBox().getCenter();
                        target.setDeltaMovement(0.0D, Math.min(0.0D, target.getDeltaMovement().y), 0.0D);
                        target.hurtMarked = true;
                        if (age % 3 == 0) {
                            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, SpellVfx.ICE_SPARKS, tc.x, tc.y, tc.z, 3, 0.42D, 0.52D, 0.42D, 0.05D);
                        }
                    }
                }
                return true;
            }

            DamageSource source = iceDamage(level, dragon(), owner());
            double splashRadius = 4.2D + 1.0D * scale;
            int batch = Math.max(2, (encasedIds.size() + 4) / 5);
            for (int i = 0; i < batch && shatterCursor < encasedIds.size(); i++) {
                UUID id = encasedIds.get(shatterCursor++);
                Entity e = level.getEntity(id);
                if (!(e instanceof LivingEntity victim) || !victim.isAlive() || !isTarget(victim)) {
                    continue;
                }
                Vec3 tc = victim.getBoundingBox().getCenter();
                boolean hadPreFrost = preFrozenIds.contains(id);
                float shatterDmg = baseDamage * (hadPreFrost ? 1.25F : 0.95F);

                victim.invulnerableTime = 0;
                victim.hurt(source, shatterDmg);
                applyFreeze(victim, 220 + spellLevel * 25, 220, 110 + spellLevel * 20, 4);

                Set<UUID> splashHit = new HashSet<>();
                splashHit.add(id);
                SpellEffects.dealAoE(
                        level, dragonId, ownerId, tc, splashRadius, baseDamage * 0.48F, 0.30D, 0.75D, 0.55D, source, splashHit,
                        other -> applyFreeze(other, 140, 160, 80, 3)
                );

                level.playSound(null, tc.x, tc.y, tc.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 2.4F, 0.55F + level.random.nextFloat() * 0.25F);
                AbstractPrimitiveDragonSpell.spawnSphereDome(level, tc, DragonWaveEntity.ELEMENT_ICE, (float) (splashRadius * 0.85D), 12, false);
                AbstractPrimitiveDragonSpell.spawnExpandingRing(level, tc, DragonMagicCircleEntity.ELEMENT_ICE, (float) splashRadius, 12, -1);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.FLASH, tc.x, tc.y, tc.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
                SpellVfx.iceImpact(level, tc, splashRadius, scale, true);
            }

            return shatterCursor < encasedIds.size();
        }
    }

    public static final class PrimordialAvalanche extends SpellEffects.ActiveEffect {
        private static final int TOTAL_WAVES = 5;
        private static final int WAVE_INTERVAL = 7;

        private final Vec3 zoneCenter;
        private final Vec3 forward;
        private final Vec3 right;
        private final float scale;
        private final float damage;
        private final int spellLevel;
        private final double zoneLength;
        private final double halfWidth;
        private final Map<UUID, Integer> lastWaveHit = new HashMap<>();
        private int wavesSpawned = 0;

        public PrimordialAvalanche(
                ServerLevel level, UUID dragonId, @Nullable UUID ownerId, Vec3 targetZone, Vec3 forwardHoriz,
                float scale, float damage, int spellLevel
        ) {
            super(level, dragonId, ownerId);
            this.zoneCenter = targetZone;
            this.forward = forwardHoriz.normalize();
            this.right = new Vec3(-this.forward.z, 0.0D, this.forward.x).normalize();
            this.scale = scale;
            this.damage = damage;
            this.spellLevel = spellLevel;
            this.zoneLength = 15.0D + 3.5D * scale + 1.0D * spellLevel;
            this.halfWidth = 6.2D + 1.8D * scale + 0.45D * spellLevel;
        }

        @Override
        public boolean tick(MinecraftServer server) {
            if (age % WAVE_INTERVAL == 0 && wavesSpawned < TOTAL_WAVES) {
                spawnAvalancheWave(wavesSpawned);
                wavesSpawned++;
            }
            age++;
            return wavesSpawned < TOTAL_WAVES;
        }

        private void spawnAvalancheWave(int waveIndex) {
            RandomSource rand = level.random;
            double alongFrac = ((double) waveIndex / (TOTAL_WAVES - 1)) * 0.90D - 0.42D;
            Vec3 waveCenter = zoneCenter.add(forward.scale(alongFrac * zoneLength));
            double waveY = SpellEffects.findSurfaceY(level, waveCenter.x, zoneCenter.y, waveCenter.z, 6, 12);
            Vec3 waveGround = new Vec3(waveCenter.x, waveY, waveCenter.z);

            SoundSource src = ownerId != null ? SoundSource.PLAYERS : SoundSource.HOSTILE;
            level.playSound(null, waveGround.x, waveGround.y + 4.0D, waveGround.z, SoundEvents.RAVAGER_ROAR, src, 1.6F, 0.52F + waveIndex * 0.03F);
            AbstractPrimitiveDragonSpell.spawnExpandingRing(
                    level, waveGround.add(0.0D, 0.14D, 0.0D), DragonMagicCircleEntity.ELEMENT_ICE,
                    (float) (halfWidth * 0.85D), 12, -1
            );

            int slabCount = (waveIndex == 2 || scale >= 1.45F) ? 4 : 3;
            for (int i = 0; i < slabCount; i++) {
                double latFrac = slabCount == 1 ? 0.0D : ((double) i / (slabCount - 1)) * 2.0D - 1.0D;
                double latJitter = (rand.nextDouble() - 0.5D) * 2.4D;
                double fwdJitter = (rand.nextDouble() - 0.5D) * 2.8D;
                double tx = waveGround.x + right.x * (latFrac * halfWidth * 0.86D + latJitter) + forward.x * fwdJitter;
                double tz = waveGround.z + right.z * (latFrac * halfWidth * 0.86D + latJitter) + forward.z * fwdJitter;
                double ty = SpellEffects.findSurfaceY(level, tx, waveY, tz, 6, 10);
                Vec3 impactTarget = new Vec3(tx, ty, tz);

                boolean heavySlab = (i == slabCount / 2) || (waveIndex == TOTAL_WAVES - 1 && i == 0);
                float slabRadius = (heavySlab ? 1.55F : 1.08F) + 0.36F * scale + rand.nextFloat() * 0.28F;
                double dropH = 13.0D + 2.2D * scale + i * 2.2D + rand.nextDouble() * 3.5D;
                Vec3 startPos = impactTarget
                        .subtract(forward.scale(3.2D + rand.nextDouble() * 2.0D))
                        .add((rand.nextDouble() - 0.5D) * 1.4D, dropH, (rand.nextDouble() - 0.5D) * 1.4D);
                Vec3 toImpact = impactTarget.subtract(startPos);
                double flightTicks = 7.5D + i * 1.4D + rand.nextDouble() * 1.6D;
                double gravity = 0.20D;
                double vx = toImpact.x / flightTicks;
                double vz = toImpact.z / flightTicks;
                double vy = (toImpact.y + 0.5D * gravity * flightTicks * flightTicks) / flightTicks;

                add(new FallingAvalancheSlab(
                        level, dragonId, ownerId, startPos, new Vec3(vx, vy, vz), impactTarget,
                        slabRadius, (float) gravity, scale, damage, spellLevel, waveIndex, heavySlab, lastWaveHit
                ));
            }
        }
    }

    public static final class FallingAvalancheSlab extends SpellEffects.ActiveEffect {
        private Vec3 pos;
        private Vec3 vel;
        private final Vec3 groundTarget;
        private final float slabRadius;
        private final float gravity;
        private final float scale;
        private final float baseDamage;
        private final int spellLevel;
        private final int waveIndex;
        private final boolean heavySlab;
        private final Map<UUID, Integer> lastWaveHit;
        private final int slabEntityId;

        public FallingAvalancheSlab(
                ServerLevel level, UUID dragonId, @Nullable UUID ownerId, Vec3 startPos, Vec3 initialVel, Vec3 groundTarget,
                float slabRadius, float gravity, float scale, float baseDamage, int spellLevel,
                int waveIndex, boolean heavySlab, Map<UUID, Integer> lastWaveHit
        ) {
            super(level, dragonId, ownerId);
            this.pos = startPos;
            this.vel = initialVel;
            this.groundTarget = groundTarget;
            this.slabRadius = slabRadius;
            this.gravity = gravity;
            this.scale = scale;
            this.baseDamage = baseDamage;
            this.spellLevel = spellLevel;
            this.waveIndex = waveIndex;
            this.heavySlab = heavySlab;
            this.lastWaveHit = lastWaveHit;
            DragonConstructEntity slab = AbstractPrimitiveDragonSpell.spawnAvalancheSlab(
                    level, startPos, initialVel, groundTarget.y, slabRadius, gravity, 34
            );
            this.slabEntityId = slab.getId();
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            Vec3 next = pos.add(vel);

            if (age % 2 == 0) {
                SpellVfx.iceTrail(level, pos, slabRadius * 0.42D, 2);
            }

            BlockHitResult blockHit = clipBlock(pos, next);
            if (blockHit.getType() != HitResult.Type.MISS) {
                crash(blockHit.getLocation());
                return false;
            }
            if (next.y <= groundTarget.y + 0.65D || age >= 28) {
                crash(new Vec3(next.x, groundTarget.y, next.z));
                return false;
            }

            pos = next;
            vel = new Vec3(vel.x, Math.max(-3.6D, vel.y - gravity), vel.z);
            return true;
        }

        private void crash(Vec3 impact) {
            finishConstruct(slabEntityId, impact);
            double blastRadius = (heavySlab ? 4.4D : 3.3D) + 1.05D * scale + 0.25D * spellLevel;
            double blastRadiusSq = blastRadius * blastRadius;
            DamageSource source = iceDamage(level, dragon(), owner());
            AABB box = new AABB(impact, impact).inflate(blastRadius + 1.0D, 4.5D, blastRadius + 1.0D);

            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
                if (!isTarget(target)) {
                    continue;
                }
                double distSq = target.getBoundingBox().getCenter().distanceToSqr(impact);
                if (distSq > blastRadiusSq) {
                    continue;
                }
                Integer prevWave = lastWaveHit.get(target.getUUID());
                if (prevWave != null && prevWave == waveIndex) {
                    continue;
                }
                lastWaveHit.put(target.getUUID(), waveIndex);
                double falloff = 1.0D - 0.28D * (Math.sqrt(distSq) / Math.max(0.5D, blastRadius));
                float waveMult = prevWave == null ? (heavySlab ? 0.85F : 0.68F) : (heavySlab ? 0.52F : 0.42F);
                target.invulnerableTime = 0;
                target.hurt(source, (float) (baseDamage * waveMult * falloff));
                applyFreeze(target, 115 + spellLevel * 15, 220, 100 + spellLevel * 15, 3);
                SpellEffects.pushAway(target, impact, (heavySlab ? 0.95D : 0.65D) + 0.14D * scale, 0.55D);
            }

            SoundSource src = ownerId != null ? SoundSource.PLAYERS : SoundSource.HOSTILE;
            level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.GENERIC_EXPLODE, src,
                    heavySlab ? 2.4F : 1.7F, 0.48F + level.random.nextFloat() * 0.12F);
            level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.GLASS_BREAK, src,
                    heavySlab ? 2.6F : 1.9F, 0.42F + level.random.nextFloat() * 0.14F);
            level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.AMETHYST_BLOCK_BREAK, src,
                    heavySlab ? 2.2F : 1.5F, 0.56F + level.random.nextFloat() * 0.12F);

            AbstractPrimitiveDragonSpell.spawnExpandingRing(
                    level, impact.add(0.0D, 0.14D, 0.0D), DragonMagicCircleEntity.ELEMENT_ICE, (float) (blastRadius * 1.08D), 14, -1
            );
            if (heavySlab) {
                AbstractPrimitiveDragonSpell.spawnSphereDome(
                        level, impact, DragonWaveEntity.ELEMENT_ICE, (float) (blastRadius * 0.88D), 14, true
                );
                for (int s = 0; s < 3; s++) {
                    float yaw = s * 120.0F + level.random.nextFloat() * 35.0F;
                    double rad = blastRadius * 0.36D;
                    double sx = impact.x + Math.cos(Math.toRadians(yaw)) * rad;
                    double sz = impact.z + Math.sin(Math.toRadians(yaw)) * rad;
                    AbstractPrimitiveDragonSpell.spawnGroundSpire(
                            level, new Vec3(sx, impact.y, sz), DragonLanceEntity.ELEMENT_ICE,
                            2.2F + 0.75F * scale, 0.36F + 0.10F * scale, yaw, 34.0F, 14
                    );
                }
            }
            SpellVfx.avalancheSlabImpact(level, impact, blastRadius, scale);
        }
    }
}
