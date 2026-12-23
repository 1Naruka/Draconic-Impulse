package com.draconicimpulse.compat.iaf.legacy;

import com.draconicimpulse.compat.iaf.DragonKind;
import com.draconicimpulse.compat.iaf.IafAdapter;
import com.draconicimpulse.compat.iaf.IafCompat;

import com.github.alexthe666.iceandfire.IceAndFire;
import com.github.alexthe666.iceandfire.api.FoodUtils;
import com.github.alexthe666.iceandfire.block.IDragonProof;
import com.github.alexthe666.iceandfire.config.BiomeConfig;
import com.github.alexthe666.iceandfire.entity.EntityDragonBase;
import com.github.alexthe666.iceandfire.entity.EntityDragonFireCharge;
import com.github.alexthe666.iceandfire.entity.EntityDragonIceCharge;
import com.github.alexthe666.iceandfire.entity.EntityDragonLightningCharge;
import com.github.alexthe666.iceandfire.entity.EntityDreadQueen;
import com.github.alexthe666.iceandfire.entity.EntityMutlipartPart;
import com.github.alexthe666.iceandfire.entity.EntityPixie;
import com.github.alexthe666.iceandfire.entity.EntitySiren;
import com.github.alexthe666.iceandfire.entity.IafDragonDestructionManager;
import com.github.alexthe666.iceandfire.entity.IafEntityRegistry;
import com.github.alexthe666.iceandfire.entity.props.EntityData;
import com.github.alexthe666.iceandfire.entity.props.EntityDataProvider;
import com.github.alexthe666.iceandfire.entity.util.DragonUtils;
import com.github.alexthe666.iceandfire.message.MessageStartRidingMob;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import javax.annotation.Nullable;

public final class LegacyIafAdapter implements IafAdapter {
    @Override
    public List<TamableAnimal> getDragons(Level level, AABB box, Predicate<TamableAnimal> filter) {
        List<EntityDragonBase> raw = level.getEntitiesOfClass(EntityDragonBase.class, box, filter::test);
        return new ArrayList<>(raw);
    }

    @Override
    public boolean isMultipart(Entity entity) {
        return entity instanceof EntityMutlipartPart;
    }

    @Override
    @Nullable
    public Entity getMultipartParent(Entity entity) {
        return entity instanceof EntityMutlipartPart part ? part.getParent() : null;
    }

    @Override
    @Nullable
    public UUID getMultipartParentId(Entity entity) {
        return entity instanceof EntityMutlipartPart part ? part.getParentId() : null;
    }

    @Override
    public boolean isChainedInEntityData(LivingEntity entity) {
        AtomicBoolean chained = new AtomicBoolean(false);
        EntityDataProvider.getCapability(entity).ifPresent(data -> {
            if (data != null && data.chainData != null) {
                chained.set(!data.chainData.getChainedTo().isEmpty());
            }
        });
        return chained.get();
    }

    @Override
    public int getFoodPoints(ItemStack stack, boolean meatOnly, boolean piscivore) {
        return FoodUtils.getFoodPoints(stack, meatOnly, piscivore);
    }

    @Override
    public void broadcastStartRiding(Entity mount, boolean ride, boolean baby) {
        IceAndFire.sendMSGToAll(new MessageStartRidingMob(mount.getId(), ride, baby));
    }

    @Override
    public boolean isWearingEarplugs(LivingEntity entity) {
        return EntitySiren.isWearingEarplugs(entity);
    }

    @Override
    @Nullable
    public LivingEntity getActiveCharmingSiren(Player player) {
        EntityData data = EntityDataProvider.getCapability(player).orElse(null);
        if (data == null || data.sirenData == null || !data.sirenData.isCharmed) {
            return null;
        }
        EntitySiren siren = data.sirenData.charmedBy;
        if (siren == null || !siren.isAlive() || siren.isRemoved() || !siren.isActuallySinging()) {
            return null;
        }
        return siren;
    }

    @Override
    public boolean isDreadQueen(Entity entity) {
        return entity instanceof EntityDreadQueen;
    }

