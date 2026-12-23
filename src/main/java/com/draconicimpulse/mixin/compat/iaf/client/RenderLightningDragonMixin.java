package com.draconicimpulse.mixin.compat.iaf.client;

import com.github.alexthe666.iceandfire.client.render.entity.RenderLightningDragon;
import com.github.alexthe666.iceandfire.entity.EntityDragonBase;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.MultiBufferSource;

@Mixin(RenderLightningDragon.class)
public abstract class RenderLightningDragonMixin {
    @Inject(
            method = "render(Lcom/github/alexthe666/iceandfire/entity/EntityDragonBase;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V",
                    remap = true
            ),
            cancellable = true,
            remap = false
    )
    private void draconicimpulse$suppressOriginalLightningTube(
            EntityDragonBase entityIn,
            float entityYaw,
            float partialTicks,
            PoseStack matrixStackIn,
            MultiBufferSource bufferIn,
            int packedLightIn,
            CallbackInfo ci
    ) {
        ci.cancel();
    }
}
