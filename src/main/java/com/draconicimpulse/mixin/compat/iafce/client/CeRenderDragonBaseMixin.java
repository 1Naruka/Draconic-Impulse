package com.draconicimpulse.mixin.compat.iafce.client;

import com.draconicimpulse.client.DragonAerobaticRenderer;

import com.iafenvoy.iceandfire.entity.EntityDragonBase;
import com.iafenvoy.iceandfire.render.entity.RenderDragonBase;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderDragonBase.class)
public abstract class CeRenderDragonBaseMixin {
    @Inject(
            method = "scale(Lcom/iafenvoy/iceandfire/entity/EntityDragonBase;Lcom/mojang/blaze3d/vertex/PoseStack;F)V",
            at = @At("TAIL"),
            remap = false
    )
    private void draconicimpulse$applyAerobaticRotations(
            EntityDragonBase entity,
            PoseStack matrixStackIn,
            float partialTickTime,
            CallbackInfo ci
    ) {
        DragonAerobaticRenderer.applyAerobaticRotations(entity, matrixStackIn, partialTickTime);
    }
}
