package com.draconicimpulse.world;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.DragonKind;
import com.draconicimpulse.compat.iaf.IafCompat;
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
    private static final double MIN_PLAYER_GROUP_SQR = 160.0D * 160.0D;
    private static final double MIN_SPAWN_CLEARANCE_SQR = 56.0D * 56.0D;
    private static final double REGION_COUNT_RADIUS = 200.0D;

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

        RandomSource random = level.getRandom();
        double spawnChance = DraconicImpulseConfig.getSkyDragonSpawnChance();
        int maxNearby = DraconicImpulseConfig.getSkyDragonMaxNearby();
        int minY = DraconicImpulseConfig.getSkyDragonMinY();
        int maxY = DraconicImpulseConfig.getSkyDragonMaxY();

        List<ServerPlayer> checkedRegions = new ArrayList<>();
        for (ServerPlayer player : players) {
            if (!player.isAlive() || player.isSpectator()) {
                continue;
            }
            if (isNearCheckedPlayer(player, checkedRegions)) {
                continue;
            }
            checkedRegions.add(player);

            if (random.nextDouble() >= spawnChance) {
                continue;
            }

            AABB regionBox = new AABB(
                    player.getX() - REGION_COUNT_RADIUS,
                    level.getMinBuildHeight(),
                    player.getZ() - REGION_COUNT_RADIUS,
                    player.getX() + REGION_COUNT_RADIUS,
                    Math.max(maxY + 64, level.getMaxBuildHeight() + 64),
                    player.getZ() + REGION_COUNT_RADIUS
            );
            int nearbyRoamers = IafCompat.getDragons(
                    level,
                    regionBox,
                    d -> d.isAlive() && !d.isTame() && IafCompat.dragon(d).iaf$isSkyRoamer()
            ).size();
            if (nearbyRoamers >= maxNearby) {
                continue;
            }

            trySpawnNear(level, player, players, minY, maxY, random);
        }
    }

    private static boolean isNearCheckedPlayer(ServerPlayer candidate, List<ServerPlayer> checked) {
        for (ServerPlayer other : checked) {
            double dx = candidate.getX() - other.getX();
            double dz = candidate.getZ() - other.getZ();
            if (dx * dx + dz * dz < MIN_PLAYER_GROUP_SQR) {
                return true;
            }
        }
        return false;
    }

    private static void trySpawnNear(
            ServerLevel level,
            ServerPlayer anchor,
            List<ServerPlayer> allPlayers,
            int minY,
            int maxY,
            RandomSource random
    ) {
        int simDist = level.getServer().getPlayerList().getSimulationDistance();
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
            if (isTooCloseToAnyPlayer(x, y, z, allPlayers)) {
                continue;
            }

            Holder<Biome> biome = level.getBiome(probePos);
            DragonKind kind = IafCompat.resolveDragonKindForBiome(biome, random);
            if (kind == null) {
                kind = fallbackKindByClimate(biome.value(), random);
            }

            TamableAnimal dragon = IafCompat.createWildSkyDragon(level, kind, x, y, z, random);
            if (dragon != null) {
                IafCompat.dragon(dragon).iaf$setSkyRoamer(true, false);
                level.addFreshEntity(dragon);
            }
            return;
        }
    }

    private static boolean isTooCloseToAnyPlayer(double x, double y, double z, List<ServerPlayer> players) {
        for (ServerPlayer p : players) {
            if (!p.isAlive() || p.isSpectator()) {
                continue;
            }
            double dx = p.getX() - x;
            double dy = p.getY() - y;
            double dz = p.getZ() - z;
            if (dx * dx + dy * dy + dz * dz < MIN_SPAWN_CLEARANCE_SQR) {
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
}
