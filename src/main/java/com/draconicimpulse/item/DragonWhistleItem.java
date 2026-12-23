package com.draconicimpulse.item;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.AerialRescue;
import com.draconicimpulse.entity.DragonPlatform;
import com.draconicimpulse.entity.DragonPlatformAccess;
import com.draconicimpulse.entity.DragonRescueAccess;
import com.draconicimpulse.entity.DragonSacrificeAccess;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;

public class DragonWhistleItem extends Item {
    public static final String TAG_BOUND_UUID = "BoundDragonUUID";
    public static final String TAG_BOUND_NAME = "BoundDragonName";

    private static final int WHISTLE_COOLDOWN_TICKS = 60;
    private static final int RESCUE_FAIL_COOLDOWN_TICKS = 15;
    private static final int ORBIT_TOGGLE_COOLDOWN_TICKS = 15;

    public DragonWhistleItem(Properties properties) {
        super(properties);
    }

    private static boolean isSacrificing(TamableAnimal dragon) {
        return dragon instanceof DragonSacrificeAccess sac && sac.draconicimpulse$isSacrificing();
    }

    public static InteractionResult tryBindToDragon(ItemStack stack, Player player, TamableAnimal dragon) {
        if (IafCompat.dragon(dragon).iaf$isModelDead() || !dragon.isAlive() || isSacrificing(dragon)) {
            return InteractionResult.PASS;
        }
        if (!dragon.isTame() || !dragon.isOwnedBy(player)) {
            if (!player.level().isClientSide) {
                player.displayClientMessage(
                        Component.translatable("message.draconicimpulse.whistle.not_owner")
                                .withStyle(ChatFormatting.RED),
                        true
                );
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.7F, 1.0F);
            }
            return InteractionResult.sidedSuccess(player.level().isClientSide);
        }

