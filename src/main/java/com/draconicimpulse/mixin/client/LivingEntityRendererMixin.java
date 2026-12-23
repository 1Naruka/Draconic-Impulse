package com.draconicimpulse.mixin.client;

import com.draconicimpulse.client.DragonClientEffects;
import com.draconicimpulse.client.DragonSacrificeClientHandler;
import com.draconicimpulse.client.ShaderCompat;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.DragonSacrificeAccess;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<T extends LivingEntity, M extends EntityModel<T>> extends EntityRenderer<T> {
    @Shadow
    protected M model;

    @Shadow
    protected abstract float getWhiteOverlayProgress(T entity, float partialTicks);

    @Unique
    private TamableAnimal draconicimpulse$sacrificingDragon = null;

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
        this.draconicimpulse$sacrificeProgress = 0.0F;

        if (!DragonClientEffects.isRenderingScreen()
                && IafCompat.asDragonObj(entity) instanceof TamableAnimal dragon
                && dragon instanceof DragonSacrificeAccess sac
                && sac.draconicimpulse$isSacrificing()) {
            float safePartial = Minecraft.getInstance().getPartialTick();
            this.draconicimpulse$sacrificingDragon = dragon;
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
            float p = this.draconicimpulse$sacrificeProgress;
            if (ShaderCompat.isRenderingShadowPass()) {
                if (p >= 0.85F) {
                    cir.setReturnValue(null);
                    return;
                }
            } else {
                float fadeAlpha = Mth.clamp((float) Math.pow(1.0F - p, 1.15D), 0.0F, 1.0F);
                if (fadeAlpha <= 0.01F) {
                    cir.setReturnValue(null);
                    return;
                }
            }
            ResourceLocation tex = this.getTextureLocation(entity);
            cir.setReturnValue(DragonSacrificeClientHandler.getSacrificeBodyRenderType(tex));
        }
    }

    @ModifyVariable(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("STORE")
    )
    private VertexConsumer draconicimpulse$fadeSacrificingDragonBody(VertexConsumer consumer) {
        TamableAnimal dragon = this.draconicimpulse$sacrificingDragon;
        if (dragon == null) {
            return consumer;
        }
        float p = this.draconicimpulse$sacrificeProgress;
        if (ShaderCompat.isRenderingShadowPass()) {
            return DragonSacrificeClientHandler.wrapShadowDissolveConsumer(consumer, p, dragon.getId() * 31);
        }
        float fadeAlpha = Mth.clamp((float) Math.pow(1.0F - p, 1.15D), 0.0F, 1.0F);
        float[] tint = DragonSacrificeClientHandler.getBodyTint(IafCompat.dragon(dragon).iaf$getDragonKind(), p);
        return DragonSacrificeClientHandler.wrapTintFadeConsumer(consumer, tint[0], tint[1], tint[2], fadeAlpha);
    }

    @Inject(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/LivingEntity;isSpectator()Z"
            )
    )
    private void draconicimpulse$renderSacrificeSheen(
            T entity,
            float entityYaw,
            float partialTicks,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            CallbackInfo ci
    ) {
        TamableAnimal dragon = this.draconicimpulse$sacrificingDragon;
        if (dragon == null || entity != dragon || ShaderCompat.isRenderingShadowPass()) {
            return;
        }
        float p = this.draconicimpulse$sacrificeProgress;
        float fadeAlpha = Mth.clamp((float) Math.pow(1.0F - p, 1.15D), 0.0F, 1.0F);
        if (fadeAlpha <= 0.01F) {
            return;
        }
        float sheenAlpha = Mth.sin(p * Mth.PI) * 0.34F * (1.0F - p * 0.30F);
        if (sheenAlpha <= 0.01F) {
            return;
        }
        ResourceLocation tex = this.getTextureLocation(entity);
        float[] glow = DragonSacrificeClientHandler.getSheenRgb(IafCompat.dragon(dragon).iaf$getDragonKind());
        VertexConsumer sheenBuf = buffer.getBuffer(DragonSacrificeClientHandler.getSacrificeSheenRenderType(tex));
        boolean shaderActive = ShaderCompat.isShaderPackActive();
        float sr = shaderActive ? glow[0] * sheenAlpha * 0.45F : glow[0];
        float sg = shaderActive ? glow[1] * sheenAlpha * 0.45F : glow[1];
        float sb = shaderActive ? glow[2] * sheenAlpha * 0.45F : glow[2];
        float sa = shaderActive ? 1.0F : sheenAlpha;
        int overlay = LivingEntityRenderer.getOverlayCoords(entity, this.getWhiteOverlayProgress(entity, partialTicks));

        poseStack.pushPose();
        poseStack.scale(1.002F, 1.002F, 1.002F);
        this.model.renderToBuffer(poseStack, sheenBuf, LightTexture.FULL_BRIGHT, overlay, sr, sg, sb, sa);
        poseStack.popPose();
    }

    @ModifyVariable(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("STORE")
    )
    @SuppressWarnings("unchecked")
    private RenderLayer<T, M> draconicimpulse$fadeSacrificingDragonLayers(RenderLayer<T, M> layer) {
        TamableAnimal dragon = this.draconicimpulse$sacrificingDragon;
        if (dragon == null) {
            return layer;
        }
        float p = this.draconicimpulse$sacrificeProgress;
        return new RenderLayer<T, M>((RenderLayerParent<T, M>) (Object) this) {
            @Override
            public void render(
                    PoseStack poseStack,
                    MultiBufferSource buffer,
                    int packedLight,
                    T entity,
                    float limbSwing,
                    float limbSwingAmount,
                    float partialTicks,
                    float ageInTicks,
                    float netHeadYaw,
                    float headPitch
            ) {
                if (entity != dragon) {
                    layer.render(poseStack, buffer, packedLight, entity, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch);
                    return;
                }
                String name = layer.getClass().getSimpleName();
                if (name.contains("Rider")) {
                    return;
                }
                boolean isEyes = name.contains("Eyes");
                if (ShaderCompat.isRenderingShadowPass()) {
                    if (isEyes || p >= 0.85F) {
                        return;
                    }
                    MultiBufferSource wrapped = DragonSacrificeClientHandler.wrapDissolveBuffer(buffer, p, dragon.getId() * 31 + name.hashCode());
                    layer.render(poseStack, wrapped, packedLight, entity, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch);
                    return;
                }
                float fadeAlpha = Mth.clamp((float) Math.pow(1.0F - p, 1.15D), 0.0F, 1.0F);
                if (fadeAlpha <= 0.01F || (isEyes && fadeAlpha <= 0.08F)) {
                    return;
                }
                MultiBufferSource wrapped = isEyes
                        ? DragonSacrificeClientHandler.wrapEyesBuffer(buffer, fadeAlpha)
                        : DragonSacrificeClientHandler.wrapDissolveBuffer(buffer, p, dragon.getId() * 31 + name.hashCode());
                layer.render(poseStack, wrapped, packedLight, entity, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch);
            }
        };
    }
}
