package com.draconicimpulse.mixin.compat.iafce.client;

import com.draconicimpulse.client.DragonRiderRenderer;
import com.draconicimpulse.compat.iaf.ModelBoxAccess;
import com.draconicimpulse.compat.iaf.TabulaModelAccess;
import com.iafenvoy.iceandfire.entity.EntityDragonBase;
import com.iafenvoy.iceandfire.render.entity.layer.LayerDragonRider;
import com.iafenvoy.uranus.client.model.AdvancedModelBox;
import com.iafenvoy.uranus.client.model.TabulaModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LayerDragonRider.class)
public abstract class CeLayerDragonRiderMixin {
    @Shadow(remap = false)
    @Final
    private MobRenderer<EntityDragonBase, TabulaModel<EntityDragonBase>> render;

    @Shadow(remap = false)
    @Final
    private boolean excludeDreadQueenMob;

    @Shadow(remap = false)
    protected abstract void translateToBody(PoseStack stack);

    @Shadow(remap = false)
    protected abstract void translateToHead(PoseStack stack);

    // IaF:CE removed the float scale parameter from postRender
    @Shadow(remap = false)
    protected abstract void postRender(AdvancedModelBox renderer, PoseStack matrixStackIn);

    @Shadow(remap = false)
    public abstract <E extends Entity> void renderEntity(
            E entityIn,
            int x,
            int y,
            int z,
            float yaw,
            float partialTicks,
            PoseStack matrixStack,
            MultiBufferSource bufferIn,
            int packedLight
    );

    @Unique
    private boolean draconicimpulse$pushedRescueSeatPose = false;

    @Unique
    private final DragonRiderRenderer.LayerHooks draconicimpulse$hooks = new DragonRiderRenderer.LayerHooks() {
        @Override
        public void translateToBody(PoseStack stack) {
            CeLayerDragonRiderMixin.this.translateToBody(stack);
        }

        @Override
        public void translateToHead(PoseStack stack) {
            CeLayerDragonRiderMixin.this.translateToHead(stack);
        }

        @Override
        public void postRenderBox(ModelBoxAccess box, PoseStack stack) {
            CeLayerDragonRiderMixin.this.postRender((AdvancedModelBox) (Object) box, stack);
        }

        @Override
        public void renderPassenger(Entity passenger, float partialTicks, PoseStack stack, MultiBufferSource buffer, int packedLight) {
            CeLayerDragonRiderMixin.this.renderEntity(passenger, 0, 0, 0, 0.0F, partialTicks, stack, buffer, packedLight);
        }

        // CE's PlayerEntityRendererMixin hides riders unless present in renderingRiders (opposite of legacy currentDragonRiders)
        @Override
        public void beginRiderRender(Entity passenger) {
            if (!LayerDragonRider.renderingRiders.contains(passenger)) {
                LayerDragonRider.renderingRiders.add(passenger);
            }
        }

        @Override
        public void endRiderRender(Entity passenger) {
            LayerDragonRider.renderingRiders.remove(passenger);
        }
    };

    @Inject(
            method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/Entity;FFFFFF)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void draconicimpulse$renderMultiRiderSeats(
            PoseStack matrixStackIn,
            MultiBufferSource bufferIn,
            int packedLightIn,
            Entity entity,
            float limbSwing,
            float limbSwingAmount,
            float partialTicks,
            float ageInTicks,
            float netHeadYaw,
            float headPitch,
            CallbackInfo ci
    ) {
        if (!(entity instanceof EntityDragonBase dragon)) {
            return;
        }
        TabulaModelAccess tabulaModel = (TabulaModelAccess) (Object) this.render.getModel();
        if (DragonRiderRenderer.renderMultiRiderSeats(
                matrixStackIn, bufferIn, packedLightIn, dragon, partialTicks,
                tabulaModel, this.excludeDreadQueenMob, this.draconicimpulse$hooks
        )) {
            ci.cancel();
        }
    }

    @Inject(
            method = "renderEntity(Lnet/minecraft/world/entity/Entity;IIIFFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private <E extends Entity> void draconicimpulse$handleFirstPersonAndRescueSeatHead(
            E entityIn,
            int x,
            int y,
            int z,
            float yaw,
            float partialTicks,
            PoseStack matrixStack,
            MultiBufferSource bufferIn,
            int packedLight,
            CallbackInfo ci
    ) {
        this.draconicimpulse$pushedRescueSeatPose = false;
        int res = DragonRiderRenderer.prepareRenderEntity(entityIn, matrixStack);
        if (res < 0) {
            ci.cancel();
        } else if (res > 0) {
            this.draconicimpulse$pushedRescueSeatPose = true;
        }
    }

    @Inject(
            method = "renderEntity(Lnet/minecraft/world/entity/Entity;IIIFFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("RETURN"),
            remap = false
    )
    private <E extends Entity> void draconicimpulse$handleRescueSeatReturn(
            E entityIn,
            int x,
            int y,
            int z,
            float yaw,
            float partialTicks,
            PoseStack matrixStack,
            MultiBufferSource bufferIn,
            int packedLight,
            CallbackInfo ci
    ) {
        if (this.draconicimpulse$pushedRescueSeatPose) {
            matrixStack.popPose();
            this.draconicimpulse$pushedRescueSeatPose = false;
        }
    }
}
