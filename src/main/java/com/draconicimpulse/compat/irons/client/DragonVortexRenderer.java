package com.draconicimpulse.compat.irons.client;

import com.draconicimpulse.client.DraconicRenderTypes;
import com.draconicimpulse.client.DragonClientEffects;
import com.draconicimpulse.client.DragonPostVfxRenderer;
import com.draconicimpulse.client.ShaderCompat;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.irons.entity.DragonVortexEntity;
import com.draconicimpulse.entity.DragonMath;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.phys.Vec3;

public class DragonVortexRenderer extends EntityRenderer<DragonVortexEntity> {
    private static final int FUNNEL_SIDES = 8;
    private static final int FUNNEL_STACKS = 6;

    public DragonVortexRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
        this.shadowStrength = 0.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(DragonVortexEntity entity) {
        return entity.getElement() == DragonVortexEntity.ELEMENT_ICE
                ? MagicMesh.TEX_VORTEX_ICE
                : MagicMesh.TEX_VORTEX_FIRE;
    }

    @Override
    public void render(
            DragonVortexEntity entity, float entityYaw, float partialTick,
            PoseStack poseStack, MultiBufferSource bufferSource, int packedLight
    ) {
        int duration = Math.max(4, entity.getDuration());
        float age = entity.tickCount + partialTick;
        if (age >= duration) {
            return;
        }

        renderSolidPass(entity, partialTick, duration, age, poseStack, bufferSource, packedLight);

        if (ShaderCompat.isRenderingShadowPass()) {
            return;
        }
        if (DragonClientEffects.isRenderingScreen()) {
            renderEmissivePass(entity, partialTick, duration, age, poseStack, bufferSource);
            return;
        }
        double rx = Mth.lerp(partialTick, entity.xOld, entity.getX());
        double ry = Mth.lerp(partialTick, entity.yOld, entity.getY());
        double rz = Mth.lerp(partialTick, entity.zOld, entity.getZ());
        DragonPostVfxRenderer.enqueue(rx, ry, rz,
                (postPose, postBuffers) -> renderEmissivePass(entity, partialTick, duration, age, postPose, postBuffers));
    }

    private static float computeAlpha(float age, int duration) {
        float inT = Mth.clamp(age / Math.max(1.0F, Math.min(7.0F, duration * 0.25F)), 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / Math.max(1.0F, Math.min(12.0F, duration * 0.30F)), 0.0F, 1.0F);
        return DragonMath.smoothstep(inT) * DragonMath.smoothstep(outT);
    }

    private static void applyFollowOffset(DragonVortexEntity entity, float partialTick, PoseStack poseStack) {
        TamableAnimal followed = entity.resolveFollowedDragon();
        if (followed != null && followed.isAlive() && !followed.isRemoved() && !IafCompat.dragon(followed).iaf$isModelDead()) {
            Vec3 smoothAnchor = entity.computeFollowedAnchor(followed, partialTick);
            double rx = Mth.lerp(partialTick, entity.xOld, entity.getX());
            double ry = Mth.lerp(partialTick, entity.yOld, entity.getY());
            double rz = Mth.lerp(partialTick, entity.zOld, entity.getZ());
            poseStack.translate(smoothAnchor.x - rx, smoothAnchor.y - ry, smoothAnchor.z - rz);
        }
    }

