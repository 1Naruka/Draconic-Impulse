package com.draconicimpulse.mixin.compat.iaf.client;

import com.github.alexthe666.iceandfire.client.render.entity.RenderLightningDragon;
import com.github.alexthe666.iceandfire.entity.EntityLightningDragon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(RenderLightningDragon.class)
public abstract class RenderLightningDragonMixin {
    @Redirect(
            method = "render(Lcom/github/alexthe666/iceandfire/entity/EntityDragonBase;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/github/alexthe666/iceandfire/entity/EntityLightningDragon;hasLightningTarget()Z"
            ),
            remap = false
    )
    private boolean draconicimpulse$suppressOriginalLightningTube(EntityLightningDragon dragon) {
        return false;
    }
}
