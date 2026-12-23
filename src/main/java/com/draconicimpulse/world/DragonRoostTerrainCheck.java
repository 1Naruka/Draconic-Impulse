package com.draconicimpulse.world;

import com.draconicimpulse.DraconicImpulseConfig;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;

public final class DragonRoostTerrainCheck {
    private static final int MAX_HEIGHT_MARGIN = 16;

    private static final int[][] SEARCH_OFFSETS = {
            {0, 0},
            {8, 0}, {-8, 0}, {0, 8}, {0, -8},
            {6, 6}, {6, -6}, {-6, 6}, {-6, -6}
    };

    private static final int[][] RING_OFFSETS = {
            {28, 0}, {-28, 0}, {0, 28}, {0, -28},
            {20, 20}, {20, -20}, {-20, 20}, {-20, -20}
    };

    private DragonRoostTerrainCheck() {
    }

    public static BlockPos findValidRealPeakInChunk(
            WorldGenLevel level,
            ChunkGenerator generator,
            RandomState randomState,
            BlockPos origin
    ) {
        if (!DraconicImpulseConfig.isMountainPeakRoostsEnabled()) {
            return origin;
        }
        int minY = DraconicImpulseConfig.getRoostMinY();
        int maxY = level.getMaxBuildHeight() - MAX_HEIGHT_MARGIN;
        if (minY > maxY) {
            return null;
        }

        int chunkMinX = origin.getX() & ~15;
        int chunkMaxX = chunkMinX + 15;
        int chunkMinZ = origin.getZ() & ~15;
        int chunkMaxZ = chunkMinZ + 15;

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int bestX = origin.getX();
        int bestZ = origin.getZ();
        int bestSolidY = Integer.MIN_VALUE;

        for (int[] off : SEARCH_OFFSETS) {
            int cx = Mth.clamp(origin.getX() + off[0], chunkMinX, chunkMaxX);
            int cz = Mth.clamp(origin.getZ() + off[1], chunkMinZ, chunkMaxZ);
            int solidY = getRealSolidSurfaceY(level, cx, cz, cursor);
            if (solidY >= minY && solidY <= maxY && solidY > bestSolidY) {
                bestSolidY = solidY;
                bestX = cx;
                bestZ = cz;
            }
        }

        if (bestSolidY == Integer.MIN_VALUE) {
            return null;
        }
        if (!meetsProminence(generator, level, randomState, bestX, bestZ, bestSolidY)) {
            return null;
        }
        return new BlockPos(bestX, bestSolidY + 1, bestZ);
    }

    public static BlockPos findHighestNoisePeakInChunk(
            ChunkGenerator generator,
            LevelHeightAccessor heightAccessor,
            RandomState randomState,
            ChunkPos chunkPos,
            BlockPos initialPos
    ) {
        if (!DraconicImpulseConfig.isMountainPeakRoostsEnabled()) {
            return initialPos;
        }
        int maxY = heightAccessor.getMaxBuildHeight() - MAX_HEIGHT_MARGIN;
        int chunkMinX = chunkPos.getMinBlockX();
        int chunkMaxX = chunkPos.getMaxBlockX();
        int chunkMinZ = chunkPos.getMinBlockZ();
        int chunkMaxZ = chunkPos.getMaxBlockZ();

        int bestX = initialPos.getX();
        int bestZ = initialPos.getZ();
        int bestSolidY = Integer.MIN_VALUE;

        for (int[] off : SEARCH_OFFSETS) {
            int cx = Mth.clamp(initialPos.getX() + off[0], chunkMinX, chunkMaxX);
            int cz = Mth.clamp(initialPos.getZ() + off[1], chunkMinZ, chunkMaxZ);
            int solidY = generator.getFirstOccupiedHeight(
                    cx,
                    cz,
                    Heightmap.Types.OCEAN_FLOOR_WG,
                    heightAccessor,
                    randomState
            );
            if (solidY <= maxY && solidY > bestSolidY) {
                bestSolidY = solidY;
                bestX = cx;
                bestZ = cz;
            }
        }

        if (bestSolidY == Integer.MIN_VALUE) {
            return initialPos;
        }
        return new BlockPos(bestX, bestSolidY, bestZ);
    }

    public static boolean isAllowedStructurePeak(
            ChunkGenerator generator,
            LevelHeightAccessor heightAccessor,
            RandomState randomState,
            BlockPos pos
    ) {
        if (!DraconicImpulseConfig.isMountainPeakRoostsEnabled()) {
            return true;
        }
        int minY = DraconicImpulseConfig.getRoostMinY();
        int maxY = heightAccessor.getMaxBuildHeight() - MAX_HEIGHT_MARGIN;
        if (pos.getY() < minY || pos.getY() > maxY) {
            return false;
        }
        int solidY = generator.getFirstOccupiedHeight(
                pos.getX(),
                pos.getZ(),
                Heightmap.Types.OCEAN_FLOOR_WG,
                heightAccessor,
                randomState
        );
        if (solidY < minY || solidY > maxY) {
            return false;
        }
        return meetsProminence(generator, heightAccessor, randomState, pos.getX(), pos.getZ(), solidY);
    }

    public static boolean isValidRealStructurePlacement(
            WorldGenLevel level,
            ChunkPos chunkPos,
            BlockPos pivot
    ) {
        if (!DraconicImpulseConfig.isMountainPeakRoostsEnabled()) {
            return true;
        }
        int minY = DraconicImpulseConfig.getRoostMinY();
        int maxY = level.getMaxBuildHeight() - MAX_HEIGHT_MARGIN;
        if (pivot.getY() < minY || pivot.getY() > maxY) {
            return false;
        }
        if ((pivot.getX() >> 4) == chunkPos.x && (pivot.getZ() >> 4) == chunkPos.z) {
            int solidY = getRealSolidSurfaceY(level, pivot.getX(), pivot.getZ(), new BlockPos.MutableBlockPos());
            return solidY >= minY && solidY <= maxY;
        }
        return true;
    }

    private static int getRealSolidSurfaceY(
            WorldGenLevel level,
            int x,
            int z,
            BlockPos.MutableBlockPos cursor
    ) {
        int solidY = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
        if (solidY < level.getMinBuildHeight()) {
            return Integer.MIN_VALUE;
        }
        cursor.set(x, solidY, z);
        BlockState ground = level.getBlockState(cursor);
        if (ground.isAir() || !ground.getFluidState().isEmpty()) {
            return Integer.MIN_VALUE;
        }
        cursor.set(x, solidY + 1, z);
        if (!level.getFluidState(cursor).isEmpty()) {
            return Integer.MIN_VALUE;
        }
        return solidY;
    }

    private static boolean meetsProminence(
            ChunkGenerator generator,
            LevelHeightAccessor heightAccessor,
            RandomState randomState,
            int x,
            int z,
            int peakY
    ) {
        int minProminence = DraconicImpulseConfig.getRoostMinProminence();
        if (minProminence <= 0) {
            return true;
        }
        int sum = 0;
        for (int[] off : RING_OFFSETS) {
            sum += generator.getFirstOccupiedHeight(
                    x + off[0],
                    z + off[1],
                    Heightmap.Types.OCEAN_FLOOR_WG,
                    heightAccessor,
                    randomState
            );
        }
        double ringAvg = sum / (double) RING_OFFSETS.length;
        return (peakY - ringAvg) >= minProminence;
    }
}
