package com.draconicimpulse.compat.irons.spell.fire;

import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.compat.irons.DragonMagic;
import com.draconicimpulse.compat.irons.entity.DragonConstructEntity;
import com.draconicimpulse.compat.irons.entity.DragonLanceEntity;
import com.draconicimpulse.compat.irons.entity.DragonVortexEntity;
import com.draconicimpulse.compat.irons.entity.DragonWaveEntity;
import com.draconicimpulse.compat.irons.spell.AbstractPrimitiveDragonSpell;
import com.draconicimpulse.compat.irons.spell.SpellEffects;
import com.draconicimpulse.compat.irons.spell.SpellVfx;
import com.draconicimpulse.entity.DragonMagicBeamEntity;
import com.draconicimpulse.entity.DragonMagicCircleEntity;
import com.draconicimpulse.entity.DragonSpellOrigin;
import com.draconicimpulse.particle.ModParticles;

import io.redspace.ironsspellbooks.util.ParticleHelper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;

public final class FireSpells {
    private FireSpells() {
    }

    public static void add(SpellEffects.ActiveEffect effect) {
        SpellEffects.add(effect);
    }

    public static int brandArea(
            ServerLevel level,
            UUID dragonId,
            @Nullable UUID ownerId,
            Vec3 center,
            double radius,
            float scale,
            float damage,
            int spellLevel
    ) {
        return brandArea(level, dragonId, ownerId, center, radius, scale, damage, spellLevel, true);
    }

