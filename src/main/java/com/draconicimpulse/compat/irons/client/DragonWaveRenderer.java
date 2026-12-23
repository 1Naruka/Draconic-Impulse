package com.draconicimpulse.compat.irons.client;

import com.draconicimpulse.client.DraconicRenderTypes;
import com.draconicimpulse.client.DragonClientEffects;
import com.draconicimpulse.client.DragonPostVfxRenderer;
import com.draconicimpulse.client.ShaderCompat;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.irons.entity.DragonWaveEntity;
import com.draconicimpulse.entity.DragonMagicCircleEntity;
import com.draconicimpulse.entity.DragonMath;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.phys.Vec3;

public class DragonWaveRenderer extends EntityRenderer<DragonWaveEntity> {
    public DragonWaveRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
        this.shadowStrength = 0.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(DragonWaveEntity entity) {
        return switch (entity.getStyle()) {
            case DragonWaveEntity.STYLE_GUST_ARC -> MagicMesh.TEX_SLASH_ARC;
            default -> MagicMesh.TEX_ENERGY_DOME;
        };
    }

    @Override
    public void render(
            DragonWaveEntity entity, float entityYaw, float partialTick,
            PoseStack poseStack, MultiBufferSource bufferSource, int packedLight
    ) {
        int duration = Math.max(2, entity.getDuration());
        float age = entity.tickCount + partialTick;
        if (age >= duration) {
            return;
        }

        int style = entity.getStyle();
        renderSolidPass(entity, style, age, duration, partialTick, poseStack, bufferSource, packedLight);

        if (ShaderCompat.isRenderingShadowPass()) {
            return;
        }
        if (DragonClientEffects.isRenderingScreen()) {
            renderEmissivePass(entity, style, age, duration, partialTick, poseStack, bufferSource);
            return;
        }
        double rx = Mth.lerp(partialTick, entity.xOld, entity.getX());
        double ry = Mth.lerp(partialTick, entity.yOld, entity.getY());
        double rz = Mth.lerp(partialTick, entity.zOld, entity.getZ());
        DragonPostVfxRenderer.enqueue(rx, ry, rz,
                (postPose, postBuffers) -> renderEmissivePass(entity, style, age, duration, partialTick, postPose, postBuffers));
    }

    private static Quaternionf applyFollowAndBody(DragonWaveEntity entity, float partialTick, PoseStack poseStack) {
        TamableAnimal followed = entity.resolveFollowedDragon();
        if (followed != null && followed.isAlive() && !followed.isRemoved() && !IafCompat.dragon(followed).iaf$isModelDead()) {
            Vec3 smoothAnchor = entity.computeFollowedAnchor(followed, partialTick);
            double rx = Mth.lerp(partialTick, entity.xOld, entity.getX());
            double ry = Mth.lerp(partialTick, entity.yOld, entity.getY());
            double rz = Mth.lerp(partialTick, entity.zOld, entity.getZ());
            poseStack.translate(smoothAnchor.x - rx, smoothAnchor.y - ry, smoothAnchor.z - rz);
            return DragonMath.computeDragonBodyQuaternion(followed, partialTick, 1.0F, 1.0F);
        }
        return null;
    }

    private static void renderSolidPass(
            DragonWaveEntity entity, int style, float age, int duration, float partialTick,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        if (style == DragonWaveEntity.STYLE_DRAGON_COCOON) {
            renderDragonCocoonSolid(entity, age, duration, partialTick, poseStack, buffers, packedLight);
        }
    }

    private static void renderEmissivePass(
            DragonWaveEntity entity, int style, float age, int duration, float partialTick,
            PoseStack poseStack, MultiBufferSource buffers
    ) {
        switch (style) {
            case DragonWaveEntity.STYLE_SPHERE_DOME ->
                    renderSphereDome(entity, age, duration, poseStack, buffers);
            case DragonWaveEntity.STYLE_DRAGON_COCOON ->
                    renderDragonCocoonVfx(entity, age, duration, partialTick, poseStack, buffers);
            case DragonWaveEntity.STYLE_GUST_ARC ->
                    renderGustArc(entity, age, duration, poseStack, buffers);
            case DragonWaveEntity.STYLE_HELIX_PILLAR ->
                    renderHelixPillar(entity, age, duration, partialTick, poseStack, buffers);
            default -> {
            }
        }
    }

