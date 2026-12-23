package com.draconicimpulse.compat.irons.spell.lightning;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.compat.irons.entity.DragonConstructEntity;
import com.draconicimpulse.compat.irons.entity.DragonLanceEntity;
import com.draconicimpulse.compat.irons.entity.DragonWaveEntity;
import com.draconicimpulse.compat.irons.spell.AbstractPrimitiveDragonSpell;
import com.draconicimpulse.compat.irons.spell.SpellEffects;
import com.draconicimpulse.compat.irons.spell.SpellVfx;
import com.draconicimpulse.entity.DragonFriendlyFire;
import com.draconicimpulse.entity.DragonMagicBeamEntity;
import com.draconicimpulse.entity.DragonMagicCircleEntity;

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
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;

public final class LightningSpells {
    private static final Map<UUID, Float> OVERCHARGE_MULTIPLIERS = new HashMap<>();

    private LightningSpells() {
    }

    public static void add(SpellEffects.ActiveEffect effect) {
        SpellEffects.add(effect);
    }

    public static float overchargeMultiplier(UUID dragonId) {
        return OVERCHARGE_MULTIPLIERS.getOrDefault(dragonId, 1.0F);
    }

    public static void cancelOvercharge(UUID dragonId) {
        OVERCHARGE_MULTIPLIERS.remove(dragonId);
    }

    public static DamageSource lightningDamage(ServerLevel level, @Nullable TamableAnimal dragon, @Nullable Player owner) {
        return SpellEffects.buildDamage(level, dragon, owner, level.damageSources().lightningBolt());
    }

    public static void dealAoE(
            ServerLevel level,
            UUID dragonId,
            UUID ownerId,
            Vec3 center,
            double radius,
            float damage,
            int stunSlowTicks,
            double knockback
    ) {
        dealAoE(level, dragonId, ownerId, center, radius, damage, stunSlowTicks, knockback, null);
    }

