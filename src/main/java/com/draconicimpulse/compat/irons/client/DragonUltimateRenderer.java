package com.draconicimpulse.compat.irons.client;

import com.draconicimpulse.client.DraconicRenderTypes;
import com.draconicimpulse.client.DragonClientEffects;
import com.draconicimpulse.client.DragonPostVfxRenderer;
import com.draconicimpulse.client.ShaderCompat;
import com.draconicimpulse.compat.irons.entity.DragonUltimateEntity;
import com.draconicimpulse.entity.DragonMath;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class DragonUltimateRenderer extends EntityRenderer<DragonUltimateEntity> {
    public DragonUltimateRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
        this.shadowStrength = 0.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(DragonUltimateEntity entity) {
        return switch (entity.getElement()) {
            case DragonUltimateEntity.ELEMENT_ICE -> MagicMesh.TEX_CIRCLE_ICE;
            case DragonUltimateEntity.ELEMENT_LIGHTNING -> MagicMesh.TEX_CIRCLE_LIGHTNING;
            default -> MagicMesh.TEX_CIRCLE_FIRE;
        };
    }

    @Override
    public void render(
            DragonUltimateEntity entity, float entityYaw, float partialTick,
            PoseStack poseStack, MultiBufferSource bufferSource, int packedLight
    ) {
        int duration = entity.getDuration();
        float age = entity.tickCount + partialTick;
        if (age >= duration) {
            return;
        }

        renderSolidPass(entity, age, duration, poseStack, bufferSource, packedLight);

        if (ShaderCompat.isRenderingShadowPass()) {
            return;
        }
        if (DragonClientEffects.isRenderingScreen()) {
            renderEmissivePass(entity, age, duration, poseStack, bufferSource);
            return;
        }
        double rx = Mth.lerp(partialTick, entity.xOld, entity.getX());
        double ry = Mth.lerp(partialTick, entity.yOld, entity.getY());
        double rz = Mth.lerp(partialTick, entity.zOld, entity.getZ());
        DragonPostVfxRenderer.enqueue(rx, ry, rz,
                (postPose, postBuffers) -> renderEmissivePass(entity, age, duration, postPose, postBuffers));
    }

    private static void renderSolidPass(
            DragonUltimateEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        switch (entity.getElement()) {
            case DragonUltimateEntity.ELEMENT_ICE ->
                    renderEternalWinterSolid(entity, age, duration, poseStack, buffers, packedLight);
            case DragonUltimateEntity.ELEMENT_LIGHTNING ->
                    renderHeavensRuinSolid(entity, age, poseStack, buffers);
            default ->
                    renderSupernovaSolid(entity, age, poseStack, buffers);
        }
    }

    private static void renderEmissivePass(
            DragonUltimateEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers
    ) {
        switch (entity.getElement()) {
            case DragonUltimateEntity.ELEMENT_ICE ->
                    renderEternalWinterVfx(entity, age, duration, poseStack, buffers);
            case DragonUltimateEntity.ELEMENT_LIGHTNING ->
                    renderHeavensRuinVfx(entity, age, duration, poseStack, buffers);
            default ->
                    renderSupernovaVfx(entity, age, duration, poseStack, buffers);
        }
    }

    private static void renderSupernovaSolid(
            DragonUltimateEntity entity, float age, PoseStack poseStack, MultiBufferSource buffers
    ) {
        if (age >= 63.0F) {
            return;
        }
        float rScale = Mth.clamp(entity.getRadius() / 45.0F, 1.0F, 2.2F);
        float chargeT = Mth.clamp(age / 60.0F, 0.0F, 1.0F);
        float pinchT = Mth.clamp((age - 51.0F) / 9.0F, 0.0F, 1.0F);
        float starGrow = MagicMesh.easeOutCubic(Mth.clamp(age / 48.0F, 0.0F, 1.0F));
        float starR = Mth.lerp(pinchT, (0.55F + 4.4F * starGrow) * rScale, 1.9F * rScale);
        float jitter = chargeT * 0.22F;

        poseStack.pushPose();
        poseStack.translate(
                entity.getFocalX() + Mth.sin(age * 5.7F) * jitter,
                entity.getFocalY() + Mth.cos(age * 6.3F) * jitter,
                entity.getFocalZ() + Mth.sin(age * 4.9F + 1.2F) * jitter
        );

        ResourceLocation coreTex = MagicMesh.frame(MagicMesh.TEX_IMPLOSION_CORE, age, 2.0F, 0);
        VertexConsumer coreBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(coreTex));
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(age * (6.0F + 16.0F * chargeT)));
        poseStack.mulPose(Axis.XP.rotationDegrees(age * (4.5F + 12.0F * chargeT)));
        MagicMesh.emitUvBox(poseStack, coreBuf, starR * 0.46F, starR * 0.46F, starR * 0.46F,
                false, 1.00F, 0.88F, 0.52F, 1.0F, false, true, LightTexture.FULL_BRIGHT);
        poseStack.popPose();

        ResourceLocation shellTex = MagicMesh.frame(MagicMesh.TEX_FIRE_SHELL, age, 2.0F, 1);
        VertexConsumer shellBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(shellTex));
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-age * (5.0F + 11.0F * chargeT)));
        poseStack.mulPose(Axis.ZP.rotationDegrees(age * 8.0F));
        MagicMesh.emitUvBox(poseStack, shellBuf, starR * 0.78F, starR * 0.78F, starR * 0.78F,
                false, 1.00F, 0.80F, 0.46F, 1.0F, false, true, LightTexture.FULL_BRIGHT);
        poseStack.popPose();

        VertexConsumer magmaBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(MagicMesh.TEX_MAGMA_METEOR));
        for (int i = 0; i < 6; i++) {
            float ang = age * (0.14F + 0.12F * chargeT) + (Mth.TWO_PI * i) / 6.0F;
            float dist = starR * (1.85F - 0.55F * pinchT);
            float sz = starR * 0.22F;
            poseStack.pushPose();
            poseStack.translate(Mth.cos(ang) * dist, Mth.sin(ang * 2.0F) * starR * 0.55F, Mth.sin(ang) * dist);
            poseStack.mulPose(Axis.YP.rotationDegrees(age * 16.0F + i * 50.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(age * 11.0F));
            MagicMesh.emitUvBox(poseStack, magmaBuf, sz, sz * 0.9F, sz * 1.1F,
                    true, 1.00F, 0.90F, 0.80F, 1.0F, false, true, LightTexture.FULL_BRIGHT);
            poseStack.popPose();
        }

        poseStack.popPose();
    }

    private static void renderSupernovaVfx(
            DragonUltimateEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers
    ) {
        float radius = entity.getRadius();
        float rScale = Mth.clamp(radius / 45.0F, 1.0F, 2.2F);
        float skyH = entity.getSkyHeight();
        float sx = entity.getFocalX();
        float sy = entity.getFocalY();
        float sz = entity.getFocalZ();
        int seed = entity.getVisualSeed();

        float openT = MagicMesh.easeOutCubic(Mth.clamp(age / 20.0F, 0.0F, 1.0F));
        float endFade = DragonMath.smoothstep(Mth.clamp((duration - age) / 32.0F, 0.0F, 1.0F));
        if (endFade <= 0.008F) {
            return;
        }

        float circleR = radius * openT;
        float pulse = 0.90F + 0.10F * Mth.sin(age * 0.35F);

        VertexConsumer circleBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_CIRCLE_FIRE));
        VertexConsumer ringBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_RING_SHOCKWAVE));
        VertexConsumer fireBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_VORTEX_FIRE));
        VertexConsumer domeBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_ENERGY_DOME));
        VertexConsumer beamBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_MAGIC_BEAM));

        MagicMesh.emitFlatXZ(poseStack, ringBuf, circleR * 1.09F, 0.22F, -age * 1.35F, 1.00F, 0.46F, 0.09F, endFade * 0.78F * pulse);
        MagicMesh.emitFlatXZ(poseStack, circleBuf, circleR, 0.44F, age * 0.85F, 1.00F, 0.88F, 0.64F, endFade * 0.90F);
        MagicMesh.emitFlatXZ(poseStack, circleBuf, circleR * 0.54F, 0.68F, -age * 2.10F, 1.00F, 0.82F, 0.50F, endFade * 0.82F);

        MagicMesh.emitFlatXZ(poseStack, circleBuf, circleR, skyH, -age * 0.95F, 1.00F, 0.88F, 0.64F, endFade * 0.88F);
        MagicMesh.emitFlatXZ(poseStack, ringBuf, circleR * 1.08F, skyH + 0.55F, age * 1.60F, 1.00F, 0.48F, 0.10F, endFade * 0.78F);
        MagicMesh.emitFlatXZ(poseStack, circleBuf, circleR * 0.52F, skyH - 1.40F, age * 2.40F, 1.00F, 0.84F, 0.52F, endFade * 0.80F);

        if (age < 63.0F) {
            float chargeT = Mth.clamp(age / 60.0F, 0.0F, 1.0F);
            float pinchT = Mth.clamp((age - 51.0F) / 9.0F, 0.0F, 1.0F);
            float starGrow = MagicMesh.easeOutCubic(Mth.clamp(age / 48.0F, 0.0F, 1.0F));
            float starR = Mth.lerp(pinchT, (0.55F + 5.25F * starGrow) * rScale, 2.25F * rScale);
            float jitter = chargeT * 0.22F;
            Vector3f starCenter = new Vector3f(
                    sx + Mth.sin(age * 5.7F) * jitter,
                    sy + Mth.cos(age * 6.3F) * jitter,
                    sz + Mth.sin(age * 4.9F + 1.2F) * jitter
            );
            float starAlpha = DragonMath.smoothstep(Mth.clamp(age / 6.0F, 0.0F, 1.0F))
                    * DragonMath.smoothstep(Mth.clamp((63.0F - age) / 3.0F, 0.0F, 1.0F));

            PoseStack.Pose rootPose = poseStack.last();
            Matrix4f mat = rootPose.pose();
            Matrix3f nm = rootPose.normal();
            for (int i = 0; i < 6; i++) {
                float a = (Mth.TWO_PI * i) / 6.0F + age * 0.045F;
                float rimR = circleR * 0.88F;
                float startY = (i % 2 == 0) ? 1.2F : (skyH - 1.2F);
                Vector3f p0 = new Vector3f(Mth.cos(a) * rimR, startY, Mth.sin(a) * rimR);
                Vector3f mid = new Vector3f(
                        Mth.lerp(0.52F, p0.x, starCenter.x) + Mth.cos(a + 1.2F) * 7.5F * (1.0F - chargeT * 0.45F),
                        Mth.lerp(0.45F, p0.y, starCenter.y) + ((i % 2 == 0) ? 6.0F : -6.0F),
                        Mth.lerp(0.52F, p0.z, starCenter.z) + Mth.sin(a + 1.2F) * 7.5F * (1.0F - chargeT * 0.45F)
                );
                float hw = 0.36F + 0.48F * chargeT;
                MagicMesh.emitCrossedRibbonSeg(fireBuf, mat, nm, p0, mid, hw, age * 0.2F, age * 0.2F + 2.0F, 1.00F, 0.78F, 0.42F, starAlpha * 0.72F);
                MagicMesh.emitCrossedRibbonSeg(fireBuf, mat, nm, mid, starCenter, hw * 0.82F, age * 0.2F + 2.0F, age * 0.2F + 4.0F, 1.00F, 0.88F, 0.56F, starAlpha * 0.80F);
            }

            poseStack.pushPose();
            poseStack.translate(starCenter.x, starCenter.y, starCenter.z);

            float spinBoost = 1.0F + 3.0F * chargeT * chargeT;
            float[][] rings = {
                    {1.65F, 26.0F, 0.0F, 8.0F},
                    {2.05F, -48.0F, 52.0F, -10.5F},
                    {2.42F, 68.0F, -44.0F, 13.0F}
            };
            for (int i = 0; i < rings.length; i++) {
                float[] spec = rings[i];
                poseStack.pushPose();
                poseStack.mulPose(Axis.XP.rotationDegrees(spec[1] + age * (i % 2 == 0 ? 1.5F : -1.5F)));
                poseStack.mulPose(Axis.ZP.rotationDegrees(spec[2]));
                MagicMesh.emitFlatXZ(poseStack, ringBuf, starR * spec[0], 0.0F, age * spec[3] * spinBoost,
                        1.00F, i == 0 ? 0.72F : 0.46F, i == 0 ? 0.22F : 0.09F, starAlpha * 0.82F);
                poseStack.popPose();
            }

            ResourceLocation flareTex = MagicMesh.frame(MagicMesh.TEX_LANCE_FIRE, age, 1.5F, 0);
            VertexConsumer flareBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(flareTex));
            for (int i = 0; i < 8; i++) {
                float az = i * 45.0F + age * 3.5F;
                float el = ((i % 2 == 0) ? 28.0F : -28.0F) + Mth.sin(age * 0.28F + i) * 18.0F;
                float flareLen = starR * (1.55F + 0.45F * Mth.sin(age * 0.6F + i * 1.7F));
                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(az));
                poseStack.mulPose(Axis.XP.rotationDegrees(el));
                MagicMesh.emitCrossedPlanesZ(poseStack, flareBuf, starR * 0.35F, flareLen, starR * 0.30F,
                        0.0F, 1.0F, 1.00F, 0.84F, 0.52F, starAlpha * 0.76F, false, LightTexture.FULL_BRIGHT);
                poseStack.popPose();
            }
            poseStack.popPose();
        }

        if (age >= 60.0F) {
            float blastAge = age - 60.0F;
            float blastT = Mth.clamp(blastAge / 128.0F, 0.0F, 1.0F);
            float expand = MagicMesh.easeOutCubic(Mth.clamp(blastAge / 30.0F, 0.0F, 1.0F));
            float sphereFade = DragonMath.smoothstep(Mth.clamp(blastAge / 3.0F, 0.0F, 1.0F))
                    * DragonMath.smoothstep(Mth.clamp((132.0F - blastAge) / 40.0F, 0.0F, 1.0F));

            if (sphereFade > 0.008F) {
                poseStack.pushPose();
                poseStack.translate(sx, sy, sz);

                float coreR = Mth.lerp(expand, 2.2F, radius * 0.70F);
                float coreFade = sphereFade * Mth.clamp(1.0F - blastT * 0.78F, 0.0F, 1.0F);
                if (coreFade > 0.01F) {
                    poseStack.pushPose();
                    poseStack.mulPose(Axis.YP.rotationDegrees(blastAge * 5.0F));
                    MagicMesh.emitFacetedDome(poseStack, domeBuf, coreR, coreR, coreR, false,
                            blastAge * 0.04F, -blastAge * 0.06F, 3.0F, 2.5F,
                            1.00F, 0.82F, 0.36F, coreFade * 0.62F);
                    poseStack.popPose();
                }

                float fireR = Mth.lerp(expand, 2.8F, radius);
                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(-blastAge * 3.5F));
                MagicMesh.emitFacetedDome(poseStack, fireBuf, fireR, fireR, fireR, false,
                        -blastAge * 0.03F, blastAge * 0.055F, 4.0F, 3.0F,
                        1.00F, 0.78F, 0.42F, sphereFade * 0.58F);
                poseStack.popPose();

                float ringExpand = MagicMesh.easeOutCubic(Mth.clamp(blastAge / 34.0F, 0.0F, 1.0F));
                float ringR = Mth.lerp(ringExpand, 4.0F, radius * 1.18F);
                float[][] blastRings = {{0.0F, 0.0F, 4.0F}, {34.0F, 26.0F, -5.2F}, {-38.0F, -24.0F, 6.0F}};
                for (int i = 0; i < blastRings.length; i++) {
                    poseStack.pushPose();
                    poseStack.mulPose(Axis.XP.rotationDegrees(blastRings[i][0]));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(blastRings[i][1]));
                    MagicMesh.emitFlatXZ(poseStack, ringBuf, ringR * (1.0F - i * 0.06F), 0.0F, blastAge * blastRings[i][2],
                            1.00F, i == 0 ? 0.70F : 0.46F, i == 0 ? 0.20F : 0.09F, sphereFade * 0.82F);
                    poseStack.popPose();
                }

                float flareFade = DragonMath.smoothstep(Mth.clamp((48.0F - blastAge) / 28.0F, 0.0F, 1.0F));
                if (flareFade > 0.01F) {
                    ResourceLocation lanceTex = MagicMesh.frame(MagicMesh.TEX_LANCE_FIRE, blastAge, 1.5F, 0);
                    VertexConsumer lanceBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(lanceTex));
                    for (int i = 0; i < 12; i++) {
                        float az = (360.0F * i) / 12.0F + MagicMesh.hashSigned(seed, i * 13) * 14.0F;
                        float el = MagicMesh.hashSigned(seed, i * 29 + 5) * 58.0F;
                        float len = Mth.lerp(expand, 4.0F, radius * (0.92F + 0.20F * MagicMesh.hash01(seed, i * 37)));
                        poseStack.pushPose();
                        poseStack.mulPose(Axis.YP.rotationDegrees(az));
                        poseStack.mulPose(Axis.XP.rotationDegrees(el));
                        MagicMesh.emitCrossedPlanesZ(poseStack, lanceBuf, 1.5F, len, 1.8F * rScale,
                                0.0F, 1.0F, 1.00F, 0.84F, 0.50F, flareFade * 0.76F, false, LightTexture.FULL_BRIGHT);
                        poseStack.popPose();
                    }
                }
                poseStack.popPose();
            }

            for (int i = 0; i < 12; i++) {
                boolean inner = i < 4;
                float delay = inner ? (i * 1.8F) : (5.0F + (i - 4) * 1.4F);
                float pAge = blastAge - delay;
                if (pAge <= 0.0F) {
                    continue;
                }
                float pIn = MagicMesh.easeOutCubic(Mth.clamp(pAge / 10.0F, 0.0F, 1.0F));
                float pOut = DragonMath.smoothstep(Mth.clamp((duration - age) / 28.0F, 0.0F, 1.0F));
                float pAlpha = DragonMath.smoothstep(Mth.clamp(pAge / 5.0F, 0.0F, 1.0F)) * pOut;
                if (pAlpha <= 0.008F) {
                    continue;
                }

                float angle = inner ? (Mth.TWO_PI * i) / 4.0F + 0.35F : (Mth.TWO_PI * (i - 4)) / 8.0F + 0.18F;
                float dist = inner ? (radius * 0.36F) : (radius * 0.74F);
                float pillarH = (inner ? 58.0F : 50.0F) * rScale * pIn;
                float pillarR = (inner ? 3.8F : 3.1F) * rScale * (0.55F + 0.45F * pIn) * (0.45F + 0.55F * pOut);

                poseStack.pushPose();
                poseStack.translate(Mth.cos(angle) * dist, 0.0D, Mth.sin(angle) * dist);

                MagicMesh.emitFlatXZ(poseStack, circleBuf, pillarR * 2.4F, 0.32F, pAge * (inner ? 3.5F : -3.0F),
                        1.00F, 0.84F, 0.54F, pAlpha * 0.80F);

                poseStack.pushPose();
                poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
                float vScroll = -pAge * 0.30F;
                MagicMesh.emitSquarePrismZ(poseStack, beamBuf, -4.0F, pillarR * 0.40F, pillarH, pillarR * 0.30F,
                        vScroll, vScroll + pillarH * 0.16F, 1.00F, 0.84F, 0.42F, pAlpha * 0.86F, false, LightTexture.FULL_BRIGHT);
                MagicMesh.emitPolygonalPrismZ(poseStack, fireBuf, 8, -4.0F, pillarR, pillarH * 0.98F, pillarR * 0.85F,
                        vScroll * 0.8F, vScroll * 0.8F + pillarH * 0.14F, -pAge * 0.14F, -pAge * 0.14F - 1.6F,
                        1.00F, 0.76F, 0.40F, pAlpha * 0.74F, true, false, LightTexture.FULL_BRIGHT);
                MagicMesh.emitHelicalRibbonZ(poseStack, fireBuf, 0.5F, pillarH, pillarR * 1.28F, pillarR * 1.45F,
                        pillarR * 0.44F, 2.4F, -pAge * 0.28F + i, 20, vScroll,
                        1.00F, 0.84F, 0.50F, pAlpha * 0.74F);
                poseStack.popPose();

                for (int k = 0; k < 3; k++) {
                    float hFrac = ((pAge * 0.032F) + k / 3.0F) % 1.0F;
                    float ry = 1.5F + hFrac * pillarH * 0.88F;
                    float rAlpha = Mth.sin(hFrac * Mth.PI) * pAlpha * 0.76F;
                    MagicMesh.emitFlatXZ(poseStack, ringBuf, pillarR * (1.42F + 0.35F * hFrac), ry,
                            pAge * (k % 2 == 0 ? 6.0F : -6.0F), 1.00F, 0.66F, 0.16F, rAlpha);
                }

                poseStack.popPose();
            }
        }
    }

    private static void renderEternalWinterSolid(
            DragonUltimateEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float radius = entity.getRadius();
        float rScale = Mth.clamp(radius / 45.0F, 1.0F, 2.2F);
        float skyH = entity.getSkyHeight();
        int seed = entity.getVisualSeed();
        float openT = MagicMesh.easeOutCubic(Mth.clamp(age / 20.0F, 0.0F, 1.0F));
        float endFade = DragonMath.smoothstep(Mth.clamp((duration - age) / 34.0F, 0.0F, 1.0F));
        if (endFade <= 0.05F) {
            return;
        }
        float sealR = radius * openT;

        VertexConsumer chunkBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(MagicMesh.TEX_GLACIER_CHUNK));
        VertexConsumer crystalBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(MagicMesh.TEX_ICE_CRYSTAL));

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(age * 0.45F));
        for (int i = 0; i < 6; i++) {
            float a = (Mth.TWO_PI * i) / 6.0F;
            poseStack.pushPose();
            poseStack.translate(Mth.cos(a) * sealR, 5.5F + Mth.sin(age * 0.14F + i) * 0.8F, Mth.sin(a) * sealR);
            poseStack.mulPose(Axis.YP.rotationDegrees(age * 3.8F + i * 60.0F));
            MagicMesh.emitCrystalShardY(poseStack, crystalBuf, 6.2F * endFade, 1.55F * endFade,
                    0.92F, 0.98F, 1.00F, 1.0F, true, packedLight);
            poseStack.popPose();
        }
        poseStack.popPose();

        if (age >= 6.0F && age < 64.0F) {
            float formT = Mth.clamp((age - 6.0F) / 28.0F, 0.0F, 1.0F);
            float scale = 0.25F + 0.75F * MagicMesh.easeOutBack(formT);
            float fallT = Mth.clamp((age - 42.0F) / 16.0F, 0.0F, 1.0F);
            float glacierY = Mth.lerp(fallT * fallT, skyH, 2.5F);
            float shatter = DragonMath.smoothstep(Mth.clamp((64.0F - age) / 6.0F, 0.0F, 1.0F));
            float gRad = 11.4F * rScale * scale * shatter;
            if (gRad < 0.2F) {
                return;
            }

            poseStack.pushPose();
            poseStack.translate(0.0D, glacierY, 0.0D);
            poseStack.mulPose(Axis.YP.rotationDegrees(age * (fallT > 0.0F ? 4.8F : 1.4F)));

            int iceLight = LightTexture.pack(Math.max(12, LightTexture.block(packedLight)), Math.max(12, LightTexture.sky(packedLight)));
            MagicMesh.emitFacetedIceSlab(poseStack, chunkBuf, gRad * 0.88F, gRad * 1.18F, gRad * 0.84F, gRad * 0.16F,
                    0.94F, 0.99F, 1.00F, iceLight);
            for (int c = 0; c < 4; c++) {
                float ca = (Mth.HALF_PI * c) + 0.35F;
                poseStack.pushPose();
                poseStack.translate(Mth.cos(ca) * gRad * 0.54F, -gRad * 0.14F + (c % 2) * gRad * 0.22F, Mth.sin(ca) * gRad * 0.54F);
                poseStack.mulPose(Axis.YP.rotationDegrees(c * 28.0F));
                MagicMesh.emitFacetedIceSlab(poseStack, chunkBuf, gRad * 0.54F, gRad * 0.86F, gRad * 0.50F, -gRad * 0.10F,
                        0.86F, 0.97F, 1.00F, iceLight);
                poseStack.popPose();
            }

            for (int i = 0; i < 12; i++) {
                float az = i * 30.0F + MagicMesh.hashSigned(seed, 40 + i) * 14.0F;
                float el = (i % 2 == 0 ? 48.0F : -24.0F) + MagicMesh.hashSigned(seed, 80 + i) * 16.0F;
                float tLen = gRad * (0.76F + 0.32F * MagicMesh.hash01(seed, 120 + i));
                float tRad = gRad * (0.22F + 0.08F * MagicMesh.hash01(seed, 160 + i));
                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(az));
                poseStack.mulPose(Axis.XP.rotationDegrees(el));
                MagicMesh.emitIcePrismZ(poseStack, crystalBuf, 4, gRad * 0.38F, tRad, gRad * 0.38F + tLen * 0.52F, tRad * 0.52F,
                        0.88F, 0.34F, Mth.HALF_PI * 0.5F, 0.90F, 0.98F, 1.00F, iceLight);
                MagicMesh.emitIcePrismZ(poseStack, crystalBuf, 4, gRad * 0.38F + tLen * 0.52F, tRad * 0.52F, gRad * 0.38F + tLen, 0.0F,
                        0.34F, 0.00F, Mth.HALF_PI * 0.5F, 0.98F, 1.00F, 1.00F, iceLight);
                poseStack.popPose();
            }
            poseStack.popPose();
        }
    }

    private static void renderEternalWinterVfx(
            DragonUltimateEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers
    ) {
        float radius = entity.getRadius();
        float rScale = Mth.clamp(radius / 45.0F, 1.0F, 2.2F);
        float skyH = entity.getSkyHeight();
        float openT = MagicMesh.easeOutCubic(Mth.clamp(age / 20.0F, 0.0F, 1.0F));
        float endFade = DragonMath.smoothstep(Mth.clamp((duration - age) / 34.0F, 0.0F, 1.0F));
        if (endFade <= 0.008F) {
            return;
        }
        float sealR = radius * openT;

        VertexConsumer circleBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_CIRCLE_ICE));
        VertexConsumer ringBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_RING_SHOCKWAVE));
        VertexConsumer iceBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_LANCE_ICE));
        VertexConsumer vortexBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_VORTEX_ICE));
        VertexConsumer domeBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_ENERGY_DOME));

        MagicMesh.emitFlatXZ(poseStack, ringBuf, sealR * 1.08F, 0.20F, -age * 1.10F, 0.42F, 0.90F, 1.00F, endFade * 0.74F);
        MagicMesh.emitFlatXZ(poseStack, circleBuf, sealR, 0.42F, age * 0.70F, 0.92F, 0.98F, 1.00F, endFade * 0.94F);
        MagicMesh.emitFlatXZ(poseStack, circleBuf, sealR * 0.48F, 0.68F, -age * 1.85F, 0.62F, 0.94F, 1.00F, endFade * 0.84F);

        emitHexCrystalFrame(poseStack, iceBuf, sealR, 0.95F, 0.56F, age * 0.45F, 0.52F, 0.92F, 1.00F, endFade * 0.92F);
        emitHexCrystalFrame(poseStack, iceBuf, sealR * 0.76F, 1.25F, 0.46F, 30.0F - age * 0.65F, 0.86F, 0.98F, 1.00F, endFade * 0.86F);
        emitHexCrystalFrame(poseStack, iceBuf, sealR * 0.42F, 1.50F, 0.38F, age * 1.10F, 0.40F, 0.86F, 1.00F, endFade * 0.88F);
        emitHexSpokes(poseStack, iceBuf, sealR, 1.05F, age, endFade);

        for (int i = 0; i < 6; i++) {
            float cycle = ((age * 0.016F) + i / 6.0F) % 1.0F;
            float ringY = 1.5F + cycle * (skyH - 4.0F);
            float ringR = sealR * (0.34F + 0.56F * Mth.sin(cycle * Mth.PI * 0.85F + 0.25F));
            float ringAlpha = Mth.sin(cycle * Mth.PI) * endFade * 0.80F;
            if (ringAlpha > 0.01F) {
                emitHexCrystalFrame(poseStack, iceBuf, ringR, ringY, 0.36F,
                        age * (i % 2 == 0 ? 2.6F : -3.2F) + i * 30.0F,
                        i % 2 == 0 ? 0.66F : 0.88F, 0.96F, 1.00F, ringAlpha);
            }
        }

        float stormR = radius * 1.12F * MagicMesh.easeOutCubic(Mth.clamp(age / 32.0F, 0.0F, 1.0F));
        poseStack.pushPose();
        poseStack.translate(0.0D, skyH - 2.0D, 0.0D);
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        float vScroll = age * 0.14F;
        MagicMesh.emitPolygonalPrismZ(poseStack, vortexBuf, 8, -4.0F, stormR * 0.36F, 14.0F, stormR,
                vScroll, vScroll + 2.4F, age * 0.06F, age * 0.06F + 1.5F,
                0.56F, 0.90F, 1.00F, endFade * 0.66F, true, false, 0xF000F0);
        poseStack.popPose();
        MagicMesh.emitFlatXZ(poseStack, circleBuf, stormR * 0.82F, skyH + 3.5F, -age * 1.4F, 0.72F, 0.95F, 1.00F, endFade * 0.78F);

        if (age >= 42.0F && age < 64.0F) {
            float fallT = Mth.clamp((age - 42.0F) / 16.0F, 0.0F, 1.0F);
            float glacierY = Mth.lerp(fallT * fallT, skyH, 2.5F);
            float gAlpha = DragonMath.smoothstep(Mth.clamp((64.0F - age) / 6.0F, 0.0F, 1.0F));
            float gRad = 11.4F * rScale;
            poseStack.pushPose();
            poseStack.translate(0.0D, glacierY, 0.0D);
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            MagicMesh.emitPolygonalPrismZ(poseStack, vortexBuf, 8, -3.5F, gRad * 1.18F, gRad * 2.9F, gRad * 0.28F,
                    -age * 0.34F, -age * 0.34F + 2.2F, age * 0.14F, age * 0.14F + 1.5F,
                    0.72F, 0.96F, 1.00F, gAlpha * 0.66F, true, false, 0xF000F0);
            poseStack.popPose();
        }

        if (age >= 58.0F) {
            float impAge = age - 58.0F;
            float domeExpand = MagicMesh.easeOutCubic(Mth.clamp(impAge / 26.0F, 0.0F, 1.0F));
            float domeFade = DragonMath.smoothstep(Mth.clamp(impAge / 4.0F, 0.0F, 1.0F))
                    * DragonMath.smoothstep(Mth.clamp((duration - age) / 34.0F, 0.0F, 1.0F));

            if (domeFade > 0.008F) {
                float curR = Mth.lerp(domeExpand, 4.5F, radius);
                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(impAge * 1.4F));
                MagicMesh.emitFacetedDome(poseStack, domeBuf, curR, curR * 0.86F, curR, true,
                        impAge * 0.015F, -impAge * 0.035F, 5.0F, 3.0F,
                        0.42F, 0.90F, 1.00F, domeFade * 0.56F);
                poseStack.popPose();

                for (int w = 0; w < 4; w++) {
                    float wAge = impAge - w * 8.0F;
                    if (wAge <= 0.0F || wAge > 44.0F) {
                        continue;
                    }
                    float wt = wAge / 44.0F;
                    float wR = Mth.lerp(MagicMesh.easeOutCubic(wt), 5.0F, radius * 1.14F);
                    float wAlpha = DragonMath.smoothstep(Mth.clamp(wt * 6.0F, 0.0F, 1.0F))
                            * DragonMath.smoothstep(1.0F - wt) * 0.92F;
                    MagicMesh.emitFlatXZ(poseStack, ringBuf, wR, 1.2F + w * 0.85F, wAge * (w % 2 == 0 ? 5.0F : -6.0F),
                            0.72F, 0.96F, 1.00F, wAlpha);
                }
            }
        }
    }

    private static void renderHeavensRuinSolid(
            DragonUltimateEntity entity, float age, PoseStack poseStack, MultiBufferSource buffers
    ) {
        if (age < 6.0F || age >= 68.0F) {
            return;
        }
        float chargeT = Mth.clamp((age - 6.0F) / 58.0F, 0.0F, 1.0F);
        float fade = DragonMath.smoothstep(Mth.clamp((age - 6.0F) / 6.0F, 0.0F, 1.0F))
                * DragonMath.smoothstep(Mth.clamp((68.0F - age) / 4.0F, 0.0F, 1.0F));
        float orbR = (1.1F + 3.6F * chargeT) * fade;
        if (orbR < 0.15F) {
            return;
        }

        poseStack.pushPose();
        poseStack.translate(0.0D, entity.getSkyHeight() - 12.0D, 0.0D);

        ResourceLocation orbTex = MagicMesh.frame(MagicMesh.TEX_LIGHTNING_ORB, age, 2.0F, 0);
        VertexConsumer orbBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(orbTex));
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(age * 12.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(age * 9.0F));
        MagicMesh.emitBox(poseStack, orbBuf, orbR, orbR, orbR, 0.92F, 0.92F, 1.00F, 1.0F, true, LightTexture.FULL_BRIGHT);
        poseStack.popPose();

        ResourceLocation orbTex2 = MagicMesh.frame(MagicMesh.TEX_LIGHTNING_ORB, age, 2.0F, 2);
        VertexConsumer orbBuf2 = buffers.getBuffer(DraconicRenderTypes.solidCutout(orbTex2));
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-age * 16.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(age * 11.0F));
        MagicMesh.emitBox(poseStack, orbBuf2, orbR * 0.68F, orbR * 0.68F, orbR * 0.68F, 0.98F, 0.98F, 1.00F, 1.0F, true, LightTexture.FULL_BRIGHT);
        poseStack.popPose();

        poseStack.popPose();
    }

    private static void renderHeavensRuinVfx(
            DragonUltimateEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers
    ) {
        float radius = entity.getRadius();
        float rScale = Mth.clamp(radius / 45.0F, 1.0F, 2.2F);
        float skyH = entity.getSkyHeight();
        int seed = entity.getVisualSeed();

        float openT = MagicMesh.easeOutCubic(Mth.clamp(age / 20.0F, 0.0F, 1.0F));
        float endFade = DragonMath.smoothstep(Mth.clamp((duration - age) / 32.0F, 0.0F, 1.0F));
        if (endFade <= 0.008F) {
            return;
        }
        float circleR = radius * openT;

        ResourceLocation arcTex = MagicMesh.frame(MagicMesh.TEX_LIGHTNING_ARC, age, 1.5F, 0);
        VertexConsumer circleBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_CIRCLE_LIGHTNING));
        VertexConsumer ringBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_RING_SHOCKWAVE));
        VertexConsumer arcBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(arcTex));
        VertexConsumer beamBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_MAGIC_BEAM));
        VertexConsumer domeBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_ENERGY_DOME));

        MagicMesh.emitFlatXZ(poseStack, ringBuf, circleR * 1.09F, 0.22F, -age * 1.6F, 0.42F, 0.88F, 1.00F, endFade * 0.82F);
        MagicMesh.emitFlatXZ(poseStack, circleBuf, circleR, 0.44F, age * 1.05F, 0.94F, 0.92F, 1.00F, endFade * 0.96F);
        MagicMesh.emitFlatXZ(poseStack, circleBuf, circleR * 0.50F, 0.70F, -age * 2.50F, 0.72F, 0.46F, 1.00F, endFade * 0.88F);

        MagicMesh.emitFlatXZ(poseStack, circleBuf, circleR, skyH, -age * 1.15F, 0.94F, 0.92F, 1.00F, endFade * 0.95F);
        MagicMesh.emitFlatXZ(poseStack, ringBuf, circleR * 1.08F, skyH + 0.55F, age * 1.90F, 0.70F, 0.44F, 1.00F, endFade * 0.82F);

        float[][] focusArray = {
                {skyH - 4.5F, 0.68F, 3.2F, 0.42F, 0.88F, 1.00F},
                {skyH - 9.5F, 0.42F, -5.0F, 0.74F, 0.46F, 1.00F},
                {skyH - 14.5F, 0.24F, 7.6F, 0.94F, 0.94F, 1.00F}
        };
        for (float[] f : focusArray) {
            MagicMesh.emitFlatXZ(poseStack, ringBuf, circleR * f[1], f[0], age * f[2], f[3], f[4], f[5], endFade * 0.86F);
        }

        int phase = Mth.floor(age * 0.42F);
        if (openT > 0.35F) {
            float rimAlpha = DragonMath.smoothstep((openT - 0.35F) / 0.65F) * endFade * 0.74F;
            for (int i = 0; i < 8; i++) {
                float a = (Mth.TWO_PI * i) / 8.0F + age * 0.015F;
                float rx = Mth.cos(a) * circleR * 0.96F;
                float rz = Mth.sin(a) * circleR * 0.96F;
                MagicMesh.emitJaggedBolt(poseStack, arcBuf,
                        new Vector3f(rx, skyH - 0.5F, rz), new Vector3f(rx, 0.6F, rz),
                        0.38F, 2.2F, 10, 1, seed + i * 73, phase, -age * 0.25F,
                        i % 2 == 0 ? 0.42F : 0.72F, i % 2 == 0 ? 0.88F : 0.44F, 1.00F, rimAlpha);
            }
        }

        if (age >= 6.0F && age < 68.0F) {
            float chargeT = Mth.clamp((age - 6.0F) / 58.0F, 0.0F, 1.0F);
            float chargeFade = DragonMath.smoothstep(Mth.clamp((age - 6.0F) / 6.0F, 0.0F, 1.0F))
                    * DragonMath.smoothstep(Mth.clamp((68.0F - age) / 4.0F, 0.0F, 1.0F));
            Vector3f skyFocus = new Vector3f(0.0F, skyH - 12.0F, 0.0F);
            Vector3f groundFocus = new Vector3f(0.0F, 2.5F, 0.0F);

            int boltCount = 6 + (int) (chargeT * 8.0F);
            int fastPhase = Mth.floor(age * 0.65F);
            for (int i = 0; i < boltCount; i++) {
                float a = (Mth.TWO_PI * i) / boltCount + fastPhase * 0.42F;
                float d = circleR * (0.45F + 0.50F * MagicMesh.hash01(seed + fastPhase * 17, i * 31));
                boolean fromSky = (i % 2 == 0);
                Vector3f src = new Vector3f(Mth.cos(a) * d, fromSky ? (skyH - 1.0F) : 1.0F, Mth.sin(a) * d);
                MagicMesh.emitJaggedBolt(poseStack, arcBuf, src, fromSky ? skyFocus : groundFocus,
                        0.28F + 0.24F * chargeT, 2.4F, 8, 2, seed + i * 97, fastPhase, -age * 0.36F,
                        0.66F, 0.42F, 1.00F, chargeFade * 0.90F);
            }
        }

        if (age >= 64.0F) {
            float strikeAge = age - 64.0F;
            float strikeIn = MagicMesh.easeOutCubic(Mth.clamp(strikeAge / 4.0F, 0.0F, 1.0F));
            float strikeOut = DragonMath.smoothstep(Mth.clamp((duration - age) / 28.0F, 0.0F, 1.0F));
            float strikeAlpha = strikeIn * strikeOut;

            if (strikeAlpha > 0.008F) {
                float beamHeight = skyH + 46.0F;
                float punch = 1.0F + 0.28F * DragonMath.smoothstep(Mth.clamp((18.0F - strikeAge) / 18.0F, 0.0F, 1.0F));
                float pulse = 1.0F + 0.06F * Mth.sin(strikeAge * 1.9F);
                float beamR = 7.4F * rScale * punch * pulse * (0.40F + 0.60F * strikeOut);
                float vScroll = strikeAge * 0.45F;

                poseStack.pushPose();
                poseStack.translate(0.0D, -1.5D, 0.0D);
                poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));

                MagicMesh.emitSquarePrismZ(poseStack, beamBuf, 0.0F, beamR * 0.46F, beamHeight, beamR * 0.40F,
                        vScroll, vScroll + beamHeight * 0.12F, 0.98F, 0.97F, 1.00F, strikeAlpha * 0.98F, false, 0xF000F0);
                MagicMesh.emitPolygonalPrismZ(poseStack, arcBuf, 8, 0.0F, beamR * 0.88F, beamHeight, beamR * 0.80F,
                        vScroll * 0.85F, vScroll * 0.85F + beamHeight * 0.10F, -strikeAge * 0.16F, -strikeAge * 0.16F - 1.8F,
                        0.68F, 0.40F, 1.00F, strikeAlpha * 0.82F, true, false, 0xF000F0);

                for (int i = 0; i < 5; i++) {
                    float hPhase = -strikeAge * 0.36F + (Mth.TWO_PI * i) / 5.0F;
                    boolean cyan = (i % 2 == 0);
                    MagicMesh.emitHelicalRibbonZ(poseStack, cyan ? arcBuf : domeBuf,
                            1.0F, beamHeight, beamR * 1.44F, beamR * 1.28F,
                            beamR * 0.24F, 3.6F, hPhase, 28, vScroll,
                            cyan ? 0.42F : 0.76F, cyan ? 0.90F : 0.46F, 1.00F, strikeAlpha * 0.86F);
                }
                poseStack.popPose();

                int strikePhase = Mth.floor(strikeAge * 0.60F);
                for (int i = 0; i < 6; i++) {
                    float a0 = (Mth.TWO_PI * i) / 6.0F + strikeAge * 0.08F;
                    float a1 = a0 + 0.95F;
                    float outR = beamR * 1.45F;
                    Vector3f top = new Vector3f(Mth.cos(a0) * outR, skyH + 14.0F, Mth.sin(a0) * outR);
                    Vector3f bot = new Vector3f(Mth.cos(a1) * (outR * 1.18F), 0.5F, Mth.sin(a1) * (outR * 1.18F));
                    MagicMesh.emitJaggedBolt(poseStack, arcBuf, top, bot, 0.58F, 3.4F, 12, 2,
                            seed + 400 + i * 59, strikePhase, -strikeAge * 0.40F,
                            i % 2 == 0 ? 0.42F : 0.74F, i % 2 == 0 ? 0.90F : 0.44F, 1.00F, strikeAlpha * 0.94F);
                }

                for (int k = 0; k < 8; k++) {
                    float f = 1.0F - (((strikeAge * 0.042F) + k / 8.0F) % 1.0F);
                    float ry = 1.5F + f * (skyH + 10.0F);
                    float rAlpha = Mth.sin(f * Mth.PI) * strikeAlpha * 0.88F;
                    MagicMesh.emitFlatXZ(poseStack, ringBuf, beamR * (1.62F + 0.45F * (1.0F - f)), ry,
                            strikeAge * (k % 2 == 0 ? 8.5F : -9.5F),
                            k % 2 == 0 ? 0.46F : 0.76F, k % 2 == 0 ? 0.90F : 0.48F, 1.00F, rAlpha);
                }

                float impactCoreR = beamR * 2.10F;
                MagicMesh.emitFacetedDome(poseStack, domeBuf, impactCoreR, impactCoreR * 0.78F, impactCoreR, true,
                        strikeAge * 0.05F, -strikeAge * 0.07F, 3.0F, 2.0F,
                        0.82F, 0.86F, 1.00F, strikeAlpha * 0.62F);

                for (int w = 0; w < 5; w++) {
                    float wAge = strikeAge - w * 11.0F;
                    if (wAge <= 0.0F || wAge > 48.0F) {
                        continue;
                    }
                    float wt = wAge / 48.0F;
                    float wR = Mth.lerp(MagicMesh.easeOutCubic(wt), beamR, radius * 1.16F);
                    float wAlpha = DragonMath.smoothstep(Mth.clamp(wt * 7.0F, 0.0F, 1.0F)) * DragonMath.smoothstep(1.0F - wt);
                    MagicMesh.emitFlatXZ(poseStack, ringBuf, wR, 1.4F + w * 0.65F, wAge * (w % 2 == 0 ? 6.0F : -7.0F),
                            w % 2 == 0 ? 0.42F : 0.74F, w % 2 == 0 ? 0.90F : 0.44F, 1.00F, wAlpha * 0.92F);
                }

                if (strikeAge < 95.0F) {
                    float webFade = DragonMath.smoothstep(Mth.clamp((95.0F - strikeAge) / 26.0F, 0.0F, 1.0F)) * strikeAlpha;
                    for (int i = 0; i < 10; i++) {
                        float a = (Mth.TWO_PI * i) / 10.0F + strikePhase * 0.25F;
                        Vector3f p0 = new Vector3f(Mth.cos(a) * beamR * 0.9F, 1.6F, Mth.sin(a) * beamR * 0.9F);
                        Vector3f p1 = new Vector3f(Mth.cos(a) * radius * 0.95F, 1.2F + (i % 3) * 1.4F, Mth.sin(a) * radius * 0.95F);
                        MagicMesh.emitJaggedBolt(poseStack, arcBuf, p0, p1, 0.40F, 2.6F, 10, 2,
                                seed + 800 + i * 47, strikePhase, -strikeAge * 0.34F,
                                0.50F, 0.86F, 1.00F, webFade * 0.88F);
                    }
                }
            }
        }
    }

    private static void emitHexCrystalFrame(
            PoseStack poseStack, VertexConsumer buf,
            float radius, float yOffset, float halfWidth, float spinDeg,
            float r, float g, float b, float alpha
    ) {
        if (radius <= 0.2F || alpha <= 0.008F) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.0D, yOffset, 0.0D);
        poseStack.mulPose(Axis.YP.rotationDegrees(spinDeg));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f nm = pose.normal();

        Vector3f[] corners = new Vector3f[6];
        for (int i = 0; i < 6; i++) {
            float a = (Mth.TWO_PI * i) / 6.0F;
            corners[i] = new Vector3f(Mth.cos(a) * radius, 0.0F, Mth.sin(a) * radius);
        }
        for (int i = 0; i < 6; i++) {
            MagicMesh.emitCrossedRibbonSeg(buf, mat, nm, corners[i], corners[(i + 1) % 6],
                    halfWidth, 0.0F, 3.0F, r, g, b, alpha);
        }
        poseStack.popPose();
    }

    private static void emitHexSpokes(
            PoseStack poseStack, VertexConsumer buf,
            float radius, float yOffset, float age, float alpha
    ) {
        if (radius <= 0.5F || alpha <= 0.008F) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.0D, yOffset, 0.0D);
        poseStack.mulPose(Axis.YP.rotationDegrees(age * 0.45F));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f nm = pose.normal();

        for (int i = 0; i < 6; i++) {
            float a = (Mth.TWO_PI * i) / 6.0F;
            float cx = Mth.cos(a), sz = Mth.sin(a);
            MagicMesh.emitCrossedRibbonSeg(buf, mat, nm,
                    new Vector3f(cx * radius * 0.42F, 0.0F, sz * radius * 0.42F),
                    new Vector3f(cx * radius, 0.0F, sz * radius),
                    0.42F, 0.0F, 2.5F, 0.78F, 0.96F, 1.00F, alpha * 0.84F);
        }
        poseStack.popPose();
    }
}
