package com.draconicimpulse.mixin.compat.iaf.client;

import com.draconicimpulse.client.DragonRiderRenderer;
import com.draconicimpulse.compat.iaf.ModelBoxAccess;
import com.draconicimpulse.compat.iaf.TabulaModelAccess;

import com.github.alexthe666.citadel.client.model.AdvancedModelBox;
import com.github.alexthe666.citadel.client.model.TabulaModel;
import com.github.alexthe666.iceandfire.client.ClientProxy;
import com.github.alexthe666.iceandfire.client.render.entity.layer.LayerDragonRider;
import com.github.alexthe666.iceandfire.entity.EntityDragonBase;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.world.entity.Entity;

@Mixin(LayerDragonRider.class)
public abstract class LayerDragonRiderMixin {
    @Shadow(remap = false)
    @Final
    private MobRenderer render;

    @Shadow(remap = false)
    @Final
    private boolean excludeDreadQueenMob;

    @Shadow(remap = false)
    protected abstract void translateToBody(PoseStack stack);

    @Shadow(remap = false)
    protected abstract void translateToHead(PoseStack stack);

    @Shadow(remap = false)
    protected abstract void postRender(AdvancedModelBox renderer, PoseStack matrixStackIn, float scale);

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
            LayerDragonRiderMixin.this.translateToBody(stack);
        }

        @Override
        public void translateToHead(PoseStack stack) {
            LayerDragonRiderMixin.this.translateToHead(stack);
        }

        @Override
        public void postRenderBox(ModelBoxAccess box, PoseStack stack) {
            LayerDragonRiderMixin.this.postRender((AdvancedModelBox) (Object) box, stack, 0.0625F);
        }

        @Override
        public void renderPassenger(Entity passenger, float partialTicks, PoseStack stack, MultiBufferSource buffer, int packedLight) {
            LayerDragonRiderMixin.this.renderEntity(passenger, 0, 0, 0, 0.0F, partialTicks, stack, buffer, packedLight);
        }

        @Override
        public void beginRiderRender(Entity passenger) {
            while (ClientProxy.currentDragonRiders.remove(passenger.getUUID())) {
            }
        }

        @Override
        public void endRiderRender(Entity passenger) {
            if (!ClientProxy.currentDragonRiders.contains(passenger.getUUID())) {
                ClientProxy.currentDragonRiders.add(passenger.getUUID());
            }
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
        TabulaModelAccess tabulaModel = (this.render.getModel() instanceof TabulaModel tm)
                ? (TabulaModelAccess) (Object) tm
                : null;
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