    public static void dealAoE(
            ServerLevel level,
            UUID dragonId,
            UUID ownerId,
            Vec3 center,
            double radius,
            float damage,
            int stunSlowTicks,
            double knockback,
            @Nullable Set<UUID> hitSet
    ) {
        DamageSource source = lightningDamage(level, SpellEffects.resolveDragon(level, dragonId), SpellEffects.resolveOwner(level, ownerId));
        float finalDamage = damage * overchargeMultiplier(dragonId);
        SpellEffects.dealAoE(level, dragonId, ownerId, center, radius, finalDamage, 0.30D, knockback, 0.95D, source, hitSet,
                stunSlowTicks > 0 ? target -> target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, stunSlowTicks, 1)) : null);
    }

    public static void drawArc(ServerLevel level, Vec3 from, Vec3 to, double jitter, int segments, boolean thick) {
        RandomSource rand = level.random;
        Vec3 prev = from;
        for (int s = 1; s <= segments; s++) {
            double t = (double) s / segments;
            Vec3 base = from.lerp(to, t);
            Vec3 next = (s == segments) ? to : base.add(
                    (rand.nextDouble() - 0.5D) * 2.0D * jitter,
                    (rand.nextDouble() - 0.5D) * 2.0D * jitter,
                    (rand.nextDouble() - 0.5D) * 2.0D * jitter
            );
            int subSteps = thick ? 3 : 2;
            for (int k = 0; k < subSteps; k++) {
                Vec3 p = prev.lerp(next, (double) k / subSteps);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRICITY, p.x, p.y, p.z, thick ? 2 : 1, 0.10D, 0.10D, 0.10D, 0.04D);
                if (thick || k == 0) {
                    AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRIC_SPARKS, p.x, p.y, p.z, thick ? 2 : 1, 0.14D, 0.14D, 0.14D, 0.08D);
                }
                if (thick && k == 1) {
                    AbstractPrimitiveDragonSpell.sendDraconicParticles(level, SpellVfx.VIOLET_SPARKS, p.x, p.y, p.z, 1, 0.16D, 0.16D, 0.16D, 0.06D);
                }
            }
            prev = next;
        }
    }

    public static void strikeSkyBolt(
            ServerLevel level,
            UUID dragonId,
            UUID ownerId,
            Vec3 groundPos,
            double skyHeight,
            double blastRadius,
            float damage,
            float scale,
            boolean colossal
    ) {
        Vec3 skyStart = groundPos.add(
                (level.random.nextDouble() - 0.5D) * 4.0D,
                skyHeight,
                (level.random.nextDouble() - 0.5D) * 4.0D
        );
        float boltThickness = colossal ? (0.32F + 0.14F * scale) : (0.19F + 0.08F * scale);
        AbstractPrimitiveDragonSpell.spawnLightningBolt(
                level, skyStart, groundPos, boltThickness, colossal ? 12 : 9, colossal ? 4 : 3
        );
        if (colossal) {
            AbstractPrimitiveDragonSpell.spawnLightningBolt(
                    level, skyStart.add(1.6D, -1.5D, -1.6D), groundPos.add(0.4D, 0.2D, -0.4D),
                    boltThickness * 0.60F, 10, 2
            );
            AbstractPrimitiveDragonSpell.spawnSphereDome(
                    level, groundPos, DragonWaveEntity.ELEMENT_LIGHTNING, (float) (blastRadius * 0.85D), 12, true
            );
        }

        DamageSource source = lightningDamage(level, SpellEffects.resolveDragon(level, dragonId), SpellEffects.resolveOwner(level, ownerId));
        float finalDamage = damage * overchargeMultiplier(dragonId);
        int slowTicks = colossal ? 55 : 35;
        double shaftRadius = colossal ? (2.5D + 0.70D * scale) : (1.65D + 0.45D * scale);
        Set<UUID> boltHits = new HashSet<>();
        SpellEffects.dealSegmentDamage(
                level, dragonId, ownerId, null, skyStart, groundPos, shaftRadius, finalDamage, source, boltHits,
                target -> {
                    target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slowTicks, colossal ? 2 : 1));
                    SpellEffects.pushAway(target, groundPos, colossal ? 0.90D : 0.50D, 0.65D);
                }
        );
        dealAoE(level, dragonId, ownerId, groundPos, blastRadius, damage, slowTicks, colossal ? 0.95D : 0.55D, boltHits);

        level.playSound(null, groundPos.x, groundPos.y, groundPos.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, colossal ? 3.2F : 2.2F, 0.85F + level.random.nextFloat() * 0.25F);
        level.playSound(null, groundPos.x, groundPos.y, groundPos.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, colossal ? 2.6F : 1.8F, 0.9F + level.random.nextFloat() * 0.2F);

        AbstractPrimitiveDragonSpell.spawnExpandingRing(level, groundPos, DragonMagicCircleEntity.ELEMENT_LIGHTNING, (float) (blastRadius * 1.05D), colossal ? 14 : 10, -1);
        SpellVfx.lightningImpact(level, groundPos, blastRadius, scale, colossal);
    }

    private static Vec3 pickStormStrikePos(
            ServerLevel level,
            UUID dragonId,
            UUID ownerId,
            Vec3 center,
            double radius,
            double verticalInflation,
            float lockChance,
            int searchDown
    ) {
        if (level.random.nextFloat() < lockChance) {
            AABB box = new AABB(center, center).inflate(radius, verticalInflation, radius);
            List<LivingEntity> candidates = new ArrayList<>();
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box)) {
                if (SpellEffects.isSafeTarget(level, dragonId, ownerId, e)) {
                    candidates.add(e);
                }
            }
            if (!candidates.isEmpty()) {
                return candidates.get(level.random.nextInt(candidates.size())).position();
            }
        }
        double angle = level.random.nextDouble() * Mth.TWO_PI;
        double dist = Math.sqrt(level.random.nextDouble()) * radius;
        double x = center.x + Math.cos(angle) * dist;
        double z = center.z + Math.sin(angle) * dist;
        double y = SpellEffects.findSurfaceY(level, x, center.y, z, 8, searchDown);
        return new Vec3(x, y, z);
    }

    public static final class ThunderSpear extends SpellEffects.ActiveEffect {
        private Vec3 pos;
        private final Vec3 dir;
        private final double speed;
        private final double maxRange;
        private double traveled = 0.0D;
        private final float scale;
        private final float directDamage;
        private final float blastDamage;
        private final int spellLevel;
        private final int lanceEntityId;

        public ThunderSpear(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 startPos, Vec3 dir,
                            float scale, float directDamage, float blastDamage, int spellLevel) {
            super(level, dragonId, ownerId);
            this.pos = startPos;
            this.dir = dir.normalize();
            this.speed = 3.6D + 0.30D * scale;
            this.maxRange = 54.0D + 8.0D * scale + spellLevel * 3.0D;
            this.scale = scale;
            this.directDamage = directDamage;
            this.blastDamage = blastDamage;
            this.spellLevel = spellLevel;
            DragonLanceEntity spear = AbstractPrimitiveDragonSpell.spawnLanceProjectile(
                    level, startPos, this.dir.scale(this.speed),
                    DragonLanceEntity.ELEMENT_LIGHTNING, DragonLanceEntity.MODE_PROJECTILE,
                    4.8F + 2.0F * scale, 0.36F + 0.18F * scale, 24.0F, 40, true
            );
            this.lanceEntityId = spear.getId();
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            Vec3 next = pos.add(dir.scale(speed));
            double hitRadius = 1.0D + 0.40D * scale;

            int samples = 3;
            for (int i = 0; i < samples; i++) {
                Vec3 p = pos.lerp(next, (double) i / samples);
                SpellVfx.lightningTrail(level, p, 0.34D * scale, 2);
            }

            LivingEntity hit = findFirstTarget(pos, next, hitRadius);
            if (hit != null) {
                DamageSource source = lightningDamage(level, dragon(), owner());
                hit.hurt(source, directDamage * overchargeMultiplier(dragonId));
                detonate(hit.getBoundingBox().getCenter());
                return false;
            }

            BlockHitResult blockHit = clipBlock(pos, next);
            if (blockHit.getType() != HitResult.Type.MISS) {
                detonate(blockHit.getLocation());
                return false;
            }

            traveled += speed;
            pos = next;
            if (traveled >= maxRange || age > 35) {
                detonate(pos);
                return false;
            }
            return true;
        }

        private void detonate(Vec3 impact) {
            embedLance(lanceEntityId, impact, 7);
            double blastRadius = 4.6D + 1.5D * scale + 0.4D * spellLevel;
            dealAoE(level, dragonId, ownerId, impact, blastRadius, blastDamage, 45 + spellLevel * 10, 0.90D + 0.15D * scale);

            level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 2.8F, 1.05F);
            level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 2.2F, 1.25F);

            AbstractPrimitiveDragonSpell.spawnSphereDome(level, impact, DragonWaveEntity.ELEMENT_LIGHTNING, (float) (blastRadius * 0.90D), 14, false);
            AbstractPrimitiveDragonSpell.spawnExpandingRing(level, impact, DragonMagicCircleEntity.ELEMENT_LIGHTNING, (float) (blastRadius * 1.15D), 14, -1);
            SpellVfx.lightningImpact(level, impact, blastRadius, scale, true);

            for (int i = 0; i < 4; i++) {
                double a = (Mth.TWO_PI * i) / 4.0D + level.random.nextDouble() * 0.45D;
                Vec3 end = impact.add(Math.cos(a) * blastRadius * 0.95D, (level.random.nextDouble() - 0.25D) * 2.4D, Math.sin(a) * blastRadius * 0.95D);
                AbstractPrimitiveDragonSpell.spawnLightningBolt(level, impact, end, 0.14F + 0.04F * scale, 8, 1);
            }
        }
    }

    public static final class StormDash extends SpellEffects.ActiveEffect {
        private final Vec3 dashDir;
        private final double dashSpeed;
        private final float scale;
        private final float trailDamage;
        private final int spellLevel;
        private final int dashTicks = 12;
        @Nullable
        private Vec3 lastNodePos = null;
        private final Set<UUID> dashHitSet = new HashSet<>();

        public StormDash(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 dashDir, double dashSpeed,
                         float scale, float trailDamage, int spellLevel) {
            super(level, dragonId, ownerId);
            this.dashDir = dashDir.normalize();
            this.dashSpeed = dashSpeed;
            this.scale = scale;
            this.trailDamage = trailDamage;
            this.spellLevel = spellLevel;
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            TamableAnimal dragon = dragon();
            if (dragon == null || age > dashTicks) {
                return false;
            }

            double decay = 1.0D - (age / (double) (dashTicks + 4)) * 0.45D;
            Vec3 impulse = dashDir.scale(dashSpeed * decay);
            dragon.setDeltaMovement(impulse.x, Math.max(impulse.y, dragon.onGround() ? 0.22D : impulse.y), impulse.z);
            dragon.hurtMarked = true;
            dragon.fallDistance = 0.0F;

            Vec3 chest = AbstractPrimitiveDragonSpell.getDragonChestOrigin(dragon);
            if (age == 1) {
                AbstractPrimitiveDragonSpell.spawnDragonCocoon(
                        level, chest, DragonWaveEntity.ELEMENT_LIGHTNING,
                        1.7F * scale, 3.8F * scale, dashTicks + 4, dragon.getId()
                );
            }
            double spread = 0.85D + 0.50D * scale;
            SpellVfx.lightningTrail(level, chest, spread, (int) (6 + 2 * scale));

            if (age % 2 == 0) {
                int nodeDur = 60 + spellLevel * 12;
                Vec3 segPrev = (lastNodePos != null && lastNodePos.distanceToSqr(chest) > 0.5D) ? lastNodePos : null;
                if (segPrev != null) {
                    AbstractPrimitiveDragonSpell.spawnLightningBolt(
                            level, segPrev, chest, 0.15F + 0.05F * scale, Math.min(48, nodeDur), 1
                    );
                    DamageSource source = lightningDamage(level, dragon, owner());
                    float dmg = trailDamage * overchargeMultiplier(dragonId);
                    SpellEffects.dealSegmentDamage(
                            level, dragonId, ownerId, null, segPrev, chest, 1.8D + 0.55D * scale, dmg, source, dashHitSet,
                            target -> {
                                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 1));
                                SpellEffects.pushAway(target, chest, 0.35D, 0.35D);
                            }
                    );
                }
                add(new TrailNode(level, dragonId, ownerId, segPrev, chest, scale, trailDamage, nodeDur));
                lastNodePos = chest;
            }
            return true;
        }
    }

    public static final class StaticGaleWave extends SpellEffects.ActiveEffect {
        private final float scale;
        private final double maxRadius;
        private final float damage;
        private final int spellLevel;
        private final int duration = 14;
        private final Set<UUID> hitTargets = new HashSet<>();
        private int counterBoltsFired = 0;

        public StaticGaleWave(ServerLevel level, UUID dragonId, @Nullable UUID ownerId,
                              float scale, double maxRadius, float damage, int spellLevel) {
            super(level, dragonId, ownerId);
            this.scale = scale;
            this.maxRadius = maxRadius;
            this.damage = damage;
            this.spellLevel = spellLevel;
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
            Vec3 chest = AbstractPrimitiveDragonSpell.getDragonChestOrigin(dragon);
            double prevR = ((double) (age - 1) / duration) * maxRadius;
            double currR = ((double) age / duration) * maxRadius;

            DamageSource source = lightningDamage(level, dragon, owner());
            float finalDmg = damage * overchargeMultiplier(dragonId);
            AABB entityBox = new AABB(chest, chest).inflate(currR + 1.4D);
            double minR = Math.max(0.0D, prevR - 1.5D);
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, entityBox)) {
                if (!isTarget(target) || hitTargets.contains(target.getUUID())) {
                    continue;
                }
                double dist = target.getBoundingBox().getCenter().distanceTo(chest);
                if (dist >= minR && dist <= currR + 1.2D) {
                    hitTargets.add(target.getUUID());
                    target.hurt(source, finalDmg);
                    target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 32, 2));
                    SpellEffects.pushAway(target, chest, 1.35D + 0.22D * scale, 0.75D);
                }
            }

            int maxCounterBolts = 4 + spellLevel;
            double projR = currR + 2.5D;
            AABB projBox = new AABB(chest, chest).inflate(projR);
            Player owner = owner();
            int zappedNow = 0;
            for (Projectile proj : level.getEntitiesOfClass(Projectile.class, projBox)) {
                if (!proj.isAlive() || proj.position().distanceToSqr(chest) > projR * projR) {
                    continue;
                }
                Entity projOwner = proj.getOwner();
                if (projOwner == dragon || projOwner == owner || (projOwner != null && dragon.hasPassenger(projOwner))) {
                    continue;
                }
                if (projOwner instanceof LivingEntity shooter && DragonFriendlyFire.isProtectedAlly(dragon, owner, ownerId, shooter)) {
                    continue;
                }
                Vec3 pp = proj.position();
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRIC_SPARKS, pp.x, pp.y, pp.z, 8, 0.25D, 0.25D, 0.25D, 0.18D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRICITY, pp.x, pp.y, pp.z, 4, 0.20D, 0.20D, 0.20D, 0.08D);
                proj.discard();
                zappedNow++;

                if (counterBoltsFired < maxCounterBolts) {
                    LivingEntity counterTarget = resolveCounterTarget(projOwner, pp);
                    if (counterTarget != null) {
                        counterBoltsFired++;
                        Vec3 end = counterTarget.getBoundingBox().getCenter();
                        AbstractPrimitiveDragonSpell.spawnLightningBolt(level, pp, end, 0.14F + 0.04F * scale, 8, 2);
                        SpellEffects.dealSegmentDamage(
                                level, dragonId, ownerId, null, pp, end, 1.05D + 0.25D * scale,
                                finalDmg * 0.85F, source, new HashSet<>(),
                                hit -> {
                                    hit.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 36, 3));
                                    Vec3 hc = hit.getBoundingBox().getCenter();
                                    AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRIC_SPARKS, hc.x, hc.y, hc.z, 8, 0.3D, 0.35D, 0.3D, 0.18D);
                                }
                        );
                    } else {
                        AbstractPrimitiveDragonSpell.spawnLightningBolt(level, chest, pp, 0.09F, 6, 1);
                    }
                }
            }
            if (zappedNow > 0) {
                level.playSound(null, chest.x, chest.y, chest.z, SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.6F, 1.5F);
                level.playSound(null, chest.x, chest.y, chest.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1.5F, 1.6F);
            }
            return true;
        }

        @Nullable
        private LivingEntity resolveCounterTarget(@Nullable Entity projOwner, Vec3 from) {
            if (projOwner instanceof LivingEntity shooter && isTarget(shooter) && shooter.position().distanceToSqr(from) <= 36.0D * 36.0D) {
                return shooter;
            }
            double bestSq = 24.0D * 24.0D;
            LivingEntity best = null;
            for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, from).inflate(24.0D))) {
                if (!isTarget(candidate)) {
                    continue;
                }
                double dSq = candidate.getBoundingBox().getCenter().distanceToSqr(from);
                if (dSq < bestSq) {
                    bestSq = dSq;
                    best = candidate;
                }
            }
            return best;
        }
    }

    public static final class TrailNode extends SpellEffects.ActiveEffect {
        @Nullable
        private final Vec3 prevPos;
        private final Vec3 pos;
        private final float scale;
        private final float tickDamage;
        private final int duration;

        public TrailNode(ServerLevel level, UUID dragonId, UUID ownerId, @Nullable Vec3 prevPos, Vec3 pos,
                         float scale, float tickDamage, int duration) {
            super(level, dragonId, ownerId);
            this.prevPos = prevPos;
            this.pos = pos;
            this.scale = scale;
            this.tickDamage = tickDamage;
            this.duration = duration;
            AbstractPrimitiveDragonSpell.spawnExpandingRing(
                    level, pos, DragonMagicCircleEntity.ELEMENT_LIGHTNING, (float) (2.0D + 0.65D * scale), 14, -1
            );
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            if (age > duration) {
                return false;
            }
            double radius = 2.2D + 0.75D * scale;
            if (age % 20 == 0) {
                AbstractPrimitiveDragonSpell.spawnExpandingRing(
                        level, pos, DragonMagicCircleEntity.ELEMENT_LIGHTNING, (float) (radius * 0.95D), 12, -1
                );
            }
            if (age % 4 == 0) {
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRICITY, pos.x, pos.y, pos.z, 4, radius * 0.45D, radius * 0.35D, radius * 0.45D, 0.08D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, SpellVfx.VIOLET_SPARKS, pos.x, pos.y, pos.z, 3, radius * 0.4D, radius * 0.3D, radius * 0.4D, 0.08D);
            }
            if (age % 10 == 0) {
                if (prevPos != null) {
                    DamageSource source = lightningDamage(level, dragon(), owner());
                    float dmg = tickDamage * overchargeMultiplier(dragonId);
                    SpellEffects.dealSegmentDamage(
                            level, dragonId, ownerId, null, prevPos, pos, radius * 0.85D, dmg, source, new HashSet<>(),
                            target -> {
                                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 1));
                                SpellEffects.pushAway(target, pos, 0.25D, 0.30D);
                            }
                    );
                } else {
                    dealAoE(level, dragonId, ownerId, pos, radius, tickDamage, 25, 0.25D);
                }
            }
            return true;
        }
    }

    public static final class SkyfallBolts extends SpellEffects.ActiveEffect {
        private final Vec3 startCenter;
        private final Vec3 forward;
        private final Vec3 right;
        private final float scale;
        private final float boltDamage;
        private final int totalSteps;
        private int strikesDone = 0;
        @Nullable
        private Vec3 prevStepCenter = null;

        public SkyfallBolts(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 center,
                            float scale, float boltDamage, int totalBolts) {
            this(level, dragonId, ownerId, center, resolveDefaultForward(level, dragonId), scale, boltDamage, Math.max(4, (totalBolts + 1) / 2));
        }

        public SkyfallBolts(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 startCenter, Vec3 horizForward,
                            float scale, float boltDamage, int totalSteps) {
            super(level, dragonId, ownerId);
            this.startCenter = startCenter;
            Vec3 flat = new Vec3(horizForward.x, 0.0D, horizForward.z);
            this.forward = flat.lengthSqr() > 1.0E-4D ? flat.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
            this.right = new Vec3(-this.forward.z, 0.0D, this.forward.x);
            this.scale = scale;
            this.boltDamage = boltDamage;
            this.totalSteps = Math.max(3, totalSteps);
        }

        private static Vec3 resolveDefaultForward(ServerLevel level, UUID dragonId) {
            TamableAnimal d = SpellEffects.resolveDragon(level, dragonId);
            if (d != null) {
                float rad = d.yBodyRot * Mth.DEG_TO_RAD;
                return new Vec3(-Mth.sin(rad), 0.0D, Mth.cos(rad));
            }
            return new Vec3(0.0D, 0.0D, 1.0D);
        }

        private Vec3 stepPoint(int stepIndex, double lateralOffset) {
            double spacing = 3.8D + 0.95D * scale;
            double along = stepIndex * spacing;
            double x = startCenter.x + forward.x * along + right.x * lateralOffset;
            double z = startCenter.z + forward.z * along + right.z * lateralOffset;
            double y = SpellEffects.findSurfaceY(level, x, startCenter.y, z, 10, 14);
            return new Vec3(x, y, z);
        }

        @Override
        public boolean tick(MinecraftServer server) {
            double lateral = 2.2D + 0.55D * scale;
            double boltRadius = 3.0D + 0.90D * scale;
            double skyHeight = 26.0D + 3.5D * scale;

            if (age == 0) {
                Vec3 pL = stepPoint(0, -lateral);
                Vec3 pR = stepPoint(0, lateral);
                AbstractPrimitiveDragonSpell.spawnExpandingRing(level, pL, DragonMagicCircleEntity.ELEMENT_LIGHTNING, (float) (boltRadius * 0.85D), 6, -1);
                AbstractPrimitiveDragonSpell.spawnExpandingRing(level, pR, DragonMagicCircleEntity.ELEMENT_LIGHTNING, (float) (boltRadius * 0.85D), 6, -1);
            }

            if (age > 0 && age % 4 == 0) {
                Vec3 pL = stepPoint(strikesDone, -lateral);
                Vec3 pR = stepPoint(strikesDone, lateral);
                strikeSkyBolt(level, dragonId, ownerId, pL, skyHeight, boltRadius, boltDamage, scale, false);
                strikeSkyBolt(level, dragonId, ownerId, pR, skyHeight, boltRadius, boltDamage, scale, false);

                DamageSource source = lightningDamage(level, dragon(), owner());
                float arcDmg = boltDamage * 0.55F * overchargeMultiplier(dragonId);
                Set<UUID> arcHits = new HashSet<>();
                Vec3 arcL = pL.add(0.0D, 0.9D, 0.0D);
                Vec3 arcR = pR.add(0.0D, 0.9D, 0.0D);
                AbstractPrimitiveDragonSpell.spawnLightningBolt(level, arcL, arcR, 0.14F + 0.04F * scale, 8, 2);
                SpellEffects.dealSegmentDamage(
                        level, dragonId, ownerId, null, arcL, arcR, 1.4D + 0.35D * scale, arcDmg, source, arcHits,
                        t -> t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 28, 3))
                );

                Vec3 stepMid = arcL.lerp(arcR, 0.5D);
                if (prevStepCenter != null) {
                    AbstractPrimitiveDragonSpell.spawnLightningBolt(level, prevStepCenter, stepMid, 0.15F + 0.04F * scale, 9, 2);
                    SpellEffects.dealSegmentDamage(
                            level, dragonId, ownerId, null, prevStepCenter, stepMid, 1.5D + 0.35D * scale, arcDmg, source, arcHits,
                            t -> t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 28, 3))
                    );
                }
                prevStepCenter = stepMid;
                strikesDone++;

                if (strikesDone < totalSteps) {
                    Vec3 nextL = stepPoint(strikesDone, -lateral);
                    Vec3 nextR = stepPoint(strikesDone, lateral);
                    AbstractPrimitiveDragonSpell.spawnExpandingRing(level, nextL, DragonMagicCircleEntity.ELEMENT_LIGHTNING, (float) (boltRadius * 0.85D), 6, -1);
                    AbstractPrimitiveDragonSpell.spawnExpandingRing(level, nextR, DragonMagicCircleEntity.ELEMENT_LIGHTNING, (float) (boltRadius * 0.85D), 6, -1);
                } else {
                    return false;
                }
            }
            age++;
            return true;
        }
    }

    public static final class FulminatingOrb extends SpellEffects.ActiveEffect {
        private Vec3 pos;
        private final Vec3 vel;
        private final float scale;
        private final float zapDamage;
        private final float detonateDamage;
        private final int duration;
        private final int orbEntityId;

        public FulminatingOrb(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 startPos, Vec3 dir,
                              float scale, float zapDamage, float detonateDamage, int duration) {
            super(level, dragonId, ownerId);
            this.pos = startPos;
            this.vel = dir.normalize().scale(0.55D + 0.05D * scale);
            this.scale = scale;
            this.zapDamage = zapDamage;
            this.detonateDamage = detonateDamage;
            this.duration = duration;
            DragonConstructEntity orb = AbstractPrimitiveDragonSpell.spawnFulminatingOrb(
                    level, startPos, this.vel, 1.05F + 0.45F * scale, duration + 4
            );
            this.orbEntityId = orb.getId();
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            Vec3 next = pos.add(vel);
            double orbRadius = 1.4D + 0.65D * scale;

            if (age % 2 == 0) {
                SpellVfx.lightningTrail(level, pos, orbRadius * 0.60D, (int) (4 + 2 * scale));
            }

            if (age % 10 == 0) {
                level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 1.4F, 1.65F);
            }

            if (age % 6 == 0) {
                double zapRadius = 8.0D + 2.4D * scale;
                AABB box = new AABB(pos, pos).inflate(zapRadius);
                List<LivingEntity> targets = new ArrayList<>();
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box)) {
                    if (isTarget(e) && e.getBoundingBox().getCenter().distanceToSqr(pos) <= zapRadius * zapRadius) {
                        targets.add(e);
                    }
                }
                targets.sort(Comparator.comparingDouble(e -> e.getBoundingBox().getCenter().distanceToSqr(pos)));

                DamageSource source = lightningDamage(level, dragon(), owner());
                float dmg = zapDamage * overchargeMultiplier(dragonId);

                int zaps = Math.min(3, targets.size());
                Set<UUID> pulseHits = new HashSet<>();
                for (int i = 0; i < zaps; i++) {
                    LivingEntity target = targets.get(i);
                    Vec3 tc = target.getBoundingBox().getCenter();
                    AbstractPrimitiveDragonSpell.spawnLightningBolt(level, pos, tc, 0.14F + 0.04F * scale, 7, 2);
                    SpellEffects.dealSegmentDamage(
                            level, dragonId, ownerId, null, pos, tc, 0.95D + 0.25D * scale, dmg, source, pulseHits,
                            hit -> hit.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 0))
                    );
                }
                if (zaps > 0) {
                    level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1.3F, 1.4F);
                }
            }

            BlockHitResult hit = clipBlock(pos, next);
            if (hit.getType() != HitResult.Type.MISS) {
                detonate(hit.getLocation());
                return false;
            }
            pos = next;
            if (age >= duration) {
                detonate(pos);
                return false;
            }
            return true;
        }

        private void detonate(Vec3 impact) {
            finishConstruct(orbEntityId, impact);
            double blastRadius = 5.5D + 1.8D * scale;
            dealAoE(level, dragonId, ownerId, impact, blastRadius, detonateDamage, 55, 1.05D + 0.15D * scale);

            level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 3.0F, 0.9F);
            level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 2.4F, 1.1F);

            AbstractPrimitiveDragonSpell.spawnSphereDome(level, impact, DragonWaveEntity.ELEMENT_LIGHTNING, (float) (blastRadius * 1.02D), 16, false);
            AbstractPrimitiveDragonSpell.spawnExpandingRing(level, impact, DragonMagicCircleEntity.ELEMENT_LIGHTNING, (float) (blastRadius * 1.20D), 15, -1);
            SpellVfx.lightningImpact(level, impact, blastRadius, scale, true);
        }
    }

    public static final class TempestCage extends SpellEffects.ActiveEffect {
        private final Vec3 center;
        private final float scale;
        private final float tickDamage;
        private final int duration;
        private final int pillarCount;
        private final double cageRadius;
        private final double pillarHeight;

        public TempestCage(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 center,
                           float scale, float tickDamage, int duration, int spellLevel) {
            super(level, dragonId, ownerId);
            this.center = center;
            this.scale = scale;
            this.tickDamage = tickDamage;
            this.duration = duration;
            this.pillarCount = 6 + (spellLevel >= 4 ? 2 : 0);
            this.cageRadius = 5.5D + 1.6D * scale;
            this.pillarHeight = 7.0D + 2.0D * scale;
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            if (age > duration) {
                return false;
            }

            if (age % 5 == 0) {
                for (int i = 0; i < pillarCount; i++) {
                    double angle = (Mth.TWO_PI * i) / pillarCount;
                    double px = center.x + Math.cos(angle) * cageRadius;
                    double pz = center.z + Math.sin(angle) * cageRadius;
                    AbstractPrimitiveDragonSpell.sendDraconicParticles(level, (i & 1) == 0 ? ParticleHelper.ELECTRICITY : ParticleHelper.ELECTRIC_SPARKS, px, center.y + pillarHeight * 0.55D, pz, 2, 0.28D, pillarHeight * 0.35D, 0.28D, 0.08D);
                }
            }

            if (age % 20 == 0) {
                level.playSound(null, center.x, center.y + 2.0D, center.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1.4F, 1.35F);
            }

            if (age % 8 == 0) {
                AABB box = new AABB(
                        center.x - cageRadius - 2.0D, center.y - 1.5D, center.z - cageRadius - 2.0D,
                        center.x + cageRadius + 2.0D, center.y + pillarHeight + 2.0D, center.z + cageRadius + 2.0D
                );
                DamageSource source = lightningDamage(level, dragon(), owner());
                float dmg = tickDamage * overchargeMultiplier(dragonId);

                for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
                    if (!isTarget(target)) {
                        continue;
                    }
                    Vec3 tc = target.getBoundingBox().getCenter();
                    double dx = tc.x - center.x;
                    double dz = tc.z - center.z;
                    double dist = Math.sqrt(dx * dx + dz * dz);

                    if (dist <= cageRadius + 1.5D) {
                        target.hurt(source, dmg);
                        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1));
                        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRIC_SPARKS, tc.x, tc.y, tc.z, 6, 0.35D, 0.4D, 0.35D, 0.14D);

                        if (dist >= cageRadius - 1.4D && dist > 0.1D) {
                            double pull = 0.85D + 0.12D * scale;
                            target.push((-dx / dist) * pull, 0.15D, (-dz / dist) * pull);
                            target.hurtMarked = true;
                        }
                    }
                }
            }
            return true;
        }
    }

    public static final class OverchargeSurge extends SpellEffects.ActiveEffect {
        private final int duration;
        private final float damageMultiplier;
        private final float auraShockDamage;
        private final int spellLevel;

        public OverchargeSurge(ServerLevel level, UUID dragonId, UUID ownerId, int duration,
                               float damageMultiplier, float auraShockDamage, int spellLevel) {
            super(level, dragonId, ownerId);
            this.duration = duration;
            this.damageMultiplier = damageMultiplier;
            this.auraShockDamage = auraShockDamage;
            this.spellLevel = spellLevel;
            OVERCHARGE_MULTIPLIERS.put(dragonId, damageMultiplier);
        }

        @Override
        protected void onCancel() {
            OVERCHARGE_MULTIPLIERS.remove(dragonId);
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            TamableAnimal dragon = dragon();
            if (dragon == null || age > duration) {
                OVERCHARGE_MULTIPLIERS.remove(dragonId);
                return false;
            }
            OVERCHARGE_MULTIPLIERS.put(dragonId, damageMultiplier);

            float scale = AbstractPrimitiveDragonSpell.getDragonScale(dragon);
            Vec3 chest = AbstractPrimitiveDragonSpell.getDragonChestOrigin(dragon);

            if ((IafCompat.dragon(dragon).iaf$isFlying() || !dragon.onGround()) && dragon.getDeltaMovement().horizontalDistanceSqr() > 0.04D) {
                Vec3 dm = dragon.getDeltaMovement();
                double boost = 1.035D + 0.008D * spellLevel;
                double maxHoriz = 1.65D + 0.15D * spellLevel;
                double nx = dm.x * boost;
                double nz = dm.z * boost;
                double hSq = nx * nx + nz * nz;
                if (hSq > maxHoriz * maxHoriz) {
                    double factor = maxHoriz / Math.sqrt(hSq);
                    nx *= factor;
                    nz *= factor;
                }
                dragon.setDeltaMovement(nx, dm.y, nz);
            }

            if (age % 3 == 0) {
                Vec3[] wings = AbstractPrimitiveDragonSpell.getDragonWingOrigins(dragon);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRICITY, chest.x, chest.y, chest.z, 4, 0.75D * scale, 0.55D * scale, 0.75D * scale, 0.10D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRIC_SPARKS, wings[0].x, wings[0].y, wings[0].z, 3, 0.35D * scale, 0.35D * scale, 0.35D * scale, 0.10D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, SpellVfx.VIOLET_SPARKS, wings[1].x, wings[1].y, wings[1].z, 3, 0.35D * scale, 0.35D * scale, 0.35D * scale, 0.10D);
                if (age % 12 == 0) {
                    AbstractPrimitiveDragonSpell.spawnLightningBolt(level, wings[0], wings[1], 0.09F + 0.03F * scale, 5, 1);
                }
            }

            if (age % 15 == 0) {
                double auraRadius = 4.5D + 1.5D * scale;
                if (age % 30 == 0) {
                    AbstractPrimitiveDragonSpell.spawnExpandingRing(
                            level, chest, DragonMagicCircleEntity.ELEMENT_LIGHTNING, (float) (auraRadius * 0.85D), 14, dragon.getId()
                    );
                }
                dealAoE(level, dragonId, ownerId, chest, auraRadius, auraShockDamage, 20, 0.30D);
            }
            return true;
        }
    }

    public static final class JudgmentStorm extends SpellEffects.ActiveEffect {
        private final Vec3 center;
        private final float scale;
        private final float boltDamage;
        private final int duration;

        public JudgmentStorm(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 center,
                             float scale, float boltDamage, int duration) {
            super(level, dragonId, ownerId);
            this.center = center;
            this.scale = scale;
            this.boltDamage = boltDamage;
            this.duration = duration;
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            if (age > duration) {
                return false;
            }

            double stormRadius = 11.0D + 3.2D * scale;
            double cloudY = center.y + 18.0D + 3.5D * scale;

            if (age % 4 == 0) {
                SpellVfx.stormCloud(level, new Vec3(center.x, cloudY, center.z), stormRadius * 0.62D, 1.5D, true);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.ELECTRICITY, center.x, cloudY - 1.5D, center.z, 10, stormRadius * 0.62D, 1.3D, stormRadius * 0.62D, 0.10D);
            }
            if (age % 10 == 0) {
                double a1 = level.random.nextDouble() * Mth.TWO_PI;
                double a2 = a1 + 1.5D + level.random.nextDouble() * 2.5D;
                Vec3 p1 = new Vec3(center.x + Math.cos(a1) * stormRadius * 0.65D, cloudY - 1.0D, center.z + Math.sin(a1) * stormRadius * 0.65D);
                Vec3 p2 = new Vec3(center.x + Math.cos(a2) * stormRadius * 0.65D, cloudY - 1.0D, center.z + Math.sin(a2) * stormRadius * 0.65D);
                AbstractPrimitiveDragonSpell.spawnLightningBolt(level, p1, p2, 0.16F + 0.06F * scale, 8, 2);
            }

            if (age % 5 == 1) {
                int bolts = scale >= 1.5F ? 2 : 1;
                for (int b = 0; b < bolts; b++) {
                    Vec3 strikePos = pickStormStrikePos(level, dragonId, ownerId, center, stormRadius, 14.0D, 0.65F, 14);
                    strikeSkyBolt(level, dragonId, ownerId, strikePos, cloudY - strikePos.y, 4.2D + 1.2D * scale, boltDamage, scale, true);
                }
            }
            return true;
        }
    }

    public static final class DragonsMaelstrom extends SpellEffects.ActiveEffect {
        private final float scale;
        private final float beamTickDamage;
        private final float shockwaveDamage;
        private final int spellLevel;
        private final int chargeTicks = 10;
        private final int beamTicks = 20;
        private Vec3 lastEndPoint;
        private int beamEntityId = -1;
        private int helixEntityId = -1;

        public DragonsMaelstrom(ServerLevel level, UUID dragonId, UUID ownerId, float scale,
                                float beamTickDamage, float shockwaveDamage, int spellLevel) {
            super(level, dragonId, ownerId);
            this.scale = scale;
            this.beamTickDamage = beamTickDamage;
            this.shockwaveDamage = shockwaveDamage;
            this.spellLevel = spellLevel;
        }

        private void fadeOutBeam() {
            if (beamEntityId >= 0) {
                Entity e = level.getEntity(beamEntityId);
                if (e instanceof DragonMagicBeamEntity beam && beam.isAlive()) {
                    beam.beginFadeOut(4);
                }
                beamEntityId = -1;
            }
            if (helixEntityId >= 0) {
                Entity e = level.getEntity(helixEntityId);
                if (e instanceof DragonWaveEntity helix && helix.isAlive()) {
                    helix.beginFadeOut(4);
                }
                helixEntityId = -1;
            }
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            TamableAnimal dragon = dragon();
            Player owner = owner();
            if (dragon == null || owner == null) {
                fadeOutBeam();
                return false;
            }

            var cast = AbstractPrimitiveDragonSpell.getDragonCastOrigin(dragon, owner);
            Vec3 spawnPos = cast.spellSpawnPos();
            Vec3 dir = cast.aimDir();

            if (age <= chargeTicks) {
                if (age == 1) {
                    AbstractPrimitiveDragonSpell.spawnMouthCastCircle(
                            level, dragon, owner, DragonElement.LIGHTNING, 1.45F, chargeTicks + 6, true, 0.55F
                    );
                }
                double r = (1.6D - (age / (double) chargeTicks) * 1.1D) * (1.2D + 0.6D * scale);
                for (int i = 0; i < 4; i++) {
                    double a = age * 0.7D + (Mth.TWO_PI * i) / 4.0D;
                    double ox = Math.cos(a) * r;
                    double oz = Math.sin(a) * r;
                    double oy = Math.sin(a * 2.0D) * r * 0.5D;
                    AbstractPrimitiveDragonSpell.sendDraconicParticles(level, (i & 1) == 0 ? ParticleHelper.ELECTRICITY : ParticleHelper.ELECTRIC_SPARKS, spawnPos.x + ox, spawnPos.y + oy, spawnPos.z + oz, 2, 0.12D, 0.12D, 0.12D, 0.08D);
                }
                if (age == 1 || age == 5 || age == 9) {
                    level.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2.2F, 0.7F + age * 0.12F);
                }
                return true;
            }

            int beamAge = age - chargeTicks;
            double maxRange = 46.0D + 10.0D * scale + spellLevel * 4.0D;
            Vec3 rayEnd = spawnPos.add(dir.scale(maxRange));
            BlockHitResult hit = clipBlock(spawnPos, rayEnd, owner);
            Vec3 beamEnd = hit.getType() != HitResult.Type.MISS ? hit.getLocation() : rayEnd;
            lastEndPoint = beamEnd;

            double actualRange = spawnPos.distanceTo(beamEnd);
            double beamRadius = 2.4D + 0.90D * scale;

            if (beamAge == 1) {
                DragonMagicBeamEntity laser = AbstractPrimitiveDragonSpell.spawnFollowedMouthBeam(
                        level, dragon, owner,
                        DragonMagicBeamEntity.ELEMENT_LIGHTNING,
                        DragonMagicBeamEntity.STYLE_BEAM,
                        0.76F + 0.34F * scale,
                        (float) maxRange,
                        beamTicks + 4
                );
                this.beamEntityId = laser.getId();
                DragonWaveEntity helix = AbstractPrimitiveDragonSpell.spawnHelixPillar(
                        level, spawnPos,
                        DragonWaveEntity.ELEMENT_LIGHTNING,
                        1.45F + 0.62F * scale,
                        (float) maxRange,
                        DragonMagicCircleEntity.yawFromDirection(dir),
                        DragonMagicCircleEntity.pitchFromDirection(dir),
                        beamTicks + 4,
                        dragon.getId()
                );
                this.helixEntityId = helix.getId();
                level.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 3.0F, 0.75F);
                level.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 3.2F, 0.7F);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.FLASH, spawnPos.x, spawnPos.y, spawnPos.z, 2, 0.2D, 0.2D, 0.2D, 0.0D);
            }

            if (beamAge % 2 == 1) {
                int steps = Math.max(8, Math.min(18, (int) (actualRange / 2.8D)));
                for (int i = 1; i <= steps; i++) {
                    Vec3 p = spawnPos.lerp(beamEnd, (double) i / steps);
                    SpellVfx.lightningTrail(level, p, 0.65D * scale, 2);
                }
            }
            if (beamAge % 5 == 0) {
                AbstractPrimitiveDragonSpell.spawnLightningBolt(level, spawnPos, beamEnd, 0.18F + 0.08F * scale, 6, 2);
            }

            if (beamAge % 2 == 1) {
                DamageSource source = lightningDamage(level, dragon, owner);
                float dmg = beamTickDamage * overchargeMultiplier(dragonId);
                SpellEffects.dealSegmentDamage(
                        level, dragonId, ownerId, null, spawnPos, beamEnd, beamRadius, dmg, source, new HashSet<>(),
                        target -> {
                            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
                            target.push(dir.x * 0.45D, 0.12D, dir.z * 0.45D);
                            target.hurtMarked = true;
                        }
                );
            }

            if (beamAge >= beamTicks) {
                Vec3 blastCenter = lastEndPoint != null ? lastEndPoint : beamEnd;
                double shockwaveRadius = 10.0D + 3.0D * scale + spellLevel * 0.8D;
                dealAoE(level, dragonId, ownerId, blastCenter, shockwaveRadius, shockwaveDamage, 80, 1.55D + 0.25D * scale);

                level.playSound(null, blastCenter.x, blastCenter.y, blastCenter.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 4.0F, 0.65F);
                level.playSound(null, blastCenter.x, blastCenter.y, blastCenter.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 3.5F, 0.75F);

                AbstractPrimitiveDragonSpell.spawnSphereDome(level, blastCenter, DragonWaveEntity.ELEMENT_LIGHTNING, (float) (shockwaveRadius * 1.05D), 22, false);
                AbstractPrimitiveDragonSpell.spawnExpandingRing(level, blastCenter, DragonMagicCircleEntity.ELEMENT_LIGHTNING, (float) (shockwaveRadius * 1.25D), 18, -1);
                SpellVfx.lightningImpact(level, blastCenter, shockwaveRadius, scale, true);
                return false;
            }
            return true;
        }
    }
}
