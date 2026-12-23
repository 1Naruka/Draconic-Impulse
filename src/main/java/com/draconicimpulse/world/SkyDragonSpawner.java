package com.draconicimpulse.world;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.DragonKind;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafDragon;
import com.draconicimpulse.entity.WildAirspaceGuard;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;

public final class SkyDragonSpawner {
    private static final double MIN_SPAWN_CLEARANCE_SQR = 56.0D * 56.0D;
    private static final double MIN_REGION_COUNT_RADIUS = 256.0D;

    private static long nextCheckTick = Long.MIN_VALUE;

    private SkyDragonSpawner() {
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
        if (level.dimension() != Level.OVERWORLD
                || level.getDifficulty() == Difficulty.PEACEFUL
                || !DraconicImpulseConfig.isSkyRoamingDragonsEnabled()) {
            return;
        }

        long gameTime = level.getGameTime();
        long intervalTicks = Math.max(10, DraconicImpulseConfig.getSkyDragonSpawnCheckSeconds()) * 20L;
        if (nextCheckTick == Long.MIN_VALUE || gameTime + intervalTicks < nextCheckTick) {
            nextCheckTick = gameTime + intervalTicks;
            return;
        }
        if (gameTime < nextCheckTick) {
            return;
        }
        nextCheckTick = gameTime + intervalTicks;

        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) {
            return;
        }

        int maxNearby = DraconicImpulseConfig.getSkyDragonMaxNearby();
        if (maxNearby <= 0) {
            return;
        }

        RandomSource random = level.getRandom();
        double spawnChance = DraconicImpulseConfig.getSkyDragonSpawnChance();
        int minY = DraconicImpulseConfig.getSkyDragonMinY();
        int maxY = DraconicImpulseConfig.getSkyDragonMaxY();
        int simDist = level.getServer().getPlayerList().getSimulationDistance();
        double countRadius = Math.max(MIN_REGION_COUNT_RADIUS, simDist * 16.0D + 64.0D);
        double groupDistSqr = countRadius * countRadius;

