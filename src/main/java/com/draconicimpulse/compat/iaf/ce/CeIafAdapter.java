package com.draconicimpulse.compat.iaf.ce;

import com.draconicimpulse.compat.iaf.DragonKind;
import com.draconicimpulse.compat.iaf.IafAdapter;
import com.draconicimpulse.compat.iaf.IafCompat;

import com.iafenvoy.iceandfire.StaticVariables;
import com.iafenvoy.iceandfire.api.IafEvents;
import com.iafenvoy.iceandfire.data.DragonColor;
import com.iafenvoy.iceandfire.data.component.IafEntityData;
import com.iafenvoy.iceandfire.entity.EntityDragonBase;
import com.iafenvoy.iceandfire.entity.EntityDragonFireCharge;
import com.iafenvoy.iceandfire.entity.EntityDragonIceCharge;
import com.iafenvoy.iceandfire.entity.EntityDragonLightningCharge;
import com.iafenvoy.iceandfire.entity.EntityDreadQueen;
import com.iafenvoy.iceandfire.entity.EntityMultipartPart;
import com.iafenvoy.iceandfire.entity.EntityPixie;
import com.iafenvoy.iceandfire.entity.EntitySiren;
import com.iafenvoy.iceandfire.entity.util.dragon.DragonUtils;
import com.iafenvoy.iceandfire.entity.util.dragon.IafDragonDestructionManager;
import com.iafenvoy.iceandfire.item.block.util.IDragonProof;
import com.iafenvoy.iceandfire.registry.IafEntities;
import com.iafenvoy.iceandfire.registry.tag.IafBiomeTags;
import com.iafenvoy.uranus.network.PacketBufferUtils;
import com.iafenvoy.uranus.object.item.FoodUtils;
import dev.architectury.networking.NetworkManager;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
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
import java.util.function.Predicate;
import javax.annotation.Nullable;

public final class CeIafAdapter implements IafAdapter {
    // Fallback tag keys for IaF:CE versions that split roost biome tags from structure_gen/{fire,ice,lightning}.
    private static final TagKey<Biome> CE_FIRE_ROOST_TAG =
            TagKey.create(Registries.BIOME, new ResourceLocation("iceandfire", "structure_gen/fire_roost"));
    private static final TagKey<Biome> CE_ICE_ROOST_TAG =
            TagKey.create(Registries.BIOME, new ResourceLocation("iceandfire", "structure_gen/ice_roost"));
    private static final TagKey<Biome> CE_LIGHTNING_ROOST_TAG =
            TagKey.create(Registries.BIOME, new ResourceLocation("iceandfire", "structure_gen/lightning_roost"));

    @Override
    public List<TamableAnimal> getDragons(Level level, AABB box, Predicate<TamableAnimal> filter) {
        List<EntityDragonBase> raw = level.getEntitiesOfClass(EntityDragonBase.class, box, filter::test);
        return new ArrayList<>(raw);
    }

    @Override
    public boolean isMultipart(Entity entity) {
        return entity instanceof EntityMultipartPart;
    }

    @Override
    @Nullable
    public Entity getMultipartParent(Entity entity) {
        return entity instanceof EntityMultipartPart part ? part.getParent() : null;
    }

    @Override
    @Nullable
    public UUID getMultipartParentId(Entity entity) {
        return entity instanceof EntityMultipartPart part ? part.getParentId() : null;
    }

    @Override
    public boolean isChainedInEntityData(LivingEntity entity) {
        IafEntityData data = IafEntityData.get(entity);
        return data != null && data.chainData != null && !data.chainData.getChainedTo().isEmpty();
    }

    @Override
    public int getFoodPoints(ItemStack stack, boolean meatOnly, boolean piscivore) {
        return FoodUtils.getFoodPoints(stack, meatOnly, piscivore);
    }

    @Override
    public void broadcastStartRiding(Entity mount, boolean ride, boolean baby) {
        if (!(mount.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        // Works on both IaF:CE 1.2.x and 1.3.x without depending on 1.3-only EntityNetwork
        FriendlyByteBuf buf = PacketBufferUtils.create();
        buf.writeInt(mount.getId()).writeBoolean(ride).writeBoolean(baby);
        NetworkManager.sendToPlayers(serverLevel.players(), StaticVariables.START_RIDING_MOB_S2C, buf);
    }

    @Override
    public boolean isWearingEarplugs(LivingEntity entity) {
        return EntitySiren.isWearingEarplugs(entity);
    }

    @Override
    @Nullable
    public LivingEntity getActiveCharmingSiren(Player player) {
        IafEntityData data = IafEntityData.get(player);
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
        if (biome.is(IafBiomeTags.FIRE) || biome.is(CE_FIRE_ROOST_TAG)) {
            matches[count++] = DragonKind.FIRE;
        }
        if (biome.is(IafBiomeTags.ICE) || biome.is(CE_ICE_ROOST_TAG)) {
            matches[count++] = DragonKind.ICE;
        }
        if (biome.is(IafBiomeTags.LIGHTNING) || biome.is(CE_LIGHTNING_ROOST_TAG)) {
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
            case ICE -> IafEntities.ICE_DRAGON.get();
            case LIGHTNING -> IafEntities.LIGHTNING_DRAGON.get();
            case FIRE -> IafEntities.FIRE_DRAGON.get();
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
        List<DragonColor> colors = DragonColor.getColorsByType(dragon.dragonType);
        if (!colors.isEmpty()) {
            dragon.setVariant(colors.get(random.nextInt(colors.size())).name());
        }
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
                && dragon.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                && DragonUtils.canGrief(base);
    }

    @Override
    public boolean canDragonAffectBlock(TamableAnimal dragon, BlockPos pos, BlockState state) {
        if (!(dragon instanceof EntityDragonBase base)) {
            return false;
        }
        if (state.hasBlockEntity() || state.getBlock() instanceof IDragonProof) {
            return false;
        }
        if (state.getDestroySpeed(dragon.level(), pos) < 0.0F) {
            return false;
        }
        if (IafEvents.ON_DRAGON_DAMAGE_BLOCK.invoker().onDamageBlock(base, pos.getX(), pos.getY(), pos.getZ())) {
            return false;
        }
        return DragonUtils.canDragonBreak(state, base);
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
        return CeDragonCamera.baseDistance(frontView, scale);
    }
}
