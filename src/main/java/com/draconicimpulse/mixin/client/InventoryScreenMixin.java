package com.draconicimpulse.mixin.client;

import com.draconicimpulse.client.DragonClientEffects;

import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;

@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {
    @Inject(method = "renderEntityInInventory", at = @At("HEAD"))
    private static void draconicimpulse$beginInventoryEntityRender(
            GuiGraphics guiGraphics,
            int x,
            int y,
            int scale,
            Quaternionf pose,
            Quaternionf cameraOrientation,
            LivingEntity entity,
            CallbackInfo ci
    ) {
        DragonClientEffects.beginInventoryEntityRender();
    }

    @Inject(method = "renderEntityInInventory", at = @At("RETURN"))
    private static void draconicimpulse$endInventoryEntityRender(
            GuiGraphics guiGraphics,
            int x,
            int y,
            int scale,
            Quaternionf pose,
            Quaternionf cameraOrientation,
            LivingEntity entity,
            CallbackInfo ci
    ) {
        DragonClientEffects.endInventoryEntityRender();
    }
}
