package com.draconicimpulse.mixin.compat.iaf.client;

import com.draconicimpulse.client.DragonCameraOverride;
import com.draconicimpulse.client.DragonClientEffects;
import com.draconicimpulse.compat.irons.IronsCompat;
import com.draconicimpulse.entity.DragonSeats;
import com.github.alexthe666.iceandfire.IceAndFire;
import com.github.alexthe666.iceandfire.client.IafKeybindRegistry;
import com.github.alexthe666.iceandfire.entity.EntityDragonBase;
import com.github.alexthe666.iceandfire.event.ClientEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientEvents.class)
public abstract class ClientEventsMixin {
    @Inject(
            method = "onPreRenderLiving(Lnet/minecraftforge/client/event/RenderLivingEvent$Pre;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void draconicimpulse$skipPreRenderLivingInInventory(RenderLivingEvent.Pre<?, ?> event, CallbackInfo ci) {
        if (DragonClientEffects.isRenderingInventoryEntity() || DragonClientEffects.isRenderingScreen()) {
            ci.cancel();
        }
    }

    @Inject(
            method = "onPostRenderLiving(Lnet/minecraftforge/client/event/RenderLivingEvent$Post;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void draconicimpulse$skipPostRenderLivingInInventory(RenderLivingEvent.Post<?, ?> event, CallbackInfo ci) {
        if (DragonClientEffects.isRenderingInventoryEntity() || DragonClientEffects.isRenderingScreen()) {
            ci.cancel();
        }
    }

    @Inject(
            method = "onLivingUpdate(Lnet/minecraftforge/event/entity/living/LivingEvent$LivingTickEvent;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void draconicimpulse$blockExtraPassengerDragonControls(LivingEvent.LivingTickEvent event, CallbackInfo ci) {
        if (event.getEntity() instanceof Player player
                && player.level().isClientSide
                && player.getVehicle() instanceof EntityDragonBase dragon
                && !DragonSeats.isControllingPilot(dragon, player)) {
            Minecraft mc = Minecraft.getInstance();
            if (player == mc.player && IafKeybindRegistry.dragon_change_view.isDown()) {
                int view = IceAndFire.PROXY.getDragon3rdPersonView();
                view = (view + 1 > 3) ? 0 : (view + 1);
                IceAndFire.PROXY.setDragon3rdPersonView(view);
            }
            ci.cancel();
        }
    }

    @ModifyArg(
            method = "onLivingUpdate(Lnet/minecraftforge/event/entity/living/LivingEvent$LivingTickEvent;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/github/alexthe666/iceandfire/entity/util/ICustomMoveController;strike(Z)V"
            ),
            index = 0,
            remap = false
    )
    private boolean draconicimpulse$suppressVanillaDragonBreathKey(boolean pressed) {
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
            method = "onCameraSetup(Lnet/minecraftforge/client/event/ViewportEvent$ComputeCameraAngles;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void draconicimpulse$overrideDragonCamera(ViewportEvent.ComputeCameraAngles event, CallbackInfo ci) {
        if (DragonCameraOverride.applyThirdPersonDragonCamera(event.getCamera(), IceAndFire.PROXY.getDragon3rdPersonView())) {
            ci.cancel();
        }
    }
}
