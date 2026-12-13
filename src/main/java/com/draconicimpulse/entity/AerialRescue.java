package com.draconicimpulse.entity;

import com.draconicimpulse.compat.iaf.IafCompat;
import net.minecraft.world.entity.TamableAnimal;
import com.draconicimpulse.DraconicImpulse;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Mod.EventBusSubscriber(modid = DraconicImpulse.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AerialRescue {
    public static final double DEFAULT_MAX_RESCUE_RANGE = 160.0D;
    public static final double MIN_FREEFALL_VEL_Y = -0.25D;
    public static final float MIN_FREEFALL_DISTANCE = 2.5F;
    public static final int MIN_CLEAR_BLOCKS_BELOW_PLAYER = 5;
    public static final double RESCUE_CAPTURE_RADIUS = 5.5D;

    public enum RescueAirspaceResult {
        CLEAR,
        SOLID_CEILING,
        ENCLOSED_WALLS
    }

    private static final class PlayerFallState {
        Vec3 lastPos;
        Vec3 lastVelocity = Vec3.ZERO;
        double recentMinDy = 0.0D;
        int recentDropDecayTicks = 0;
        float trackedFallDrop = 0.0F;
        int idlePacketTicks = 0;
    }

    private static final Map<UUID, PlayerFallState> SERVER_FALL_STATES = new ConcurrentHashMap<>();

    private AerialRescue() {
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.side != LogicalSide.SERVER || event.phase != TickEvent.Phase.END) {
            return;
        }
        Player player = event.player;
        if (player == null) {
            return;
        }

        PlayerFallState state = SERVER_FALL_STATES.computeIfAbsent(player.getUUID(), k -> new PlayerFallState());
        Vec3 curr = player.position();

        boolean resetFall = !player.isAlive()
                || player.isSpectator()
                || player.isPassenger()
                || player.onGround()
                || player.isInWater()
                || player.isInLava()
                || player.isFallFlying()
                || player.getAbilities().flying
                || DragonPlatform.findSupportingDragon(player) != null;

        if (state.lastPos == null) {
            state.lastPos = curr;
            resetState(state, Vec3.ZERO);
            return;
        }

        Vec3 delta = curr.subtract(state.lastPos);
        state.lastPos = curr;

        if (delta.lengthSqr() > 144.0D) {
            resetState(state, Vec3.ZERO);
            return;
        }

        if (resetFall) {
            resetState(state, delta);
            return;
        }

        if (delta.lengthSqr() > 1.0E-7D) {
            state.lastVelocity = delta;
            state.idlePacketTicks = 0;

            if (delta.y < -0.02D) {
                state.trackedFallDrop += (float) (-delta.y);
                state.recentMinDy = delta.y < state.recentMinDy
                        ? delta.y
                        : Mth.lerp(0.35D, state.recentMinDy, delta.y);
                state.recentDropDecayTicks = 6;
            } else if (delta.y > 0.08D) {
                state.trackedFallDrop = 0.0F;
                state.recentMinDy = 0.0D;
                state.recentDropDecayTicks = 0;
            }
        } else {
            // Preserve last velocity briefly across client movement packet gaps so mid-fall whistles don't miss.
            state.idlePacketTicks++;
            if (state.idlePacketTicks >= 4) {
                state.lastVelocity = Vec3.ZERO;
            }
            if (state.recentDropDecayTicks > 0) {
                state.recentDropDecayTicks--;
            } else {
                state.recentMinDy = 0.0D;
            }
        }
    }

    private static void resetState(PlayerFallState state, Vec3 vel) {
        state.lastVelocity = vel;
        state.recentMinDy = 0.0D;
        state.recentDropDecayTicks = 0;
        state.trackedFallDrop = 0.0F;
        state.idlePacketTicks = 0;
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() != null) {
            SERVER_FALL_STATES.remove(event.getEntity().getUUID());
        }
    }

    public static Vec3 getEffectivePlayerVelocity(Player player) {
        Vec3 dm = player.getDeltaMovement();
        if (player.level().isClientSide) {
            return dm;
        }
        PlayerFallState state = SERVER_FALL_STATES.get(player.getUUID());
        if (state == null) {
            return dm;
        }
        Vec3 tracked = state.lastVelocity;
        double vy = Math.min(dm.y, tracked.y);
        if (state.recentDropDecayTicks > 0 && state.recentMinDy < vy) {
            vy = state.recentMinDy;
        }
        double vx = Math.abs(tracked.x) > Math.abs(dm.x) ? tracked.x : dm.x;
        double vz = Math.abs(tracked.z) > Math.abs(dm.z) ? tracked.z : dm.z;
        return new Vec3(vx, vy, vz);
    }

    // IaF 2.1.13's IafCompat.dragon(TamableAnimal).iaf$isChained() is inverted (returns getChainedTo().isEmpty()).
    public static boolean isDragonActuallyChained(TamableAnimal dragon) {
        if (dragon == null) {
            return false;
        }
        return IafCompat.isChainedInEntityData(dragon);
    }

    public static boolean isPlayerInRealFreeFall(Player player) {
        if (player == null || !player.isAlive() || player.isSpectator() || player.isPassenger()) {
            return false;
        }
        if (player.onGround() || player.isInWater() || player.isInLava()
                || player.isFallFlying() || player.getAbilities().flying) {
            return false;
        }
        if (DragonPlatform.findSupportingDragon(player) != null) {
            return false;
        }

        float effectiveFallDist = player.fallDistance;
        double recentMinDy = 0.0D;
        if (!player.level().isClientSide) {
            PlayerFallState state = SERVER_FALL_STATES.get(player.getUUID());
            if (state != null) {
                effectiveFallDist = Math.max(effectiveFallDist, state.trackedFallDrop);
                if (state.recentDropDecayTicks > 0) {
                    recentMinDy = state.recentMinDy;
                }
            }
        }

        if (effectiveFallDist < MIN_FREEFALL_DISTANCE) {
            return false;
        }

        Vec3 vel = getEffectivePlayerVelocity(player);
        return vel.y < MIN_FREEFALL_VEL_Y || recentMinDy < MIN_FREEFALL_VEL_Y;
    }

    public static boolean hasClearSpaceBelowPlayer(Level level, Player player, int minBlocks) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        double px = player.getX();
        double pz = player.getZ();
        int startY = Mth.floor(player.getY() - 0.1D);

        double[] offsets = { 0.0D, -0.28D, 0.28D };
        for (int dy = 0; dy < minBlocks; dy++) {
            int y = startY - dy;
            for (double ox : offsets) {
                for (double oz : offsets) {
                    pos.set(Mth.floor(px + ox), y, Mth.floor(pz + oz));
                    if (isHardSolidObstruction(level, pos)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    public static RescueAirspaceResult checkPlayerRescueAirspace(Level level, Player player) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int cx = Mth.floor(player.getX());
        int cy = Mth.floor(player.getY());
        int cz = Mth.floor(player.getZ());

        int blockedOverheadColumns = 0;
        boolean centerColumnBlocked = false;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean colBlocked = false;
                for (int dy = 2; dy <= 10; dy++) {
                    pos.set(cx + dx, cy + dy, cz + dz);
                    if (isHardSolidObstruction(level, pos)) {
                        colBlocked = true;
                        break;
                    }
                }
                if (colBlocked) {
                    blockedOverheadColumns++;
                    if (dx == 0 && dz == 0) {
                        centerColumnBlocked = true;
                    }
                }
            }
        }
        if ((centerColumnBlocked && blockedOverheadColumns >= 6) || blockedOverheadColumns >= 8) {
            return RescueAirspaceResult.SOLID_CEILING;
        }

        int[][] dirs = { {1, 0}, {-1, 0}, {0, 1}, {0, -1} };
        int walledSides = 0;
        for (int[] d : dirs) {
            int solidRowsOnSide = 0;
            for (int dy = -2; dy <= 3; dy++) {
                boolean rowBlocked = false;
                for (int dist = 1; dist <= 2; dist++) {
                    pos.set(cx + d[0] * dist, cy + dy, cz + d[1] * dist);
                    if (isHardSolidObstruction(level, pos)) {
                        rowBlocked = true;
                        break;
                    }
                }
                if (rowBlocked) {
                    solidRowsOnSide++;
                }
            }
            if (solidRowsOnSide >= 3) {
                walledSides++;
            }
        }
        if (walledSides >= 3) {
            return RescueAirspaceResult.ENCLOSED_WALLS;
        }

        return RescueAirspaceResult.CLEAR;
    }

    public static boolean hasOpenDiveSpaceAroundDragon(Level level, TamableAnimal dragon) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int cx = Mth.floor(dragon.getX());
        int cy = Mth.floor(dragon.getY());
        int cz = Mth.floor(dragon.getZ());
        int bodyClearStartY = Math.max(2, Mth.ceil(dragon.getBbHeight() * 0.85F));

        int blockedOverheadColumns = 0;
        boolean centerBlocked = false;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean colBlocked = false;
                for (int dy = bodyClearStartY; dy <= bodyClearStartY + 8; dy++) {
                    pos.set(cx + dx, cy + dy, cz + dz);
                    if (isHardSolidObstruction(level, pos)) {
                        colBlocked = true;
                        break;
                    }
                }
                if (colBlocked) {
                    blockedOverheadColumns++;
                    if (dx == 0 && dz == 0) {
                        centerBlocked = true;
                    }
                }
            }
        }

        if (centerBlocked && blockedOverheadColumns >= 7) {
            return false;
        }

        if (blockedOverheadColumns >= 5) {
            int[][] dirs = { {1, 0}, {-1, 0}, {0, 1}, {0, -1} };
            int walledSides = 0;
            for (int[] d : dirs) {
                int solidCount = 0;
                for (int dy = 1; dy <= bodyClearStartY + 3; dy++) {
                    for (int dist = 2; dist <= 4; dist++) {
                        pos.set(cx + d[0] * dist, cy + dy, cz + d[1] * dist);
                        if (isHardSolidObstruction(level, pos)) {
                            solidCount++;
                            break;
                        }
                    }
                }
                if (solidCount >= 3) {
                    walledSides++;
                }
            }
            if (walledSides >= 3) {
                return false;
            }
        }

        return true;
    }

    public static double findSolidGroundYBelow(Level level, double x, double startY, double z, int maxScan) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        int sy = Mth.floor(startY);
        for (int dy = 0; dy <= maxScan; dy++) {
            pos.set(bx, sy - dy, bz);
            if (isHardSolidObstruction(level, pos)) {
                return pos.getY() + 1.0D;
            }
        }
        return Double.NaN;
    }

    public static double distancePointToSegmentSqr(Vec3 point, Vec3 segStart, Vec3 segEnd) {
        Vec3 ab = segEnd.subtract(segStart);
        double lenSqr = ab.lengthSqr();
        if (lenSqr < 1.0E-8D) {
            return point.distanceToSqr(segEnd);
        }
        double t = Mth.clamp(point.subtract(segStart).dot(ab) / lenSqr, 0.0D, 1.0D);
        return point.distanceToSqr(segStart.add(ab.scale(t)));
    }

    public static float computeRescueSeatOffsetY(float seatProgress, float initialOffset) {
        float p = Mth.clamp(seatProgress, 0.0F, 1.0F);
        if (p >= 1.0F) {
            return 0.0F;
        }
        float u = Mth.clamp(p / 0.62F, 0.0F, 1.0F);
        float descent = initialOffset * (1.0F - u * u * (3.0F - 2.0F * u));

        float dip = 0.0F;
        if (p > 0.50F) {
            float v = Mth.clamp((p - 0.50F) / 0.50F, 0.0F, 1.0F);
            dip = -0.18F * Mth.sin(v * Mth.PI) * (1.0F - 0.30F * v);
        }
        return descent + dip;
    }

    public static float computeRescueCatchDip(float seatProgress) {
        float p = Mth.clamp(seatProgress, 0.0F, 1.0F);
        if (p <= 0.35F || p >= 1.0F) {
            return 0.0F;
        }
        float v = Mth.clamp((p - 0.35F) / 0.65F, 0.0F, 1.0F);
        return Mth.sin(v * Mth.PI) * (1.0F - 0.25F * v);
    }

    private static boolean isHardSolidObstruction(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty()) {
            return false;
        }
        if (state.is(BlockTags.LEAVES)
                || state.is(BlockTags.FLOWERS)
                || state.is(BlockTags.SAPLINGS)
                || state.is(BlockTags.CROPS)
                || state.is(BlockTags.CLIMBABLE)
                || state.is(BlockTags.CAVE_VINES)
                || state.is(BlockTags.REPLACEABLE)
                || state.canBeReplaced()) {
            return false;
        }
        if (state.getBlock() instanceof SnowLayerBlock && state.getValue(SnowLayerBlock.LAYERS) <= 4) {
            return false;
        }
        return state.blocksMotion() && !state.getCollisionShape(level, pos).isEmpty();
    }
}