    @Override
    public boolean isDragonCharge(Entity entity) {
        return entity instanceof EntityDragonFireCharge
                || entity instanceof EntityDragonIceCharge
                || entity instanceof EntityDragonLightningCharge;
    }

    @Override
    public float[] getPixieColorRgb(int colorIndex) {
        int idx = Mth.clamp(colorIndex, 0, EntityPixie.PARTICLE_RGB.length - 1);
        return EntityPixie.PARTICLE_RGB[idx];
    }

    @Override
    @Nullable
    public DragonKind resolveDragonKindForBiome(Holder<Biome> biome, RandomSource random) {
        DragonKind[] matches = new DragonKind[3];
        int count = 0;
        if (BiomeConfig.test(BiomeConfig.fireDragonBiomes, biome)) {
            matches[count++] = DragonKind.FIRE;
        }
        if (BiomeConfig.test(BiomeConfig.iceDragonBiomes, biome)) {
            matches[count++] = DragonKind.ICE;
        }
        if (BiomeConfig.test(BiomeConfig.lightningDragonBiomes, biome)) {
            matches[count++] = DragonKind.LIGHTNING;
        }
        return count == 0 ? null : matches[random.nextInt(count)];
    }

    @Override
    @Nullable
    public TamableAnimal createWildSkyDragon(
            ServerLevel level,
            DragonKind kind,
            int stage,
            double x,
            double y,
            double z,
            RandomSource random
    ) {
        EntityType<? extends EntityDragonBase> type = switch (kind) {
            case ICE -> IafEntityRegistry.ICE_DRAGON.get();
            case LIGHTNING -> IafEntityRegistry.LIGHTNING_DRAGON.get();
            case FIRE -> IafEntityRegistry.FIRE_DRAGON.get();
        };
        EntityDragonBase dragon = type.create(level);
        if (dragon == null) {
            return null;
        }
        int age = IafCompat.rollAgeForStage(stage, random);
        dragon.setGender(random.nextBoolean());
        dragon.growDragon(age);
        dragon.setAgingDisabled(true);
        dragon.setHealth(dragon.getMaxHealth());
        dragon.setVariant(random.nextInt(4));
        dragon.setHunger(50);
        dragon.setInSittingPose(false);
        dragon.setOrderedToSit(false);
        dragon.setFlying(true);
        dragon.setHovering(false);
        dragon.flyProgress = 20.0F;
        dragon.usingGroundAttack = false;
        dragon.moveTo(x, y, z, random.nextFloat() * 360.0F, 0.0F);
        return dragon;
    }

    @Override
    public boolean canDragonGrief(TamableAnimal dragon) {
        return dragon instanceof EntityDragonBase base
                && base.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                && DragonUtils.canGrief(base);
    }

    @Override
    public boolean canDragonAffectBlock(TamableAnimal dragon, BlockPos pos, BlockState state) {
        if (state.hasBlockEntity() || state.getBlock() instanceof IDragonProof) {
            return false;
        }
        if (state.getDestroySpeed(dragon.level(), pos) < 0.0F) {
            return false;
        }
        return DragonUtils.canDragonBreak(state, dragon);
    }

    @Override
    @Nullable
    public BlockState transformBreathBlock(DragonKind kind, BlockState in) {
        return switch (kind) {
            case FIRE -> IafDragonDestructionManager.transformBlockFire(in);
            case ICE -> IafDragonDestructionManager.transformBlockIce(in);
            case LIGHTNING -> IafDragonDestructionManager.transformBlockLightning(in);
        };
    }

    @Override
    public double getDragonCameraBaseDistance(boolean frontView, float scale) {
        int view = IceAndFire.PROXY.getDragon3rdPersonView();
        return switch (view) {
            case 0 -> frontView ? 4.2D + scale * 1.85D : 3.4D + scale * 0.92D;
            case 1 -> frontView ? 5.0D + scale * 2.15D : 4.2D + scale * 1.18D;
            case 3 -> frontView ? 6.8D + scale * 2.95D : 5.8D + scale * 1.90D;
            default -> frontView ? 5.8D + scale * 2.50D : 4.8D + scale * 1.48D;
        };
    }
}
