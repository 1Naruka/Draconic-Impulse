package com.draconicimpulse.entity;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafDragon;
import com.draconicimpulse.item.DragonWhistleItem;
import com.draconicimpulse.network.C2SRemountDragonPacket;
import com.draconicimpulse.network.ModNetworking;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.EggItem;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.EmptyMapItem;
import net.minecraft.world.item.EnderpearlItem;
import net.minecraft.world.item.ExperienceBottleItem;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.FireworkRocketItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.LeadItem;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.NameTagItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.SaddleItem;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SnowballItem;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.ThrowablePotionItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.WritableBookItem;
import net.minecraft.world.item.WrittenBookItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.CartographyTableBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EnchantmentTableBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.LoomBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.SmithingTableBlock;
import net.minecraft.world.level.block.StonecutterBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;

@Mod.EventBusSubscriber(modid = DraconicImpulse.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DragonRemount {
    public static final float CLIENT_LOOK_DOWN_MIN_PITCH = -15.0F;
    public static final float CLIENT_ITEM_LOOK_DOWN_MIN_PITCH = 5.0F;

    private DragonRemount() {
    }

    // Intercepts clicks on dragons and IaF multipart hitboxes before EntityInteract/interactAt drops or rejects reach.
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        handleEntityInteract(event, event.getTarget(), event.getHand());
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        handleEntityInteract(event, event.getTarget(), event.getHand());
    }

    private static void handleEntityInteract(PlayerInteractEvent event, Entity target, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return;
        }
        Player player = event.getEntity();
        if (player == null || player.isSpectator()) {
            return;
        }

        TamableAnimal dragon = resolveDragonFromTarget(target);
        if (dragon == null) {
            return;
        }
        if (DragonSacrificeAccess.isSacrificing(dragon)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.CONSUME);
            return;
        }
        if (player.isShiftKeyDown() || player.isPassenger() || !canPlayerRemountDragon(player, dragon)) {
            return;
        }

        ItemStack mainHand = player.getMainHandItem();
        if (hasPriorityRightClickAction(player, dragon, mainHand, false)) {
            return;
        }

        boolean isMultipart = IafCompat.isMultipart(target);
        boolean standingOnBack = isPlayerStandingOnDragonForRemount(player, dragon);
        if (!isMultipart && !standingOnBack && !isWithinDirectMountReach(player, dragon)) {
            return;
        }

        if (player.level().isClientSide) {
            ModNetworking.CHANNEL.sendToServer(new C2SRemountDragonPacket(dragon.getId(), false));
            player.swing(InteractionHand.MAIN_HAND);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        } else if (player instanceof ServerPlayer serverPlayer && performServerMount(serverPlayer, dragon)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    @Nullable
    public static InteractionResult tryMountOwnerOnMobInteract(
            TamableAnimal dragon,
            Player player,
            InteractionHand hand
    ) {
        if (hand != InteractionHand.MAIN_HAND || player == null || !dragon.isOwnedBy(player)) {
            return null;
        }
        if (!canPlayerRemountDragon(player, dragon)) {
            return null;
        }
        if (hasPriorityRightClickAction(player, dragon, player.getMainHandItem(), false)) {
            return null;
        }
        if (!dragon.level().isClientSide) {
            if (player instanceof ServerPlayer serverPlayer && performServerMount(serverPlayer, dragon)) {
                return InteractionResult.CONSUME;
            }
            return null;
        }
        player.swing(hand);
        return InteractionResult.SUCCESS;
    }

    @Nullable
    public static TamableAnimal resolveDragonFromTarget(@Nullable Entity target) {
        TamableAnimal direct = IafCompat.asDragon(target);
        if (direct != null) {
            return direct;
        }
        if (IafCompat.isMultipart(target)) {
            TamableAnimal parent = IafCompat.asDragon(IafCompat.getMultipartParent(target));
            if (parent != null) {
                return parent;
            }
            UUID parentId = IafCompat.getMultipartParentId(target);
            Level level = target.level();
            if (level != null && parentId != null) {
                if (level instanceof ServerLevel serverLevel) {
                    TamableAnimal byId = IafCompat.asDragon(serverLevel.getEntity(parentId));
                    if (byId != null) {
                        return byId;
                    }
                }
                TamableAnimal tracked = DragonPlatform.findTrackedDragonByUuid(level, parentId);
                if (tracked != null) {
                    return tracked;
                }
                List<TamableAnimal> nearby = IafCompat.getDragons(
                        level,
                        target.getBoundingBox().inflate(36.0D),
                        d -> parentId.equals(d.getUUID())
                );
                if (!nearby.isEmpty()) {
                    return nearby.get(0);
                }
            }
        }
        return null;
    }

    public static void nudgeMobAsideFromDragon(@Nullable TamableAnimal dragon, @Nullable Entity mob) {
        if (dragon == null
                || mob == null
                || mob == dragon
                || mob instanceof Player
                || IafCompat.isDragon(mob)
                || IafCompat.isMultipart(mob)
                || mob.isPassenger()
                || mob.noPhysics
                || dragon.hasPassenger(mob)
                || IafCompat.isDragon(mob.getRootVehicle())) {
            return;
        }

        Vec3 dragonVel = dragon.getDeltaMovement();
        double velHorizSq = dragonVel.x * dragonVel.x + dragonVel.z * dragonVel.z;
        double fwdX;
        double fwdZ;
        if (velHorizSq > 1.0E-4D) {
            double invLen = 1.0D / Math.sqrt(velHorizSq);
            fwdX = dragonVel.x * invLen;
            fwdZ = dragonVel.z * invLen;
        } else {
            float yawRad = dragon.yBodyRot * Mth.DEG_TO_RAD;
            fwdX = -Mth.sin(yawRad);
            fwdZ = Mth.cos(yawRad);
        }

        double rightX = -fwdZ;
        double rightZ = fwdX;

        double dx = mob.getX() - dragon.getX();
        double dz = mob.getZ() - dragon.getZ();
        double lateralDot = dx * rightX + dz * rightZ;
        double sideSign = Math.abs(lateralDot) > 0.05D
                ? (lateralDot >= 0.0D ? 1.0D : -1.0D)
                : ((mob.getId() & 1) == 0 ? 1.0D : -1.0D);

        double distSq = dx * dx + dz * dz;
        double outX = 0.0D;
        double outZ = 0.0D;
        if (distSq > 1.0E-4D) {
            double invDist = 1.0D / Math.sqrt(distSq);
            outX = dx * invDist;
            outZ = dz * invDist;
        }
        double pushX = rightX * sideSign * 0.85D + outX * 0.25D;
        double pushZ = rightZ * sideSign * 0.85D + outZ * 0.25D;
        double pushLen = Math.sqrt(pushX * pushX + pushZ * pushZ);
        if (pushLen > 1.0E-4D) {
            pushX /= pushLen;
            pushZ /= pushLen;
        }

        double strength = 0.22D;
        double liftY = mob.onGround() ? 0.03D : 0.0D;
        Vec3 curMobVel = mob.getDeltaMovement();
        double nextVx = Mth.clamp(curMobVel.x + pushX * strength, -0.55D, 0.55D);
        double nextVz = Mth.clamp(curMobVel.z + pushZ * strength, -0.55D, 0.55D);
        mob.setDeltaMovement(nextVx, Math.max(curMobVel.y, liftY), nextVz);
        if (!mob.level().isClientSide) {
            mob.hurtMarked = true;
        }
    }

    public static void nudgeOverlappingMobsForMountedDragon(TamableAnimal dragon) {
        if (dragon == null || dragon.level().isClientSide || !IafCompat.isDragon(dragon) || IafCompat.dragon(dragon).iaf$isModelDead()) {
            return;
        }
        AABB sweepBox = dragon.getBoundingBox().inflate(0.50D, 0.25D, 0.50D);
        List<LivingEntity> overlapping = dragon.level().getEntitiesOfClass(
                LivingEntity.class,
                sweepBox,
                e -> e != dragon
                        && e.isAlive()
                        && !e.isSpectator()
                        && !e.isPassenger()
                        && !e.noPhysics
                        && !(e instanceof Player)
                        && !IafCompat.isDragon(e)
                        && !dragon.hasPassenger(e)
                        && !IafCompat.isDragon(e.getRootVehicle())
        );
        for (LivingEntity mob : overlapping) {
            nudgeMobAsideFromDragon(dragon, mob);
        }
    }

    public static boolean canPlayerRemountDragon(@Nullable Player player, @Nullable TamableAnimal dragon) {
        if (player == null || dragon == null || !IafCompat.isDragon(dragon)) {
            return false;
        }
        if (!player.isAlive() || player.isSpectator() || player.isPassenger() || player.isShiftKeyDown()) {
            return false;
        }
        IafDragon data = IafCompat.dragon(dragon);
        if (!dragon.isAlive() || dragon.isRemoved() || data.iaf$isModelDead() || data.iaf$isSleeping()
                || DragonSacrificeAccess.isSacrificing(dragon)) {
            return false;
        }
        if (!dragon.isTame() || data.iaf$getDragonStage() < 3) {
            return false;
        }
        if (dragon.isOwnedBy(player)) {
            return dragon.getControllingPassenger() == null
                    && dragon.getPassengers().size() < DragonSeats.MAX_DRAGON_PASSENGERS;
        }
        return DragonSeats.canMountAsExtraPassenger(dragon, player);
    }

    public static boolean isPlayerStandingOnDragonForRemount(Player player, TamableAnimal dragon) {
        if (dragon == null || dragon.hasPassenger(player)) {
            return false;
        }
        double scale = Math.max(1.0D, IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0D);
        double maxDist = 12.0D + scale * 3.0D;
        if (dragon.distanceToSqr(player) > maxDist * maxDist) {
            return false;
        }
        if (DragonPlatform.hasWalkablePlatform(dragon)) {
            if (DragonPlatform.isEntitySupportedByDragon(player, dragon)) {
                return true;
            }
            AABB pbb = player.getBoundingBox();
            double feetY = pbb.minY;
            for (AABB box : DragonPlatform.buildPlatformBoxes(dragon)) {
                if (pbb.maxX > box.minX - 0.65D && pbb.minX < box.maxX + 0.65D
                        && pbb.maxZ > box.minZ - 0.65D && pbb.minZ < box.maxZ + 0.65D
                        && feetY >= box.maxY - 0.90D && feetY <= box.maxY + 1.35D) {
                    return true;
                }
            }
        }
        return isPlayerTouchingDragonOrMultipart(player, dragon, scale);
    }

    private static boolean isPlayerTouchingDragonOrMultipart(Player player, TamableAnimal dragon, double scale) {
        AABB pbb = player.getBoundingBox();
        AABB bodyZone = dragon.getBoundingBox().inflate(1.25D + scale * 0.35D, 1.50D, 1.25D + scale * 0.35D);
        if (pbb.minY >= dragon.getY() + 0.15D && pbb.intersects(bodyZone)) {
            return true;
        }
        List<Entity> nearbyParts = player.level().getEntities(
                player,
                pbb.inflate(1.35D, 1.65D, 1.35D),
                e -> IafCompat.isMultipart(e) && resolveDragonFromTarget(e) == dragon
        );
        return !nearbyParts.isEmpty();
    }

    @Nullable
    public static TamableAnimal findStandingRemountDragon(Player player) {
        if (player == null || player.isPassenger() || player.isSpectator()) {
            return null;
        }
        TamableAnimal supporting = DragonPlatform.findSupportingDragon(player);
        if (supporting != null && canPlayerRemountDragon(player, supporting)) {
            return supporting;
        }

        List<Entity> touchingParts = player.level().getEntities(
                player,
                player.getBoundingBox().inflate(1.35D, 1.65D, 1.35D),
                IafCompat::isMultipart
        );
        for (Entity part : touchingParts) {
            TamableAnimal parent = resolveDragonFromTarget(part);
            if (parent != null && canPlayerRemountDragon(player, parent)) {
                return parent;
            }
        }

        AABB search = player.getBoundingBox().inflate(18.0D, 12.0D, 18.0D);
        List<TamableAnimal> candidates = IafCompat.getDragons(
                player.level(),
                search,
                d -> canPlayerRemountDragon(player, d) && isPlayerStandingOnDragonForRemount(player, d)
        );
        return candidates.stream()
                .min(Comparator.comparingDouble(d -> d.distanceToSqr(player)))
                .orElse(null);
    }

    public static boolean isWithinDirectMountReach(Player player, TamableAnimal dragon) {
        if (isPlayerStandingOnDragonForRemount(player, dragon)) {
            return true;
        }
        double scale = Math.max(1.0D, IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0D);
        double maxDist = 8.5D + scale * 3.8D;
        return dragon.distanceToSqr(player) <= maxDist * maxDist;
    }

    public static boolean hasPriorityRightClickAction(
            Player player,
            TamableAnimal dragon,
            ItemStack stack,
            boolean clickingBlock
    ) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        if (item instanceof DragonWhistleItem) {
            return true;
        }
        if (stack.isEdible() || dragon.isFood(stack)) {
            return true;
        }
        if (IafCompat.getFoodPoints(stack, true, IafCompat.dragon(dragon).iaf$isPiscivore()) > 0) {
            return true;
        }
        if (stack.getUseAnimation() != UseAnim.NONE || stack.getUseDuration() > 0) {
            return true;
        }
        if (item instanceof ProjectileWeaponItem
                || item instanceof ThrowablePotionItem
                || item instanceof EnderpearlItem
                || item instanceof SnowballItem
                || item instanceof EggItem
                || item instanceof ExperienceBottleItem
                || item instanceof FireworkRocketItem
                || item instanceof FishingRodItem
                || item instanceof BucketItem
                || item instanceof BoatItem
                || item instanceof SpawnEggItem
                || item instanceof MapItem
                || item instanceof EmptyMapItem
                || item instanceof WritableBookItem
                || item instanceof WrittenBookItem
                || item instanceof ArmorItem
                || item instanceof BannerItem
                || item instanceof ElytraItem
                || item instanceof SaddleItem
                || item instanceof NameTagItem
                || item instanceof LeadItem
                || item instanceof ShearsItem) {
            return true;
        }

        ResourceLocation itemId = ForgeRegistries.ITEMS.getKey(item);
        if (itemId != null && "iceandfire".equals(itemId.getNamespace())) {
            boolean isMeleeOrTool = item instanceof SwordItem || item instanceof DiggerItem || item instanceof TieredItem;
            if (!isMeleeOrTool) {
                return true;
            }
        }

        if (clickingBlock) {
            return item instanceof BlockItem
                    || item instanceof FlintAndSteelItem
                    || item instanceof BoneMealItem
                    || item instanceof FireChargeItem
                    || item instanceof HoeItem
                    || item instanceof ShovelItem
                    || item instanceof AxeItem;
        }

        return false;
    }

    public static boolean isInteractiveBlock(Level level, BlockPos pos, BlockState state) {
        if (state.hasBlockEntity()) {
            return true;
        }
        Block block = state.getBlock();
        return block instanceof DoorBlock
                || block instanceof TrapDoorBlock
                || block instanceof FenceGateBlock
                || block instanceof ButtonBlock
                || block instanceof LeverBlock
                || block instanceof CraftingTableBlock
                || block instanceof AnvilBlock
                || block instanceof EnchantmentTableBlock
                || block instanceof BedBlock
                || block instanceof ChestBlock
                || block instanceof BarrelBlock
                || block instanceof NoteBlock
                || block instanceof RepeaterBlock
                || block instanceof ComparatorBlock
                || block instanceof BellBlock
                || block instanceof GrindstoneBlock
                || block instanceof LoomBlock
                || block instanceof StonecutterBlock
                || block instanceof CartographyTableBlock
                || block instanceof SmithingTableBlock
                || block instanceof RespawnAnchorBlock
                || block instanceof CakeBlock
                || block instanceof CandleCakeBlock
                || block instanceof ComposterBlock;
    }

    public static boolean performServerMount(ServerPlayer player, TamableAnimal dragon) {
        if (!canPlayerRemountDragon(player, dragon)) {
            return false;
        }

        boolean isOwner = dragon.isOwnedBy(player);
        if (isOwner) {
            if (dragon instanceof DragonPlatformAccess platform) {
                platform.draconicimpulse$setHoverPlatformMode(false);
                platform.draconicimpulse$cancelWhistleRecall();
            }
            if (dragon instanceof DragonRescueAccess rescue) {
                rescue.draconicimpulse$cancelAerialRescue();
            }

            dragon.setOrderedToSit(false);
            dragon.setInSittingPose(false);
            dragon.getNavigation().stop();
            IafCompat.dragon(dragon).iaf$setFlightTarget(null);
        }

        player.setShiftKeyDown(false);
        player.resetFallDistance();
        player.fallDistance = 0.0F;

        boolean mounted = player.startRiding(dragon, true);
        if (mounted && isOwner) {
            IafCompat.broadcastStartRiding(dragon, true, false);
        }
        return mounted;
    }
}
