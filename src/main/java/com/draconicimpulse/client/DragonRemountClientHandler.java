package com.draconicimpulse.client;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.entity.DragonRemount;
import com.draconicimpulse.network.C2SRemountDragonPacket;
import com.draconicimpulse.network.ModNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DraconicImpulse.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DragonRemountClientHandler {
    private static long lastSentGameTime = -100L;

    private DragonRemountClientHandler() {
    }

    @SubscribeEvent
    public static void onRightClickEmpty(PlayerInteractEvent.RightClickEmpty event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        tryTriggerStandingRemount(event.getEntity(), false);
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!event.getLevel().isClientSide || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        if (tryTriggerStandingRemount(event.getEntity(), false)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        if (!level.isClientSide || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        BlockState state = level.getBlockState(event.getPos());
        if (DragonRemount.isInteractiveBlock(level, event.getPos(), state)) {
            return;
        }
        if (tryTriggerStandingRemount(event.getEntity(), true)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    private static boolean tryTriggerStandingRemount(Player player, boolean clickingBlock) {
        Minecraft mc = Minecraft.getInstance();
        if (player == null || player != mc.player || mc.level == null || mc.screen != null || mc.isPaused()) {
            return false;
        }
        if (player.isShiftKeyDown() || player.isPassenger() || player.isSpectator()) {
            return false;
        }
        float minPitch = player.getMainHandItem().isEmpty()
                ? DragonRemount.CLIENT_LOOK_DOWN_MIN_PITCH
                : DragonRemount.CLIENT_ITEM_LOOK_DOWN_MIN_PITCH;
        if (player.getXRot() < minPitch) {
            return false;
        }

        long now = mc.level.getGameTime();
        if (now - lastSentGameTime >= 0L && now - lastSentGameTime < 4L) {
            return false;
        }

        TamableAnimal dragon = DragonRemount.findStandingRemountDragon(player);
        if (dragon == null) {
            return false;
        }
        if (DragonRemount.hasPriorityRightClickAction(player, dragon, player.getMainHandItem(), clickingBlock)) {
            return false;
        }

        lastSentGameTime = now;
        ModNetworking.CHANNEL.sendToServer(new C2SRemountDragonPacket(dragon.getId(), true));
        player.swing(InteractionHand.MAIN_HAND);
        return true;
    }
}
