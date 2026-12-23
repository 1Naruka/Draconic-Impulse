package com.draconicimpulse.entity;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafCompat;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;

@Mod.EventBusSubscriber(modid = DraconicImpulse.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DragonPlatform {
    private static final float MIN_WALKABLE_RENDER_SIZE = 0.95F;

    // Outer WeakHashMap avoids retaining unloaded Levels; lock guards integrated-server client/server threads.
    private static final Object TRACKER_LOCK = new Object();
    private static final WeakHashMap<Level, ConcurrentHashMap<Integer, TrackedDragon>> TRACKED_PLATFORMS = new WeakHashMap<>();

    private static final class TrackedDragon {
        final int entityId;
        final WeakReference<TamableAnimal> ref;
        double minX, minY, minZ, maxX, maxY, maxZ;

        TrackedDragon(TamableAnimal dragon) {
            this.entityId = dragon.getId();
            this.ref = new WeakReference<>(dragon);
            updateBounds(dragon);
        }

        void updateBounds(TamableAnimal dragon) {
            float scale = IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0F;
            double stableY = (dragon instanceof DragonPlatformAccess p)
                    ? p.draconicimpulse$getPlatformStableY()
                    : dragon.getY();
            double dx = dragon.getX();
            double dz = dragon.getZ();
            double hReach = 2.2D * scale + 3.6D;
            AABB bb = dragon.getBoundingBox();
            this.minX = Math.min(bb.minX - 1.0D, dx - hReach);
            this.minZ = Math.min(bb.minZ - 1.0D, dz - hReach);
            this.maxX = Math.max(bb.maxX + 1.0D, dx + hReach);
            this.maxZ = Math.max(bb.maxZ + 1.0D, dz + hReach);
            this.minY = Math.min(bb.minY - 1.0D, stableY - 0.9D * scale - 1.5D);
            this.maxY = Math.max(bb.maxY + 2.0D, stableY + 1.9D * scale + 1.5D);
        }

        boolean intersects(AABB box) {
            return box.maxX > minX && box.minX < maxX
                    && box.maxY > minY && box.minY < maxY
                    && box.maxZ > minZ && box.minZ < maxZ;
        }

        boolean intersectsInflated(AABB box, double padXZ, double padBelow, double padAbove) {
            return box.maxX > minX - padXZ && box.minX < maxX + padXZ
                    && box.maxY > minY - padBelow && box.minY < maxY + padAbove
                    && box.maxZ > minZ - padXZ && box.minZ < maxZ + padXZ;
        }
    }

    private static final double[][] DECK_SEGMENTS = {
            { -0.44D, 0.94D, 0.34D, 0.00D, 0.25D },
            { -0.10D, 0.96D, 0.44D, 0.00D, 0.15D },
            {  0.20D, 0.98D, 0.49D, 0.00D, 0.05D },
            {  0.50D, 0.99D, 0.50D, 0.00D, 0.15D },
            {  0.80D, 1.00D, 0.40D, 0.20D, 0.25D },
            {  1.10D, 1.01D, 0.35D, 0.45D, 0.35D },
            {  1.38D, 1.02D, 0.33D, 0.72D, 0.45D },
            {  1.66D, 1.03D, 0.37D, 0.95D, 0.50D },
            {  1.96D, 1.01D, 0.30D, 0.95D, 0.50D }
    };

    private DragonPlatform() {
    }

    @Nullable
    private static ConcurrentHashMap<Integer, TrackedDragon> getLevelMap(@Nullable Level level) {
        if (level == null) {
            return null;
        }
        synchronized (TRACKER_LOCK) {
            return TRACKED_PLATFORMS.get(level);
        }
    }

    private static ConcurrentHashMap<Integer, TrackedDragon> getOrCreateLevelMap(Level level) {
        synchronized (TRACKER_LOCK) {
            return TRACKED_PLATFORMS.computeIfAbsent(level, k -> new ConcurrentHashMap<>());
        }
    }

    public static boolean hasActivePlatforms(@Nullable Level level) {
        ConcurrentHashMap<Integer, TrackedDragon> map = getLevelMap(level);
        return map != null && !map.isEmpty();
    }

    public static boolean updateTrackedDragon(TamableAnimal dragon) {
        Level level = dragon.level();
        if (level == null) {
            return false;
        }
        if (!hasWalkablePlatform(dragon)) {
            ConcurrentHashMap<Integer, TrackedDragon> map = getLevelMap(level);
            if (map != null) {
                map.remove(dragon.getId());
            }
            return false;
        }
        ConcurrentHashMap<Integer, TrackedDragon> map = getOrCreateLevelMap(level);
        int id = dragon.getId();
        TrackedDragon entry = map.get(id);
        if (entry != null && entry.ref.get() == dragon) {
            entry.updateBounds(dragon);
        } else {
            map.put(id, new TrackedDragon(dragon));
        }
        return true;
    }

    public static void untrackDragon(@Nullable TamableAnimal dragon) {
        if (dragon == null) {
            return;
        }
        untrackDragon(dragon.level(), dragon.getId());
    }

    public static void untrackDragon(@Nullable Level level, int entityId) {
        ConcurrentHashMap<Integer, TrackedDragon> map = getLevelMap(level);
        if (map != null) {
            map.remove(entityId);
        }
    }

    @Nullable
    public static TamableAnimal findTrackedDragonByUuid(@Nullable Level level, @Nullable UUID uuid) {
        if (level == null || uuid == null) {
            return null;
        }
        ConcurrentHashMap<Integer, TrackedDragon> map = getLevelMap(level);
        if (map == null || map.isEmpty()) {
            return null;
        }
        for (TrackedDragon entry : map.values()) {
            TamableAnimal dragon = entry.ref.get();
            if (dragon == null || dragon.isRemoved() || dragon.level() != level) {
                map.remove(entry.entityId, entry);
                continue;
            }
            if (uuid.equals(dragon.getUUID())) {
                return dragon;
            }
        }
        return null;
    }

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        TamableAnimal dragon = IafCompat.asDragon(event.getEntity());
        if (dragon != null) {
            updateTrackedDragon(dragon);
        }
    }

    @SubscribeEvent
    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (IafCompat.isDragon(event.getEntity())) {
            untrackDragon(event.getLevel(), event.getEntity().getId());
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof Level level) {
            synchronized (TRACKER_LOCK) {
                TRACKED_PLATFORMS.remove(level);
            }
        }
    }

    public static boolean isPushRelevant(@Nullable Entity entity) {
        if (entity == null) {
            return false;
        }
        if (IafCompat.isDragon(entity) || LightMounts.isLightMount(entity) || IafCompat.isMultipart(entity)) {
            return true;
        }
        if (entity.isPassenger()) {
            Entity root = entity.getRootVehicle();
            return IafCompat.isDragon(root) || LightMounts.isLightMount(root);
        }
        return false;
    }

    public static boolean handlePushCollision(Entity self, Entity other) {
        if (shouldIgnoreDragonSelfPartOrRiderPush(self, other)
                || LightMounts.shouldIgnoreSelfOrRiderPush(self, other)) {
            return true;
        }
        TamableAnimal dragonSelf = DragonRemount.resolveDragonFromTarget(self);
        TamableAnimal dragonOther = DragonRemount.resolveDragonFromTarget(other);
        if (shouldSuppressEntityPush(self, other, dragonSelf, dragonOther)) {
            return true;
        }

        boolean selfPiloted = dragonSelf != null && dragonSelf.getControllingPassenger() instanceof Player;
        boolean otherPiloted = dragonOther != null && dragonOther.getControllingPassenger() instanceof Player;
        if (selfPiloted) {
            if (dragonOther == null) {
                DragonRemount.nudgeMobAsideFromDragon(dragonSelf, other);
            }
            return true;
        } else if (otherPiloted) {
            if (dragonSelf == null) {
                DragonRemount.nudgeMobAsideFromDragon(dragonOther, self);
            }
            return true;
        }

        boolean selfLight = self instanceof LivingEntity && LightMounts.isControlledLightMount(self);
        boolean otherLight = other instanceof LivingEntity && LightMounts.isControlledLightMount(other);
        if (selfLight) {
            if (!otherLight && dragonOther == null) {
                LightMounts.nudgeMobAside((LivingEntity) self, other);
            }
            return true;
        } else if (otherLight) {
            if (dragonSelf == null) {
                LightMounts.nudgeMobAside((LivingEntity) other, self);
            }
            return true;
        }
        return false;
    }

    public static boolean hasWalkablePlatform(TamableAnimal dragon) {
        if (!DraconicImpulseConfig.isWalkableDragonBackEnabled()) {
            return false;
        }
        if (dragon == null || dragon.isRemoved() || !dragon.isAlive() || IafCompat.dragon(dragon).iaf$isModelDead() || dragon.isPassenger()) {
            return false;
        }
        if (IafCompat.dragon(dragon).iaf$getRenderSize() < MIN_WALKABLE_RENDER_SIZE) {
            return false;
        }
        if (IafCompat.dragon(dragon).iaf$isSleeping()) {
            return false;
        }
        return true;
    }

    public static boolean isSolidPlatformActiveForEntity(TamableAnimal dragon, Entity entity) {
        if (dragon == null || entity == null) {
            return false;
        }
        if (entity == dragon
                || IafCompat.isDragon(entity)
                || IafCompat.isMultipart(entity)
                || dragon.hasPassenger(entity)
                || entity.isPassenger()
                || IafCompat.isDragon(entity.getRootVehicle())) {
            return false;
        }
        if (IafCompat.dragon(dragon).iaf$getDragonStage() <= 3) {
            boolean hoverOrOrbit = dragon instanceof DragonPlatformAccess p
                    && (p.draconicimpulse$isHoverPlatformMode() || p.draconicimpulse$isOrbitMode());
            if (hoverOrOrbit) {
                return true;
            }
            if (dragon.getControllingPassenger() != null || !dragon.getPassengers().isEmpty()) {
                return false;
            }
            return entity instanceof Player;
        }
        if (dragon.getControllingPassenger() instanceof Player && !(entity instanceof Player)) {
            return false;
        }
        return true;
    }

    public static boolean isAirborneAboveGround(TamableAnimal dragon, double minClearance) {
        if (dragon == null || IafCompat.dragon(dragon).iaf$isModelDead() || dragon.onGround() || dragon.isInWater() || dragon.isInLava()) {
            return false;
        }
        boolean flightFlags = IafCompat.dragon(dragon).iaf$isFlying()
                || IafCompat.dragon(dragon).iaf$isHovering()
                || IafCompat.dragon(dragon).iaf$getFlyProgress() > 0.5F
                || IafCompat.dragon(dragon).iaf$getHoverProgress() > 0.5F;
        if (!flightFlags) {
            return false;
        }
        double groundDist = findSolidGroundDistance(dragon, (int) Math.ceil(minClearance + 2.0D));
        return groundDist < 0.0D || groundDist > minClearance;
    }

    public static boolean isAirborneForHoverPlatform(TamableAnimal dragon) {
        return isAirborneAboveGround(dragon, 0.8D);
    }

    public static double findSolidGroundDistance(TamableAnimal dragon, int maxBlocks) {
        Level level = dragon.level();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int bx = Mth.floor(dragon.getX());
        int bz = Mth.floor(dragon.getZ());
        int startY = Mth.floor(dragon.getY());
        for (int dy = 0; dy <= maxBlocks; dy++) {
            pos.set(bx, startY - dy, bz);
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && state.getFluidState().isEmpty() && !state.getCollisionShape(level, pos).isEmpty()) {
                return dragon.getY() - (pos.getY() + 1.0D);
            }
        }
        return -1.0D;
    }

    public static List<AABB> buildPlatformBoxes(TamableAnimal dragon) {
        List<AABB> boxes = new ArrayList<>(DECK_SEGMENTS.length);
        float scale = IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0F;

        double dx = dragon.getX();
        double dy = (dragon instanceof DragonPlatformAccess platform)
                ? platform.draconicimpulse$getPlatformStableY()
                : dragon.getY();
        double dz = dragon.getZ();

        float bodyYaw = dragon.yBodyRot;
        float headYawOffset = Mth.clamp(Mth.wrapDegrees(dragon.yHeadRot - bodyYaw), -58.0F, 58.0F);
        float dragonPitch = Mth.clamp(IafCompat.dragon(dragon).iaf$getDragonPitch(), -35.0F, 35.0F);
        float headPitch = Mth.clamp(dragon.getXRot() - dragonPitch, -28.0F, 28.0F);

        boolean airborne = (IafCompat.dragon(dragon).iaf$isFlying() || IafCompat.dragon(dragon).iaf$isHovering() || IafCompat.dragon(dragon).iaf$getFlyProgress() > 1.0F || IafCompat.dragon(dragon).iaf$getHoverProgress() > 1.0F)
                && !dragon.onGround();
        boolean isOrbiting = dragon instanceof DragonPlatformAccess p && p.draconicimpulse$isOrbitMode();
        boolean unmountedHover = airborne && dragon.getControllingPassenger() == null
                && ((dragon instanceof DragonPlatformAccess p && p.draconicimpulse$isHoverPlatformMode())
                || isOrbiting
                || (IafCompat.dragon(dragon).iaf$isHovering() && !IafCompat.dragon(dragon).iaf$isFlying()));
        boolean sitting = dragon.isOrderedToSit() && !airborne;

        if (unmountedHover) {
            if (Math.abs(dragonPitch) < 2.5F) {
                dragonPitch = 0.0F;
            }
            if (Math.abs(headPitch) < 5.0F) {
                headPitch = 0.0F;
            }
        }

        int stage = IafCompat.dragon(dragon).iaf$getDragonStage();
        boolean smallDragon = stage <= 3;
        double vanillaBbHeight = dragon.getBbHeight();

        double poseHeightShift = airborne ? 0.03D : (sitting ? -0.14D : -0.04D);
        double minThickness = smallDragon ? 0.44D : 0.34D;
        double thickness = Mth.clamp(0.42D * scale, minThickness, 1.15D);
        double headPitchFactor = unmountedHover ? 0.12D : 0.30D;

        float bodyYawRad = bodyYaw * Mth.DEG_TO_RAD;
        double bodyFwdX = -Mth.sin(bodyYawRad);
        double bodyFwdZ = Mth.cos(bodyYawRad);

        double neckRootFwd = 0.56D * scale;
        double neckRootX = dx + bodyFwdX * neckRootFwd;
        double neckRootZ = dz + bodyFwdZ * neckRootFwd;

        double sinBodyPitch = Mth.sin(dragonPitch * Mth.DEG_TO_RAD);

        double minSmallDeckHeight = smallDragon
                ? (vanillaBbHeight + (stage <= 2 ? 0.16D : 0.12D))
                : 0.0D;

        for (int i = 0; i < DECK_SEGMENTS.length; i++) {
            double[] seg = DECK_SEGMENTS[i];
            double segFwd = seg[0] * scale;
            double segTopUp = (seg[1] + poseHeightShift) * scale;

            if (smallDragon) {
                double smallGrad = (i <= 4) ? (i * 0.006D) : (0.024D + (i - 4) * 0.005D);
                segTopUp = Math.max(segTopUp, minSmallDeckHeight + smallGrad);
            }

            double minRadius = smallDragon
                    ? ((i <= 4) ? 0.78D : 0.62D)
                    : ((i >= 1 && i <= 4) ? 0.44D : 0.36D);
            double segHalfW = Math.max(seg[2] * scale, minRadius);
            double headYawBlend = seg[3];
            double pitchInfluence = seg[4];

            double cx;
            double cz;
            double topY;

            if (headYawBlend <= 0.001D) {
                cx = dx + bodyFwdX * segFwd;
                cz = dz + bodyFwdZ * segFwd;
                double relFwd = segFwd - 0.20D * scale;
                double pitchDeltaY = -relFwd * sinBodyPitch * (smallDragon ? 0.28D : 0.65D);
                topY = dy + segTopUp + pitchDeltaY;
            } else {
                double distFromNeckRoot = Math.max(0.0D, segFwd - neckRootFwd);
                float segYawRad = (bodyYaw + headYawOffset * (float) headYawBlend) * Mth.DEG_TO_RAD;
                double segFwdX = -Mth.sin(segYawRad);
                double segFwdZ = Mth.cos(segYawRad);

                cx = neckRootX + segFwdX * distFromNeckRoot;
                cz = neckRootZ + segFwdZ * distFromNeckRoot;

                double bodyPitchDelta = -(segFwd - 0.20D * scale) * sinBodyPitch * (smallDragon ? 0.25D : 0.55D);
                double headPitchDelta = -distFromNeckRoot * Mth.sin(headPitch * Mth.DEG_TO_RAD) * headPitchFactor * pitchInfluence;
                topY = dy + segTopUp + bodyPitchDelta + headPitchDelta;
            }

            if (smallDragon && topY < dy + minSmallDeckHeight) {
                topY = dy + minSmallDeckHeight;
            }

            double r = Mth.clamp(segHalfW, minRadius, 2.45D);
            boxes.add(new AABB(cx - r, topY - thickness, cz - r, cx + r, topY, cz + r));
        }

        return boxes;
    }

    public static Vec3 computeDismountStandPos(TamableAnimal dragon) {
        List<AABB> boxes = buildPlatformBoxes(dragon);
        if (boxes.size() >= 4) {
            AABB midBox = boxes.get(2);
            AABB saddleBox = boxes.get(3);
            double px = ((midBox.minX + midBox.maxX) * 0.5D + (saddleBox.minX + saddleBox.maxX) * 0.5D) * 0.5D;
            double pz = ((midBox.minZ + midBox.maxZ) * 0.5D + (saddleBox.minZ + saddleBox.maxZ) * 0.5D) * 0.5D;

            double highestTopY = Math.max(midBox.maxY, saddleBox.maxY);
            double footHalf = 0.30D;
            for (AABB box : boxes) {
                if (px + footHalf > box.minX && px - footHalf < box.maxX
                        && pz + footHalf > box.minZ && pz - footHalf < box.maxZ) {
                    if (box.maxY > highestTopY) {
                        highestTopY = box.maxY;
                    }
                }
            }
            return new Vec3(px, highestTopY + 0.04D, pz);
        }

        float scale = IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0F;
        float bodyYawRad = dragon.yBodyRot * Mth.DEG_TO_RAD;
        double fwdX = -Mth.sin(bodyYawRad);
        double fwdZ = Mth.cos(bodyYawRad);
        double baseY = (dragon instanceof DragonPlatformAccess platform)
                ? platform.draconicimpulse$getPlatformStableY()
                : dragon.getY();
        double backFwd = 0.35D * scale;
        double backTopUp = (0.99D + 0.03D) * scale;
        return new Vec3(
                dragon.getX() + fwdX * backFwd,
                baseY + backTopUp + 0.04D,
                dragon.getZ() + fwdZ * backFwd
        );
    }

    public static List<VoxelShape> collectDragonPlatformShapes(
            Entity entity,
            AABB movementSearchBox,
            Level level
    ) {
        if (!(entity instanceof Player) || level == null || !DraconicImpulseConfig.isWalkableDragonBackEnabled()) {
            return List.of();
        }
        if (entity.isSpectator() || entity.isPassenger() || entity.noPhysics) {
            return List.of();
        }

        ConcurrentHashMap<Integer, TrackedDragon> map = getLevelMap(level);
        if (map == null || map.isEmpty()) {
            return List.of();
        }

        double entityFeetY = entity.getBoundingBox().minY;
        double maxStepAllowance = Math.max(0.65D, entity.getStepHeight() + 0.08D);
        AABB expandedHitCheck = movementSearchBox.inflate(0.05D, maxStepAllowance, 0.05D);
        List<VoxelShape> outShapes = null;

        for (TrackedDragon entry : map.values()) {
            if (!entry.intersects(expandedHitCheck)) {
                continue;
            }
            TamableAnimal dragon = entry.ref.get();
            if (dragon == null || dragon.isRemoved() || dragon.level() != level || !hasWalkablePlatform(dragon)) {
                map.remove(entry.entityId, entry);
                continue;
            }
            if (dragon.hasPassenger(entity) || !isSolidPlatformActiveForEntity(dragon, entity)) {
                continue;
            }
            List<AABB> boxes = buildPlatformBoxes(dragon);
            for (AABB box : boxes) {
                if (!box.intersects(expandedHitCheck)) {
                    continue;
                }
                if (entityFeetY >= box.maxY - maxStepAllowance) {
                    if (outShapes == null) {
                        outShapes = new ArrayList<>(4);
                    }
                    outShapes.add(Shapes.create(box));
                }
            }
        }
        return outShapes != null ? outShapes : List.of();
    }

    public static TamableAnimal findSupportingDragon(Entity entity) {
        if (entity == null || entity.isPassenger() || entity.isSpectator() || !DraconicImpulseConfig.isWalkableDragonBackEnabled()) {
            return null;
        }
        if (IafCompat.isDragon(entity) || IafCompat.isMultipart(entity)) {
            return null;
        }
        Level level = entity.level();
        ConcurrentHashMap<Integer, TrackedDragon> map = getLevelMap(level);
        if (map == null || map.isEmpty()) {
            return null;
        }

        AABB bb = entity.getBoundingBox();
        double feetY = bb.minY;
        for (TrackedDragon entry : map.values()) {
            if (!entry.intersects(bb)) {
                continue;
            }
            TamableAnimal dragon = entry.ref.get();
            if (dragon == null || dragon.isRemoved() || dragon.level() != level || !hasWalkablePlatform(dragon)) {
                map.remove(entry.entityId, entry);
                continue;
            }
            if (dragon.hasPassenger(entity) || !isSolidPlatformActiveForEntity(dragon, entity)) {
                continue;
            }
            for (AABB box : buildPlatformBoxes(dragon)) {
                if (bb.maxX > box.minX - 0.08D && bb.minX < box.maxX + 0.08D
                        && bb.maxZ > box.minZ - 0.08D && bb.minZ < box.maxZ + 0.08D
                        && feetY >= box.maxY - 0.45D && feetY <= box.maxY + 0.32D) {
                    return dragon;
                }
            }
        }
        return null;
    }

    public static boolean isEntitySupportedByDragon(Entity entity, TamableAnimal dragon) {
        if (entity == null || dragon == null || !hasWalkablePlatform(dragon) || dragon.hasPassenger(entity)) {
            return false;
        }
        if (entity == dragon || IafCompat.isDragon(entity) || IafCompat.isMultipart(entity)) {
            return false;
        }
        AABB bb = entity.getBoundingBox();
        double feetY = bb.minY;
        double minGroundClearanceY = dragon.getY() + Math.min(0.22D, dragon.getBbHeight() * 0.34D);
        if (feetY < minGroundClearanceY) {
            return false;
        }
        double horizMargin = IafCompat.dragon(dragon).iaf$getDragonStage() <= 3 ? 0.45D : 0.32D;
        double belowMargin = IafCompat.dragon(dragon).iaf$getDragonStage() <= 3 ? 0.78D : 0.65D;
        double aboveMargin = IafCompat.dragon(dragon).iaf$getDragonStage() <= 3 ? 1.25D : 0.95D;
        for (AABB box : buildPlatformBoxes(dragon)) {
            if (bb.maxX > box.minX - horizMargin && bb.minX < box.maxX + horizMargin
                    && bb.maxZ > box.minZ - horizMargin && bb.minZ < box.maxZ + horizMargin
                    && feetY >= box.maxY - belowMargin && feetY <= box.maxY + aboveMargin) {
                return true;
            }
        }
        return false;
    }

    public static boolean shouldIgnoreDragonSelfPartOrRiderPush(Entity a, Entity b) {
        if (a == null || b == null) {
            return false;
        }
        if (IafCompat.asDragonObj(a) instanceof TamableAnimal dragon) {
            if (b == dragon || IafCompat.isMultipart(b)
                    || dragon.hasPassenger(b) || b.getRootVehicle() == dragon) {
                return true;
            }
        }
        if (IafCompat.asDragonObj(b) instanceof TamableAnimal dragon) {
            if (a == dragon || IafCompat.isMultipart(a)
                    || dragon.hasPassenger(a) || a.getRootVehicle() == dragon) {
                return true;
            }
        }
        if (IafCompat.isMultipart(a)) {
            if (IafCompat.isMultipart(b) || IafCompat.isDragon(b.getRootVehicle())) {
                return true;
            }
        }
        if (IafCompat.isMultipart(b)) {
            if (IafCompat.isDragon(a.getRootVehicle())) {
                return true;
            }
        }
        Entity rootA = a.getRootVehicle();
        if (IafCompat.asDragonObj(rootA) instanceof TamableAnimal dragon) {
            if (b == dragon || IafCompat.isMultipart(b) || dragon.hasPassenger(b) || b.getRootVehicle() == dragon) {
                return true;
            }
        }
        Entity rootB = b.getRootVehicle();
        if (IafCompat.asDragonObj(rootB) instanceof TamableAnimal dragon) {
            if (a == dragon || IafCompat.isMultipart(a) || dragon.hasPassenger(a) || a.getRootVehicle() == dragon) {
                return true;
            }
        }
        return false;
    }

    public static boolean shouldSuppressEntityPush(Entity a, Entity b) {
        if (a == null || b == null || a == b) {
            return false;
        }
        return shouldSuppressEntityPush(a, b, DragonRemount.resolveDragonFromTarget(a), DragonRemount.resolveDragonFromTarget(b));
    }

    private static boolean shouldSuppressEntityPush(
            Entity a,
            Entity b,
            @Nullable TamableAnimal dragonA,
            @Nullable TamableAnimal dragonB
    ) {
        if (a == null || b == null || a == b) {
            return false;
        }
        TamableAnimal dragon;
        Entity other;
        if (dragonA != null && dragonB == null) {
            dragon = dragonA;
            other = b;
        } else if (dragonB != null && dragonA == null) {
            dragon = dragonB;
            other = a;
        } else {
            if (IafCompat.isMultipart(a) && b instanceof Player player) {
                return player.getBoundingBox().minY >= a.getBoundingBox().minY + 0.06D
                        || findSupportingDragon(player) != null;
            }
            if (IafCompat.isMultipart(b) && a instanceof Player player) {
                return player.getBoundingBox().minY >= b.getBoundingBox().minY + 0.06D
                        || findSupportingDragon(player) != null;
            }
            return false;
        }

        if (dragon.hasPassenger(other) || other.isPassenger()) {
            return true;
        }
        if (!hasWalkablePlatform(dragon)) {
            return false;
        }
        if (isEntitySupportedByDragon(other, dragon)) {
            return true;
        }

        if (IafCompat.dragon(dragon).iaf$getDragonStage() <= 3 && other instanceof Player) {
            AABB obb = other.getBoundingBox();
            double feetY = obb.minY;
            double minStandY = dragon.getY() + Math.min(0.10D, dragon.getBbHeight() * 0.20D);
            if (feetY >= minStandY) {
                List<AABB> boxes = buildPlatformBoxes(dragon);
                double maxDeckY = dragon.getBoundingBox().maxY;
                for (AABB box : boxes) {
                    if (box.maxY > maxDeckY) {
                        maxDeckY = box.maxY;
                    }
                    if (obb.maxX > box.minX - 0.78D && obb.minX < box.maxX + 0.78D
                            && obb.maxZ > box.minZ - 0.78D && obb.minZ < box.maxZ + 0.78D
                            && feetY >= box.maxY - 1.10D && feetY <= box.maxY + 1.85D) {
                        return true;
                    }
                }
                AABB dragonBox = dragon.getBoundingBox().inflate(0.85D, 0.0D, 0.85D);
                if (obb.maxX > dragonBox.minX && obb.minX < dragonBox.maxX
                        && obb.maxZ > dragonBox.minZ && obb.minZ < dragonBox.maxZ
                        && feetY <= maxDeckY + 1.85D) {
                    return true;
                }
                if ((IafCompat.isMultipart(a) || IafCompat.isMultipart(b))
                        && feetY <= maxDeckY + 1.85D) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean isAnyPlayerStandingOnPlatform(TamableAnimal dragon) {
        return isAnyPlayerNearPlatform(dragon, 0.32D, 0.48D, 1.55D);
    }

    public static boolean isAnyPlayerInBodyArea(TamableAnimal dragon) {
        return isAnyPlayerNearPlatform(dragon, 0.48D, 0.55D, 2.40D);
    }

    private static boolean isAnyPlayerNearPlatform(
            TamableAnimal dragon,
            double horizMargin,
            double belowMargin,
            double aboveMargin
    ) {
        if (!hasWalkablePlatform(dragon)) {
            return false;
        }
        Level level = dragon.level();
        List<? extends Player> players = level.players();
        if (players.isEmpty()) {
            return false;
        }

        ConcurrentHashMap<Integer, TrackedDragon> map = getLevelMap(level);
        TrackedDragon tracked = map != null ? map.get(dragon.getId()) : null;
        if (tracked != null && tracked.ref.get() != dragon) {
            tracked = null;
        }

        List<AABB> boxes = null;
        for (Player player : players) {
            if (!player.isAlive() || player.isSpectator() || player.isPassenger() || dragon.hasPassenger(player)) {
                continue;
            }
            AABB pbb = player.getBoundingBox();
            if (tracked != null && !tracked.intersectsInflated(pbb, horizMargin + 0.5D, belowMargin + 0.5D, aboveMargin + 0.5D)) {
                continue;
            }
            if (boxes == null) {
                boxes = buildPlatformBoxes(dragon);
            }
            double feetY = pbb.minY;
            for (AABB box : boxes) {
                if (pbb.maxX > box.minX - horizMargin && pbb.minX < box.maxX + horizMargin
                        && pbb.maxZ > box.minZ - horizMargin && pbb.minZ < box.maxZ + horizMargin
                        && feetY >= box.maxY - belowMargin && feetY <= box.maxY + aboveMargin) {
                    return true;
                }
            }
        }
        return false;
    }

    public static void carryStandingEntities(
            TamableAnimal dragon,
            double dx,
            double dy,
            double dz,
            float dYawDeg
    ) {
        if (!hasWalkablePlatform(dragon)) {
            return;
        }
        if (dx * dx + dy * dy + dz * dz > 16.0D) {
            return;
        }

        Level level = dragon.level();
        List<? extends Player> players = level.players();
        if (players.isEmpty()) {
            return;
        }

        ConcurrentHashMap<Integer, TrackedDragon> map = getLevelMap(level);
        TrackedDragon tracked = map != null ? map.get(dragon.getId()) : null;
        if (tracked != null && tracked.ref.get() != dragon) {
            tracked = null;
        }

        boolean isClient = level.isClientSide;
        boolean isOrbiting = dragon instanceof DragonPlatformAccess p && p.draconicimpulse$isOrbitMode();
        boolean hasHorizMotion = dx * dx + dz * dz > 1.0E-5D;
        double dYawRad = dYawDeg * Mth.DEG_TO_RAD;
        double cosY = Math.cos(dYawRad);
        double sinY = Math.sin(dYawRad);
        double prevDragonX = dragon.getX() - dx;
        double prevDragonZ = dragon.getZ() - dz;

        List<AABB> boxes = null;
        for (Player player : players) {
            if (!player.isAlive()
                    || player.isSpectator()
                    || player.isPassenger()
                    || player.noPhysics
                    || dragon.hasPassenger(player)) {
                continue;
            }
            if (isClient && !player.isLocalPlayer()) {
                continue;
            }
            AABB bb = player.getBoundingBox();
            if (tracked != null && !tracked.intersectsInflated(bb, Math.max(Math.abs(dx), Math.abs(dz)) + 0.6D, 0.5D, 0.8D)) {
                continue;
            }
            if (!isSolidPlatformActiveForEntity(dragon, player)) {
                continue;
            }
            if (boxes == null) {
                boxes = buildPlatformBoxes(dragon);
            }

            double feetY = bb.minY;
            double bestTopY = Double.NEGATIVE_INFINITY;

            for (AABB box : boxes) {
                boolean onCurrent = bb.maxX > box.minX && bb.minX < box.maxX
                        && bb.maxZ > box.minZ && bb.minZ < box.maxZ;
                boolean onPrevious = hasHorizMotion
                        && bb.maxX > (box.minX - dx) && bb.minX < (box.maxX - dx)
                        && bb.maxZ > (box.minZ - dz) && bb.minZ < (box.maxZ - dz);
                if ((onCurrent || onPrevious)
                        && feetY >= box.maxY - 0.38D && feetY <= box.maxY + 0.22D) {
                    if (box.maxY > bestTopY) {
                        bestTopY = box.maxY;
                    }
                }
            }

            if (bestTopY == Double.NEGATIVE_INFINITY) {
                continue;
            }

            player.resetFallDistance();

            Vec3 vel = player.getDeltaMovement();
            if (vel.y > 0.08D) {
                continue;
            }

            if (!isClient) {
                player.setOnGround(true);
                continue;
            }

            double relX = player.getX() - prevDragonX;
            double relZ = player.getZ() - prevDragonZ;
            double rotX = relX * cosY - relZ * sinY;
            double rotZ = relX * sinY + relZ * cosY;

            double carryX = dx + (rotX - relX);
            double carryZ = dz + (rotZ - relZ);
            double carryY = dy;

            double nextY = player.getY() + carryY;
            double yDiff = nextY - bestTopY;
            if (yDiff > 0.002D && yDiff <= 0.16D && vel.y <= 0.02D) {
                nextY = bestTopY;
            } else if (yDiff < -0.002D && yDiff >= -0.22D) {
                nextY = bestTopY;
            }

            boolean needsHorizCarry = Math.abs(carryX) > 1.0E-5D || Math.abs(carryZ) > 1.0E-5D;
            boolean needsVertSnap = Math.abs(nextY - player.getY()) > 1.0E-4D;
            if (needsHorizCarry || needsVertSnap) {
                player.setPos(player.getX() + carryX, nextY, player.getZ() + carryZ);
            }
            if (!isOrbiting && Math.abs(dYawDeg) > 0.01F && Math.abs(dYawDeg) < 25.0F) {
                player.setYRot(player.getYRot() + dYawDeg);
                player.yRotO += dYawDeg;
            }
            player.setOnGround(true);

            if (vel.y < -0.12D) {
                player.setDeltaMovement(vel.x, -0.08D, vel.z);
            }
        }
    }
}
