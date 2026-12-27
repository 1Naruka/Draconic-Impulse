package com.draconicimpulse.entity;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.DragonKind;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafDragon;
import com.draconicimpulse.network.ModNetworking;
import com.draconicimpulse.network.S2CLightningChainPacket;
import com.draconicimpulse.network.S2CSpellAreaPacket;
import com.draconicimpulse.particle.ModParticles;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

@Mod.EventBusSubscriber(modid = DraconicImpulse.MODID)
public final class DragonBreathServerHandler {
    private static final double CHAIN_RADIUS = 8.0D;
    private static final int MAX_CHAIN_TARGETS = 4;
    private static final long CHAIN_COOLDOWN_TICKS = 7L;
    private static final float CHAIN_DAMAGE_RATIO = 0.50F;

    private static final int BREATH_DAMAGE_INTERVAL = 5;
    private static final int BREATH_BLOCK_INTERVAL = 2;
    private static final long BLOCK_COOLDOWN_TICKS = 20L;
    private static final double CHAIN_BROADCAST_RANGE = 224.0D;
    private static final double ICE_IMPACT_BROADCAST_RANGE_SQ = 128.0D * 128.0D;
    private static final long ICE_ENTITY_IMPACT_COOLDOWN_TICKS = 4L;

    private static final Map<UUID, Long> LAST_CHAIN_TICK = new HashMap<>();
    private static final Map<UUID, Long> LAST_ICE_ENTITY_IMPACT = new HashMap<>();
    private static final Map<ResourceKey<Level>, Long2LongOpenHashMap> BLOCK_COOLDOWN = new HashMap<>();
    private static final Map<UUID, BreathStroke> LAST_STROKE = new HashMap<>();
    private static final ThreadLocal<Boolean> PROPAGATING_CHAIN = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private static final ThreadLocal<Boolean> APPLYING_EXTENDED_BREATH = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private static final class BreathStroke {
        long lastBlockTick = -100L;
        long lastHitTick = -100L;
        @Nullable
        Vec3 lastHit;
    }

