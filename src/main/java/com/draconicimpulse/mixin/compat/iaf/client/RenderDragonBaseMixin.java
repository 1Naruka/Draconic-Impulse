package com.draconicimpulse.mixin.compat.iaf.client;

import com.draconicimpulse.client.DragonAerobaticRenderer;

import com.github.alexthe666.iceandfire.client.render.entity.RenderDragonBase;
import com.github.alexthe666.iceandfire.entity.EntityDragonBase;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderDragonBase.class)
public abstract class RenderDragonBaseMixin {
    @Inject(
            method = "scale(Lcom/github/alexthe666/iceandfire/entity/EntityDragonBase;Lcom/mojang/blaze3d/vertex/PoseStack;F)V",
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