    private static void renderSphereDome(
            DragonWaveEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers
    ) {
        float t = Mth.clamp(age / (float) duration, 0.0F, 1.0F);
        float inv = 1.0F - t;
        float expand = MagicMesh.easeOutCubic(t);
        float alpha = DragonMath.smoothstep(Mth.clamp(t * 7.5F, 0.0F, 1.0F)) * DragonMath.smoothstep(inv);
        if (alpha < 0.008F) {
            return;
        }

        int element = entity.getElement();
        boolean fire = element == DragonWaveEntity.ELEMENT_FIRE;
        float maxR = entity.getRadius();
        boolean hemisphere = entity.getSecondarySize() > 0.5F;
        float curR = Mth.lerp(expand, maxR * 0.16F, maxR);
        float[] coreRgb = MagicMesh.getCoreRgb(element);
        float[] primaryRgb = MagicMesh.getPrimaryRgb(element);
        float[] accentRgb = MagicMesh.getAccentRgb(element);
        float[] innerRingRgb = fire ? accentRgb : coreRgb;

        poseStack.pushPose();
        try {
            VertexConsumer ringBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_RING_SHOCKWAVE));
            MagicMesh.emitFlatXZ(poseStack, ringBuf, curR * 1.12F, hemisphere ? 0.12F : 0.0F, age * 9.0F,
                    primaryRgb[0], primaryRgb[1], primaryRgb[2], alpha * (fire ? 0.86F : 0.92F));
            MagicMesh.emitFlatXZ(poseStack, ringBuf, curR * 0.86F, hemisphere ? 0.24F : 0.08F, -age * 13.0F,
                    innerRingRgb[0], innerRingRgb[1], innerRingRgb[2], alpha * (fire ? 0.76F : 0.78F));