        if (!player.level().isClientSide) {
            CompoundTag tag = stack.getOrCreateTag();
            tag.putUUID(TAG_BOUND_UUID, dragon.getUUID());
            String dragonName = dragon.getDisplayName().getString();
            tag.putString(TAG_BOUND_NAME, dragonName);

            player.displayClientMessage(
                    Component.translatable("message.draconicimpulse.whistle.bound", dragonName)
                            .withStyle(ChatFormatting.GOLD),
                    true
            );
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.85F, 1.35F);
            player.level().playSound(null, dragon.getX(), dragon.getY(), dragon.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.9F, 1.2F);
        }
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    @Override
    public InteractionResult interactLivingEntity(
            ItemStack stack,
            Player player,
            LivingEntity interactionTarget,
            InteractionHand hand
    ) {
        if (player.isShiftKeyDown() && IafCompat.asDragonObj(interactionTarget) instanceof TamableAnimal dragon) {
            return tryBindToDragon(stack, player, dragon);
        }
        return super.interactLivingEntity(stack, player, interactionTarget, hand);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            if (DraconicImpulseConfig.isAerialWhistleRescueEnabled()
                    && AerialRescue.isPlayerInRealFreeFall(player)) {
                handleFreeFallRescueAttempt(serverLevel, player, stack);
            } else if (!tryToggleOrbitMode(serverLevel, player, stack)) {
                handleNormalWhistleCall(serverLevel, player, stack);
            }
        }

        player.swing(hand);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    public boolean tryToggleOrbitMode(ServerLevel serverLevel, Player player, ItemStack stack) {
        TamableAnimal activeDragon = findPlayerRidingOrStandingDragon(player);
        if (activeDragon == null || !activeDragon.isAlive() || IafCompat.dragon(activeDragon).iaf$isModelDead() || isSacrificing(activeDragon)) {
            return false;
        }
        if (!activeDragon.isTame() || !activeDragon.isOwnedBy(player)) {
            return false;
        }

        CompoundTag tag = stack.getTag();
        boolean boundToThis = tag != null
                && tag.hasUUID(TAG_BOUND_UUID)
                && activeDragon.getUUID().equals(tag.getUUID(TAG_BOUND_UUID));
        if (!boundToThis) {
            player.getCooldowns().addCooldown(this, ORBIT_TOGGLE_COOLDOWN_TICKS);
            player.displayClientMessage(
                    Component.translatable("message.draconicimpulse.whistle.orbit_requires_bound")
                            .withStyle(ChatFormatting.YELLOW),
                    true
            );
            serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.55F, 0.80F);
            return true;
        }

        if (!(activeDragon instanceof DragonPlatformAccess platform)) {
            return false;
        }

        boolean currentlyOrbiting = platform.draconicimpulse$isOrbitMode();
        boolean airborne = DragonPlatform.isAirborneAboveGround(activeDragon, 0.5D);
        if (!currentlyOrbiting && !airborne) {
            player.getCooldowns().addCooldown(this, ORBIT_TOGGLE_COOLDOWN_TICKS);
            player.displayClientMessage(
                    Component.translatable("message.draconicimpulse.whistle.orbit_must_be_airborne",
                                    activeDragon.getDisplayName().getString())
                            .withStyle(ChatFormatting.YELLOW),
                    true
            );
            serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.55F, 0.80F);
            return true;
        }

        tag.putString(TAG_BOUND_NAME, activeDragon.getDisplayName().getString());
        boolean nowOrbiting = platform.draconicimpulse$toggleOrbitMode(player);
        player.getCooldowns().addCooldown(this, ORBIT_TOGGLE_COOLDOWN_TICKS);

        if (nowOrbiting) {
            serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.PLAYERS, 0.95F, 1.55F);
            serverLevel.playSound(null, activeDragon.getX(), activeDragon.getY(), activeDragon.getZ(),
                    SoundEvents.ENDER_DRAGON_FLAP, SoundSource.NEUTRAL, 0.85F, 0.95F);
            player.displayClientMessage(
                    Component.translatable("message.draconicimpulse.whistle.orbit_enabled",
                                    activeDragon.getDisplayName().getString())
                            .withStyle(ChatFormatting.GOLD),
                    true
            );
        } else {
            serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.PLAYERS, 0.85F, 1.15F);
            player.displayClientMessage(
                    Component.translatable("message.draconicimpulse.whistle.orbit_disabled",
                                    activeDragon.getDisplayName().getString())
                            .withStyle(ChatFormatting.YELLOW),
                    true
            );
        }
        return true;
    }

    @Nullable
    public static TamableAnimal findPlayerRidingOrStandingDragon(Player player) {
        if (IafCompat.asDragonObj(player.getVehicle()) instanceof TamableAnimal mounted) {
            return mounted;
        }
        return DragonPlatform.findSupportingDragon(player);
    }

    public static boolean isBoundToDragon(ItemStack stack, TamableAnimal dragon) {
        CompoundTag tag = stack.getTag();
        return tag != null
                && tag.hasUUID(TAG_BOUND_UUID)
                && dragon.getUUID().equals(tag.getUUID(TAG_BOUND_UUID));
    }

    private void handleFreeFallRescueAttempt(ServerLevel serverLevel, Player player, ItemStack stack) {
        if (!AerialRescue.hasClearSpaceBelowPlayer(serverLevel, player, AerialRescue.MIN_CLEAR_BLOCKS_BELOW_PLAYER)) {
            playRescueFail(serverLevel, player, "message.draconicimpulse.whistle.rescue_too_low");
            return;
        }

        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.hasUUID(TAG_BOUND_UUID)) {
            playRescueFail(serverLevel, player, "message.draconicimpulse.whistle.rescue_requires_bound");
            return;
        }

        UUID boundUuid = tag.getUUID(TAG_BOUND_UUID);
        String savedName = tag.contains(TAG_BOUND_NAME) ? tag.getString(TAG_BOUND_NAME) : "Dragon";
        Entity boundEntity = serverLevel.getEntity(boundUuid);
        if (!(IafCompat.asDragonObj(boundEntity) instanceof TamableAnimal dragon)
                || !dragon.isAlive()
                || IafCompat.dragon(dragon).iaf$isModelDead()
                || isSacrificing(dragon)
                || !dragon.isTame()
                || !dragon.isOwnedBy(player)) {
            playRescueFail(serverLevel, player, "message.draconicimpulse.whistle.bound_not_found", savedName);
            return;
        }

        double maxRange = DraconicImpulseConfig.getWhistleMaxRange();
        if (dragon.distanceToSqr(player) > maxRange * maxRange) {
            playRescueFail(serverLevel, player, "message.draconicimpulse.whistle.rescue_too_far",
                    dragon.getDisplayName().getString());
            return;
        }

        if (IafCompat.dragon(dragon).iaf$getDragonStage() < 3) {
            playRescueFail(serverLevel, player, "message.draconicimpulse.whistle.rescue_too_small",
                    dragon.getDisplayName().getString());
            return;
        }
        if (dragon.getControllingPassenger() != null) {
            playRescueFail(serverLevel, player, "message.draconicimpulse.whistle.rescue_occupied",
                    dragon.getDisplayName().getString());
            return;
        }
        if (AerialRescue.isDragonActuallyChained(dragon)) {
            playRescueFail(serverLevel, player, "message.draconicimpulse.whistle.rescue_chained",
                    dragon.getDisplayName().getString());
            return;
        }

        AerialRescue.RescueAirspaceResult playerSpace = AerialRescue.checkPlayerRescueAirspace(serverLevel, player);
        if (playerSpace == AerialRescue.RescueAirspaceResult.SOLID_CEILING) {
            playRescueFail(serverLevel, player, "message.draconicimpulse.whistle.rescue_ceiling_player");
            return;
        }
        if (playerSpace == AerialRescue.RescueAirspaceResult.ENCLOSED_WALLS) {
            playRescueFail(serverLevel, player, "message.draconicimpulse.whistle.rescue_enclosed_player");
            return;
        }
        if (!AerialRescue.hasOpenDiveSpaceAroundDragon(serverLevel, dragon)) {
            playRescueFail(serverLevel, player, "message.draconicimpulse.whistle.rescue_blocked_dragon",
                    dragon.getDisplayName().getString());
            return;
        }

        if (dragon instanceof DragonPlatformAccess platform) {
            platform.draconicimpulse$setHoverPlatformMode(false);
            platform.draconicimpulse$cancelWhistleRecall();
        }

        player.getCooldowns().addCooldown(this, WHISTLE_COOLDOWN_TICKS);
        tag.putString(TAG_BOUND_NAME, dragon.getDisplayName().getString());

        SoundEvent hornCall = SoundEvents.GOAT_HORN_SOUND_VARIANTS.size() > 2
                ? SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(2).value()
                : SoundEvents.GOAT_HORN_PLAY;
        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                hornCall, SoundSource.PLAYERS, 1.45F, 1.66F);
        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.PLAYERS, 1.15F, 2.0F);
        serverLevel.playSound(null, dragon.getX(), dragon.getY(), dragon.getZ(),
                SoundEvents.ENDER_DRAGON_FLAP, SoundSource.NEUTRAL, 1.50F, 1.15F);

        if (dragon instanceof DragonRescueAccess rescue) {
            rescue.draconicimpulse$startAerialRescue(player);
        }

        player.displayClientMessage(
                Component.translatable("message.draconicimpulse.whistle.rescue_incoming",
                                dragon.getDisplayName().getString())
                        .withStyle(ChatFormatting.GOLD),
                true
        );
    }

    private void playRescueFail(ServerLevel level, Player player, String translationKey, Object... args) {
        player.getCooldowns().addCooldown(this, RESCUE_FAIL_COOLDOWN_TICKS);
        player.displayClientMessage(
                Component.translatable(translationKey, args).withStyle(ChatFormatting.RED),
                true
        );
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.55F, 0.72F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.42F, 1.05F);
    }

    private void handleNormalWhistleCall(ServerLevel serverLevel, Player player, ItemStack stack) {
        player.getCooldowns().addCooldown(this, WHISTLE_COOLDOWN_TICKS);

        SoundEvent hornCall = SoundEvents.GOAT_HORN_SOUND_VARIANTS.size() > 2
                ? SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(2).value()
                : SoundEvents.GOAT_HORN_PLAY;
        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                hornCall, SoundSource.PLAYERS, 1.15F, 1.52F);
        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.PLAYERS, 0.95F, 1.88F);

        TamableAnimal targetDragon = findDragonToSummon(serverLevel, player, stack);
        if (targetDragon == null) {
            CompoundTag tag = stack.getTag();
            if (tag != null && tag.hasUUID(TAG_BOUND_UUID)) {
                String savedName = tag.contains(TAG_BOUND_NAME) ? tag.getString(TAG_BOUND_NAME) : "";
                player.displayClientMessage(
                        Component.translatable("message.draconicimpulse.whistle.bound_not_found", savedName)
                                .withStyle(ChatFormatting.YELLOW),
                        true
                );
            } else {
                player.displayClientMessage(
                        Component.translatable("message.draconicimpulse.whistle.none_found")
                                .withStyle(ChatFormatting.YELLOW),
                        true
                );
            }
        } else {
            CompoundTag tag = stack.getTag();
            if (tag != null && tag.hasUUID(TAG_BOUND_UUID)
                    && targetDragon.getUUID().equals(tag.getUUID(TAG_BOUND_UUID))) {
                tag.putString(TAG_BOUND_NAME, targetDragon.getDisplayName().getString());
            }

            if (targetDragon instanceof DragonPlatformAccess recallAccess) {
                recallAccess.draconicimpulse$startWhistleRecall(player);
            }
            player.displayClientMessage(
                    Component.translatable("message.draconicimpulse.whistle.calling",
                                    targetDragon.getDisplayName().getString())
                            .withStyle(ChatFormatting.AQUA),
                    true
            );
        }
    }

    @Nullable
    private static TamableAnimal findDragonToSummon(ServerLevel serverLevel, Player player, ItemStack stack) {
        double maxRange = DraconicImpulseConfig.getWhistleMaxRange();
        double maxRangeSqr = maxRange * maxRange;

        CompoundTag tag = stack.getTag();
        if (tag != null && tag.hasUUID(TAG_BOUND_UUID)) {
            UUID boundUuid = tag.getUUID(TAG_BOUND_UUID);
            Entity boundEntity = serverLevel.getEntity(boundUuid);
            if (IafCompat.asDragonObj(boundEntity) instanceof TamableAnimal dragon
                    && dragon.isAlive()
                    && !IafCompat.dragon(dragon).iaf$isModelDead()
                    && !isSacrificing(dragon)
                    && dragon.isTame()
                    && dragon.isOwnedBy(player)
                    && dragon.getControllingPassenger() == null
                    && dragon.distanceToSqr(player) <= maxRangeSqr) {
                return dragon;
            }
            return null;
        }

        AABB searchBox = player.getBoundingBox().inflate(maxRange, maxRange, maxRange);
        List<TamableAnimal> ownedDragons = IafCompat.getDragons(
                serverLevel,
                searchBox,
                dragon -> dragon.isAlive()
                        && !IafCompat.dragon(dragon).iaf$isModelDead()
                        && !isSacrificing(dragon)
                        && dragon.isTame()
                        && dragon.isOwnedBy(player)
                        && dragon.getControllingPassenger() == null
                        && dragon.distanceToSqr(player) <= maxRangeSqr
        );
        return ownedDragons.stream()
                .min(Comparator.comparingDouble(d -> d.distanceToSqr(player)))
                .orElse(null);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.hasUUID(TAG_BOUND_UUID)) {
            String boundName = tag.contains(TAG_BOUND_NAME) ? tag.getString(TAG_BOUND_NAME) : "Dragon";
            tooltip.add(Component.translatable("tooltip.draconicimpulse.whistle.bound", boundName)
                    .withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(Component.translatable("tooltip.draconicimpulse.whistle.unbound")
                    .withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("tooltip.draconicimpulse.whistle.hint_bind")
                .withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.draconicimpulse.whistle.hint_call")
                .withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.draconicimpulse.whistle.hint_orbit")
                .withStyle(ChatFormatting.GOLD));
        if (DraconicImpulseConfig.isAerialWhistleRescueEnabled()) {
            tooltip.add(Component.translatable("tooltip.draconicimpulse.whistle.hint_rescue")
                    .withStyle(ChatFormatting.DARK_AQUA));
        }
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return (tag != null && tag.hasUUID(TAG_BOUND_UUID)) || super.isFoil(stack);
    }
}
