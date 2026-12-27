package com.draconicimpulse.mixin.compat.iafce.client;

import com.draconicimpulse.client.DragonAerobaticRenderer;
import com.draconicimpulse.entity.DragonFlightOrientationAccess;

import com.iafenvoy.iceandfire.entity.EntityDragonBase;
import com.iafenvoy.iceandfire.render.entity.RenderDragonBase;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderDragonBase.class)
public abstract class CeRenderDragonBaseMixin {
    @Unique
    private float draconicimpulse$rawBodyYaw;

    @SuppressWarnings("target") // CE 1.3.3 only; skipped on CE 1.3.2.
    @Inject(
            method = "setupTransforms(Lcom/iafenvoy/iceandfire/entity/EntityDragonBase;Lcom/mojang/blaze3d/vertex/PoseStack;FFF)V",
            at = @At("HEAD"),
            require = 0,
            remap = false
    )
    private void draconicimpulse$captureRawBodyYaw(
            EntityDragonBase entity,
            PoseStack poseStack,
            float ageInTicks,
            float bodyYaw,
            float partialTicks,
            CallbackInfo ci
    ) {
        this.draconicimpulse$rawBodyYaw = bodyYaw;
    }

    @SuppressWarnings("target") // CE 1.3.3 only; skipped on CE 1.3.2.
    @ModifyVariable(
            method = "setupTransforms(Lcom/iafenvoy/iceandfire/entity/EntityDragonBase;Lcom/mojang/blaze3d/vertex/PoseStack;FFF)V",
            at = @At("STORE"),
            index = 4,
            require = 0,
            remap = false
    )
    private float draconicimpulse$restoreRawBodyYawInFreeFlight(float smoothedYaw, EntityDragonBase entity) {
        if (entity instanceof DragonFlightOrientationAccess orientation
                && orientation.draconicimpulse$isFreeFlightOrientationActive()) {
            return this.draconicimpulse$rawBodyYaw;
        }
        return smoothedYaw;
    }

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