    private static void renderSolidPass(
            DragonVortexEntity entity, float partialTick, int duration, float age,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float inT = Mth.clamp(age / Math.max(1.0F, Math.min(7.0F, duration * 0.25F)), 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / Math.max(1.0F, Math.min(12.0F, duration * 0.30F)), 0.0F, 1.0F);
        float scaleEnv = MagicMesh.easeOutCubic(inT) * DragonMath.smoothstep(outT);
        if (scaleEnv < 0.05F) {
            return;
        }

        float baseR = entity.getBaseRadius() * (0.25F + 0.75F * MagicMesh.easeOutCubic(inT));
        float topR = entity.getTopRadius() * (0.25F + 0.75F * MagicMesh.easeOutCubic(inT));
        float height = entity.getVortexHeight() * (0.20F + 0.80F * MagicMesh.easeOutCubic(inT));
        int style = entity.getStyle();

        poseStack.pushPose();
        try {
            applyFollowOffset(entity, partialTick, poseStack);

            if (style == DragonVortexEntity.STYLE_BLIZZARD_WING) {
                poseStack.translate(0.0D, -height * 0.5D, 0.0D);
                int iceLight = LightTexture.pack(Math.max(12, LightTexture.block(packedLight)), Math.max(12, LightTexture.sky(packedLight)));
                VertexConsumer iceBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(MagicMesh.TEX_ICE_CRYSTAL));
                VertexConsumer chunkBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(MagicMesh.TEX_GLACIER_CHUNK));
                int crystalCount = 12;
                for (int i = 0; i < crystalCount; i++) {
                    float hFrac = ((i + 0.5F) / crystalCount + 0.07F * Mth.sin(age * 0.14F + i)) % 1.0F;
                    float y = hFrac * height;
                    float rOrb = Mth.lerp(hFrac, baseR * 0.84F, topR * 1.08F) * (0.90F + 0.14F * Mth.cos(i * 1.9F));
                    float dir = (i % 2 == 0) ? 1.0F : -1.0F;
                    float ang = age * dir * (0.28F + 0.04F * (i % 3)) + i * 1.7F;

                    poseStack.pushPose();
                    poseStack.translate(Mth.cos(ang) * rOrb, y, Mth.sin(ang) * rOrb);
                    poseStack.mulPose(Axis.YP.rotationDegrees(-ang * Mth.RAD_TO_DEG + 90.0F));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(age * 16.0F * dir + i * 35.0F));
                    poseStack.mulPose(Axis.XP.rotationDegrees(32.0F + (i % 4) * 12.0F));
                    float len = Math.max(0.42F, baseR * 0.11F) * scaleEnv;
                    if (i % 3 == 0) {
                        MagicMesh.emitFacetedIceSlab(poseStack, chunkBuf, len * 0.34F, len * 0.38F, len * 0.30F, len * 0.06F,
                                0.92F, 0.98F, 1.00F, iceLight);
                    } else {
                        MagicMesh.emitCrystalShardY(poseStack, iceBuf, len, len * 0.34F,
                                0.92F, 0.99F, 1.00F, 1.0F, true, iceLight);
                    }
                    poseStack.popPose();
                }
            } else if (style == DragonVortexEntity.STYLE_THERMAL_UPDRAFT) {
                float yShift = Mth.clamp(age / 14.0F, 0.0F, 1.0F) * height * 0.14F;
                poseStack.translate(0.0D, yShift, 0.0D);
                ResourceLocation shellTex = MagicMesh.frame(MagicMesh.TEX_FIRE_SHELL, age, 2.0F, 0);
                VertexConsumer fireBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(shellTex));
                for (int i = 0; i < 6; i++) {
                    float cycle = ((age * 0.065F) + i / 6.0F) % 1.0F;
                    float y = cycle * height;
                    float rOrb = Mth.lerp(cycle, baseR * 0.95F, topR * 0.78F);
                    float ang = age * 0.38F + i * (Mth.TWO_PI / 6.0F) + cycle * 4.2F;
                    float sz = Math.max(0.18F, baseR * 0.09F) * Mth.sin(cycle * Mth.PI) * scaleEnv;
                    if (sz <= 0.03F) {
                        continue;
                    }
                    poseStack.pushPose();
                    poseStack.translate(Mth.cos(ang) * rOrb, y, Mth.sin(ang) * rOrb);
                    poseStack.mulPose(Axis.YP.rotationDegrees(age * 16.0F + i * 55.0F));
                    poseStack.mulPose(Axis.XP.rotationDegrees(age * 12.0F));
                    MagicMesh.emitUvBox(poseStack, fireBuf, sz, sz * 1.35F, sz,
                            true, 1.00F, 0.84F, 0.54F, 1.0F, false, true, LightTexture.FULL_BRIGHT);
                    poseStack.popPose();
                }
            } else if (style == DragonVortexEntity.STYLE_FLAME_CYCLONE) {
                ResourceLocation shellTex = MagicMesh.frame(MagicMesh.TEX_FIRE_SHELL, age, 1.8F, 0);
                VertexConsumer fireBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(shellTex));
                VertexConsumer magmaBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(MagicMesh.TEX_MAGMA_METEOR));
                int emberCount = 6;
                for (int i = 0; i < emberCount; i++) {
                    float cycle = ((age * 0.060F) + i / (float) emberCount) % 1.0F;
                    float y = cycle * height;
                    float rOrb = Mth.lerp((float) Math.pow(cycle, 0.85D), baseR * 0.75F, topR * 1.05F);
                    float ang = age * 0.42F + i * (Mth.TWO_PI / emberCount) + cycle * 6.0F;
                    float sz = Math.max(0.12F, baseR * 0.095F) * Mth.sin(cycle * Mth.PI) * scaleEnv;
                    if (sz <= 0.03F) {
                        continue;
                    }
                    poseStack.pushPose();
                    poseStack.translate(Mth.cos(ang) * rOrb, y, Mth.sin(ang) * rOrb);
                    poseStack.mulPose(Axis.YP.rotationDegrees(age * 20.0F + i * 53.0F));
                    poseStack.mulPose(Axis.XP.rotationDegrees(age * 15.0F + i * 29.0F));
                    MagicMesh.emitUvBox(poseStack, (i & 1) == 0 ? magmaBuf : fireBuf, sz, sz, sz,
                            false, 1.00F, 0.86F, 0.58F, 1.0F, false, true, LightTexture.FULL_BRIGHT);
                    poseStack.popPose();
                }
            } else {
                VertexConsumer magmaBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(MagicMesh.TEX_MAGMA_METEOR));
                int emberCount = 8;
                for (int i = 0; i < emberCount; i++) {
                    float cycle = ((age * 0.044F) + i / (float) emberCount) % 1.0F;
                    float y = cycle * height;
                    float rOrb = Mth.lerp((float) Math.pow(cycle, 0.82D), baseR * 0.82F, topR * 1.14F);
                    float ang = age * 0.34F + i * 2.1F + cycle * 7.2F;
                    float sz = Math.max(0.18F, baseR * 0.11F) * Mth.sin(cycle * Mth.PI) * scaleEnv;
                    if (sz <= 0.03F) {
                        continue;
                    }
                    poseStack.pushPose();
                    poseStack.translate(Mth.cos(ang) * rOrb, y, Mth.sin(ang) * rOrb);
                    poseStack.mulPose(Axis.YP.rotationDegrees(age * 18.0F + i * 47.0F));
                    poseStack.mulPose(Axis.XP.rotationDegrees(age * 13.0F + i * 31.0F));
                    MagicMesh.emitUvBox(poseStack, magmaBuf, sz, sz, sz,
                            false, 1.00F, 0.86F, 0.62F, 1.0F, false, true, LightTexture.FULL_BRIGHT);
                    poseStack.popPose();
                }
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static void renderEmissivePass(
            DragonVortexEntity entity, float partialTick, int duration, float age,
            PoseStack poseStack, MultiBufferSource bufferSource
    ) {
        float alpha = computeAlpha(age, duration);
        if (alpha < 0.008F) {
            return;
        }

        float inT = Mth.clamp(age / Math.max(1.0F, Math.min(7.0F, duration * 0.25F)), 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / Math.max(1.0F, Math.min(12.0F, duration * 0.30F)), 0.0F, 1.0F);
        float grow = 0.25F + 0.75F * MagicMesh.easeOutCubic(inT);
        float shrinkOut = 0.65F + 0.35F * DragonMath.smoothstep(outT);
        float baseR = entity.getBaseRadius() * grow * shrinkOut;
        float topR = entity.getTopRadius() * grow * shrinkOut;
        float height = entity.getVortexHeight() * (0.20F + 0.80F * MagicMesh.easeOutCubic(inT));

        poseStack.pushPose();
        try {
            applyFollowOffset(entity, partialTick, poseStack);

            switch (entity.getStyle()) {
                case DragonVortexEntity.STYLE_BLIZZARD_WING ->
                        renderBlizzardVortex(poseStack, bufferSource, baseR, topR, height, age, alpha);
                case DragonVortexEntity.STYLE_THERMAL_UPDRAFT ->
                        renderThermalUpdraft(poseStack, bufferSource, baseR, topR, height, age, alpha);
                case DragonVortexEntity.STYLE_FLAME_CYCLONE ->
                        renderFlameCyclone(poseStack, bufferSource, baseR, topR, height, age, alpha);
                default ->
                        renderFlameVortex(poseStack, bufferSource, entity.getElement(), baseR, topR, height, age, alpha);
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static void renderFlameVortex(
            PoseStack poseStack, MultiBufferSource buffers, int element,
            float baseR, float topR, float height, float age, float alpha
    ) {
        boolean ice = element == DragonVortexEntity.ELEMENT_ICE;
        ResourceLocation tex = ice ? MagicMesh.TEX_VORTEX_ICE : MagicMesh.TEX_VORTEX_FIRE;
        float[] coreRgb = MagicMesh.getCoreRgb(element);
        float[] primaryRgb = MagicMesh.getPrimaryRgb(element);
        float[] accentRgb = MagicMesh.getAccentRgb(element);

        VertexConsumer circleBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(ice ? MagicMesh.TEX_CIRCLE_ICE : MagicMesh.TEX_CIRCLE_FIRE));
        MagicMesh.emitFlatXZ(poseStack, circleBuf, baseR * 1.18F, 0.08F, age * 4.5F,
                ice ? primaryRgb[0] : 1.00F, ice ? primaryRgb[1] : 0.86F, ice ? primaryRgb[2] : 0.58F, alpha * 0.78F);

        VertexConsumer ringBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_RING_SHOCKWAVE));
        for (int i = 0; i < 2; i++) {
            float cyc = ((age * 0.055F) + i * 0.5F) % 1.0F;
            float rRing = Mth.lerp(cyc, baseR * 0.92F, topR * 1.15F);
            float yRing = 0.3F + cyc * height * 0.88F;
            float ra = Mth.sin(cyc * Mth.PI) * alpha * 0.72F;
            MagicMesh.emitFlatXZ(poseStack, ringBuf, rRing, yRing, age * (i == 0 ? 7.5F : -8.5F),
                    accentRgb[0], accentRgb[1], accentRgb[2], ra);
        }

        VertexConsumer funnelBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(tex));
        float swayAmp = Math.min(0.75F, topR * 0.12F);

        emitTwistedFunnel(
                poseStack, funnelBuf,
                baseR * 0.34F, topR * 0.44F, height * 0.95F,
                0.78F, swayAmp * 0.55F,
                age * 16.5F, 2.2F * Mth.TWO_PI, -age * 0.145F, 2.2F,
                ice ? coreRgb[0] : 1.00F, ice ? coreRgb[1] : 0.88F, ice ? coreRgb[2] : 0.54F, alpha * 0.66F, false
        );

        emitTwistedFunnel(
                poseStack, funnelBuf,
                baseR * 0.76F, topR * 0.92F, height,
                0.84F, swayAmp * 0.88F,
                age * 10.5F, 1.7F * Mth.TWO_PI, -age * 0.105F, 1.9F,
                ice ? primaryRgb[0] : 1.00F, ice ? primaryRgb[1] : 0.74F, ice ? primaryRgb[2] : 0.38F, alpha * (ice ? 0.56F : 0.58F), true
        );

        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        for (int i = 0; i < 3; i++) {
            float phase = age * 0.24F + i * (Mth.TWO_PI / 3.0F);
            MagicMesh.emitHelicalRibbonZ(
                    poseStack, funnelBuf,
                    0.25F, height * 1.02F,
                    baseR * 1.06F, topR * 1.22F,
                    Math.max(0.32F, baseR * 0.24F),
                    1.65F, phase, 14, -age * 0.16F,
                    ice ? accentRgb[0] : 1.00F, ice ? accentRgb[1] : 0.82F, ice ? accentRgb[2] : 0.48F, alpha * 0.72F
            );
        }
        poseStack.popPose();
    }

    private static void renderFlameCyclone(
            PoseStack poseStack, MultiBufferSource buffers,
            float baseR, float topR, float height, float age, float alpha
    ) {
        VertexConsumer circleBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_CIRCLE_FIRE));
        MagicMesh.emitFlatXZ(poseStack, circleBuf, baseR * 1.22F, 0.08F, age * 8.0F,
                1.00F, 0.84F, 0.54F, alpha * 0.76F);

        VertexConsumer ringBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_RING_SHOCKWAVE));
        for (int i = 0; i < 2; i++) {
            float cyc = ((age * 0.075F) + i * 0.5F) % 1.0F;
            float rRing = Mth.lerp(cyc, baseR * 0.85F, topR * 1.08F);
            float yRing = 0.22F + cyc * height * 0.86F;
            float ra = Mth.sin(cyc * Mth.PI) * alpha * 0.70F;
            MagicMesh.emitFlatXZ(poseStack, ringBuf, rRing, yRing, age * (i == 0 ? 11.0F : -12.0F),
                    1.00F, i == 0 ? 0.68F : 0.44F, i == 0 ? 0.18F : 0.08F, ra);
        }

        VertexConsumer ribbonBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_VORTEX_FIRE));
        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        for (int i = 0; i < 4; i++) {
            boolean inner = (i & 1) == 0;
            float phase = age * (inner ? 0.36F : 0.26F) + i * Mth.HALF_PI;
            float r0 = inner ? baseR * 0.52F : baseR * 0.98F;
            float r1 = inner ? topR * 0.62F : topR * 1.12F;
            float hw = Math.max(0.24F, baseR * (inner ? 0.20F : 0.26F));
            float turns = inner ? 1.85F : 1.45F;
            MagicMesh.emitHelicalRibbonZ(
                    poseStack, ribbonBuf,
                    0.15F, height * (inner ? 0.96F : 1.04F),
                    r0, r1, hw, turns, phase, 14, -age * 0.22F,
                    1.00F, inner ? 0.88F : 0.74F, inner ? 0.54F : 0.36F, alpha * (inner ? 0.76F : 0.66F)
            );
        }
        poseStack.popPose();
    }

    private static void renderBlizzardVortex(
            PoseStack poseStack, MultiBufferSource buffers,
            float baseR, float topR, float height, float age, float alpha
    ) {
        VertexConsumer windBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_VORTEX_ICE));
        VertexConsumer slashBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_SLASH_ARC));
        VertexConsumer circleBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_CIRCLE_ICE));
        float halfH = height * 0.5F;

        poseStack.pushPose();
        poseStack.translate(0.0D, -halfH, 0.0D);

        MagicMesh.emitFlatXZ(poseStack, circleBuf, baseR * 1.05F, 0.15F, -age * 3.8F,
                0.42F, 0.88F, 1.00F, alpha * 0.65F);

        emitHourglassVortex(
                poseStack, windBuf,
                baseR * 0.82F, topR * 0.88F, height * 0.94F,
                age * 12.5F, 1.5F * Mth.TWO_PI, -age * 0.10F, 1.8F,
                0.68F, 0.94F, 1.00F, alpha * 0.48F
        );

        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        for (int i = 0; i < 3; i++) {
            float phase = age * 0.28F + i * (Mth.TWO_PI / 3.0F);
            MagicMesh.emitHelicalRibbonZ(
                    poseStack, windBuf,
                    0.2F, height - 0.2F,
                    baseR * 1.04F, topR * 1.12F,
                    Math.max(0.36F, baseR * 0.14F),
                    1.35F, phase, 14, -age * 0.14F,
                    0.85F, 0.98F, 1.00F, alpha * 0.64F
            );
        }
        poseStack.popPose();

        for (int i = 0; i < 3; i++) {
            float ySlice = height * (0.22F + i * 0.28F);
            float rSlice = Mth.lerp(i * 0.35F, baseR * 1.06F, topR * 1.12F);
            poseStack.pushPose();
            poseStack.translate(0.0D, ySlice, 0.0D);
            poseStack.mulPose(Axis.YP.rotationDegrees(age * (i % 2 == 0 ? 15.0F : -18.0F) + i * 120.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees((i - 1) * 14.0F));
            MagicMesh.emitCrescentSlash(poseStack, slashBuf, rSlice, Math.max(0.45F, rSlice * 0.28F), 0.0F,
                    0.82F, 0.98F, 1.00F, alpha * 0.72F);
            poseStack.popPose();
        }

        poseStack.popPose();
    }

    private static void renderThermalUpdraft(
            PoseStack poseStack, MultiBufferSource buffers,
            float baseR, float topR, float height, float age, float alpha
    ) {
        VertexConsumer fireBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_VORTEX_FIRE));
        VertexConsumer ringBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_RING_SHOCKWAVE));
        VertexConsumer circleBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_CIRCLE_FIRE));

        float yShift = Mth.clamp(age / 14.0F, 0.0F, 1.0F) * height * 0.14F;

        poseStack.pushPose();
        poseStack.translate(0.0D, yShift, 0.0D);

        MagicMesh.emitFlatXZ(poseStack, circleBuf, baseR * 1.25F, 0.12F, age * 6.0F,
                1.00F, 0.84F, 0.54F, alpha * 0.76F);

        for (int i = 0; i < 4; i++) {
            float cyc = ((age * 0.085F) + i * 0.25F) % 1.0F;
            float ry = cyc * height;
            float rr = Mth.lerp(cyc, baseR * 1.18F, topR * 0.88F);
            float ra = Mth.sin(cyc * Mth.PI) * alpha * 0.72F;
            MagicMesh.emitFlatXZ(poseStack, ringBuf, rr, ry, age * (i % 2 == 0 ? 11.0F : -12.0F),
                    1.00F, i % 2 == 0 ? 0.68F : 0.44F, i % 2 == 0 ? 0.18F : 0.08F, ra);
        }

        emitTwistedFunnel(
                poseStack, fireBuf,
                baseR * 0.56F, topR * 0.40F, height,
                0.70F, 0.16F,
                age * 18.0F, 2.0F * Mth.TWO_PI, -age * 0.20F, 2.4F,
                1.00F, 0.88F, 0.54F, alpha * 0.68F, false
        );

        emitTwistedFunnel(
                poseStack, fireBuf,
                baseR * 1.04F, topR * 0.80F, height * 1.04F,
                0.65F, 0.20F,
                age * 12.0F, 1.6F * Mth.TWO_PI, -age * 0.15F, 1.9F,
                1.00F, 0.74F, 0.38F, alpha * 0.58F, true
        );

        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        for (int i = 0; i < 3; i++) {
            float phase = age * 0.32F + i * (Mth.TWO_PI / 3.0F);
            MagicMesh.emitHelicalRibbonZ(
                    poseStack, fireBuf,
                    0.0F, height * 1.06F,
                    baseR * 1.16F, topR * 0.92F,
                    Math.max(0.32F, baseR * 0.18F),
                    1.75F, phase, 14, -age * 0.22F,
                    1.00F, 0.82F, 0.48F, alpha * 0.70F
            );
        }
        poseStack.popPose();

        poseStack.popPose();
    }

    private static void emitTwistedFunnel(
            PoseStack poseStack, VertexConsumer buf,
            float baseRadius, float topRadius, float height,
            float flarePower, float swayAmp, float spinDeg,
            float totalTwistRad, float vScroll, float vTile,
            float r, float g, float b, float a, boolean doubleSided
    ) {
        if (a <= 0.008F || height <= 0.1F) {
            return;
        }
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(spinDeg));

        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f nm = pose.normal();

        for (int stack = 0; stack < FUNNEL_STACKS; stack++) {
            float h0 = (float) stack / FUNNEL_STACKS;
            float h1 = (float) (stack + 1) / FUNNEL_STACKS;
            float y0 = h0 * height;
            float y1 = h1 * height;
            float r0 = Mth.lerp((float) Math.pow(h0, flarePower), baseRadius, topRadius);
            float r1 = Mth.lerp((float) Math.pow(h1, flarePower), baseRadius, topRadius);
            float tw0 = h0 * totalTwistRad;
            float tw1 = h1 * totalTwistRad;
            float sx0 = Mth.sin(h0 * Mth.PI * 1.5F) * swayAmp * h0;
            float sz0 = Mth.cos(h0 * Mth.PI * 1.5F) * swayAmp * h0 * 0.65F;
            float sx1 = Mth.sin(h1 * Mth.PI * 1.5F) * swayAmp * h1;
            float sz1 = Mth.cos(h1 * Mth.PI * 1.5F) * swayAmp * h1 * 0.65F;

            float edgeFade0 = Mth.clamp(h0 * 4.5F, 0.16F, 1.0F) * Mth.clamp((1.0F - h0) * 4.2F, 0.08F, 1.0F);
            float edgeFade1 = Mth.clamp(h1 * 4.5F, 0.16F, 1.0F) * Mth.clamp((1.0F - h1) * 4.2F, 0.08F, 1.0F);
            float bandAlpha = a * 0.5F * (edgeFade0 + edgeFade1);
            float v0 = h0 * vTile + vScroll;
            float v1 = h1 * vTile + vScroll;

            for (int seg = 0; seg < FUNNEL_SIDES; seg++) {
                float u0 = (float) seg / FUNNEL_SIDES;
                float u1 = (float) (seg + 1) / FUNNEL_SIDES;
                float a00 = u0 * Mth.TWO_PI + tw0;
                float a10 = u1 * Mth.TWO_PI + tw0;
                float a01 = u0 * Mth.TWO_PI + tw1;
                float a11 = u1 * Mth.TWO_PI + tw1;

                MagicMesh.emitQuad(
                        buf, mat, nm,
                        sx0 + Mth.cos(a00) * r0, y0, sz0 + Mth.sin(a00) * r0, u0 * 2.0F, v0,
                        sx1 + Mth.cos(a01) * r1, y1, sz1 + Mth.sin(a01) * r1, u0 * 2.0F, v1,
                        sx1 + Mth.cos(a11) * r1, y1, sz1 + Mth.sin(a11) * r1, u1 * 2.0F, v1,
                        sx0 + Mth.cos(a10) * r0, y0, sz0 + Mth.sin(a10) * r0, u1 * 2.0F, v0,
                        r, g, b, bandAlpha, doubleSided
                );
            }
        }
        poseStack.popPose();
    }

    private static void emitHourglassVortex(
            PoseStack poseStack, VertexConsumer buf,
            float baseRadius, float topRadius, float height,
            float spinDeg, float totalTwistRad, float vScroll, float vTile,
            float r, float g, float b, float a
    ) {
        if (a <= 0.008F || height <= 0.1F) {
            return;
        }
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(spinDeg));

        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f nm = pose.normal();

        for (int stack = 0; stack < FUNNEL_STACKS; stack++) {
            float h0 = (float) stack / FUNNEL_STACKS;
            float h1 = (float) (stack + 1) / FUNNEL_STACKS;
            float y0 = h0 * height;
            float y1 = h1 * height;
            float r0 = Mth.lerp(h0, baseRadius, topRadius) * (0.86F + 0.22F * Mth.sin(h0 * Mth.PI));
            float r1 = Mth.lerp(h1, baseRadius, topRadius) * (0.86F + 0.22F * Mth.sin(h1 * Mth.PI));
            float tw0 = h0 * totalTwistRad;
            float tw1 = h1 * totalTwistRad;
            float bandAlpha = a * Mth.clamp(0.18F + 0.82F * 0.5F * (Mth.sin(h0 * Mth.PI) + Mth.sin(h1 * Mth.PI)), 0.05F, 1.0F);
            float v0 = h0 * vTile + vScroll;
            float v1 = h1 * vTile + vScroll;

            for (int seg = 0; seg < FUNNEL_SIDES; seg++) {
                float u0 = (float) seg / FUNNEL_SIDES;
                float u1 = (float) (seg + 1) / FUNNEL_SIDES;
                float a00 = u0 * Mth.TWO_PI + tw0;
                float a10 = u1 * Mth.TWO_PI + tw0;
                float a01 = u0 * Mth.TWO_PI + tw1;
                float a11 = u1 * Mth.TWO_PI + tw1;

                MagicMesh.emitQuad(
                        buf, mat, nm,
                        Mth.cos(a00) * r0, y0, Mth.sin(a00) * r0, u0 * 2.0F, v0,
                        Mth.cos(a01) * r1, y1, Mth.sin(a01) * r1, u0 * 2.0F, v1,
                        Mth.cos(a11) * r1, y1, Mth.sin(a11) * r1, u1 * 2.0F, v1,
                        Mth.cos(a10) * r0, y0, Mth.sin(a10) * r0, u1 * 2.0F, v0,
                        r, g, b, bandAlpha, true
                );
            }
        }
        poseStack.popPose();
    }
}