            ResourceLocation domeTex = fire
                    ? MagicMesh.TEX_VORTEX_FIRE
                    : MagicMesh.TEX_ENERGY_DOME;
            VertexConsumer domeBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(domeTex));
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(age * 4.5F));
            MagicMesh.emitFacetedDome(poseStack, domeBuf, curR, curR * (hemisphere ? 0.88F : 1.0F), curR,
                    hemisphere, age * 0.02F, -age * 0.05F, 2.0F, 1.5F,
                    fire ? 1.00F : primaryRgb[0], fire ? 0.78F : primaryRgb[1], fire ? 0.42F : primaryRgb[2], alpha * (fire ? 0.56F : 0.52F));
            poseStack.popPose();

            float burstFade = DragonMath.smoothstep(Mth.clamp((0.68F - t) / 0.42F, 0.0F, 1.0F)) * alpha;
            if (burstFade > 0.015F) {
                ResourceLocation spikeTex = switch (element) {
                    case DragonWaveEntity.ELEMENT_ICE -> MagicMesh.TEX_LANCE_ICE;
                    case DragonWaveEntity.ELEMENT_LIGHTNING -> MagicMesh.frame(MagicMesh.TEX_LIGHTNING_ARC, age, 1.5F, 0);
                    default -> MagicMesh.frame(MagicMesh.TEX_LANCE_FIRE, age, 1.5F, 0);
                };
                VertexConsumer spikeBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(spikeTex));
                for (int i = 0; i < 6; i++) {
                    float az = i * 60.0F + entity.getId() * 19.0F;
                    float el = hemisphere ? (-18.0F - (i % 3) * 18.0F) : ((i % 2 == 0 ? 28.0F : -28.0F));
                    poseStack.pushPose();
                    poseStack.mulPose(Axis.YP.rotationDegrees(az));
                    poseStack.mulPose(Axis.XP.rotationDegrees(el));
                    MagicMesh.emitCrossedPlanesZ(poseStack, spikeBuf, curR * 0.10F, curR * 1.10F, curR * 0.16F,
                            0.0F, 1.0F, fire ? 1.00F : accentRgb[0], fire ? 0.84F : accentRgb[1], fire ? 0.52F : accentRgb[2], burstFade * (fire ? 0.78F : 0.85F), false, LightTexture.FULL_BRIGHT);
                    poseStack.popPose();
                }
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static void renderDragonCocoonSolid(
            DragonWaveEntity entity, float age, int duration, float partialTick,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float inT = Mth.clamp(age / 7.0F, 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / 12.0F, 0.0F, 1.0F);
        float env = DragonMath.smoothstep(inT) * DragonMath.smoothstep(outT);
        if (env < 0.05F) {
            return;
        }

        int element = entity.getElement();
        float r = entity.getRadius();
        float len = entity.getSecondarySize();

        poseStack.pushPose();
        try {
            Quaternionf bodyQuat = applyFollowAndBody(entity, partialTick, poseStack);
            if (bodyQuat != null) {
                poseStack.mulPose(bodyQuat);
            }

            if (element == DragonWaveEntity.ELEMENT_ICE) {
                int iceLight = LightTexture.pack(Math.max(12, LightTexture.block(packedLight)), Math.max(12, LightTexture.sky(packedLight)));
                VertexConsumer shardBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(MagicMesh.TEX_ICE_CRYSTAL));
                VertexConsumer blockBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(MagicMesh.TEX_GLACIER_CHUNK));
                for (int i = 0; i < 6; i++) {
                    float a = age * 0.12F + (Mth.TWO_PI * i) / 6.0F;
                    float ox = Mth.cos(a) * r * 1.24F;
                    float oz = Mth.sin(a) * len * 0.82F;
                    float oy = Mth.sin(a * 2.0F) * r * 0.30F - r * 0.12F;
                    poseStack.pushPose();
                    poseStack.translate(ox, oy, oz);
                    poseStack.mulPose(Axis.YP.rotationDegrees(-a * Mth.RAD_TO_DEG));
                    poseStack.mulPose(Axis.XP.rotationDegrees(age * 6.0F + i * 30.0F));
                    float sLen = Math.max(0.32F, r * 0.20F) * env;
                    if (i % 2 == 0) {
                        MagicMesh.emitCrystalShardY(poseStack, shardBuf, sLen, sLen * 0.36F,
                                0.92F, 0.98F, 1.00F, 1.0F, true, iceLight);
                    } else {
                        MagicMesh.emitFacetedIceSlab(poseStack, blockBuf, sLen * 0.36F, sLen * 0.46F, sLen * 0.24F, sLen * 0.08F,
                                0.88F, 0.97F, 1.00F, iceLight);
                    }
                    poseStack.popPose();
                }
            } else if (element == DragonWaveEntity.ELEMENT_FIRE) {
                ResourceLocation shellTex = MagicMesh.frame(MagicMesh.TEX_FIRE_SHELL, age, 2.0F, 0);
                VertexConsumer fireBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(shellTex));
                for (int i = 0; i < 4; i++) {
                    float a = (Mth.HALF_PI * i) + age * 0.18F;
                    poseStack.pushPose();
                    poseStack.translate(Mth.cos(a) * r * 0.95F, Mth.sin(a) * r * 0.78F, len * 0.12F);
                    poseStack.mulPose(Axis.ZP.rotationDegrees(a * Mth.RAD_TO_DEG));
                    MagicMesh.emitCrossedPlanesZ(poseStack, fireBuf, -len * 0.65F, len * 0.68F, r * 0.26F * env,
                            0.0F, 1.0F, 1.00F, 0.84F, 0.54F, 1.0F, true, LightTexture.FULL_BRIGHT);
                    poseStack.popPose();
                }
            } else {
                ResourceLocation orbTex = MagicMesh.frame(MagicMesh.TEX_LIGHTNING_ORB, age, 2.0F, 0);
                VertexConsumer orbBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(orbTex));
                for (int i = 0; i < 4; i++) {
                    float a = age * 0.28F + i * Mth.HALF_PI;
                    float sz = Math.max(0.14F, r * 0.10F) * env;
                    poseStack.pushPose();
                    poseStack.translate(Mth.cos(a) * r * 1.18F, Mth.sin(a * 2.0F) * r * 0.38F, Mth.sin(a) * len * 0.68F);
                    poseStack.mulPose(Axis.YP.rotationDegrees(age * 16.0F + i * 45.0F));
                    poseStack.mulPose(Axis.XP.rotationDegrees(age * 12.0F));
                    MagicMesh.emitBox(poseStack, orbBuf, sz, sz, sz,
                            0.94F, 0.96F, 1.00F, 1.0F, true, LightTexture.FULL_BRIGHT);
                    poseStack.popPose();
                }
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static void renderDragonCocoonVfx(
            DragonWaveEntity entity, float age, int duration, float partialTick,
            PoseStack poseStack, MultiBufferSource buffers
    ) {
        float inT = Mth.clamp(age / 7.0F, 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / 12.0F, 0.0F, 1.0F);
        float alpha = DragonMath.smoothstep(inT) * DragonMath.smoothstep(outT);
        if (alpha < 0.008F) {
            return;
        }

        int element = entity.getElement();
        float r = entity.getRadius();
        float len = entity.getSecondarySize();
        float pulse = 1.0F + 0.035F * Mth.sin(age * 0.25F);

        poseStack.pushPose();
        try {
            Quaternionf bodyQuat = applyFollowAndBody(entity, partialTick, poseStack);
            if (bodyQuat != null) {
                poseStack.mulPose(bodyQuat);
            }

            VertexConsumer ringBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_RING_SHOCKWAVE));

            if (element == DragonWaveEntity.ELEMENT_FIRE) {
                VertexConsumer fireBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_VORTEX_FIRE));
                float vScroll = age * 0.24F;
                MagicMesh.emitPolygonalPrismZ(poseStack, fireBuf, 8,
                        -len * 0.85F, r * 1.44F * pulse, len * 0.78F, r * 0.14F,
                        vScroll, vScroll + 2.0F, age * 0.10F, age * 0.10F + 1.1F,
                        1.00F, 0.78F, 0.42F, alpha * 0.66F, true, false, LightTexture.FULL_BRIGHT);

                for (int i = 0; i < 2; i++) {
                    float cyc = ((age * 0.12F) + i * 0.5F) % 1.0F;
                    float zRing = Mth.lerp(cyc, len * 0.68F, -len * 0.78F);
                    float rRing = Mth.lerp(cyc, r * 0.65F, r * 1.42F);
                    float ra = Mth.sin(cyc * Mth.PI) * alpha * 0.72F;
                    MagicMesh.emitFlatXY(poseStack, ringBuf, rRing, rRing, zRing, age * (i == 0 ? 10.0F : -12.0F),
                            1.00F, 0.66F, 0.16F, ra);
                }
            } else if (element == DragonWaveEntity.ELEMENT_ICE) {
                VertexConsumer circleBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_CIRCLE_ICE));
                MagicMesh.emitFlatXZ(poseStack, circleBuf, r * 1.24F * pulse, -r * 0.32F, age * 4.2F,
                        0.58F, 0.94F, 1.00F, alpha * 0.62F);

                poseStack.pushPose();
                poseStack.mulPose(Axis.XP.rotationDegrees(22.0F));
                MagicMesh.emitFlatXZ(poseStack, ringBuf, r * 1.28F * pulse, 0.0F, -age * 5.6F,
                        0.72F, 0.96F, 1.00F, alpha * 0.52F);
                poseStack.popPose();
            } else {
                poseStack.pushPose();
                poseStack.mulPose(Axis.XP.rotationDegrees(28.0F));
                MagicMesh.emitFlatXZ(poseStack, ringBuf, r * 1.22F * pulse, 0.0F, age * 10.5F,
                        0.42F, 0.90F, 1.00F, alpha * 0.72F);
                poseStack.popPose();

                poseStack.pushPose();
                poseStack.mulPose(Axis.XP.rotationDegrees(-32.0F));
                MagicMesh.emitFlatXZ(poseStack, ringBuf, r * 1.28F * pulse, 0.0F, -age * 12.0F,
                        0.72F, 0.44F, 1.00F, alpha * 0.68F);
                poseStack.popPose();

                ResourceLocation arcTex = MagicMesh.frame(MagicMesh.TEX_LIGHTNING_ARC, age, 1.5F, 0);
                VertexConsumer arcBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(arcTex));
                int phase = Mth.floor(age * 0.55F);
                for (int i = 0; i < 4; i++) {
                    float a0 = i * Mth.HALF_PI + age * 0.22F;
                    float a1 = a0 + 1.65F;
                    Vector3f p0 = new Vector3f(Mth.cos(a0) * r * 1.12F, Mth.sin(a0 * 2.0F) * r * 0.42F, Mth.sin(a0) * len * 0.68F);
                    Vector3f p1 = new Vector3f(Mth.cos(a1) * r * 1.12F, Mth.cos(a1 * 2.0F) * r * 0.42F, Mth.sin(a1) * len * 0.68F);
                    MagicMesh.emitJaggedBolt(poseStack, arcBuf, p0, p1,
                            Math.max(0.055F, r * 0.032F), r * 0.34F,
                            5, 0, entity.getId() * 31 + i * 71, phase, -age * 0.28F,
                            i % 2 == 0 ? 0.46F : 0.72F, i % 2 == 0 ? 0.90F : 0.44F, 1.00F, alpha * 0.88F);
                }
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static void renderGustArc(
            DragonWaveEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers
    ) {
        float t = Mth.clamp(age / (float) duration, 0.0F, 1.0F);
        float inv = 1.0F - t;
        float progress = MagicMesh.easeOutCubic(t);
        float alpha = DragonMath.smoothstep(Mth.clamp(t * 7.0F, 0.0F, 1.0F)) * DragonMath.smoothstep(inv);
        if (alpha < 0.008F) {
            return;
        }

        int element = entity.getElement();
        float arcR = Mth.lerp(progress, entity.getRadius(), entity.getSecondarySize());
        float curZ = Mth.lerp(progress, 0.8F, entity.getTravelDist());
        float slashDepth = Math.max(0.75F, arcR * 0.42F);
        float[] coreRgb = MagicMesh.getCoreRgb(element);
        float[] primaryRgb = MagicMesh.getPrimaryRgb(element);
        float[] accentRgb = MagicMesh.getAccentRgb(element);

        poseStack.pushPose();
        try {
            poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getWaveYaw()));
            poseStack.mulPose(Axis.XP.rotationDegrees(entity.getWavePitch()));
            poseStack.translate(0.0D, 0.0D, curZ);

            VertexConsumer slashBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_SLASH_ARC));
            boolean fire = element == DragonWaveEntity.ELEMENT_FIRE;

            MagicMesh.emitCrescentSlash(poseStack, slashBuf, arcR, slashDepth, 0.0F,
                    primaryRgb[0], primaryRgb[1], primaryRgb[2], alpha * (fire ? 0.88F : 0.94F));

            poseStack.pushPose();
            poseStack.translate(0.0D, 0.06D, 0.16D);
            MagicMesh.emitCrescentSlash(poseStack, slashBuf, arcR * 0.92F, slashDepth * 0.72F, 0.0F,
                    coreRgb[0], coreRgb[1], coreRgb[2], alpha * (fire ? 0.80F : 0.88F));
            poseStack.popPose();

            for (int tilt = -1; tilt <= 1; tilt += 2) {
                poseStack.pushPose();
                poseStack.mulPose(Axis.ZP.rotationDegrees(tilt * 24.0F));
                MagicMesh.emitCrescentSlash(poseStack, slashBuf, arcR * 0.96F, slashDepth * 0.82F, -0.35F,
                        accentRgb[0], accentRgb[1], accentRgb[2], alpha * (fire ? 0.54F : 0.56F));
                poseStack.popPose();
            }

            if (element == DragonWaveEntity.ELEMENT_LIGHTNING) {
                ResourceLocation arcTex = MagicMesh.frame(MagicMesh.TEX_LIGHTNING_ARC, age, 1.5F, 0);
                VertexConsumer arcBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(arcTex));
                int phase = Mth.floor(age * 0.75F);
                float halfSpan = arcR * 0.86F;
                Vector3f left = new Vector3f(-halfSpan, 0.0F, -slashDepth * 0.25F);
                Vector3f mid = new Vector3f(0.0F, 0.0F, arcR * 0.62F);
                Vector3f right = new Vector3f(halfSpan, 0.0F, -slashDepth * 0.25F);
                MagicMesh.emitJaggedBolt(poseStack, arcBuf, left, mid, Math.max(0.08F, arcR * 0.032F), arcR * 0.18F,
                        4, 0, entity.getId() * 13, phase, -age * 0.30F, 0.42F, 0.90F, 1.00F, alpha * 0.90F);
                MagicMesh.emitJaggedBolt(poseStack, arcBuf, mid, right, Math.max(0.08F, arcR * 0.032F), arcR * 0.18F,
                        4, 0, entity.getId() * 29, phase, -age * 0.30F, 0.72F, 0.46F, 1.00F, alpha * 0.90F);
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static void renderHelixPillar(
            DragonWaveEntity entity, float age, int duration, float partialTick,
            PoseStack poseStack, MultiBufferSource buffers
    ) {
        float inT = Mth.clamp(age / Math.max(1.0F, Math.min(4.0F, duration * 0.20F)), 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / Math.max(1.0F, Math.min(9.0F, duration * 0.30F)), 0.0F, 1.0F);
        float alpha = DragonMath.smoothstep(inT) * DragonMath.smoothstep(outT);
        if (alpha < 0.008F) {
            return;
        }

        int element = entity.getElement();
        float helixR = entity.getRadius() * (0.45F + 0.55F * MagicMesh.easeOutCubic(inT));
        float length = entity.getSecondarySize();
        float yawDeg = entity.getWaveYaw();
        float pitchDeg = entity.getWavePitch();

        poseStack.pushPose();
        try {
            TamableAnimal followed = entity.resolveFollowedDragon();
            if (followed != null && followed.isAlive() && !followed.isRemoved() && !IafCompat.dragon(followed).iaf$isModelDead()) {
                Vec3 smoothOrigin = entity.computeFollowedAnchor(followed, partialTick);
                double rx = Mth.lerp(partialTick, entity.xOld, entity.getX());
                double ry = Mth.lerp(partialTick, entity.yOld, entity.getY());
                double rz = Mth.lerp(partialTick, entity.zOld, entity.getZ());
                poseStack.translate(smoothOrigin.x - rx, smoothOrigin.y - ry, smoothOrigin.z - rz);

                Vec3 aim = entity.computeFollowedAimDirection(followed, partialTick);
                yawDeg = DragonMagicCircleEntity.yawFromDirection(aim);
                pitchDeg = DragonMagicCircleEntity.pitchFromDirection(aim);
                length = entity.raycastLength(followed, smoothOrigin, aim);
            }

            float curLen = Math.max(1.0F, length * MagicMesh.easeOutCubic(Mth.clamp(age / 3.0F, 0.0F, 1.0F)));
            poseStack.mulPose(Axis.YP.rotationDegrees(-yawDeg));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitchDeg));

            ResourceLocation ribbonTex = switch (element) {
                case DragonWaveEntity.ELEMENT_ICE -> MagicMesh.TEX_VORTEX_ICE;
                case DragonWaveEntity.ELEMENT_LIGHTNING -> MagicMesh.frame(MagicMesh.TEX_LIGHTNING_ARC, age, 1.5F, 0);
                default -> MagicMesh.TEX_VORTEX_FIRE;
            };
            float[] coreRgb = MagicMesh.getCoreRgb(element);
            float[] primaryRgb = MagicMesh.getPrimaryRgb(element);
            float[] accentRgb = MagicMesh.getAccentRgb(element);

            VertexConsumer ribbonBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(ribbonTex));
            float turns = Mth.clamp(curLen * 0.095F, 1.6F, 4.4F);
            int steps = Mth.clamp((int) (curLen * 0.95F), 14, 34);
            float ribbonHalfW = Math.max(0.28F, helixR * 0.25F);

            boolean fire = element == DragonWaveEntity.ELEMENT_FIRE;
            for (int i = 0; i < 3; i++) {
                float phase = -age * 0.34F + i * (Mth.TWO_PI / 3.0F);
                float[] rgb = (i == 0) ? coreRgb : (i == 1 ? primaryRgb : accentRgb);
                float rr = fire ? 1.00F : rgb[0];
                float rg = fire ? (i == 0 ? 0.88F : (i == 1 ? 0.74F : 0.82F)) : rgb[1];
                float rb = fire ? (i == 0 ? 0.54F : (i == 1 ? 0.36F : 0.46F)) : rgb[2];
                MagicMesh.emitHelicalRibbonZ(poseStack, ribbonBuf,
                        0.2F, curLen, helixR * 0.92F, helixR * 1.05F,
                        ribbonHalfW, turns, phase, steps, -age * 0.24F,
                        rr, rg, rb, alpha * (fire ? 0.80F : 0.86F));
            }

            VertexConsumer ringBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_RING_SHOCKWAVE));
            for (int i = 0; i < 4; i++) {
                float cyc = ((age * 0.075F) + i * 0.25F) % 1.0F;
                float rz = 0.5F + cyc * curLen;
                float ra = Mth.sin(cyc * Mth.PI) * alpha * (fire ? 0.70F : 0.72F);
                MagicMesh.emitFlatXY(poseStack, ringBuf, helixR * 1.32F, helixR * 1.32F, rz,
                        age * (i % 2 == 0 ? 9.0F : -11.0F), accentRgb[0], accentRgb[1], accentRgb[2], ra);
            }
        } finally {
            poseStack.popPose();
        }
    }
}