        List<ServerPlayer> checkedRegions = new ArrayList<>();
        for (ServerPlayer player : players) {
            if (!player.isAlive() || player.isSpectator()) {
                continue;
            }
            if (isNearCheckedPlayer(player, checkedRegions, groupDistSqr)) {
                continue;
            }
            checkedRegions.add(player);

            if (random.nextDouble() >= spawnChance) {
                continue;
            }

            if (countWildAirborneDragons(level, player.getX(), player.getZ(), countRadius, maxY) >= maxNearby) {
                continue;
            }

            trySpawnNear(level, player, players, simDist, countRadius, maxNearby, minY, maxY, random);
        }
    }

    private static boolean isNearCheckedPlayer(ServerPlayer candidate, List<ServerPlayer> checked, double groupDistSqr) {
        for (ServerPlayer other : checked) {
            double dx = candidate.getX() - other.getX();
            double dz = candidate.getZ() - other.getZ();
            if (dx * dx + dz * dz < groupDistSqr) {
                return true;
            }
        }
        return false;
    }

    private static void trySpawnNear(
            ServerLevel level,
            ServerPlayer anchor,
            List<ServerPlayer> allPlayers,
            int simDist,
            double countRadius,
            int maxNearby,
            int minY,
            int maxY,
            RandomSource random
    ) {
        double maxDist = Mth.clamp((simDist - 2) * 16.0D, 56.0D, 112.0D);
        double minDist = Math.min(56.0D, Math.max(48.0D, maxDist - 16.0D));
        int probeY = Math.min(128, level.getMaxBuildHeight() - 1);
        for (int attempt = 0; attempt < 4; attempt++) {
            double angle = random.nextDouble() * (Math.PI * 2.0D);
            double dist = minDist + random.nextDouble() * Math.max(4.0D, maxDist - minDist);
            double x = anchor.getX() + Math.cos(angle) * dist;
            double z = anchor.getZ() + Math.sin(angle) * dist;
            double y = minY + random.nextDouble() * Math.max(1, maxY - minY);

            BlockPos probePos = BlockPos.containing(x, probeY, z);
            if (!WildAirspaceGuard.hasSafeMargin(level, x, z)) {
                continue;
            }
            if (isTooCloseToAnyPlayer(x, z, allPlayers)) {
                continue;
            }
            if (wouldExceedCapForAnyPlayer(level, x, z, allPlayers, countRadius, maxNearby, maxY)) {
                continue;
            }

            Holder<Biome> biome = level.getBiome(probePos);
            DragonKind kind = IafCompat.resolveDragonKindForBiome(biome, random);
            if (kind == null) {
                kind = fallbackKindByClimate(biome.value(), random);
            }

            int stage = pickSpawnStage(random);
            TamableAnimal dragon = IafCompat.createWildSkyDragon(level, kind, stage, x, y, z, random);
            if (dragon != null) {
                IafCompat.dragon(dragon).iaf$setSkyRoamer(true, false);
                level.addFreshEntity(dragon);
            }
            return;
        }
    }

    private static int countWildAirborneDragons(
            ServerLevel level,
            double centerX,
            double centerZ,
            double radius,
            int maxY
    ) {
        double radiusSqr = radius * radius;
        double minColumnY = level.getMinBuildHeight();
        double maxColumnY = Math.max(level.getMaxBuildHeight(), maxY + 128);
        AABB column = new AABB(
                centerX - radius,
                minColumnY,
                centerZ - radius,
                centerX + radius,
                maxColumnY,
                centerZ + radius
        );
        return IafCompat.getDragons(level, column, dragon -> {
            double dx = dragon.getX() - centerX;
            double dz = dragon.getZ() - centerZ;
            return dx * dx + dz * dz <= radiusSqr && isWildAirborneDragon(dragon);
        }).size();
    }

    private static boolean wouldExceedCapForAnyPlayer(
            ServerLevel level,
            double spawnX,
            double spawnZ,
            List<ServerPlayer> players,
            double radius,
            int maxNearby,
            int maxY
    ) {
        if (countWildAirborneDragons(level, spawnX, spawnZ, radius, maxY) >= maxNearby) {
            return true;
        }
        double radiusSqr = radius * radius;
        for (ServerPlayer player : players) {
            if (!player.isAlive() || player.isSpectator()) {
                continue;
            }
            double dx = player.getX() - spawnX;
            double dz = player.getZ() - spawnZ;
            if (dx * dx + dz * dz <= radiusSqr
                    && countWildAirborneDragons(level, player.getX(), player.getZ(), radius, maxY) >= maxNearby) {
                return true;
            }
        }
        return false;
    }

    private static boolean isWildAirborneDragon(TamableAnimal dragon) {
        if (!dragon.isAlive() || dragon.isRemoved() || dragon.isTame()) {
            return false;
        }
        IafDragon iaf = IafCompat.dragon(dragon);
        if (iaf.iaf$isModelDead()) {
            return false;
        }
        if (iaf.iaf$isSkyRoamer()) {
            return true;
        }
        if (iaf.iaf$isSleeping() || dragon.isOrderedToSit() || iaf.iaf$isChained()
                || dragon.isInWater() || dragon.isInLava()) {
            return false;
        }
        return iaf.iaf$isFlying()
                || iaf.iaf$isHovering()
                || (!dragon.onGround() && dragon.level().canSeeSky(dragon.blockPosition()));
    }

    private static boolean isTooCloseToAnyPlayer(double x, double z, List<ServerPlayer> players) {
        for (ServerPlayer p : players) {
            if (!p.isAlive() || p.isSpectator()) {
                continue;
            }
            double dx = p.getX() - x;
            double dz = p.getZ() - z;
            if (dx * dx + dz * dz < MIN_SPAWN_CLEARANCE_SQR) {
                return true;
            }
        }
        return false;
    }

    private static DragonKind fallbackKindByClimate(Biome biome, RandomSource random) {
        float temp = biome.getBaseTemperature();
        if (temp <= 0.15F) {
            return DragonKind.ICE;
        }
        float downfall = biome.getModifiedClimateSettings().downfall();
        if (temp >= 0.9F && downfall < 0.35F) {
            return random.nextFloat() < 0.65F ? DragonKind.LIGHTNING : DragonKind.FIRE;
        }
        if (temp >= 0.85F && downfall >= 0.7F) {
            return DragonKind.LIGHTNING;
        }
        return DragonKind.FIRE;
    }

    private static int pickSpawnStage(RandomSource random) {
        int w1 = Math.max(0, DraconicImpulseConfig.getSkySpawnStage1Weight());
        int w2 = Math.max(0, DraconicImpulseConfig.getSkySpawnStage2Weight());
        int w3 = Math.max(0, DraconicImpulseConfig.getSkySpawnStage3Weight());
        int w4 = Math.max(0, DraconicImpulseConfig.getSkySpawnStage4Weight());
        int w5 = Math.max(0, DraconicImpulseConfig.getSkySpawnStage5Weight());
        int total = w1 + w2 + w3 + w4 + w5;
        if (total <= 0) {
            return 3;
        }
        int roll = random.nextInt(total);
        if (roll < w1) return 1;
        roll -= w1;
        if (roll < w2) return 2;
        roll -= w2;
        if (roll < w3) return 3;
        roll -= w3;
        if (roll < w4) return 4;
        return 5;
    }
}
