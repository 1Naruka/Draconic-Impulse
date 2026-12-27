package com.draconicimpulse.compat.irons.spell;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.compat.irons.entity.DragonConstructEntity;
import com.draconicimpulse.compat.irons.entity.DragonLanceEntity;
import com.draconicimpulse.entity.DragonFriendlyFire;
import com.draconicimpulse.network.S2CSpellAreaPacket.Shape;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class SpellEffects {
    private static final List<ActiveEffect> EFFECTS = new ArrayList<>();

    private SpellEffects() {
    }

    public static void add(ActiveEffect effect) {
        EFFECTS.add(effect);
    }

    public static void removeIf(Predicate<ActiveEffect> filter) {
        Iterator<ActiveEffect> it = EFFECTS.iterator();
        while (it.hasNext()) {
            ActiveEffect effect = it.next();
            if (filter.test(effect)) {
                effect.onCancel();
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || EFFECTS.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        List<ActiveEffect> snapshot = new ArrayList<>(EFFECTS);
        EFFECTS.clear();

        for (ActiveEffect effect : snapshot) {
            if (effect.tick(server)) {
                EFFECTS.add(effect);
            }
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            Iterator<ActiveEffect> it = EFFECTS.iterator();
            while (it.hasNext()) {
                ActiveEffect effect = it.next();
                if (effect.level == serverLevel) {
                    effect.onCancel();
                    it.remove();
                }
            }
        }
    }

    @Nullable
    public static TamableAnimal resolveDragon(ServerLevel level, UUID dragonId) {
        Entity e = level.getEntity(dragonId);
        return IafCompat.asDragonObj(e) instanceof TamableAnimal dragon && dragon.isAlive() ? dragon : null;
    }

    @Nullable
    public static Player resolveOwner(ServerLevel level, @Nullable UUID ownerId) {
        if (ownerId == null) {
            return null;
        }
        return level.getServer().getPlayerList().getPlayer(ownerId);
    }

    public static DamageSource buildDamage(
            ServerLevel level,
            @Nullable TamableAnimal dragon,
            @Nullable Player owner,
            DamageSource fallback
    ) {
        if (owner != null) {
            return level.damageSources().indirectMagic(dragon != null ? dragon : owner, owner);
        }
        if (dragon != null) {
            return level.damageSources().mobAttack(dragon);
        }
        return fallback;
    }

    public static boolean isSafeTarget(ServerLevel level, UUID dragonId, @Nullable UUID ownerId, LivingEntity target) {
        TamableAnimal dragon = resolveDragon(level, dragonId);
        Player owner = resolveOwner(level, ownerId);
        if (dragon != null) {
            if (dragon.isTame() && dragon.getControllingPassenger() == null
                    && DragonFriendlyFire.isAlly(dragon, owner, ownerId != null ? ownerId : dragon.getOwnerUUID(), target)) {
                return false;
            }
            return AbstractPrimitiveDragonSpell.isValidDragonSpellTarget(dragon, owner, target);
        }
        if (!target.isAlive() || target.isRemoved() || target.isSpectator()) {
            return false;
        }
        if (target.getUUID().equals(dragonId) || (ownerId != null && target.getUUID().equals(ownerId))) {
            return false;
        }
        if (ownerId != null && DragonFriendlyFire.isAlly(null, owner, ownerId, target)) {
            return false;
        }
        return owner == null || !target.isAlliedTo(owner);
    }

    public static void pushAway(LivingEntity target, Vec3 center, double strength, double maxLiftY) {
        Vec3 push = target.getBoundingBox().getCenter().subtract(center);
        Vec3 horiz = new Vec3(push.x, 0.0D, push.z);
        horiz = horiz.lengthSqr() < 1.0E-4D ? new Vec3(1.0D, 0.0D, 0.0D) : horiz.normalize();
        target.push(horiz.x * strength, Math.min(maxLiftY, strength * 0.45D), horiz.z * strength);
        target.hurtMarked = true;
    }

    public static void dealAoE(
            ServerLevel level, DragonElement element,
            UUID dragonId,
            UUID ownerId,
            Vec3 center,
            double radius,
            float damage,
            double falloffSlope,
            double knockback,
            double maxLiftY,
            DamageSource source,
            @Nullable Consumer<LivingEntity> onHit
    ) {
        dealAoE(level, element, dragonId, ownerId, center, radius, damage, falloffSlope, knockback, maxLiftY, source, null, onHit);
    }

    public static void dealAoE(
            ServerLevel level, DragonElement element,
            UUID dragonId,
            UUID ownerId,
            Vec3 center,
            double radius,
            float damage,
            double falloffSlope,
            double knockback,
            double maxLiftY,
            DamageSource source,
            @Nullable Set<UUID> hitSet,
            @Nullable Consumer<LivingEntity> onHit
    ) {
        AABB box = new AABB(center, center).inflate(radius + 1.0D);
        double radiusSq = radius * radius;
        double safeRadius = Math.max(0.5D, radius);
        List<Vec3> arcs = new ArrayList<>();
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (!isSafeTarget(level, dragonId, ownerId, target)) {
                continue;
            }
            if (hitSet != null && hitSet.contains(target.getUUID())) {
                continue;
            }
            double distSq = target.getBoundingBox().getCenter().distanceToSqr(center);
            if (distSq > radiusSq) {
                continue;
            }
            if (hitSet != null) {
                hitSet.add(target.getUUID());
            }
            double falloff = 1.0D - falloffSlope * (Math.sqrt(distSq) / safeRadius);
            if (target.hurt(source, (float) (damage * falloff)) && element == DragonElement.LIGHTNING) {
                arcs.add(target.getBoundingBox().getCenter());
            }
            if (onHit != null) {
                onHit.accept(target);
            }
            if (knockback > 0.0D) {
                pushAway(target, center, knockback, maxLiftY);
            }
        }
        SpellVfx.area(level, element, Shape.IMPACT, center, center, radius, 0.0D, arcs);
    }

    public static double distanceToAabbSegmentSq(AABB box, Vec3 start, Vec3 end) {
        double abx = end.x - start.x;
        double aby = end.y - start.y;
        double abz = end.z - start.z;
        double lenSq = abx * abx + aby * aby + abz * abz;
        double px = (box.minX + box.maxX) * 0.5D;
        double py = (box.minY + box.maxY) * 0.5D;
        double pz = (box.minZ + box.maxZ) * 0.5D;

        if (lenSq < 1.0E-8D) {
            double cx = Mth.clamp(start.x, box.minX, box.maxX);
            double cy = Mth.clamp(start.y, box.minY, box.maxY);
            double cz = Mth.clamp(start.z, box.minZ, box.maxZ);
            double dx = start.x - cx;
            double dy = start.y - cy;
            double dz = start.z - cz;
            return dx * dx + dy * dy + dz * dz;
        }

        double t1 = Mth.clamp(((px - start.x) * abx + (py - start.y) * aby + (pz - start.z) * abz) / lenSq, 0.0D, 1.0D);
        double sx = start.x + abx * t1;
        double sy = start.y + aby * t1;
        double sz = start.z + abz * t1;
        double cx = Mth.clamp(sx, box.minX, box.maxX);
        double cy = Mth.clamp(sy, box.minY, box.maxY);
        double cz = Mth.clamp(sz, box.minZ, box.maxZ);

        double t2 = Mth.clamp(((cx - start.x) * abx + (cy - start.y) * aby + (cz - start.z) * abz) / lenSq, 0.0D, 1.0D);
        sx = start.x + abx * t2;
        sy = start.y + aby * t2;
        sz = start.z + abz * t2;
        cx = Mth.clamp(sx, box.minX, box.maxX);
        cy = Mth.clamp(sy, box.minY, box.maxY);
        cz = Mth.clamp(sz, box.minZ, box.maxZ);

        double dx = sx - cx;
        double dy = sy - cy;
        double dz = sz - cz;
        return dx * dx + dy * dy + dz * dz;
    }

    public static List<LivingEntity> collectTargetsAlongSegment(
            ServerLevel level,
            UUID dragonId,
            @Nullable UUID ownerId,
            @Nullable Set<UUID> protectedIds,
            Vec3 start,
            Vec3 end,
            double radius
    ) {
        AABB box = new AABB(start, end).inflate(radius + 1.5D);
        double radiusSq = radius * radius;
        List<LivingEntity> hits = new ArrayList<>();
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (protectedIds != null && protectedIds.contains(target.getUUID())) {
                continue;
            }
            if (!isSafeTarget(level, dragonId, ownerId, target)) {
                continue;
            }
            if (distanceToAabbSegmentSq(target.getBoundingBox(), start, end) <= radiusSq) {
                hits.add(target);
            }
        }
        return hits;
    }

    public static int dealSegmentDamage(
            ServerLevel level, DragonElement element,
            UUID dragonId,
            @Nullable UUID ownerId,
            @Nullable Set<UUID> protectedIds,
            Vec3 start,
            Vec3 end,
            double radius,
            float damage,
            DamageSource source,
            @Nullable Set<UUID> hitSet,
            @Nullable Consumer<LivingEntity> onHit
    ) {
        Set<UUID> hits = hitSet != null ? hitSet : new HashSet<>();
        List<Vec3> arcs = new ArrayList<>();
        int count = 0;
        for (LivingEntity target : collectTargetsAlongSegment(level, dragonId, ownerId, protectedIds, start, end, radius)) {
            if (!hits.add(target.getUUID())) {
                continue;
            }
            if (target.hurt(source, damage) && element == DragonElement.LIGHTNING) {
                arcs.add(target.getBoundingBox().getCenter());
            }
            if (onHit != null) {
                onHit.accept(target);
            }
            count++;
        }
        SpellVfx.area(level, element, Shape.SEGMENT, start, end, radius, 0.0D, arcs);
        return count;
    }

    public static double findSurfaceY(ServerLevel level, double x, double referenceY, double z, int searchUp, int searchDown) {
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        int startY = Mth.clamp(Mth.floor(referenceY) + searchUp, level.getMinBuildHeight() + 1, level.getMaxBuildHeight() - 2);
        int endY = Math.max(level.getMinBuildHeight(), Mth.floor(referenceY) - searchDown);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(bx, startY, bz);

        for (int y = startY; y >= endY; y--) {
            cursor.setY(y);
            if (!level.getBlockState(cursor).getCollisionShape(level, cursor).isEmpty()) {
                if (level.getBlockState(cursor.above()).getCollisionShape(level, cursor.above()).isEmpty()) {
                    return y + 1.0D;
                }
            }
        }
        return referenceY;
    }

    public abstract static class ActiveEffect {
        protected final ServerLevel level;
        public final UUID dragonId;
        protected final UUID ownerId;
        protected int age = 0;
        protected boolean allowGriefing = true;

        protected ActiveEffect(ServerLevel level, UUID dragonId, UUID ownerId) {
            this.level = level;
            this.dragonId = dragonId;
            this.ownerId = ownerId;
        }

        public ActiveEffect withGriefing(boolean allow) {
            this.allowGriefing = allow;
            return this;
        }

        public abstract boolean tick(MinecraftServer server);

        protected void onCancel() {
        }

        @Nullable
        protected TamableAnimal dragon() {
            return resolveDragon(level, dragonId);
        }

        @Nullable
        protected Player owner() {
            return resolveOwner(level, ownerId);
        }

        protected boolean isTarget(LivingEntity target) {
            return isSafeTarget(level, dragonId, ownerId, target);
        }

        protected BlockHitResult clipBlock(Vec3 from, Vec3 to) {
            return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
        }

        protected BlockHitResult clipBlock(Vec3 from, Vec3 to, @Nullable Entity contextEntity) {
            return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, contextEntity));
        }

        @Nullable
        protected LivingEntity findFirstTarget(Vec3 from, Vec3 to, double inflate) {
            AABB sweep = new AABB(from, to).inflate(inflate + 0.5D);
            double maxDistSq = inflate * inflate;
            LivingEntity best = null;
            double bestOriginSq = Double.MAX_VALUE;
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, sweep)) {
                if (!isTarget(target)) {
                    continue;
                }
                if (distanceToAabbSegmentSq(target.getBoundingBox(), from, to) <= maxDistSq) {
                    double dSq = target.getBoundingBox().getCenter().distanceToSqr(from);
                    if (dSq < bestOriginSq) {
                        bestOriginSq = dSq;
                        best = target;
                    }
                }
            }
            return best;
        }

        protected void finishConstruct(int entityId, Vec3 impact) {
            Entity e = level.getEntity(entityId);
            if (e instanceof DragonConstructEntity c && c.isAlive()) {
                c.finishAtImpact(impact);
            }
        }

        protected void embedLance(int entityId, Vec3 impact, int holdTicks) {
            Entity e = level.getEntity(entityId);
            if (e instanceof DragonLanceEntity lance && lance.isAlive()) {
                lance.embedAt(impact, holdTicks);
            }
        }
    }
}