    public static int brandArea(
            ServerLevel level,
            UUID dragonId,
            @Nullable UUID ownerId,
            Vec3 center,
            double radius,
            float scale,
            float damage,
            int spellLevel,
            boolean allowGriefing
    ) {
        AABB box = new AABB(center, center).inflate(radius + 1.0D, 4.5D, radius + 1.0D);
        double radiusSq = radius * radius;
        int marked = 0;
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (!SpellEffects.isSafeTarget(level, dragonId, ownerId, target)) {
                continue;
            }
            if (target.getBoundingBox().getCenter().distanceToSqr(center) > radiusSq) {
                continue;
            }
            add(new EmberBrand(level, dragonId, ownerId, target, scale, damage, spellLevel, 40).withGriefing(allowGriefing));
            marked++;
        }
        return marked;
    }

    static DamageSource fireDamage(ServerLevel level, @Nullable TamableAnimal dragon, @Nullable Player owner) {
        return SpellEffects.buildDamage(level, dragon, owner, level.damageSources().inFire());
    }

    public static void dealAoE(
            ServerLevel level,
            UUID dragonId,
            UUID ownerId,
            Vec3 center,
            double radius,
            float damage,
            int fireSeconds,
            double knockback
    ) {
        DamageSource source = fireDamage(level, SpellEffects.resolveDragon(level, dragonId), SpellEffects.resolveOwner(level, ownerId));
        SpellEffects.dealAoE(level, dragonId, ownerId, center, radius, damage, 0.35D, knockback, 0.85D, source,
                fireSeconds > 0 ? target -> target.setSecondsOnFire(fireSeconds) : null);
    }

    public static void scatterFire(ServerLevel level, UUID dragonId, Vec3 center, double radius, int attempts) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return;
        }
        TamableAnimal dragon = SpellEffects.resolveDragon(level, dragonId);
        RandomSource rand = level.random;
        for (int i = 0; i < attempts; i++) {
            double angle = rand.nextDouble() * Mth.TWO_PI;
            double dist = Math.sqrt(rand.nextDouble()) * radius;
            int bx = Mth.floor(center.x + Math.cos(angle) * dist);
            int bz = Mth.floor(center.z + Math.sin(angle) * dist);
            int baseY = Mth.floor(center.y);
            for (int dy = 2; dy >= -3; dy--) {
                BlockPos pos = new BlockPos(bx, baseY + dy, bz);
                if (dragon != null && pos.distToCenterSqr(dragon.position()) < 9.0D) {
                    break;
                }
                if (level.isEmptyBlock(pos) && BaseFireBlock.canBePlacedAt(level, pos, Direction.UP)) {
                    level.setBlock(pos, BaseFireBlock.getState(level, pos), 3);
                    break;
                }
            }
        }
    }

    public static final class MagmaBoulder extends SpellEffects.ActiveEffect {
        private Vec3 pos;
        private Vec3 vel;
        private final float scale;
        private final float damage;
        private final int spellLevel;
        private final int meteorEntityId;

        public MagmaBoulder(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 startPos, Vec3 initialVel,
                            float scale, float damage, int spellLevel) {
            super(level, dragonId, ownerId);
            this.pos = startPos;
            this.vel = initialVel;
            this.scale = scale;
            this.damage = damage;
            this.spellLevel = spellLevel;
            DragonConstructEntity meteor = AbstractPrimitiveDragonSpell.spawnMeteor(
                    level, startPos, initialVel, 0.72F + 0.38F * scale, 0.065F, 0.985F, 95, false
            );
            this.meteorEntityId = meteor.getId();
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            if (age > 90) {
                detonate(pos);
                return false;
            }

            Vec3 next = pos.add(vel);
            BlockHitResult blockHit = clipBlock(pos, next);
            if (blockHit.getType() != HitResult.Type.MISS) {
                detonate(blockHit.getLocation());
                return false;
            }

            LivingEntity hit = findFirstTarget(pos, next, 0.85D + 0.35D * scale);
            if (hit != null) {
                detonate(hit.getBoundingBox().getCenter());
                return false;
            }

            double spread = 0.22D + 0.12D * scale;
            SpellVfx.fireballTrail(level, pos, spread, false, age);
            if (age % 3 == 0) {
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.LAVA, pos.x, pos.y, pos.z, 1, spread * 0.5D, spread * 0.5D, spread * 0.5D, 0.03D);
            }

            pos = next;
            vel = vel.scale(0.985D).add(0.0D, -0.065D, 0.0D);
            return true;
        }

        private void detonate(Vec3 impact) {
            finishConstruct(meteorEntityId, impact);
            double blastRadius = 3.6D + 1.25D * scale + 0.35D * spellLevel;
            dealAoE(level, dragonId, ownerId, impact, blastRadius, damage, 6 + spellLevel, 0.75D + 0.15D * scale);
            if (allowGriefing) {
                scatterFire(level, dragonId, impact, blastRadius * 0.75D, (int) (8 + 4 * scale));
            }

            level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 2.2F, 0.75F);
            level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.LAVA_EXTINGUISH, SoundSource.HOSTILE, 1.4F, 0.65F);

            SpellVfx.fireImpact(level, impact, blastRadius, scale, true);

            AbstractPrimitiveDragonSpell.spawnSphereDome(level, impact, DragonWaveEntity.ELEMENT_FIRE, (float) (blastRadius * 0.92D), 14, true);

            add(new MoltenPool(level, dragonId, ownerId, impact, blastRadius * 0.85D, damage * 0.25F, 100).withGriefing(allowGriefing));
        }
    }

    public static final class MoltenPool extends SpellEffects.ActiveEffect {
        private final Vec3 center;
        private final double radius;
        private final float tickDamage;
        private final int duration;

        public MoltenPool(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 center, double radius, float tickDamage, int duration) {
            super(level, dragonId, ownerId);
            this.center = center;
            this.radius = radius;
            this.tickDamage = tickDamage;
            this.duration = duration;
            AbstractPrimitiveDragonSpell.spawnGroundSeal(
                    level, center.add(0.0D, 0.08D, 0.0D), DragonMagicCircleEntity.ELEMENT_FIRE,
                    (float) radius, duration, -1
            );
            AbstractPrimitiveDragonSpell.spawnVortex(
                    level, center, DragonVortexEntity.ELEMENT_FIRE, DragonVortexEntity.STYLE_THERMAL_UPDRAFT,
                    (float) (radius * 0.68D), (float) (radius * 0.42D), (float) Math.max(1.8D, radius * 0.55D),
                    duration, -1, 0.0F
            );
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            if (age > duration) {
                return false;
            }
            if (age % 25 == 0) {
                AbstractPrimitiveDragonSpell.spawnExpandingRing(
                        level, center.add(0.0D, 0.14D, 0.0D), DragonMagicCircleEntity.ELEMENT_FIRE,
                        (float) (radius * 1.05D), 14, -1
                );
            }
            if (age % 5 == 0) {
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.EMBERS, center.x, center.y + 0.2D, center.z, 4, radius * 0.55D, 0.15D, radius * 0.55D, 0.04D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.FIRE, center.x, center.y + 0.2D, center.z, 3, radius * 0.5D, 0.18D, radius * 0.5D, 0.02D);
            }
            if (age % 12 == 0) {
                dealAoE(level, dragonId, ownerId, center, radius, tickDamage, 4, 0.0D);
            }
            return true;
        }
    }

    public static final class ScorchingBarrage extends SpellEffects.ActiveEffect {
        private static final int CIRCLE_COUNT = DragonSpellOrigin.BARRAGE_COUNT;
        private static final int WARMUP_TICKS = 2;
        private final int intervalTicks;
        private final float damagePerOrb;
        private final int spellLevel;
        @Nullable
        private final UUID targetId;
        private final int[] circleIds = new int[CIRCLE_COUNT];
        private Vec3 lastAimPoint;
        private boolean circlesSpawned = false;
        private int shotsFired = 0;

        public ScorchingBarrage(ServerLevel level, UUID dragonId, @Nullable UUID ownerId,
                                int intervalTicks, float damagePerOrb, int spellLevel,
                                @Nullable UUID targetId, @Nullable Vec3 initialAimPoint) {
            super(level, dragonId, ownerId);
            this.intervalTicks = Math.max(1, intervalTicks);
            this.damagePerOrb = damagePerOrb;
            this.spellLevel = spellLevel;
            this.targetId = targetId;
            this.lastAimPoint = initialAimPoint;
            java.util.Arrays.fill(this.circleIds, -1);
        }

        private void fadeActiveCircles() {
            for (int id : circleIds) {
                if (id >= 0 && level.getEntity(id) instanceof DragonMagicCircleEntity circle && circle.isAlive()) {
                    circle.beginFadeOut(5);
                }
            }
        }

        private Vec3 resolveAimPoint(TamableAnimal dragon, @Nullable Player owner) {
            if (owner != null && targetId == null) {
                return DragonSpellOrigin.resolveMountedAimPoint(level, dragon, owner, 64.0D);
            }
            if (targetId != null && level.getEntity(targetId) instanceof LivingEntity target && target.isAlive()) {
                return target.getBoundingBox().getCenter();
            }
            LivingEntity liveTarget = dragon.getTarget();
            if (liveTarget != null && liveTarget.isAlive()) {
                return liveTarget.getBoundingBox().getCenter();
            }
            if (lastAimPoint != null) {
                return lastAimPoint;
            }
            return dragon.position().add(DragonSpellOrigin.computeAimDirection(dragon, null, null, 1.0F).scale(24.0D));
        }

        @Override
        protected void onCancel() {
            fadeActiveCircles();
        }

        @Override
        public boolean tick(MinecraftServer server) {
            Player owner = owner();
            TamableAnimal dragon;
            if (ownerId != null && targetId == null) {
                dragon = owner != null ? DragonMagic.getPilotedDragon(owner) : null;
                if (dragon == null || !dragon.getUUID().equals(dragonId)) {
                    fadeActiveCircles();
                    return false;
                }
            } else {
                dragon = dragon();
                if (dragon == null) {
                    fadeActiveCircles();
                    return false;
                }
            }

            float scale = DragonSpellOrigin.getScale(dragon);
            Vec3 aimPoint = resolveAimPoint(dragon, owner);
            lastAimPoint = aimPoint;
            SoundSource soundSource = owner != null ? SoundSource.PLAYERS : SoundSource.HOSTILE;

            if (!circlesSpawned) {
                circlesSpawned = true;
                float circleRadius = Math.max(0.72F, 0.78F * scale);
                int circleDuration = WARMUP_TICKS + (CIRCLE_COUNT - 1) * intervalTicks + 12;
                for (int i = 0; i < CIRCLE_COUNT; i++) {
                    Vec3 circlePos = DragonSpellOrigin.computeBarrageCirclePos(dragon, i, 1.0F);
                    Vec3 toTarget = aimPoint.subtract(circlePos);
                    Vec3 dir = toTarget.lengthSqr() > 1.0E-6D
                            ? toTarget.normalize()
                            : DragonSpellOrigin.computeAimDirection(dragon, owner, aimPoint, 1.0F);
                    DragonMagicCircleEntity circle = AbstractPrimitiveDragonSpell.spawnFormationCircle(
                            level, dragon, i, circlePos, dir,
                            DragonMagicCircleEntity.ELEMENT_FIRE, circleRadius, circleDuration
                    );
                    circleIds[i] = circle.getId();
                }
                level.playSound(null, dragon.getX(), dragon.getY() + 1.5D * scale, dragon.getZ(),
                        SoundEvents.FIRECHARGE_USE, soundSource, 1.8F, 1.05F);
            } else {
                for (int i = shotsFired; i < CIRCLE_COUNT; i++) {
                    int id = circleIds[i];
                    if (id >= 0 && level.getEntity(id) instanceof DragonMagicCircleEntity circle && circle.isAlive()) {
                        Vec3 circlePos = DragonSpellOrigin.computeBarrageCirclePos(dragon, i, 1.0F);
                        Vec3 toTarget = aimPoint.subtract(circlePos);
                        if (toTarget.lengthSqr() > 1.0E-6D) {
                            Vec3 dir = toTarget.normalize();
                            circle.setCircleYaw(DragonMagicCircleEntity.yawFromDirection(dir));
                            circle.setCirclePitch(DragonMagicCircleEntity.pitchFromDirection(dir));
                        }
                    }
                }
            }

            if (age >= WARMUP_TICKS && (age - WARMUP_TICKS) % intervalTicks == 0) {
                int slot = shotsFired;
                Vec3 circlePos = DragonSpellOrigin.computeBarrageCirclePos(dragon, slot, 1.0F);
                Vec3 toTarget = aimPoint.subtract(circlePos);
                Vec3 shotDir = toTarget.lengthSqr() > 1.0E-6D
                        ? toTarget.normalize()
                        : DragonSpellOrigin.computeAimDirection(dragon, owner, aimPoint, 1.0F);
                Vec3 spawnPos = DragonSpellOrigin.computeBarrageSpawnPos(circlePos, shotDir, scale);

                int id = circleIds[slot];
                if (id >= 0 && level.getEntity(id) instanceof DragonMagicCircleEntity circle && circle.isAlive()) {
                    circle.setCircleYaw(DragonMagicCircleEntity.yawFromDirection(shotDir));
                    circle.setCirclePitch(DragonMagicCircleEntity.pitchFromDirection(shotDir));
                    circle.beginFadeOut(7);
                }

                double speed = 2.15D + 0.15D * scale;
                add(new SolarOrb(level, dragonId, ownerId, spawnPos, shotDir.scale(speed), scale, damagePerOrb, spellLevel).withGriefing(allowGriefing));

                level.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z,
                        SoundEvents.BLAZE_SHOOT, soundSource, 1.5F, 0.85F + shotsFired * 0.08F);
                SpellVfx.castFlash(level, spawnPos, DragonElement.FIRE, scale * 0.72F);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.FIERY_SPARKS, spawnPos.x, spawnPos.y, spawnPos.z, 6, 0.24D * scale, 0.24D * scale, 0.24D * scale, 0.10D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.FIRE, spawnPos.x, spawnPos.y, spawnPos.z, 4, 0.18D * scale, 0.18D * scale, 0.18D * scale, 0.06D);

                shotsFired++;
                if (shotsFired >= CIRCLE_COUNT) {
                    return false;
                }
            }
            age++;
            return true;
        }
    }

    public static final class SolarOrb extends SpellEffects.ActiveEffect {
        private Vec3 pos;
        private final Vec3 vel;
        private final float scale;
        private final float damage;
        private final int spellLevel;
        private final int meteorEntityId;

        public SolarOrb(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 startPos, Vec3 vel,
                        float scale, float damage, int spellLevel) {
            super(level, dragonId, ownerId);
            this.pos = startPos;
            this.vel = vel;
            this.scale = scale;
            this.damage = damage;
            this.spellLevel = spellLevel;
            DragonConstructEntity meteor = AbstractPrimitiveDragonSpell.spawnMeteor(
                    level, startPos, vel, 0.52F + 0.28F * scale, 0.0F, 1.0F, 48, true
            );
            this.meteorEntityId = meteor.getId();
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            if (age > 45) {
                explode(pos);
                return false;
            }
            Vec3 next = pos.add(vel);

            BlockHitResult blockHit = clipBlock(pos, next);
            if (blockHit.getType() != HitResult.Type.MISS) {
                explode(blockHit.getLocation());
                return false;
            }

            LivingEntity hit = findFirstTarget(pos, next, 0.7D + 0.28D * scale);
            if (hit != null) {
                explode(hit.getBoundingBox().getCenter());
                return false;
            }

            double spread = 0.18D + 0.10D * scale;
            SpellVfx.fireballTrail(level, pos, spread, true, age);

            pos = next;
            return true;
        }

        private void explode(Vec3 impact) {
            finishConstruct(meteorEntityId, impact);
            double splashRadius = 2.6D + 0.85D * scale;
            dealAoE(level, dragonId, ownerId, impact, splashRadius, damage, 4 + spellLevel, 0.45D);
            level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.5F, 0.8F);
            AbstractPrimitiveDragonSpell.spawnSphereDome(level, impact, DragonWaveEntity.ELEMENT_FIRE, (float) (splashRadius * 0.90D), 11, false);
            SpellVfx.fireImpact(level, impact, splashRadius, scale, false);
        }
    }

    public static final class SearingLance extends SpellEffects.ActiveEffect {
        private Vec3 pos;
        private final Vec3 dir;
        private final double speed;
        private final double maxRange;
        private double traveled = 0.0D;
        private final float scale;
        private final float pierceDamage;
        private final float endExplosionDamage;
        private final int spellLevel;
        private final Set<UUID> pierced = new HashSet<>();
        private final int lanceEntityId;

        public SearingLance(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 startPos, Vec3 dir,
                            float scale, float pierceDamage, float endExplosionDamage, int spellLevel) {
            super(level, dragonId, ownerId);
            this.pos = startPos;
            this.dir = dir.normalize();
            this.speed = 3.1D + 0.25D * scale;
            this.maxRange = 46.0D + 8.0D * scale + spellLevel * 3.0D;
            this.scale = scale;
            this.pierceDamage = pierceDamage;
            this.endExplosionDamage = endExplosionDamage;
            this.spellLevel = spellLevel;
            DragonLanceEntity lance = AbstractPrimitiveDragonSpell.spawnLanceProjectile(
                    level, startPos, this.dir.scale(this.speed),
                    DragonLanceEntity.ELEMENT_FIRE, DragonLanceEntity.MODE_PROJECTILE,
                    4.8F + 2.0F * scale, 0.46F + 0.24F * scale, 28.0F, 45, false
            );
            this.lanceEntityId = lance.getId();
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            Vec3 next = pos.add(dir.scale(speed));
            double lanceRadius = 1.15D + 0.45D * scale;

            int samples = 3;
            for (int i = 0; i < samples; i++) {
                Vec3 p = pos.lerp(next, (double) i / samples);
                double sheathSpread = 0.26D * scale;
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ModParticles.DRAGON_FIRE_SPARK.get(), p.x, p.y, p.z, 2, sheathSpread, sheathSpread, sheathSpread, 0.07D);
                if (i == 1) {
                    AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.FIERY_SPARKS, p.x, p.y, p.z, 3, sheathSpread * 0.65D, sheathSpread * 0.65D, sheathSpread * 0.65D, 0.09D);
                    AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ModParticles.DRAGON_FIRE_FLARE.get(), p.x, p.y, p.z, 1, sheathSpread * 0.45D, sheathSpread * 0.45D, sheathSpread * 0.45D, 0.03D);
                }
            }

            DamageSource source = fireDamage(level, dragon(), owner());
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
                target.setSecondsOnFire(7 + spellLevel);
                target.push(dir.x * 0.8D, 0.25D, dir.z * 0.8D);
                target.hurtMarked = true;
                Vec3 tc = target.getBoundingBox().getCenter();
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.FLASH, tc.x, tc.y, tc.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.FIERY_SPARKS, tc.x, tc.y, tc.z, 10, 0.55D, 0.55D, 0.55D, 0.18D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.FIRE, tc.x, tc.y, tc.z, 8, 0.5D, 0.5D, 0.5D, 0.14D);
            }

            BlockHitResult blockHit = clipBlock(pos, next);
            if (blockHit.getType() != HitResult.Type.MISS) {
                terminalExplode(blockHit.getLocation());
                return false;
            }

            traveled += speed;
            pos = next;
            if (traveled >= maxRange || age > 40) {
                terminalExplode(pos);
                return false;
            }
            return true;
        }

        private void terminalExplode(Vec3 impact) {
            embedLance(lanceEntityId, impact, 7);
            double blastRadius = 4.6D + 1.6D * scale + 0.4D * spellLevel;
            dealAoE(level, dragonId, ownerId, impact, blastRadius, endExplosionDamage, 8 + spellLevel, 0.95D + 0.15D * scale);
            if (allowGriefing) {
                scatterFire(level, dragonId, impact, blastRadius * 0.65D, (int) (10 + 4 * scale));
            }

            level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 2.8F, 0.65F);
            AbstractPrimitiveDragonSpell.spawnSphereDome(level, impact, DragonWaveEntity.ELEMENT_FIRE, (float) (blastRadius * 0.95D), 15, false);
            AbstractPrimitiveDragonSpell.spawnExpandingRing(level, impact, DragonMagicCircleEntity.ELEMENT_FIRE, (float) (blastRadius * 1.15D), 14, -1);
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.FLASH, impact.x, impact.y, impact.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            SpellVfx.fireImpact(level, impact, blastRadius, scale, true);
        }
    }

    public static final class FlameVortex extends SpellEffects.ActiveEffect {
        private final Vec3 baseCenter;
        private final float scale;
        private final float tickDamage;
        private final int spellLevel;
        private final int duration;

        public FlameVortex(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 baseCenter,
                           float scale, float tickDamage, int spellLevel, int duration) {
            super(level, dragonId, ownerId);
            this.baseCenter = baseCenter;
            this.scale = scale;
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

            double radius = 5.0D + 1.6D * scale;
            double height = 9.0D + 2.5D * scale;

            if (age % 2 == 0) {
                int layers = 5;
                double spinOffset = age * 0.42D;
                for (int i = 0; i < layers; i++) {
                    double frac = (double) i / layers;
                    double y = baseCenter.y + frac * height;
                    double ringR = radius * (0.40D + 0.68D * frac);
                    for (int arm = 0; arm < 2; arm++) {
                        double angle = spinOffset + frac * 4.5D + arm * Math.PI;
                        double px = baseCenter.x + Math.cos(angle) * ringR;
                        double pz = baseCenter.z + Math.sin(angle) * ringR;
                        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, (i & 1) == 0 ? ParticleHelper.FIRE : ParticleHelper.EMBERS, px, y, pz, 2, 0.20D, 0.20D, 0.20D, 0.05D);
                    }
                }
            }
            if (age % 4 == 0) {
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.FIERY_SPARKS, baseCenter.x, baseCenter.y + height * 0.55D, baseCenter.z, 6, radius * 0.45D, height * 0.30D, radius * 0.45D, 0.08D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.LAVA, baseCenter.x, baseCenter.y + 1.0D, baseCenter.z, 3, radius * 0.35D, 0.8D, radius * 0.35D, 0.08D);
            }
            if (age % 18 == 0) {
                level.playSound(null, baseCenter.x, baseCenter.y + 2.0D, baseCenter.z, SoundEvents.BLAZE_BURN, SoundSource.PLAYERS, 1.8F, 0.65F);
            }

            double pullRadius = radius * 1.35D;
            AABB box = new AABB(
                    baseCenter.x - pullRadius, baseCenter.y - 1.5D, baseCenter.z - pullRadius,
                    baseCenter.x + pullRadius, baseCenter.y + height + 1.5D, baseCenter.z + pullRadius
            );
            boolean doPull = (age % 4 == 0);
            boolean doDamage = (age % 10 == 0);
            if (doPull || doDamage) {
                DamageSource source = fireDamage(level, dragon(), owner());

                for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
                    if (!isTarget(target)) {
                        continue;
                    }
                    Vec3 tc = target.getBoundingBox().getCenter();
                    double dx = baseCenter.x - tc.x;
                    double dz = baseCenter.z - tc.z;
                    double horizDist = Math.sqrt(dx * dx + dz * dz);
                    if (horizDist > pullRadius) {
                        continue;
                    }
                    if (doPull && horizDist > 0.4D) {
                        double inv = 1.0D / horizDist;
                        double pullStr = 0.26D + 0.04D * scale;
                        double swirlStr = 0.16D;
                        double vx = dx * inv * pullStr - dz * inv * swirlStr;
                        double vz = dz * inv * pullStr + dx * inv * swirlStr;
                        double vy = tc.y < baseCenter.y + height * 0.45D ? 0.12D : -0.04D;
                        target.push(vx, vy, vz);
                        target.hurtMarked = true;
                    }
                    if (doDamage && horizDist <= radius) {
                        target.hurt(source, tickDamage);
                        target.setSecondsOnFire(4 + spellLevel);
                    }
                }
            }
            return true;
        }
    }

    public static final class FlameCyclone extends SpellEffects.ActiveEffect {
        private static final int DURATION = 70;
        private Vec3 pos;
        private final Vec3 dir;
        private final float scale;
        private final float tickDamage;
        private final int spellLevel;
        private final boolean hugGround;
        private final double stepSpeed;
        private final double radius;
        private final double height;
        private final int vortexEntityId;

        public FlameCyclone(
                ServerLevel level, UUID dragonId, @Nullable UUID ownerId, Vec3 startPos, Vec3 dir,
                float scale, float tickDamage, int spellLevel, boolean hugGround
        ) {
            super(level, dragonId, ownerId);
            this.pos = startPos;
            this.dir = dir.normalize();
            this.scale = scale;
            this.tickDamage = tickDamage;
            this.spellLevel = spellLevel;
            this.hugGround = hugGround;
            this.stepSpeed = 0.34D + 0.04D * scale;
            this.radius = 2.4D + 0.55D * scale + 0.20D * spellLevel;
            this.height = 4.4D + 1.1D * scale;
            DragonVortexEntity vortex = AbstractPrimitiveDragonSpell.spawnVortex(
                    level, startPos, DragonVortexEntity.ELEMENT_FIRE, DragonVortexEntity.STYLE_FLAME_CYCLONE,
                    (float) (this.radius * 0.52D), (float) (this.radius * 0.96D), (float) this.height,
                    DURATION + 4, -1, 0.0F
            );
            this.vortexEntityId = vortex.getId();
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            if (age > DURATION) {
                fadeVortex(4);
                return false;
            }

            Vec3 next = pos.add(dir.scale(stepSpeed));
            if (hugGround) {
                double surfY = SpellEffects.findSurfaceY(level, next.x, pos.y, next.z, 3, 5);
                if (Math.abs(surfY - pos.y) <= 3.5D) {
                    next = new Vec3(next.x, surfY, next.z);
                } else {
                    BlockHitResult wallHit = clipBlock(pos.add(0.0D, 1.0D, 0.0D), next.add(0.0D, 1.0D, 0.0D));
                    if (wallHit.getType() != HitResult.Type.MISS) {
                        fadeVortex(4);
                        return false;
                    }
                }
            } else {
                BlockHitResult blockHit = clipBlock(pos, next);
                if (blockHit.getType() != HitResult.Type.MISS) {
                    fadeVortex(4);
                    return false;
                }
            }
            pos = next;

            Entity vortexEntity = level.getEntity(vortexEntityId);
            if (vortexEntity instanceof DragonVortexEntity vortex && vortex.isAlive()) {
                vortex.setPos(pos.x, pos.y, pos.z);
            }

            if (age % 2 == 1) {
                SpellVfx.flameCycloneTick(level, pos, radius, height, age);
            }
            if (age % 16 == 1) {
                level.playSound(null, pos.x, pos.y + height * 0.4D, pos.z, SoundEvents.BLAZE_BURN,
                        ownerId != null ? SoundSource.PLAYERS : SoundSource.HOSTILE, 1.35F, 0.85F);
            }

            boolean doPull = (age % 4 == 0);
            boolean doDamage = (age % 10 == 0);
            if (doPull || doDamage) {
                double pullRadius = radius * 1.25D;
                AABB box = new AABB(
                        pos.x - pullRadius, pos.y - 1.2D, pos.z - pullRadius,
                        pos.x + pullRadius, pos.y + height + 1.2D, pos.z + pullRadius
                );
                DamageSource source = fireDamage(level, dragon(), owner());
                for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
                    if (!isTarget(target)) {
                        continue;
                    }
                    Vec3 tc = target.getBoundingBox().getCenter();
                    double dx = pos.x - tc.x;
                    double dz = pos.z - tc.z;
                    double horizDist = Math.hypot(dx, dz);
                    if (horizDist > pullRadius) {
                        continue;
                    }
                    if (doPull && horizDist > 0.35D) {
                        double inv = 1.0D / horizDist;
                        double pullStr = 0.16D + 0.025D * scale;
                        double swirlStr = 0.14D;
                        double vx = dx * inv * pullStr - dz * inv * swirlStr;
                        double vz = dz * inv * pullStr + dx * inv * swirlStr;
                        double vy = tc.y < pos.y + height * 0.42D ? 0.14D : 0.02D;
                        target.push(vx, vy, vz);
                        target.hurtMarked = true;
                    }
                    if (doDamage && horizDist <= radius) {
                        target.hurt(source, tickDamage);
                        target.setSecondsOnFire(4 + spellLevel);
                    }
                }
            }
            return true;
        }

        private void fadeVortex(int ticks) {
            Entity vortexEntity = level.getEntity(vortexEntityId);
            if (vortexEntity instanceof DragonVortexEntity vortex && vortex.isAlive()) {
                vortex.beginFadeOut(ticks);
            }
        }
    }

    public static final class EmberBrand extends SpellEffects.ActiveEffect {
        private final UUID targetId;
        private Vec3 lastPos;
        private final float scale;
        private final float damage;
        private final int spellLevel;
        private final int duration;
        private final int visualEntityId;
        private final double brandRadius;

        public EmberBrand(
                ServerLevel level, UUID dragonId, @Nullable UUID ownerId, LivingEntity target,
                float scale, float damage, int spellLevel, int duration
        ) {
            super(level, dragonId, ownerId);
            this.targetId = target.getUUID();
            this.lastPos = target.getBoundingBox().getCenter();
            this.scale = scale;
            this.damage = damage;
            this.spellLevel = spellLevel;
            this.duration = duration;
            this.brandRadius = Math.max(0.75D, target.getBbWidth() * 0.85D + 0.25D);
            DragonConstructEntity brand = AbstractPrimitiveDragonSpell.spawnEmberBrand(
                    level, target, (float) this.brandRadius, duration + 2
            );
            this.visualEntityId = brand.getId();
            target.setSecondsOnFire(3);
            SpellVfx.emberBrandTick(level, this.lastPos, this.brandRadius);
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            Entity e = level.getEntity(targetId);
            LivingEntity target = e instanceof LivingEntity living ? living : null;
            if (target == null || !target.isAlive() || target.isRemoved()) {
                detonate(null);
                return false;
            }
            lastPos = target.getBoundingBox().getCenter();

            if (age % 3 == 0) {
                SpellVfx.emberBrandTick(level, lastPos, brandRadius);
            }
            if (age % 10 == 0 && age < duration) {
                if (isTarget(target)) {
                    DamageSource source = fireDamage(level, dragon(), owner());
                    target.hurt(source, damage * 0.16F);
                    target.setSecondsOnFire(2);
                }
                level.playSound(null, lastPos.x, lastPos.y, lastPos.z, SoundEvents.CAMPFIRE_CRACKLE,
                        ownerId != null ? SoundSource.PLAYERS : SoundSource.HOSTILE, 1.3F, 0.85F + (age / (float) duration) * 0.35F);
            }

            if (age >= duration) {
                detonate(target);
                return false;
            }
            return true;
        }

        private void detonate(@Nullable LivingEntity primary) {
            finishConstruct(visualEntityId, lastPos);
            double blastRadius = 3.5D + 0.75D * scale + 0.25D * spellLevel;
            if (primary != null && primary.isAlive() && isTarget(primary)) {
                primary.invulnerableTime = 0;
            }
            dealAoE(level, dragonId, ownerId, lastPos, blastRadius, damage, 5 + spellLevel, 0.72D + 0.12D * scale);
            if (allowGriefing) {
                scatterFire(level, dragonId, lastPos, blastRadius * 0.55D, 4);
            }

            SoundSource src = ownerId != null ? SoundSource.PLAYERS : SoundSource.HOSTILE;
            level.playSound(null, lastPos.x, lastPos.y, lastPos.z, SoundEvents.GENERIC_EXPLODE, src, 2.2F, 0.82F);
            level.playSound(null, lastPos.x, lastPos.y, lastPos.z, SoundEvents.FIRECHARGE_USE, src, 1.8F, 0.72F);
            AbstractPrimitiveDragonSpell.spawnSphereDome(level, lastPos, DragonWaveEntity.ELEMENT_FIRE, (float) (blastRadius * 0.92D), 13, false);
            AbstractPrimitiveDragonSpell.spawnExpandingRing(level, lastPos, DragonMagicCircleEntity.ELEMENT_FIRE, (float) (blastRadius * 1.10D), 12, -1);
            SpellVfx.fireImpact(level, lastPos, blastRadius, scale, true);
        }
    }

    public static final class VolcanicRain extends SpellEffects.ActiveEffect {
        private final Vec3 center;
        private final float scale;
        private final float meteorDamage;
        private final int spellLevel;
        private final int duration;

        public VolcanicRain(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 center,
                            float scale, float meteorDamage, int spellLevel, int duration) {
            super(level, dragonId, ownerId);
            this.center = center;
            this.scale = scale;
            this.meteorDamage = meteorDamage;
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
                Vec3 skyPortal = center.add(0.0D, 20.0D + 3.5D * scale, 0.0D);
                AbstractPrimitiveDragonSpell.spawnGroundSeal(
                        level, skyPortal, DragonMagicCircleEntity.ELEMENT_FIRE,
                        (float) (areaRadius * 0.92D), duration, -1
                );
            }
            if (age % 5 == 0) {
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.EMBERS,
                        center.x, center.y + 18.0D + 3.0D * scale, center.z, 10, areaRadius * 0.55D, 1.4D, areaRadius * 0.55D, 0.06D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.FIRE,
                        center.x, center.y + 0.3D, center.z, 8, areaRadius * 0.55D, 0.25D, areaRadius * 0.55D, 0.04D);
            }

            if (age % 6 == 1) {
                RandomSource rand = level.random;
                int count = scale >= 1.5F ? 2 : 1;
                for (int i = 0; i < count; i++) {
                    double angle = rand.nextDouble() * Mth.TWO_PI;
                    double dist = Math.sqrt(rand.nextDouble()) * areaRadius;
                    double tx = center.x + Math.cos(angle) * dist;
                    double tz = center.z + Math.sin(angle) * dist;
                    double spawnHeight = 22.0D + 4.0D * scale + rand.nextDouble() * 6.0D;
                    Vec3 start = new Vec3(tx - 5.0D + rand.nextDouble() * 10.0D, center.y + spawnHeight, tz - 5.0D + rand.nextDouble() * 10.0D);
                    Vec3 target = new Vec3(tx, center.y, tz);
                    Vec3 vel = target.subtract(start).normalize().scale(1.85D + 0.15D * scale);
                    add(new FallingMeteor(level, dragonId, ownerId, start, vel, scale, meteorDamage, spellLevel).withGriefing(allowGriefing));
                }
            }
            return true;
        }
    }

    public static final class FallingMeteor extends SpellEffects.ActiveEffect {
        private Vec3 pos;
        private final Vec3 vel;
        private final float scale;
        private final float damage;
        private final int spellLevel;
        private final int meteorEntityId;

        public FallingMeteor(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 start, Vec3 vel,
                             float scale, float damage, int spellLevel) {
            super(level, dragonId, ownerId);
            this.pos = start;
            this.vel = vel;
            this.scale = scale;
            this.damage = damage;
            this.spellLevel = spellLevel;
            DragonConstructEntity meteor = AbstractPrimitiveDragonSpell.spawnMeteor(
                    level, start, vel, 0.68F + 0.34F * scale, 0.0F, 1.0F, 44, false
            );
            this.meteorEntityId = meteor.getId();
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            if (age > 40) {
                detonate(pos);
                return false;
            }
            Vec3 next = pos.add(vel);
            double spread = 0.22D + 0.12D * scale;
            SpellVfx.fireballTrail(level, pos, spread, false, age);

            BlockHitResult blockHit = clipBlock(pos, next);
            if (blockHit.getType() != HitResult.Type.MISS) {
                detonate(blockHit.getLocation());
                return false;
            }
            LivingEntity hit = findFirstTarget(pos, next, 0.9D + 0.3D * scale);
            if (hit != null) {
                detonate(hit.getBoundingBox().getCenter());
                return false;
            }
            pos = next;
            return true;
        }

        private void detonate(Vec3 impact) {
            finishConstruct(meteorEntityId, impact);
            double splashRadius = 3.2D + 0.95D * scale;
            dealAoE(level, dragonId, ownerId, impact, splashRadius, damage, 6 + spellLevel, 0.65D);
            if (allowGriefing) {
                scatterFire(level, dragonId, impact, splashRadius * 0.6D, 4);
            }
            level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.8F, 0.75F + level.random.nextFloat() * 0.2F);
            AbstractPrimitiveDragonSpell.spawnSphereDome(level, impact, DragonWaveEntity.ELEMENT_FIRE, (float) (splashRadius * 0.85D), 12, true);
            SpellVfx.fireImpact(level, impact, splashRadius, scale, false);
        }
    }

    public static final class ThermalImplosion extends SpellEffects.ActiveEffect {
        private static final int SUCTION_TICKS = 16;

        private final Vec3 center;
        private final float scale;
        private final float damage;
        private final int spellLevel;
        private final double radius;

        public ThermalImplosion(ServerLevel level, UUID dragonId, @Nullable UUID ownerId, Vec3 center,
                                float scale, int tier, float damage, int spellLevel) {
            super(level, dragonId, ownerId);
            this.center = center;
            this.scale = scale;
            this.damage = damage;
            this.spellLevel = spellLevel;
            this.radius = Mth.clamp(4.4D + 0.42D * spellLevel + 0.30D * tier + Math.min(0.9D, damage * 0.014D), 5.0D, 8.2D);
            AbstractPrimitiveDragonSpell.spawnImplosionCore(level, center, (float) this.radius, SUCTION_TICKS, SUCTION_TICKS + 12);
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            SoundSource soundSource = ownerId != null ? SoundSource.PLAYERS : SoundSource.HOSTILE;

            if (age < SUCTION_TICKS) {
                if (age == 1) {
                    level.playSound(null, center.x, center.y, center.z, SoundEvents.FIRECHARGE_USE, soundSource, 1.35F, 0.55F);
                    level.playSound(null, center.x, center.y, center.z, SoundEvents.CAMPFIRE_CRACKLE, soundSource, 1.6F, 0.65F);
                } else if (age == 8) {
                    level.playSound(null, center.x, center.y, center.z, SoundEvents.BLAZE_AMBIENT, soundSource, 1.15F, 0.52F);
                }

                float progress = age / (float) SUCTION_TICKS;
                pullTargets(progress);
                spawnSuctionParticles(progress);
                return true;
            }

            detonate(soundSource);
            return false;
        }

        private void pullTargets(float progress) {
            AABB box = new AABB(center, center).inflate(radius + 1.0D);
            double radiusSq = radius * radius;
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
                if (!SpellEffects.isSafeTarget(level, dragonId, ownerId, target)) {
                    continue;
                }
                Vec3 toCenter = center.subtract(target.getBoundingBox().getCenter());
                double distSq = toCenter.lengthSqr();
                if (distSq > radiusSq || distSq < 0.65D) {
                    continue;
                }
                double dist = Math.sqrt(distSq);
                Vec3 dir = toCenter.scale(1.0D / dist);
                double pull = (0.09D + 0.11D * progress) * (0.45D + 0.55D * (dist / radius));
                Vec3 nextVel = target.getDeltaMovement().scale(0.82D).add(dir.x * pull, Mth.clamp(dir.y * pull * 0.75D, -0.18D, 0.22D), dir.z * pull);
                target.setDeltaMovement(nextVel);
                target.hurtMarked = true;
            }
        }

        private void spawnSuctionParticles(float progress) {
            RandomSource rand = level.random;
            double ringR = radius * (1.02D - 0.62D * progress);
            double spinOffset = age * 0.42D;
            int sparks = 6;
            for (int i = 0; i < sparks; i++) {
                double angle = spinOffset + (Mth.TWO_PI * i / sparks) + (rand.nextDouble() - 0.5D) * 0.35D;
                double r = ringR * (0.78D + rand.nextDouble() * 0.32D);
                double oy = (rand.nextDouble() - 0.5D) * ringR * 0.65D;
                double px = center.x + Math.cos(angle) * r;
                double py = center.y + oy;
                double pz = center.z + Math.sin(angle) * r;

                Vec3 inward = center.subtract(px, py, pz);
                Vec3 tangent = new Vec3(-Math.sin(angle), 0.0D, Math.cos(angle)).scale(0.14D + 0.10D * progress);
                Vec3 vel = inward.scale(0.11D + 0.07D * progress).add(tangent);

                AbstractPrimitiveDragonSpell.sendDraconicParticles(
                        level, ModParticles.DRAGON_FIRE_SPARK.get(), px, py, pz, 0, vel.x, vel.y, vel.z, 1.0D
                );
            }

            for (int i = 0; i < 2; i++) {
                double a = rand.nextDouble() * Mth.TWO_PI;
                double cr = 0.25D + (1.0D - progress) * 0.9D;
                double px = center.x + Math.cos(a) * cr;
                double py = center.y + (rand.nextDouble() - 0.5D) * 0.6D;
                double pz = center.z + Math.sin(a) * cr;
                Vec3 vel = center.subtract(px, py, pz).scale(0.12D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(
                        level, ModParticles.DRAGON_FIRE_FLARE.get(), px, py, pz, 0, vel.x, vel.y, vel.z, 1.0D
                );
            }

            double coreSpread = 0.28D + (1.0D - progress) * 0.42D;
            AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.EMBERS, center.x, center.y, center.z, 4, coreSpread, coreSpread, coreSpread, 0.05D);
            if ((age & 1) == 0) {
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.FIERY_SPARKS, center.x, center.y, center.z, 3, coreSpread * 0.8D, coreSpread * 0.8D, coreSpread * 0.8D, 0.08D);
            }
        }

        private void detonate(SoundSource soundSource) {
            level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE, soundSource, 2.0F, 0.72F);
            level.playSound(null, center.x, center.y, center.z, SoundEvents.DRAGON_FIREBALL_EXPLODE, soundSource, 1.7F, 0.85F);

            double blastRadius = radius + 0.6D;
            double blastRadiusSq = blastRadius * blastRadius;
            AABB box = new AABB(center, center).inflate(blastRadius + 1.0D);
            DamageSource source = fireDamage(level, dragon(), owner());

            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
                if (!SpellEffects.isSafeTarget(level, dragonId, ownerId, target)) {
                    continue;
                }
                Vec3 targetCenter = target.getBoundingBox().getCenter();
                double distSq = targetCenter.distanceToSqr(center);
                if (distSq > blastRadiusSq) {
                    continue;
                }
                double dist = Math.sqrt(distSq);
                double falloff = 1.0D - 0.30D * (dist / blastRadius);
                target.hurt(source, (float) (damage * falloff));
                target.setSecondsOnFire(6 + spellLevel);

                Vec3 away = targetCenter.subtract(center);
                Vec3 horiz = new Vec3(away.x, 0.0D, away.z);
                horiz = horiz.lengthSqr() < 1.0E-4D ? new Vec3(1.0D, 0.0D, 0.0D) : horiz.normalize();
                double kb = (0.95D + 0.10D * scale) * (1.0D - 0.35D * (dist / blastRadius));
                target.push(horiz.x * kb, 0.38D + 0.05D * scale, horiz.z * kb);
                target.hurtMarked = true;
            }

            RandomSource rand = level.random;
            for (int i = 0; i < 18; i++) {
                Vec3 dir = randomUnitVec(rand);
                double spd = 0.34D + rand.nextDouble() * 0.30D;
                AbstractPrimitiveDragonSpell.sendDraconicParticles(
                        level, ModParticles.DRAGON_FIRE_FLARE.get(),
                        center.x + dir.x * 0.4D, center.y + dir.y * 0.4D, center.z + dir.z * 0.4D,
                        0, dir.x * spd, dir.y * spd + 0.08D, dir.z * spd, 1.0D
                );
            }
            for (int i = 0; i < 22; i++) {
                Vec3 dir = randomUnitVec(rand);
                double spd = 0.45D + rand.nextDouble() * 0.42D;
                AbstractPrimitiveDragonSpell.sendDraconicParticles(
                        level, ModParticles.DRAGON_FIRE_SPARK.get(),
                        center.x + dir.x * 0.3D, center.y + dir.y * 0.3D, center.z + dir.z * 0.3D,
                        0, dir.x * spd, dir.y * spd + 0.12D, dir.z * spd, 1.0D
                );
            }

            AbstractPrimitiveDragonSpell.spawnSphereDome(level, center, DragonWaveEntity.ELEMENT_FIRE, (float) (blastRadius * 1.05D), 16, false);
            AbstractPrimitiveDragonSpell.spawnExpandingRing(level, center, DragonMagicCircleEntity.ELEMENT_FIRE, (float) (blastRadius * 1.25D), 14, -1);
            SpellVfx.fireImpact(level, center, blastRadius, scale, true);
        }

        private static Vec3 randomUnitVec(RandomSource rand) {
            double theta = rand.nextDouble() * Mth.TWO_PI;
            double z = rand.nextDouble() * 2.0D - 1.0D;
            double r = Math.sqrt(Math.max(0.0D, 1.0D - z * z));
            return new Vec3(r * Math.cos(theta), z, r * Math.sin(theta));
        }
    }

    public static final class CataclysmicPillar extends SpellEffects.ActiveEffect {
        private final Vec3 baseCenter;
        private final float scale;
        private final float tickDamage;
        private final int spellLevel;
        private final int warmupTicks = 10;
        private final int duration = 96;

        public CataclysmicPillar(ServerLevel level, UUID dragonId, UUID ownerId, Vec3 baseCenter,
                                 float scale, float tickDamage, int spellLevel) {
            super(level, dragonId, ownerId);
            this.baseCenter = baseCenter;
            this.scale = scale;
            this.tickDamage = tickDamage;
            this.spellLevel = spellLevel;
        }

        @Override
        public boolean tick(MinecraftServer server) {
            age++;
            if (age > duration) {
                return false;
            }

            double radius = 5.0D + 1.7D * scale;
            double height = 44.0D + 8.0D * scale;
            Vec3 pillarTop = baseCenter.add(0.0D, height, 0.0D);

            if (age <= warmupTicks) {
                if (age == 1) {
                    AbstractPrimitiveDragonSpell.spawnGroundSeal(level, baseCenter, DragonMagicCircleEntity.ELEMENT_FIRE, (float) (radius * 1.25D), duration + 6, -1);
                }
                if (age % 2 == 0) {
                    AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.LAVA, baseCenter.x, baseCenter.y + 0.25D, baseCenter.z, 6, radius * 0.55D, 0.2D, radius * 0.55D, 0.08D);
                }
                if (age == warmupTicks) {
                    int pillarDur = duration - warmupTicks + 4;
                    AbstractPrimitiveDragonSpell.spawnVerticalPillarBeam(
                            level, baseCenter, (float) height, false,
                            DragonMagicBeamEntity.ELEMENT_FIRE, (float) (radius * 0.46D), pillarDur
                    );
                    AbstractPrimitiveDragonSpell.spawnHelixPillar(
                            level, baseCenter, DragonWaveEntity.ELEMENT_FIRE,
                            (float) (radius * 0.84D), (float) height, 0.0F, -90.0F, pillarDur, -1
                    );
                    AbstractPrimitiveDragonSpell.spawnVortex(
                            level, baseCenter, DragonVortexEntity.ELEMENT_FIRE, DragonVortexEntity.STYLE_THERMAL_UPDRAFT,
                            (float) (radius * 0.96D), (float) (radius * 0.72D), (float) Math.min(18.0D, height * 0.42D),
                            pillarDur, -1, 0.0F
                    );
                    AbstractPrimitiveDragonSpell.spawnSphereDome(level, baseCenter, DragonWaveEntity.ELEMENT_FIRE, (float) (radius * 1.45D), 18, true);
                    level.playSound(null, baseCenter.x, baseCenter.y + 2.0D, baseCenter.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 4.0F, 0.45F);
                    level.playSound(null, baseCenter.x, baseCenter.y + 4.0D, baseCenter.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 3.2F, 0.55F);
                    AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.EXPLOSION_EMITTER, baseCenter.x, baseCenter.y + 1.0D, baseCenter.z, 3, radius * 0.35D, 1.0D, radius * 0.35D, 0.0D);
                    AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.FLASH, baseCenter.x, baseCenter.y + 2.0D, baseCenter.z, 2, 0.5D, 0.5D, 0.5D, 0.0D);
                    if (allowGriefing) {
                        scatterFire(level, dragonId, baseCenter, radius, (int) (14 + 5 * scale));
                    }

                    DamageSource source = fireDamage(level, dragon(), owner());
                    SpellEffects.dealSegmentDamage(
                            level, dragonId, ownerId, null, baseCenter, pillarTop, radius, tickDamage * 1.45F, source, new HashSet<>(),
                            target -> {
                                target.setSecondsOnFire(12 + spellLevel);
                                target.push(0.0D, 0.58D, 0.0D);
                                target.hurtMarked = true;
                            }
                    );
                }
                return true;
            }

            if (age % 2 == 0) {
                double spin = age * 0.36D;
                int verticalSteps = 8;
                for (int step = 0; step < verticalSteps; step++) {
                    double y = baseCenter.y + (height * step) / verticalSteps;
                    if (step % 2 == 0) {
                        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.FIERY_SPARKS, baseCenter.x, y, baseCenter.z, 2, radius * 0.24D, 0.9D, radius * 0.24D, 0.06D);
                    }
                    for (int arm = 0; arm < 2; arm++) {
                        double angle = spin + step * 0.55D + arm * Math.PI;
                        double px = baseCenter.x + Math.cos(angle) * (radius * 0.88D);
                        double pz = baseCenter.z + Math.sin(angle) * (radius * 0.88D);
                        AbstractPrimitiveDragonSpell.sendDraconicParticles(level, (step & 1) == 0 ? ParticleHelper.FIRE : ParticleHelper.EMBERS, px, y, pz, 2, 0.30D, 0.7D, 0.30D, 0.06D);
                    }
                }
            }

            if (age % 4 == 0) {
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.LAVA, baseCenter.x, baseCenter.y + 0.8D, baseCenter.z, 8, radius * 0.55D, 1.0D, radius * 0.55D, 0.22D);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleHelper.EMBERS, baseCenter.x, baseCenter.y + 1.6D, baseCenter.z, 8, radius * 0.8D, 1.4D, radius * 0.8D, 0.12D);
            }
            if (age % 16 == 0) {
                level.playSound(null, baseCenter.x, baseCenter.y + 3.0D, baseCenter.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 2.4F, 0.5F + level.random.nextFloat() * 0.15F);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.EXPLOSION, baseCenter.x, baseCenter.y + 1.2D, baseCenter.z, 3, radius * 0.4D, 0.6D, radius * 0.4D, 0.0D);
            }

            if (age == duration - 2) {
                DamageSource source = fireDamage(level, dragon(), owner());
                double collapseRadius = radius * 1.85D;
                Set<UUID> collapseHits = new HashSet<>();
                SpellEffects.dealSegmentDamage(
                        level, dragonId, ownerId, null, baseCenter, pillarTop, collapseRadius, tickDamage * 2.1F, source, collapseHits,
                        target -> {
                            target.setSecondsOnFire(14 + spellLevel);
                            SpellEffects.pushAway(target, baseCenter, 1.85D + 0.30D * scale, 1.35D);
                        }
                );
                AbstractPrimitiveDragonSpell.spawnSphereDome(level, baseCenter, DragonWaveEntity.ELEMENT_FIRE, (float) (collapseRadius * 1.15D), 20, false);
                AbstractPrimitiveDragonSpell.spawnExpandingRing(level, baseCenter, DragonMagicCircleEntity.ELEMENT_FIRE, (float) (collapseRadius * 1.30D), 18, -1);
                level.playSound(null, baseCenter.x, baseCenter.y + 4.0D, baseCenter.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 4.4F, 0.40F);
                level.playSound(null, baseCenter.x, baseCenter.y + 4.0D, baseCenter.z, SoundEvents.DRAGON_FIREBALL_EXPLODE, SoundSource.PLAYERS, 3.8F, 0.52F);
                AbstractPrimitiveDragonSpell.sendDraconicParticles(level, ParticleTypes.EXPLOSION_EMITTER, baseCenter.x, baseCenter.y + 2.0D, baseCenter.z, 4, radius * 0.6D, 2.5D, radius * 0.6D, 0.0D);
                return true;
            }

            if (age % 2 == 0 && age < duration - 2) {
                double pullRadius = radius * 1.75D;
                for (LivingEntity target : SpellEffects.collectTargetsAlongSegment(level, dragonId, ownerId, null, baseCenter, pillarTop, pullRadius)) {
                    Vec3 tc = target.getBoundingBox().getCenter();
                    double dx = tc.x - baseCenter.x;
                    double dz = tc.z - baseCenter.z;
                    double horizDist = Math.hypot(dx, dz);
                    double nx = horizDist > 0.15D ? dx / horizDist : 1.0D;
                    double nz = horizDist > 0.15D ? dz / horizDist : 0.0D;
                    double pullStrength = horizDist > radius * 0.45D ? 0.30D : 0.10D;
                    double swirlStrength = 0.24D;
                    double lift = horizDist <= radius * 1.05D ? 0.16D : 0.04D;
                    target.push(-nx * pullStrength - nz * swirlStrength, lift, -nz * pullStrength + nx * swirlStrength);
                    target.hurtMarked = true;
                }
            }

            if (age % 8 == 0 && age < duration - 2) {
                DamageSource source = fireDamage(level, dragon(), owner());
                SpellEffects.dealSegmentDamage(
                        level, dragonId, ownerId, null, baseCenter, pillarTop, radius, tickDamage, source, new HashSet<>(),
                        target -> target.setSecondsOnFire(10 + spellLevel)
                );
            }
            return true;
        }
    }
}
