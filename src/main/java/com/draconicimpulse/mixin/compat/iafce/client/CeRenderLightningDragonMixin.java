package com.draconicimpulse.mixin.compat.iafce.client;

import com.iafenvoy.iceandfire.entity.EntityLightningDragon;
import com.iafenvoy.iceandfire.render.entity.RenderLightningDragon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(RenderLightningDragon.class)
public abstract class CeRenderLightningDragonMixin {
    @Redirect(
            method = "render(Lcom/iafenvoy/iceandfire/entity/EntityDragonBase;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/iafenvoy/iceandfire/entity/EntityLightningDragon;hasLightningTarget()Z"
            ),
            remap = false
    )
    private boolean draconicimpulse$suppressOriginalLightningTube(EntityLightningDragon dragon) {
        return false;
    }
}
