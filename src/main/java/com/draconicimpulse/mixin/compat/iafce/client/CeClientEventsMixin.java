package com.draconicimpulse.mixin.compat.iafce.client;

import com.draconicimpulse.client.DragonCameraOverride;
import com.draconicimpulse.client.DragonClientEffects;
import com.draconicimpulse.compat.irons.IronsCompat;
import com.draconicimpulse.entity.DragonSeats;
import com.iafenvoy.iceandfire.entity.EntityDragonBase;
import com.iafenvoy.iceandfire.event.ClientEvents;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientEvents.class)
public abstract class CeClientEventsMixin {
    @Inject(
            method = "onPostRenderLiving(Lnet/minecraft/world/entity/LivingEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private static void draconicimpulse$skipPostRenderLivingInInventory(
            LivingEntity entity,
            float partialRenderTick,
            PoseStack matrixStack,
            MultiBufferSource buffers,
            int light,
            CallbackInfo ci
    ) {
        if (DragonClientEffects.isRenderingInventoryEntity() || DragonClientEffects.isRenderingScreen()) {
            ci.cancel();
        }
    }

    @Inject(
            method = "onLivingUpdate(Lnet/minecraft/world/entity/LivingEntity;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private static void draconicimpulse$blockExtraPassengerDragonControls(LivingEntity entity, CallbackInfo ci) {
        if (entity instanceof Player player
                && player.level().isClientSide
                && player.getVehicle() instanceof EntityDragonBase dragon
                && !DragonSeats.isControllingPilot(dragon, player)) {
            ci.cancel();
        }
    }

    @ModifyArg(
            method = "onLivingUpdate(Lnet/minecraft/world/entity/LivingEntity;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/iafenvoy/iceandfire/entity/util/ICustomMoveController;strike(Z)V"
            ),
            index = 0,
            remap = false
    )
    private static boolean draconicimpulse$suppressVanillaDragonBreathKey(boolean pressed) {
        if (!pressed) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null
                && mc.player.getVehicle() instanceof EntityDragonBase
                && IronsCompat.shouldDisableVanillaDragonBreathKey(mc.player)) {
            return false;
        }
        return true;
    }

    @Inject(
            method = "onCameraSetup(Lnet/minecraft/client/Camera;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private static void draconicimpulse$overrideDragonCamera(Camera camera, CallbackInfo ci) {
        if (DragonCameraOverride.applyThirdPersonDragonCamera(camera, ClientEvents.currentView)) {
            ci.cancel();
        }
    }
}
