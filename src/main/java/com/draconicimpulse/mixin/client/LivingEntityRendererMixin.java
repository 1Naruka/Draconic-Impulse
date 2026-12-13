package com.draconicimpulse.mixin.client;

import com.draconicimpulse.compat.iaf.IafCompat;
import net.minecraft.world.entity.TamableAnimal;
import com.draconicimpulse.client.DragonClientEffects;
import com.draconicimpulse.client.DragonSacrificeClientHandler;
import com.draconicimpulse.client.ShaderCompat;
import com.draconicimpulse.entity.DragonSacrificeAccess;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<T extends LivingEntity, M extends EntityModel<T>> extends EntityRenderer<T> {
    @Unique
    private TamableAnimal draconicimpulse$sacrificingDragon = null;

    @Unique
    private MultiBufferSource draconicimpulse$sacrificeBuffer = null;

    @Unique
    private float draconicimpulse$sacrificeProgress = 0.0F;

    protected LivingEntityRendererMixin(EntityRendererProvider.Context context) {
        super(context);
    }

    @Inject(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD")
    )
    private void draconicimpulse$captureSacrificeRenderContext(
            T entity,
            float entityYaw,
            float partialTicks,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            CallbackInfo ci
    ) {
        this.draconicimpulse$sacrificingDragon = null;
        this.draconicimpulse$sacrificeBuffer = null;
        this.draconicimpulse$sacrificeProgress = 0.0F;

        if (!DragonClientEffects.isRenderingScreen()
                && IafCompat.asDragonObj(entity) instanceof TamableAnimal dragon
                && dragon instanceof DragonSacrificeAccess sac
                && sac.draconicimpulse$isSacrificing()) {
            float safePartial = Minecraft.getInstance().getPartialTick();
            this.draconicimpulse$sacrificingDragon = dragon;
            this.draconicimpulse$sacrificeBuffer = buffer;
            this.draconicimpulse$sacrificeProgress = sac.draconicimpulse$getInterpolatedSacrificeProgress(safePartial);
        }
    }

    @Inject(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("RETURN")
    )
    private void draconicimpulse$clearSacrificeRenderContext(
            T entity,
            float entityYaw,
            float partialTicks,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            CallbackInfo ci
    ) {
        this.draconicimpulse$sacrificingDragon = null;
        this.draconicimpulse$sacrificeBuffer = null;
        this.draconicimpulse$sacrificeProgress = 0.0F;
    }

    @Inject(
            method = "getRenderType(Lnet/minecraft/world/entity/LivingEntity;ZZZ)Lnet/minecraft/client/renderer/RenderType;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void draconicimpulse$useTranslucentNoDepthForSacrifice(
            T entity,
            boolean bodyVisible,
            boolean translucent,
            boolean glowing,
            CallbackInfoReturnable<RenderType> cir
    ) {
        if (this.draconicimpulse$sacrificingDragon != null && entity == this.draconicimpulse$sacrificingDragon) {
            ResourceLocation tex = this.getTextureLocation(entity);
            cir.setReturnValue(DragonSacrificeClientHandler.getSacrificeBodyRenderType(tex));
        }
    }

    @Redirect(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V"
            )
    )
    @SuppressWarnings("unchecked")
    private void draconicimpulse$fadeSacrificingDragonBody(
            EntityModel<T> model,
            PoseStack poseStack,
            VertexConsumer consumer,
            int packedLight,
            int overlay,
            float r,
            float g,
            float b,
            float a
    ) {
        TamableAnimal dragon = this.draconicimpulse$sacrificingDragon;
        if (dragon == null) {
            model.renderToBuffer(poseStack, consumer, packedLight, overlay, r, g, b, a);
            return;
        }

        float p = this.draconicimpulse$sacrificeProgress;
        if (ShaderCompat.isRenderingShadowPass()) {
            // Shader shadow_entities programs ignore vertex alpha; dissolve quads so cast shadow fades with the dragon
            if (p >= 0.85F) {
                return;
            }
            VertexConsumer shadowBuf = DragonSacrificeClientHandler.wrapShadowDissolveConsumer(consumer, p, dragon.getId() * 31);
            model.renderToBuffer(poseStack, shadowBuf, packedLight, overlay, r, g, b, a);
            return;
        }

        float fadeAlpha = Mth.clamp((float) Math.pow(1.0F - p, 1.15D), 0.0F, 1.0F);
        if (fadeAlpha <= 0.01F) {
            return;
        }

        float[] tint = DragonSacrificeClientHandler.getBodyTint(IafCompat.dragon(dragon).iaf$getDragonKind(), p);
        model.renderToBuffer(poseStack, consumer, packedLight, overlay, r * tint[0], g * tint[1], b * tint[2], a * fadeAlpha);

        if (this.draconicimpulse$sacrificeBuffer != null) {
            float sheenAlpha = Mth.sin(p * Mth.PI) * 0.34F * (1.0F - p * 0.30F);
            if (sheenAlpha > 0.01F) {
                ResourceLocation tex = this.getTextureLocation((T) dragon);
                float[] glow = DragonSacrificeClientHandler.getSheenRgb(IafCompat.dragon(dragon).iaf$getDragonKind());
                VertexConsumer sheenBuf = this.draconicimpulse$sacrificeBuffer.getBuffer(DragonSacrificeClientHandler.getSacrificeSheenRenderType(tex));
                boolean shaderActive = ShaderCompat.isShaderPackActive();
                float sr = shaderActive ? glow[0] * sheenAlpha * 0.45F : glow[0];
                float sg = shaderActive ? glow[1] * sheenAlpha * 0.45F : glow[1];
                float sb = shaderActive ? glow[2] * sheenAlpha * 0.45F : glow[2];
                float sa = shaderActive ? 1.0F : sheenAlpha;

                poseStack.pushPose();
                poseStack.scale(1.002F, 1.002F, 1.002F);
                model.renderToBuffer(poseStack, sheenBuf, LightTexture.FULL_BRIGHT, overlay, sr, sg, sb, sa);
                poseStack.popPose();
            }
        }
    }

    @Redirect(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/Entity;FFFFFF)V"
            )
    )
    @SuppressWarnings("unchecked")
    private void draconicimpulse$fadeSacrificingDragonLayers(
            RenderLayer<T, M> layer,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            Entity entity,
            float limbSwing,
            float limbSwingAmount,
            float partialTicks,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
        TamableAnimal dragon = this.draconicimpulse$sacrificingDragon;
        if (dragon == null || entity != dragon) {
            layer.render(poseStack, buffer, packedLight, (T) entity, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch);
            return;
        }

        String name = layer.getClass().getSimpleName();
        if (name.contains("Rider")) {
            return;
        }

        float p = this.draconicimpulse$sacrificeProgress;
        boolean isEyes = name.contains("Eyes");
        if (ShaderCompat.isRenderingShadowPass()) {
            if (isEyes || p >= 0.85F) {
                return;
            }
            MultiBufferSource wrapped = DragonSacrificeClientHandler.wrapDissolveBuffer(buffer, p, dragon.getId() * 31 + name.hashCode());
            layer.render(poseStack, wrapped, packedLight, (T) entity, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch);
            return;
        }

        float fadeAlpha = Mth.clamp((float) Math.pow(1.0F - p, 1.15D), 0.0F, 1.0F);
        if (fadeAlpha <= 0.01F || (isEyes && fadeAlpha <= 0.08F)) {
            return;
        }

        MultiBufferSource wrapped = isEyes
                ? DragonSacrificeClientHandler.wrapEyesBuffer(buffer, fadeAlpha)
                : DragonSacrificeClientHandler.wrapDissolveBuffer(buffer, p, dragon.getId() * 31 + name.hashCode());
        layer.render(poseStack, wrapped, packedLight, (T) entity, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch);
    }
}