    private DragonBreathServerHandler() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        Entity entity = event.getEntity();
        if (!IafCompat.isDragonCharge(entity)) {
            return;
        }
        if (entity instanceof Projectile projectile && IafCompat.isDragon(projectile.getOwner())) {
            event.setCanceled(true);
        }
    }

    public static void tickDragonBreath(TamableAnimal dragon) {
        if (!(dragon.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        IafDragon iaf = IafCompat.dragon(dragon);
        if (iaf.iaf$isModelDead()) {
            return;
        }

        tickLongRangeWildBreath(dragon, iaf);

        if (!iaf.iaf$isBreathingFire()) {
            return;
        }
        int burnProgress = iaf.iaf$getBurnProgress();
        DragonBreathMath.BreathRay ray = null;
        if (burnProgress >= 4) {
            BreathStroke stroke = LAST_STROKE.get(dragon.getUUID());
            long now = serverLevel.getGameTime();
            if (stroke == null || (now - stroke.lastBlockTick) >= BREATH_BLOCK_INTERVAL) {
                ray = DragonBreathMath.traceBreath(dragon, 1.0F);
                applyBreathBlocks(serverLevel, dragon, iaf, ray, null);
            }
        }
        if ((dragon.tickCount + dragon.getId()) % BREATH_DAMAGE_INTERVAL != 0) {
            return;
        }

        if (burnProgress >= 6) {
            if (ray == null) {
                ray = DragonBreathMath.traceBreath(dragon, 1.0F);
            }
            applyExtendedBreathDamage(serverLevel, dragon, iaf, iaf.iaf$getDragonKind(), ray);
        }
    }

    public static void onStimulateBreath(TamableAnimal dragon, double burnX, double burnY, double burnZ) {
        if (!(dragon.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        IafDragon iaf = IafCompat.dragon(dragon);
        if (iaf.iaf$isModelDead() || iaf.iaf$getBurnProgress() < 4) {
            return;
        }
        BreathStroke stroke = LAST_STROKE.get(dragon.getUUID());
        long now = serverLevel.getGameTime();
        if (stroke != null && (now - stroke.lastBlockTick) < BREATH_BLOCK_INTERVAL) {
            return;
        }
        DragonBreathMath.BreathRay ray = DragonBreathMath.traceBreath(dragon, 1.0F);
        Vec3 fallbackTarget = dragon.getControllingPassenger() == null ? new Vec3(burnX, burnY, burnZ) : null;
        applyBreathBlocks(serverLevel, dragon, iaf, ray, fallbackTarget);
    }

    private static void applyBreathBlocks(
            ServerLevel level,
            TamableAnimal dragon,
            IafDragon iaf,
            DragonBreathMath.BreathRay ray,
            @Nullable Vec3 directTarget
    ) {
        long now = level.getGameTime();
        BreathStroke stroke = LAST_STROKE.computeIfAbsent(dragon.getUUID(), id -> new BreathStroke());
        stroke.lastBlockTick = now;
        if (LAST_STROKE.size() > 128) {
            LAST_STROKE.entrySet().removeIf(e -> (now - e.getValue().lastBlockTick) > 200L);
        }

        DragonKind kind = iaf.iaf$getDragonKind();
        Vec3 impactVec = null;
        if (ray.hitBlock()) {
            impactVec = ray.end().subtract(ray.hitNormal().scale(0.15D));
        } else if (directTarget != null) {
            BlockHitResult directHit = level.clip(new ClipContext(
                    ray.start(), directTarget, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, dragon));
            if (directHit.getType() == HitResult.Type.BLOCK) {
                Vec3 normal = Vec3.atLowerCornerOf(directHit.getDirection().getNormal());
                impactVec = directHit.getLocation().subtract(normal.scale(0.15D));
            } else {
                BlockPos tp = BlockPos.containing(directTarget);
                if (level.isLoaded(tp)) {
                    BlockState targetState = level.getBlockState(tp);
                    if (!targetState.isAir()) {
                        impactVec = directTarget;
                    }
                }
            }
        }

        if (!IafCompat.canDragonGrief(dragon)) {
            return;
        }

        int stage = Mth.clamp(iaf.iaf$getDragonStage(), 1, 5);
        float radius = switch (stage) {
            case 1 -> 1.5F;
            case 2 -> 2.0F;
            case 3 -> 2.6F;
            case 4 -> 3.2F;
            default -> 3.8F;
        };
        int[] budget = { stage <= 3 ? 56 : (stage == 4 ? 80 : 104) };

        Long2LongOpenHashMap cooldown = BLOCK_COOLDOWN.computeIfAbsent(level.dimension(), k -> {
            Long2LongOpenHashMap m = new Long2LongOpenHashMap(256);
            m.defaultReturnValue(-1000L);
            return m;
        });
        if (cooldown.size() > 4096) {
            long cutoff = now - BLOCK_COOLDOWN_TICKS * 2L;
            cooldown.long2LongEntrySet().removeIf(e -> e.getLongValue() < cutoff);
        }

        // Ice breath also hits surface water even though ray.hitBlock uses Fluid.NONE
        if (kind == DragonKind.ICE && budget[0] > 0) {
            BlockHitResult fluidHit = level.clip(new ClipContext(
                    ray.start(), ray.end(), ClipContext.Block.COLLIDER, ClipContext.Fluid.SOURCE_ONLY, dragon));
            if (fluidHit.getType() == HitResult.Type.BLOCK) {
                BlockPos fp = fluidHit.getBlockPos();
                if (level.isLoaded(fp) && level.getBlockState(fp).is(Blocks.WATER)) {
                    stampPatch(level, dragon, kind, fp, radius, cooldown, now, budget);
                }
            }
        }

        if (impactVec != null && budget[0] > 0) {
            if (stroke.lastHit != null && (now - stroke.lastHitTick) <= 4L) {
                double distSq = stroke.lastHit.distanceToSqr(impactVec);
                if (distSq > 2.25D && distSq <= 256.0D) {
                    double dist = Math.sqrt(distSq);
                    int steps = Math.min(5, (int) Math.ceil(dist / Math.max(1.4D, radius * 0.8D)));
                    for (int s = 1; s < steps && budget[0] > 0; s++) {
                        double t = (double) s / steps;
                        Vec3 mid = stroke.lastHit.lerp(impactVec, t);
                        stampPatch(level, dragon, kind, BlockPos.containing(mid), radius * 0.85F, cooldown, now, budget);
                    }
                }
            }
            stampPatch(level, dragon, kind, BlockPos.containing(impactVec), radius, cooldown, now, budget);
            stroke.lastHit = impactVec;
            stroke.lastHitTick = now;
        }

        double len = ray.length();
        if (len > 3.0D && budget[0] > 0) {
            float grazeRadius = Math.max(1.4F, radius * 0.72F);
            int maxDrop = stage >= 4 ? 3 : 2;
            BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
            int probes = 0;
            for (double d = 2.2D; d < len - 1.4D && probes < 18 && budget[0] > 0; d += 2.2D, probes++) {
                Vec3 p = ray.start().add(ray.dir().scale(d));
                int px = Mth.floor(p.x);
                int py = Mth.floor(p.y);
                int pz = Mth.floor(p.z);
                boolean hitSurface = false;
                for (int dy = 0; dy <= maxDrop; dy++) {
                    probe.set(px, py - dy, pz);
                    if (!level.isLoaded(probe)) {
                        break;
                    }
                    BlockState st = level.getBlockState(probe);
                    if (!st.isAir() && (kind == DragonKind.ICE || !st.getFluidState().isSource())) {
                        stampPatch(level, dragon, kind, probe, grazeRadius, cooldown, now, budget);
                        hitSurface = true;
                        break;
                    }
                }
                if (!hitSurface && budget[0] > 0) {
                    for (int side = 0; side < 4; side++) {
                        int sx = px + (side == 0 ? 1 : side == 1 ? -1 : 0);
                        int sz = pz + (side == 2 ? 1 : side == 3 ? -1 : 0);
                        probe.set(sx, py, sz);
                        if (level.isLoaded(probe) && !level.getBlockState(probe).isAir()) {
                            stampPatch(level, dragon, kind, probe, grazeRadius * 0.85F, cooldown, now, budget);
                            break;
                        }
                    }
                }
            }
        }
    }

    private static void stampPatch(
            ServerLevel level,
            TamableAnimal dragon,
            DragonKind kind,
            BlockPos center,
            float radius,
            Long2LongOpenHashMap cooldown,
            long now,
            int[] budget
    ) {
        int rCeil = Mth.ceil(radius);
        float maxRSq = radius * radius;
        float coreR = Math.max(0.85F, radius - 0.35F);
        float coreRSq = coreR * coreR;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos above = new BlockPos.MutableBlockPos();

        for (int dx = -rCeil; dx <= rCeil; dx++) {
            for (int dz = -rCeil; dz <= rCeil; dz++) {
                int horizSq = dx * dx + dz * dz;
                if (horizSq > maxRSq) {
                    continue;
                }
                for (int dy = -rCeil; dy <= rCeil; dy++) {
                    if (budget[0] <= 0) {
                        return;
                    }
                    int distSq = horizSq + dy * dy;
                    if (distSq > maxRSq) {
                        continue;
                    }
                    boolean inCore = distSq <= coreRSq;
                    if (!inCore && level.random.nextFloat() > 0.65F) {
                        continue;
                    }

                    cursor.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    if (!level.isLoaded(cursor)) {
                        continue;
                    }
                    long key = cursor.asLong();
                    if ((now - cooldown.get(key)) < BLOCK_COOLDOWN_TICKS) {
                        continue;
                    }

                    BlockState state = level.getBlockState(cursor);
                    if (state.isAir() || state.hasBlockEntity()) {
                        continue;
                    }
                    cooldown.put(key, now);

                    if (kind == DragonKind.ICE && state.is(Blocks.WATER)) {
                        if (state.getFluidState().isSource()
                                && level.getFluidState(above.set(cursor.getX(), cursor.getY() + 1, cursor.getZ())).isEmpty()
                                && IafCompat.canDragonAffectBlock(dragon, cursor, state)) {
                            level.setBlock(cursor, Blocks.ICE.defaultBlockState(), Block.UPDATE_ALL);
                            budget[0]--;
                        }
                        continue;
                    }

                    if (isAlreadyElementalBlock(state)) {
                        tryPlaceSurfaceTopper(level, dragon, kind, cursor, above, state, inCore, distSq <= coreRSq * 0.5F, budget);
                        continue;
                    }

                    if (!IafCompat.canDragonAffectBlock(dragon, cursor, state)) {
                        continue;
                    }

                    BlockState transformed = resolveTransformedBlock(kind, state);
                    BlockState finalState = state;
                    if (transformed != null && !transformed.is(state.getBlock())) {
                        level.setBlock(cursor, transformed, Block.UPDATE_ALL);
                        finalState = transformed;
                        budget[0]--;
                    }

                    if (budget[0] > 0) {
                        tryPlaceSurfaceTopper(level, dragon, kind, cursor, above, finalState, inCore, distSq <= coreRSq * 0.5F, budget);
                    }
                }
            }
        }
    }

    @Nullable
    private static BlockState resolveTransformedBlock(DragonKind kind, BlockState state) {
        BlockState out = IafCompat.transformBreathBlock(kind, state);
        if (out != null && !out.is(state.getBlock())) {
            return out;
        }
        if (state.is(BlockTags.DIRT)) {
            return IafCompat.transformBreathBlock(kind, Blocks.DIRT.defaultBlockState());
        }
        if (isClearableFoliage(state)) {
            return Blocks.AIR.defaultBlockState();
        }
        return null;
    }

    private static void tryPlaceSurfaceTopper(
            ServerLevel level,
            TamableAnimal dragon,
            DragonKind kind,
            BlockPos pos,
            BlockPos.MutableBlockPos above,
            BlockState solidState,
            boolean inCore,
            boolean innerCenter,
            int[] budget
    ) {
        if (kind == DragonKind.LIGHTNING || !solidState.isFaceSturdy(level, pos, Direction.UP)) {
            return;
        }
        above.set(pos.getX(), pos.getY() + 1, pos.getZ());
        BlockState aboveState = level.getBlockState(above);
        if (isClearableFoliage(aboveState) && !aboveState.hasBlockEntity() && IafCompat.canDragonAffectBlock(dragon, above, aboveState)) {
            level.setBlock(above, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            aboveState = Blocks.AIR.defaultBlockState();
            budget[0]--;
            if (budget[0] <= 0) {
                return;
            }
        }

        if (kind == DragonKind.FIRE) {
            if (aboveState.isAir()
                    && BaseFireBlock.canBePlacedAt(level, above, Direction.UP)
                    && level.random.nextFloat() < (inCore ? 0.78F : 0.35F)) {
                level.setBlock(above, BaseFireBlock.getState(level, above), Block.UPDATE_ALL);
                budget[0]--;
            }
        } else if (kind == DragonKind.ICE) {
            if (aboveState.isAir()
                    && Blocks.SNOW.defaultBlockState().canSurvive(level, above)
                    && level.random.nextFloat() < (inCore ? 0.75F : 0.35F)) {
                level.setBlock(above, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1), Block.UPDATE_ALL);
                budget[0]--;
            } else if (innerCenter && aboveState.is(Blocks.SNOW)) {
                int layers = aboveState.getValue(SnowLayerBlock.LAYERS);
                if (layers < 2 && level.random.nextFloat() < 0.30F) {
                    level.setBlock(above, aboveState.setValue(SnowLayerBlock.LAYERS, layers + 1), Block.UPDATE_ALL);
                    budget[0]--;
                }
            }
        }
    }

    private static boolean isClearableFoliage(BlockState state) {
        return state.is(Blocks.GRASS)
                || state.is(Blocks.TALL_GRASS)
                || state.is(Blocks.FERN)
                || state.is(Blocks.LARGE_FERN)
                || state.is(Blocks.DEAD_BUSH)
                || state.is(Blocks.VINE)
                || state.is(BlockTags.FLOWERS)
                || state.is(BlockTags.CROPS);
    }

    private static boolean isAlreadyElementalBlock(BlockState state) {
        if (state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE)
                || state.is(Blocks.SNOW) || state.is(Blocks.ICE)
                || state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE)) {
            return true;
        }
        ResourceLocation id = state.getBlock().builtInRegistryHolder().key().location();
        if (!"iceandfire".equals(id.getNamespace())) {
            return false;
        }
        String path = id.getPath();
        return path.startsWith("chared_") || path.startsWith("charred_")
                || path.startsWith("frozen_") || path.startsWith("crackled_")
                || path.equals("ash") || path.startsWith("dragon_ice");
    }

    private static void tickLongRangeWildBreath(TamableAnimal dragon, IafDragon iaf) {
        if (dragon.getControllingPassenger() != null || iaf.iaf$isSleeping() || dragon.isOrderedToSit()) {
            return;
        }
        LivingEntity target = dragon.getTarget();
        if (target == null || !target.isAlive() || target.isRemoved()) {
            return;
        }
        if (target instanceof Player p && (p.isCreative() || p.isSpectator())) {
            return;
        }
        double maxRange = DragonBreathMath.getBreathRange(dragon);
        double distSq = dragon.distanceToSqr(target);
        if (distSq < 20.0D * 20.0D || distSq > maxRange * maxRange || !dragon.hasLineOfSight(target)) {
            return;
        }
        int phase = (dragon.tickCount + dragon.getId() * 17) % 110;
        if (!iaf.iaf$isBreathingFire() && phase >= 60) {
            return;
        }
        iaf.iaf$setBreathingFire(true);
        iaf.iaf$setFireStopTicks(8);
        iaf.iaf$stimulateFire(target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(), 1);
    }

    private static void applyExtendedBreathDamage(
            ServerLevel level,
            TamableAnimal dragon,
            IafDragon iaf,
            DragonKind kind,
            DragonBreathMath.BreathRay ray
    ) {
        double len = ray.length();
        if (len < 1.5D) {
            return;
        }
        float damageMult = DraconicImpulseConfig.getDragonBreathDamageMultiplier();
        if (damageMult <= 0.0F) {
            return;
        }
        Vec3 start = ray.start();
        Vec3 dir = ray.dir();
        double maxPad = Mth.clamp(1.2D + ray.scale() * 0.7D + len * 0.025D, 1.8D, 4.2D);
        AABB box = new AABB(start, ray.end()).inflate(maxPad);

        LivingEntity owner = dragon.getOwner();
        UUID ownerUuid = dragon.getOwnerUUID();
        int stage = Mth.clamp(iaf.iaf$getDragonStage(), 1, 5);
        float damage = (1.5F + stage * 1.1F) * damageMult;
        DamageSource source = kind == DragonKind.LIGHTNING
                ? level.damageSources().indirectMagic(dragon, dragon)
                : level.damageSources().mobAttack(dragon);

        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, box, e -> {
            if (e == dragon || !e.isAlive() || e.isInvulnerable() || e.invulnerableTime > 10) {
                return false;
            }
            if (e instanceof Player p && (p.isCreative() || p.isSpectator())) {
                return false;
            }
            if (dragon.hasPassenger(e) || e.getRootVehicle() == dragon) {
                return false;
            }
            return !DragonFriendlyFire.isProtectedAlly(dragon, owner, ownerUuid, e);
        });

        for (LivingEntity target : targets) {
            Vec3 center = target.getBoundingBox().getCenter();
            Vec3 rel = center.subtract(start);
            double along = rel.dot(dir);
            if (along < 0.5D || along > len + 1.5D) {
                continue;
            }
            Vec3 closest = start.add(dir.scale(Math.min(along, len)));
            double radius = Mth.clamp(0.85D + ray.scale() * 0.45D + along * 0.032D, 1.0D, 3.6D)
                    + target.getBbWidth() * 0.5D;
            if (center.distanceToSqr(closest) > radius * radius) {
                continue;
            }
            boolean hurt;
            APPLYING_EXTENDED_BREATH.set(Boolean.TRUE);
            try {
                hurt = target.hurt(source, damage);
            } finally {
                APPLYING_EXTENDED_BREATH.set(Boolean.FALSE);
            }
            if (hurt) {
                S2CSpellAreaPacket.send(level, kind.ordinal(), S2CSpellAreaPacket.Shape.IMPACT,
                        closest, closest, radius, 0.0D, kind == DragonKind.LIGHTNING ? List.of(center) : List.of());
                if (kind == DragonKind.FIRE) {
                    target.setSecondsOnFire(4 + stage);
                } else if (kind == DragonKind.ICE) {
                    target.setTicksFrozen(Math.min(target.getTicksRequiredToFreeze() + 100, target.getTicksFrozen() + 60));
                    emitIceEntityImpact(level, dragon, target, ray.scale());
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.isCanceled() || PROPAGATING_CHAIN.get()) {
            return;
        }
        LivingEntity primaryTarget = event.getEntity();
        if (!(primaryTarget.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        float originalDamage = event.getAmount();
        if (originalDamage <= 0.1F) {
            return;
        }

        DamageSource source = event.getSource();
        TamableAnimal dragon = resolveSourceDragon(source.getEntity(), source.getDirectEntity());
        if (dragon == null) {
            return;
        }
        IafDragon iaf = IafCompat.dragon(dragon);
        float breathMult = DraconicImpulseConfig.getDragonBreathDamageMultiplier();
        if (breathMult != 1.0F && !APPLYING_EXTENDED_BREATH.get() && isNativeBreathDamage(source)) {
            if (breathMult <= 0.0F) {
                event.setAmount(0.0F);
                event.setCanceled(true);
                return;
            }
            originalDamage *= breathMult;
            event.setAmount(originalDamage);
        }
        DragonKind kind = iaf.iaf$getDragonKind();
        if (kind == DragonKind.ICE) {
            if (!APPLYING_EXTENDED_BREATH.get() && isNativeBreathDamage(source)) {
                emitIceEntityImpact(serverLevel, dragon, primaryTarget, DragonBreathMath.getBreathScale(dragon));
            }
            return;
        }
        if (kind != DragonKind.LIGHTNING) {
            return;
        }
        if (!isLightningBreathHit(dragon, iaf, source)) {
            return;
        }

        long now = serverLevel.getGameTime();
        Long lastPrimary = LAST_CHAIN_TICK.get(primaryTarget.getUUID());
        if (lastPrimary != null && (now - lastPrimary) < CHAIN_COOLDOWN_TICKS) {
            return;
        }
        LAST_CHAIN_TICK.put(primaryTarget.getUUID(), now);
        if (LAST_CHAIN_TICK.size() > 256) {
            LAST_CHAIN_TICK.entrySet().removeIf(entry -> (now - entry.getValue()) > 100L);
        }

        LivingEntity owner = dragon.getOwner();
        UUID ownerUuid = dragon.getOwnerUUID();
        if (DragonFriendlyFire.isProtectedAlly(dragon, owner, ownerUuid, primaryTarget)) {
            return;
        }
        AABB searchBox = primaryTarget.getBoundingBox().inflate(CHAIN_RADIUS);
        double radiusSqr = CHAIN_RADIUS * CHAIN_RADIUS;

        List<LivingEntity> candidates = serverLevel.getEntitiesOfClass(LivingEntity.class, searchBox, candidate -> {
            if (candidate == primaryTarget || candidate == dragon || !candidate.isAlive()
                    || candidate.isInvulnerable() || candidate.invulnerableTime > 10) {
                return false;
            }
            if (candidate instanceof Player p && (p.isCreative() || p.isSpectator())) {
                return false;
            }
            if (dragon.hasPassenger(candidate) || candidate.getRootVehicle() == dragon) {
                return false;
            }
            if (candidate.distanceToSqr(primaryTarget) > radiusSqr) {
                return false;
            }
            Long lastHit = LAST_CHAIN_TICK.get(candidate.getUUID());
            if (lastHit != null && (now - lastHit) < CHAIN_COOLDOWN_TICKS) {
                return false;
            }
            return !DragonFriendlyFire.isProtectedAlly(dragon, owner, ownerUuid, candidate);
        });

        if (candidates.isEmpty()) {
            return;
        }

        candidates.sort(Comparator.comparingDouble(c -> c.distanceToSqr(primaryTarget)));
        float chainDamage = Math.max(1.0F, originalDamage * CHAIN_DAMAGE_RATIO);

        List<S2CLightningChainPacket.Arc> arcs = new ArrayList<>(MAX_CHAIN_TARGETS);
        Vec3 primaryCenter = primaryTarget.position().add(0.0D, primaryTarget.getBbHeight() * 0.55D, 0.0D);
        Vec3 prevAnchor = primaryCenter;

        PROPAGATING_CHAIN.set(Boolean.TRUE);
        try {
            DamageSource chainSource = serverLevel.damageSources().indirectMagic(dragon, dragon);
            for (LivingEntity next : candidates) {
                if (arcs.size() >= MAX_CHAIN_TARGETS) {
                    break;
                }
                Vec3 nextCenter = next.position().add(0.0D, next.getBbHeight() * 0.55D, 0.0D);
                Vec3 from = (arcs.isEmpty() || prevAnchor.distanceToSqr(nextCenter) <= radiusSqr) ? prevAnchor : primaryCenter;

                if (next.hurt(chainSource, chainDamage)) {
                    LAST_CHAIN_TICK.put(next.getUUID(), now);
                    Vec3 push = nextCenter.subtract(from).multiply(1.0D, 0.0D, 1.0D);
                    if (push.lengthSqr() > 1.0E-4D) {
                        Vec3 dir = push.normalize();
                        next.push(dir.x * 0.24D, 0.08D, dir.z * 0.24D);
                        next.hurtMarked = true;
                    }
                    arcs.add(new S2CLightningChainPacket.Arc(
                            (float) from.x, (float) from.y, (float) from.z,
                            (float) nextCenter.x, (float) nextCenter.y, (float) nextCenter.z
                    ));
                    prevAnchor = nextCenter;
                }
            }
        } finally {
            PROPAGATING_CHAIN.set(Boolean.FALSE);
        }

        if (!arcs.isEmpty()) {
            serverLevel.playSound(null, primaryCenter.x, primaryCenter.y, primaryCenter.z,
                    SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.HOSTILE, 0.45F, 1.65F + serverLevel.random.nextFloat() * 0.25F);
            ModNetworking.CHANNEL.send(
                    PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                            primaryCenter.x, primaryCenter.y, primaryCenter.z, CHAIN_BROADCAST_RANGE, serverLevel.dimension())),
                    new S2CLightningChainPacket(arcs)
            );
        }
    }

    private static boolean isNativeBreathDamage(DamageSource source) {
        String msgId = source.getMsgId();
        if (msgId == null) {
            return false;
        }
        String lower = msgId.toLowerCase(Locale.ROOT);
        return lower.contains("dragon_fire")
                || lower.contains("dragon_ice")
                || lower.contains("dragon_lightning")
                || lower.contains("dragonfire")
                || lower.contains("dragonice")
                || lower.contains("dragonlightning");
    }

    private static boolean isLightningBreathHit(TamableAnimal dragon, IafDragon iaf, DamageSource source) {
        if (iaf.iaf$isBreathingFire() || iaf.iaf$getLightningTarget() != null) {
            return true;
        }
        String msgId = source.getMsgId();
        if (msgId != null && msgId.contains("lightning")) {
            return true;
        }
        Entity direct = source.getDirectEntity();
        return direct != null && direct != dragon;
    }

    @Nullable
    private static TamableAnimal resolveSourceDragon(@Nullable Entity source, @Nullable Entity direct) {
        TamableAnimal d = IafCompat.asDragon(source);
        if (d != null) {
            return d;
        }
        d = IafCompat.asDragon(direct);
        if (d != null) {
            return d;
        }
        if (direct instanceof Projectile projectile) {
            return IafCompat.asDragon(projectile.getOwner());
        }
        return null;
    }

    private static void emitIceEntityImpact(
            ServerLevel level,
            TamableAnimal dragon,
            LivingEntity target,
            float scale
    ) {
        long now = level.getGameTime();
        Long last = LAST_ICE_ENTITY_IMPACT.get(target.getUUID());
        if (last != null && (now - last) < ICE_ENTITY_IMPACT_COOLDOWN_TICKS) {
            return;
        }
        LAST_ICE_ENTITY_IMPACT.put(target.getUUID(), now);
        if (LAST_ICE_ENTITY_IMPACT.size() > 256) {
            LAST_ICE_ENTITY_IMPACT.entrySet().removeIf(entry -> (now - entry.getValue()) > 100L);
        }

        boolean mounted = dragon.getControllingPassenger() != null;
        Vec3 center = target.getBoundingBox().getCenter();
        double sx = Mth.clamp(target.getBbWidth() * 0.35D, 0.18D, 0.65D);
        double sy = Mth.clamp(target.getBbHeight() * 0.28D, 0.18D, 0.65D);
        int sparks = mounted
                ? Mth.clamp((int) (4 + scale * 2.0F), 4, 7)
                : Mth.clamp((int) (2 + scale * 1.0F), 2, 4);
        sendIceImpactParticles(level, ModParticles.DRAGON_ICE_SPARK.get(),
                center.x, center.y, center.z, sparks, sx, sy, sx, 0.12D);
    }

    private static void sendIceImpactParticles(
            ServerLevel level,
            ParticleOptions particle,
            double x, double y, double z,
            int count,
            double dx, double dy, double dz,
            double speed
    ) {
        for (ServerPlayer viewer : level.players()) {
            if (viewer.distanceToSqr(x, y, z) <= ICE_IMPACT_BROADCAST_RANGE_SQ) {
                level.sendParticles(viewer, particle, true, x, y, z, count, dx, dy, dz, speed);
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        LAST_CHAIN_TICK.clear();
        LAST_ICE_ENTITY_IMPACT.clear();
        BLOCK_COOLDOWN.clear();
        LAST_STROKE.clear();
    }
}
