package com.draconicimpulse.compat.iaf;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;

public interface IafAdapter {
    List<TamableAnimal> getDragons(Level level, AABB box, Predicate<TamableAnimal> filter);

    boolean isMultipart(Entity entity);

    @Nullable
    Entity getMultipartParent(Entity entity);

    @Nullable
    UUID getMultipartParentId(Entity entity);

    boolean isChainedInEntityData(LivingEntity entity);

    int getFoodPoints(ItemStack stack, boolean meatOnly, boolean piscivore);

    void broadcastStartRiding(Entity mount, boolean ride, boolean baby);

    boolean isWearingEarplugs(LivingEntity entity);

    @Nullable
    LivingEntity getActiveCharmingSiren(Player player);

    boolean isDreadQueen(Entity entity);

    boolean isDragonCharge(Entity entity);

    float[] getPixieColorRgb(int colorIndex);

    @Nullable
    DragonKind resolveDragonKindForBiome(Holder<Biome> biome, RandomSource random);

    @Nullable
    TamableAnimal createWildSkyDragon(
            ServerLevel level,
            DragonKind kind,
            int stage,
            double x,
            double y,
            double z,
            RandomSource random
    );

    boolean canDragonGrief(TamableAnimal dragon);

    boolean canDragonAffectBlock(TamableAnimal dragon, BlockPos pos, BlockState state);

    @Nullable
    BlockState transformBreathBlock(DragonKind kind, BlockState in);

    double getDragonCameraBaseDistance(boolean frontView, float scale);
}
