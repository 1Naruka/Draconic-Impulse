package com.draconicimpulse.compat.irons.client;

import com.draconicimpulse.client.DraconicRenderTypes;
import com.draconicimpulse.client.DragonClientEffects;
import com.draconicimpulse.client.DragonPostVfxRenderer;
import com.draconicimpulse.client.ShaderCompat;
import com.draconicimpulse.compat.irons.entity.DragonConstructEntity;
import com.draconicimpulse.entity.DragonMagicCircleEntity;
import com.draconicimpulse.entity.DragonMath;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import org.joml.Vector3f;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public class DragonConstructRenderer extends EntityRenderer<DragonConstructEntity> {
    public DragonConstructRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
        this.shadowStrength = 0.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(DragonConstructEntity entity) {
        return switch (entity.getStyle()) {
            case DragonConstructEntity.STYLE_GLACIER_BLOCK -> MagicMesh.TEX_GLACIER_CHUNK;
            case DragonConstructEntity.STYLE_AVALANCHE_SLAB -> MagicMesh.TEX_AVALANCHE_ICE;
            case DragonConstructEntity.STYLE_EMBER_BRAND -> MagicMesh.TEX_CIRCLE_FIRE;
            case DragonConstructEntity.STYLE_MAGMA_METEOR -> MagicMesh.TEX_MAGMA_METEOR;
            case DragonConstructEntity.STYLE_FULMINATING_ORB -> MagicMesh.TEX_LIGHTNING_ORB[0];
            case DragonConstructEntity.STYLE_TEMPEST_CAGE -> MagicMesh.TEX_PYLON_LIGHTNING;
            case DragonConstructEntity.STYLE_IMPLOSION_CORE -> MagicMesh.TEX_IMPLOSION_CORE[0];
            default -> MagicMesh.TEX_LIGHTNING_ARC[0];
        };
    }

    @Override
    public void render(
            DragonConstructEntity entity, float entityYaw, float partialTick,
            PoseStack poseStack, MultiBufferSource bufferSource, int packedLight
    ) {
        int duration = Math.max(2, entity.getDuration());
        float age = entity.tickCount + partialTick;
        if (age >= duration) {
            return;
        }

        int style = entity.getStyle();
        renderSolidPass(entity, style, age, duration, poseStack, bufferSource, packedLight);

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

    private static void renderSolidPass(
            DragonConstructEntity entity, int style, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        switch (style) {
            case DragonConstructEntity.STYLE_MAGMA_METEOR ->
                    renderMagmaMeteorSolid(entity, age, duration, poseStack, buffers);
            case DragonConstructEntity.STYLE_GLACIER_BLOCK ->
                    renderGlacierBlockSolid(entity, age, duration, poseStack, buffers, packedLight);
            case DragonConstructEntity.STYLE_AVALANCHE_SLAB ->
                    renderAvalancheSlabSolid(entity, age, duration, poseStack, buffers, packedLight);
            case DragonConstructEntity.STYLE_TEMPEST_CAGE ->
                    renderTempestCageSolid(entity, age, duration, poseStack, buffers);
            case DragonConstructEntity.STYLE_IMPLOSION_CORE ->
                    renderImplosionCoreSolid(entity, age, duration, poseStack, buffers);
            default -> {
            }
        }
    }

    private static void renderEmissivePass(
            DragonConstructEntity entity, int style, float age, int duration, float partialTick,
            PoseStack poseStack, MultiBufferSource buffers
    ) {
        switch (style) {
            case DragonConstructEntity.STYLE_MAGMA_METEOR ->
                    renderMagmaMeteorVfx(entity, age, duration, poseStack, buffers);
            case DragonConstructEntity.STYLE_GLACIER_BLOCK ->
                    renderGlacierBlockVfx(entity, age, duration, poseStack, buffers);
            case DragonConstructEntity.STYLE_FULMINATING_ORB ->
                    renderFulminatingOrbVfx(entity, age, duration, poseStack, buffers);
            case DragonConstructEntity.STYLE_TEMPEST_CAGE ->
                    renderTempestCageVfx(entity, age, duration, poseStack, buffers);
            case DragonConstructEntity.STYLE_LIGHTNING_BOLT ->
                    renderLightningBoltVfx(entity, age, duration, partialTick, poseStack, buffers);
            case DragonConstructEntity.STYLE_IMPLOSION_CORE ->
                    renderImplosionCoreVfx(entity, age, duration, poseStack, buffers);
            case DragonConstructEntity.STYLE_EMBER_BRAND ->
                    renderEmberBrandVfx(entity, age, duration, poseStack, buffers);
            case DragonConstructEntity.STYLE_AVALANCHE_SLAB ->
                    renderAvalancheSlabVfx(entity, age, duration, poseStack, buffers);
            default -> {
            }
        }
    }

    private static void renderMagmaMeteorSolid(
            DragonConstructEntity entity, float age, int duration, PoseStack poseStack, MultiBufferSource buffers
    ) {
        float radius = entity.getRadius();
        int seed = entity.getVisualSeed();
        boolean solar = entity.getExtraInt() == 1;
        float inT = Mth.clamp(age / 2.0F, 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / 3.0F, 0.0F, 1.0F);
        if (DragonMath.smoothstep(inT) * DragonMath.smoothstep(outT) < 0.05F) {
            return;
        }
        float curR = radius * (0.45F + 0.55F * MagicMesh.easeOutCubic(inT));
        float f = age + (seed & 63);
        float swirlX = Mth.cos(0.08F * f) * 130.0F;
        float swirlY = Mth.sin(0.08F * f) * 130.0F;
        float swirlZ = Mth.cos(0.08F * f + 2.1F) * 130.0F;

        poseStack.pushPose();
        try {
            poseStack.pushPose();
            poseStack.mulPose(Axis.XP.rotationDegrees(swirlX));
            poseStack.mulPose(Axis.YP.rotationDegrees(swirlY));
            poseStack.mulPose(Axis.ZP.rotationDegrees(swirlZ));

            if (solar) {
                VertexConsumer coreBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(MagicMesh.TEX_FIRE_CORE));
                MagicMesh.emitUvBox(poseStack, coreBuf, curR * 0.44F, curR * 0.44F, curR * 0.44F,
                        false, 1.00F, 0.88F, 0.52F, 1.0F, false, true, LightTexture.FULL_BRIGHT);
            } else {
                VertexConsumer coreBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(MagicMesh.TEX_FIRE_CORE));
                MagicMesh.emitUvBox(poseStack, coreBuf, curR * 0.38F, curR * 0.38F, curR * 0.38F,
                        false, 1.00F, 0.84F, 0.46F, 1.0F, false, true, LightTexture.FULL_BRIGHT);

                VertexConsumer rockBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(MagicMesh.TEX_MAGMA_METEOR));
                MagicMesh.emitUvBox(poseStack, rockBuf, curR * 0.72F, curR * 0.72F, curR * 0.72F,
                        false, 1.00F, 0.92F, 0.84F, 1.0F, false, true, LightTexture.FULL_BRIGHT);
            }

            ResourceLocation swirlTex = MagicMesh.frame(MagicMesh.TEX_FIRE_SHELL, age, 1.6F, seed & 3);
            VertexConsumer swirlBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(swirlTex));
            poseStack.mulPose(Axis.XP.rotationDegrees(swirlX * 0.85F));
            poseStack.mulPose(Axis.YP.rotationDegrees(-swirlY * 0.85F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(swirlZ * 0.85F));
            float cageR = curR * (solar ? 0.78F : 0.86F);
            MagicMesh.emitUvBox(poseStack, swirlBuf, cageR, cageR, cageR,
                    false, 1.00F, solar ? 0.86F : 0.80F, solar ? 0.58F : 0.48F, 1.0F, false, true, LightTexture.FULL_BRIGHT);
            poseStack.popPose();

            Vec3 vel = entity.getCurrentSimVelocity();
            poseStack.pushPose();
            if (vel.lengthSqr() > 1.0E-5D) {
                Vec3 dir = vel.normalize();
                poseStack.mulPose(Axis.YP.rotationDegrees(-DragonMagicCircleEntity.yawFromDirection(dir)));
                poseStack.mulPose(Axis.XP.rotationDegrees(DragonMagicCircleEntity.pitchFromDirection(dir)));
            }
            poseStack.translate(0.0D, 0.0D, -curR * 0.16D);
            ResourceLocation mantleTex = MagicMesh.frame(MagicMesh.TEX_FIRE_SHELL, age, 1.4F, (seed + 2) & 3);
            VertexConsumer mantleBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(mantleTex));
            MagicMesh.emitUvBox(poseStack, mantleBuf, curR * 0.86F, curR * 0.86F, curR * 1.16F,
                    true, 1.00F, solar ? 0.78F : 0.72F, solar ? 0.46F : 0.38F, 1.0F, false, true, LightTexture.FULL_BRIGHT);
            poseStack.popPose();
        } finally {
            poseStack.popPose();
        }
    }

    private static void renderMagmaMeteorVfx(
            DragonConstructEntity entity, float age, int duration, PoseStack poseStack, MultiBufferSource buffers
    ) {
        float radius = entity.getRadius();
        int seed = entity.getVisualSeed();
        boolean solar = entity.getExtraInt() == 1;
        float inT = Mth.clamp(age / 2.0F, 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / 3.0F, 0.0F, 1.0F);
        float alpha = DragonMath.smoothstep(inT) * DragonMath.smoothstep(outT);
        if (alpha < 0.01F) {
            return;
        }
        float curR = radius * (0.45F + 0.55F * MagicMesh.easeOutCubic(inT));

        poseStack.pushPose();
        try {
            float f = age + (seed & 63);
            poseStack.pushPose();
            poseStack.mulPose(Axis.XP.rotationDegrees(Mth.cos(0.09F * f) * 140.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(Mth.sin(0.09F * f) * 140.0F));
            ResourceLocation auraTex = MagicMesh.frame(MagicMesh.TEX_FIRE_SHELL, age, 1.5F, (seed + 1) & 3);
            VertexConsumer auraBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(auraTex));
            float auraR = curR * (solar ? 0.94F : 0.98F);
            MagicMesh.emitBox(poseStack, auraBuf, auraR, auraR, auraR,
                    1.00F, solar ? 0.86F : 0.78F, solar ? 0.52F : 0.42F, alpha * (solar ? 0.76F : 0.68F), false, LightTexture.FULL_BRIGHT);
            poseStack.popPose();

            Vec3 vel = entity.getCurrentSimVelocity();
            if (vel.lengthSqr() <= 1.0E-5D) {
                return;
            }
            Vec3 dir = vel.normalize();
            float yaw = DragonMagicCircleEntity.yawFromDirection(dir);
            float pitch = DragonMagicCircleEntity.pitchFromDirection(dir);

            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitch));

            VertexConsumer wakeBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_VORTEX_FIRE));
            float tailLen = curR * (solar ? 2.9F : 3.4F);
            float vScroll = age * 0.34F;
            poseStack.pushPose();
            poseStack.mulPose(Axis.ZP.rotationDegrees(age * 11.0F));
            MagicMesh.emitCrossedPlanesZ(poseStack, wakeBuf, -tailLen, curR * 0.35F, curR * 0.84F,
                    vScroll, vScroll + 1.6F, 1.00F, solar ? 0.86F : 0.76F, solar ? 0.52F : 0.40F, alpha * 0.78F, false, LightTexture.FULL_BRIGHT);
            poseStack.popPose();

            if (solar) {
                VertexConsumer ringBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_RING_SHOCKWAVE));
                MagicMesh.emitFlatXY(poseStack, ringBuf, curR * 1.04F, curR * 1.04F, -curR * 0.12F, age * 12.0F,
                        1.00F, 0.68F, 0.18F, alpha * 0.72F);
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static void renderGlacierBlockSolid(
            DragonConstructEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float radius = entity.getRadius();
        int hoverTicks = Math.max(4, entity.getExtraInt());
        int seed = entity.getVisualSeed();

        float formT = Mth.clamp(age / Math.min(7.0F, hoverTicks * 0.6F), 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / 4.0F, 0.0F, 1.0F);
        if (formT * outT < 0.02F) {
            return;
        }
        float scale = 0.28F + 0.72F * MagicMesh.easeOutBack(formT);
        boolean falling = age > hoverTicks;
        int light = LightTexture.pack(Math.max(12, LightTexture.block(packedLight)), Math.max(12, LightTexture.sky(packedLight)));

        poseStack.pushPose();
        try {
            if (!falling) {
                poseStack.translate(0.0D, Mth.sin(age * 0.45F) * 0.18F, 0.0D);
            }
            poseStack.mulPose(Axis.YP.rotationDegrees(age * (falling ? 5.2F : 2.0F) + (seed & 255)));
            poseStack.mulPose(Axis.XP.rotationDegrees(Mth.sin(age * 0.12F) * 6.0F));

            float r = radius * scale;
            VertexConsumer chunkBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(MagicMesh.TEX_GLACIER_CHUNK));
            MagicMesh.emitFacetedIceSlab(poseStack, chunkBuf, r * 0.84F, r * 1.02F, r * 0.80F, r * 0.14F, 0.96F, 0.99F, 1.00F, light);

            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(42.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(14.0F));
            VertexConsumer slabBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(MagicMesh.TEX_AVALANCHE_ICE));
            MagicMesh.emitFacetedIceSlab(poseStack, slabBuf, r * 0.68F, r * 0.78F, r * 0.64F, -r * 0.12F, 0.88F, 0.97F, 1.00F, light);
            poseStack.popPose();

            VertexConsumer crystalBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(MagicMesh.TEX_ICE_CRYSTAL));
            for (int i = 0; i < 6; i++) {
                float az = i * 60.0F + MagicMesh.hashSigned(seed, 50 + i) * 18.0F;
                float el = (i % 2 == 0 ? 44.0F : -30.0F) + MagicMesh.hashSigned(seed, 70 + i) * 18.0F;
                float tuskLen = r * (0.68F + 0.30F * MagicMesh.hash01(seed, 90 + i));
                float tuskRad = r * (0.24F + 0.08F * MagicMesh.hash01(seed, 110 + i));
                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(az));
                poseStack.mulPose(Axis.XP.rotationDegrees(el));
                MagicMesh.emitIcePrismZ(poseStack, crystalBuf, 4, r * 0.44F, tuskRad, r * 0.44F + tuskLen * 0.48F, tuskRad * 0.55F,
                        0.88F, 0.36F, Mth.HALF_PI * 0.5F, 0.90F, 0.97F, 1.00F, light);
                MagicMesh.emitIcePrismZ(poseStack, crystalBuf, 4, r * 0.44F + tuskLen * 0.48F, tuskRad * 0.55F, r * 0.44F + tuskLen, 0.0F,
                        0.36F, 0.00F, Mth.HALF_PI * 0.5F, 0.98F, 1.00F, 1.00F, light);
                poseStack.popPose();
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static void renderGlacierBlockVfx(
            DragonConstructEntity entity, float age, int duration, PoseStack poseStack, MultiBufferSource buffers
    ) {
        float radius = entity.getRadius();
        int hoverTicks = Math.max(4, entity.getExtraInt());
        float formT = Mth.clamp(age / Math.min(7.0F, hoverTicks * 0.6F), 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / 4.0F, 0.0F, 1.0F);
        float alpha = DragonMath.smoothstep(formT) * DragonMath.smoothstep(outT);
        if (alpha < 0.01F) {
            return;
        }
        float scale = 0.28F + 0.72F * MagicMesh.easeOutBack(formT);
        boolean falling = age > hoverTicks;

        poseStack.pushPose();
        try {
            if (falling) {
                VertexConsumer windBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_VORTEX_ICE));
                poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(age * 9.0F));
                float vScroll = -age * 0.28F;
                MagicMesh.emitCrossedPlanesZ(poseStack, windBuf, -radius * 0.3F, radius * 3.2F * scale, radius * 1.15F * scale,
                        vScroll, vScroll + 2.0F, 0.72F, 0.96F, 1.00F, alpha * 0.72F, false, LightTexture.FULL_BRIGHT);
            } else {
                VertexConsumer ringBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_CIRCLE_ICE));
                MagicMesh.emitFlatXZ(poseStack, ringBuf, radius * 1.35F * scale, -radius * 0.85F, age * 4.5F,
                        0.76F, 0.96F, 1.00F, alpha * 0.70F);
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static void renderFulminatingOrbVfx(
            DragonConstructEntity entity, float age, int duration, PoseStack poseStack, MultiBufferSource buffers
    ) {
        float radius = entity.getRadius();
        int seed = entity.getVisualSeed();
        float inT = Mth.clamp(age / 3.5F, 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / 5.0F, 0.0F, 1.0F);
        float alpha = DragonMath.smoothstep(inT) * DragonMath.smoothstep(outT);
        if (alpha < 0.01F) {
            return;
        }
        float r = radius * (0.35F + 0.65F * MagicMesh.easeOutBack(inT)) * (1.0F + 0.06F * Mth.sin(age * 0.8F));

        poseStack.pushPose();
        try {
            for (int i = 0; i < 3; i++) {
                poseStack.pushPose();
                float f = age + i * 77.0F;
                float dirSign = (i % 2 == 0) ? 1.0F : -1.0F;
                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.cos(0.085F * f) * 180.0F * dirSign));
                poseStack.mulPose(Axis.YP.rotationDegrees(Mth.sin(0.085F * f) * 180.0F * dirSign));
                poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.cos(0.075F * f + 1.8F) * 180.0F * dirSign));

                float boxR = r * (0.96F - i * 0.22F);
                ResourceLocation tex = MagicMesh.frame(MagicMesh.TEX_LIGHTNING_ORB, age, 1.5F, i);
                VertexConsumer buf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(tex));
                float cr = i == 2 ? 0.96F : (i == 1 ? 0.45F : 0.64F);
                float cg = i == 2 ? 0.98F : (i == 1 ? 0.92F : 0.46F);
                float cb = 1.00F;
                MagicMesh.emitBox(poseStack, buf, boxR, boxR, boxR, cr, cg, cb, alpha * (0.72F + i * 0.12F), false, LightTexture.FULL_BRIGHT);
                poseStack.popPose();
            }

            ResourceLocation arcTex = MagicMesh.frame(MagicMesh.TEX_LIGHTNING_ARC, age, 1.2F, 0);
            VertexConsumer arcBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(arcTex));
            int phase = Mth.floor(age * 0.55F);
            for (int i = 0; i < 4; i++) {
                float a0 = i * Mth.HALF_PI + age * 0.26F;
                float a1 = a0 + 1.35F;
                Vector3f p0 = new Vector3f(Mth.cos(a0) * r * 0.65F, Mth.sin(age * 0.4F + i * 1.7F) * r * 0.55F, Mth.sin(a0) * r * 0.65F);
                Vector3f p1 = new Vector3f(Mth.cos(a1) * r * 1.48F, Mth.cos(age * 0.35F + i * 2.1F) * r * 0.68F, Mth.sin(a1) * r * 1.48F);
                MagicMesh.emitJaggedBolt(poseStack, arcBuf, p0, p1, Math.max(0.07F, r * 0.085F), r * 0.38F,
                        4, 0, seed + i * 53, phase, -age * 0.28F, 0.44F, 0.88F, 1.00F, alpha * 0.90F);
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static void renderTempestCageSolid(
            DragonConstructEntity entity, float age, int duration, PoseStack poseStack, MultiBufferSource buffers
    ) {
        float cageR = entity.getRadius();
        float pillarH = entity.getConstructHeight();
        int count = Mth.clamp(entity.getExtraInt(), 4, 12);
        float riseT = Mth.clamp(age / 6.0F, 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / 8.0F, 0.0F, 1.0F);
        if (outT < 0.05F) {
            return;
        }
        float curH = pillarH * MagicMesh.easeOutBack(riseT) * (0.25F + 0.75F * DragonMath.smoothstep(outT));
        float pR = Math.max(0.28F, cageR * 0.058F);

        VertexConsumer pylonBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(MagicMesh.TEX_PYLON_LIGHTNING));
        for (int i = 0; i < count; i++) {
            float angle = (Mth.TWO_PI * i) / count;
            float px = Mth.cos(angle) * cageR;
            float pz = Mth.sin(angle) * cageR;

            poseStack.pushPose();
            poseStack.translate(px, 0.0D, pz);
            poseStack.mulPose(Axis.YP.rotationDegrees(-angle * Mth.RAD_TO_DEG));
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            MagicMesh.emitSquarePrismZ(poseStack, pylonBuf, -0.15F, pR * 1.45F, curH * 0.16F, pR * 1.05F,
                    0.82F, 1.0F, 0.92F, 0.95F, 1.00F, 1.0F, true, LightTexture.FULL_BRIGHT);
            MagicMesh.emitSquarePrismZ(poseStack, pylonBuf, curH * 0.16F, pR * 1.05F, curH * 0.86F, pR * 0.72F,
                    0.18F, 0.82F, 0.95F, 0.97F, 1.00F, 1.0F, true, LightTexture.FULL_BRIGHT);
            MagicMesh.emitSquarePrismZ(poseStack, pylonBuf, curH * 0.86F, pR * 0.72F, curH * 1.06F, 0.0F,
                    0.0F, 0.18F, 0.98F, 0.98F, 1.00F, 1.0F, true, LightTexture.FULL_BRIGHT);
            poseStack.popPose();
        }
    }

    private static void renderTempestCageVfx(
            DragonConstructEntity entity, float age, int duration, PoseStack poseStack, MultiBufferSource buffers
    ) {
        float cageR = entity.getRadius();
        float pillarH = entity.getConstructHeight();
        int count = Mth.clamp(entity.getExtraInt(), 4, 12);
        int seed = entity.getVisualSeed();

        float riseT = Mth.clamp(age / 6.0F, 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / 10.0F, 0.0F, 1.0F);
        float alpha = DragonMath.smoothstep(Mth.clamp(age / 3.0F, 0.0F, 1.0F)) * DragonMath.smoothstep(outT);
        if (alpha < 0.01F) {
            return;
        }
        float curH = pillarH * MagicMesh.easeOutBack(riseT);
        float pR = Math.max(0.28F, cageR * 0.058F);

        VertexConsumer ringBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_RING_SHOCKWAVE));
        ResourceLocation arcTex = MagicMesh.frame(MagicMesh.TEX_LIGHTNING_ARC, age, 1.3F, 0);
        VertexConsumer arcBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(arcTex));

        Vector3f[] midPts = new Vector3f[count];
        Vector3f[] topPts = new Vector3f[count];
        for (int i = 0; i < count; i++) {
            float angle = (Mth.TWO_PI * i) / count;
            float px = Mth.cos(angle) * cageR;
            float pz = Mth.sin(angle) * cageR;
            midPts[i] = new Vector3f(px, curH * 0.48F, pz);
            topPts[i] = new Vector3f(px, curH * 0.90F, pz);

            poseStack.pushPose();
            poseStack.translate(px, curH * 0.90F, pz);
            MagicMesh.emitFlatXZ(poseStack, ringBuf, pR * 2.1F, 0.0F, age * 9.0F + i * 45.0F,
                    0.44F, 0.92F, 1.00F, alpha * 0.88F);
            poseStack.popPose();
        }

        if (riseT > 0.40F) {
            float arcAlpha = alpha * DragonMath.smoothstep((riseT - 0.40F) / 0.60F);
            int phase = Mth.floor(age * 0.50F);
            float arcW = Math.max(0.11F, cageR * 0.022F);
            float jitter = Math.max(0.30F, cageR * 0.08F);

            for (int i = 0; i < count; i++) {
                int next = (i + 1) % count;
                MagicMesh.emitJaggedBolt(poseStack, arcBuf, midPts[i], midPts[next], arcW, jitter, 5, 1,
                        seed + i * 67, phase, -age * 0.25F, 0.40F, 0.90F, 1.00F, arcAlpha * 0.94F);
                MagicMesh.emitJaggedBolt(poseStack, arcBuf, topPts[i], topPts[next], arcW * 1.15F, jitter * 1.1F, 5, 1,
                        seed + 500 + i * 83, phase + 1, age * 0.22F, 0.66F, 0.42F, 1.00F, arcAlpha * 0.96F);
            }
        }
    }

    private static void renderLightningBoltVfx(
            DragonConstructEntity entity, float age, int duration, float partialTick,
            PoseStack poseStack, MultiBufferSource buffers
    ) {
        float inT = Mth.clamp(age, 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / Math.max(2.0F, duration * 0.65F), 0.0F, 1.0F);
        float flicker = 0.84F + 0.16F * Mth.sin(age * 5.0F);
        float alpha = inT * DragonMath.smoothstep(outT) * flicker;
        if (alpha < 0.01F) {
            return;
        }

        double rx = Mth.lerp(partialTick, entity.xOld, entity.getX());
        double ry = Mth.lerp(partialTick, entity.yOld, entity.getY());
        double rz = Mth.lerp(partialTick, entity.zOld, entity.getZ());
        Vec3 target = entity.getTargetPos();

        Vector3f start = new Vector3f(0.0F, 0.0F, 0.0F);
        Vector3f end = new Vector3f((float) (target.x - rx), (float) (target.y - ry), (float) (target.z - rz));
        float dist = end.length();
        if (dist < 0.1F) {
            return;
        }

        float width = Math.max(0.12F, entity.getRadius() * 1.55F) * (0.45F + 0.55F * DragonMath.smoothstep(outT));
        int segments = Mth.clamp((int) (dist * 0.55F), 4, 14);
        float jitter = Mth.clamp(dist * 0.075F, 0.35F, 2.2F);
        int branches = entity.getExtraInt();
        int phase = Mth.floor(age * 0.55F);
        int seed = entity.getVisualSeed();

        ResourceLocation arcTex = MagicMesh.frame(MagicMesh.TEX_LIGHTNING_ARC, age, 1.1F, seed & 3);
        VertexConsumer arcBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(arcTex));

        MagicMesh.emitJaggedBolt(poseStack, arcBuf, start, end, width, jitter, segments, branches,
                seed, phase, -age * 0.35F, 0.60F, 0.38F, 1.00F, alpha);

        if (entity.getRadius() >= 0.16F) {
            MagicMesh.emitJaggedBolt(poseStack, arcBuf, start, end, width * 0.62F, jitter * 1.35F,
                    Math.max(4, segments - 2), Math.max(0, branches - 1),
                    seed ^ 0x5A5A5A, phase + 3, age * 0.32F, 0.36F, 0.90F, 1.00F, alpha * 0.78F);
        }

        poseStack.pushPose();
        poseStack.translate(end.x, end.y, end.z);
        float flashR = Math.max(0.42F, width * 2.4F);
        VertexConsumer ringBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_RING_SHOCKWAVE));
        MagicMesh.emitFlatXZ(poseStack, ringBuf, flashR, 0.12F, age * 14.0F, 0.55F, 0.90F, 1.00F, alpha * 0.86F);
        poseStack.mulPose(Axis.YP.rotationDegrees(age * 16.0F));
        MagicMesh.emitCrossedPlanesZ(poseStack, arcBuf, -flashR * 0.75F, flashR * 0.75F, flashR * 0.35F,
                0.0F, 1.0F, 0.94F, 0.96F, 1.00F, alpha * 0.92F, false, LightTexture.FULL_BRIGHT);
        poseStack.popPose();
    }

    private static void renderImplosionCoreSolid(
            DragonConstructEntity entity, float age, int duration, PoseStack poseStack, MultiBufferSource buffers
    ) {
        int suctionTicks = Math.max(6, entity.getExtraInt());
        if (age >= suctionTicks + 2.0F) {
            return;
        }
        float radius = entity.getRadius();
        float progress = Mth.clamp(age / (float) suctionTicks, 0.0F, 1.0F);
        float coreR = Mth.lerp(progress, radius * 0.24F, radius * 0.12F)
                * (0.45F + 0.55F * MagicMesh.easeOutBack(Mth.clamp(age / 4.0F, 0.0F, 1.0F)));
        float jitter = progress * 0.14F;

        poseStack.pushPose();
        try {
            poseStack.translate(Mth.sin(age * 7.2F) * jitter, Mth.cos(age * 6.4F) * jitter, Mth.sin(age * 5.8F) * jitter);
            poseStack.mulPose(Axis.YP.rotationDegrees(age * (10.0F + 24.0F * progress)));
            poseStack.mulPose(Axis.XP.rotationDegrees(age * (7.0F + 18.0F * progress)));

            VertexConsumer heartBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(MagicMesh.TEX_FIRE_CORE));
            MagicMesh.emitUvBox(poseStack, heartBuf, coreR * 0.50F, coreR * 0.50F, coreR * 0.50F,
                    false, 1.00F, 0.88F, 0.52F, 1.0F, false, true, LightTexture.FULL_BRIGHT);

            ResourceLocation coreTex = MagicMesh.frame(MagicMesh.TEX_IMPLOSION_CORE, age, 1.5F, 0);
            VertexConsumer coreBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(coreTex));
            MagicMesh.emitUvBox(poseStack, coreBuf, coreR, coreR, coreR,
                    false, 1.00F, 0.86F, 0.58F, 1.0F, false, true, LightTexture.FULL_BRIGHT);

            poseStack.mulPose(Axis.YP.rotationDegrees(45.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(45.0F));
            ResourceLocation shellTex = MagicMesh.frame(MagicMesh.TEX_FIRE_SHELL, age, 1.3F, 1);
            VertexConsumer shellBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(shellTex));
            MagicMesh.emitUvBox(poseStack, shellBuf, coreR * 1.24F, coreR * 1.24F, coreR * 1.24F,
                    false, 1.00F, 0.76F, 0.42F, 1.0F, false, true, LightTexture.FULL_BRIGHT);
        } finally {
            poseStack.popPose();
        }
    }

    private static void renderImplosionCoreVfx(
            DragonConstructEntity entity, float age, int duration, PoseStack poseStack, MultiBufferSource buffers
    ) {
        int suctionTicks = Math.max(6, entity.getExtraInt());
        float maxR = entity.getRadius();
        int seed = entity.getVisualSeed();

        if (age < suctionTicks) {
            float progress = Mth.clamp(age / (float) suctionTicks, 0.0F, 1.0F);
            float inAlpha = DragonMath.smoothstep(Mth.clamp(age / 3.0F, 0.0F, 1.0F));
            float shrinkR = Mth.lerp(progress * progress, maxR * 1.05F, maxR * 0.18F);

            VertexConsumer ringBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_RING_SHOCKWAVE));
            VertexConsumer circleBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_CIRCLE_FIRE));
            ResourceLocation flameTex = MagicMesh.frame(MagicMesh.TEX_LANCE_FIRE, age, 1.4F, 0);
            VertexConsumer flameBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(flameTex));

            MagicMesh.emitFlatXZ(poseStack, ringBuf, shrinkR, 0.0F, -age * 9.0F,
                    1.00F, 0.46F, 0.09F, inAlpha * 0.82F);
            MagicMesh.emitFlatXZ(poseStack, circleBuf, shrinkR * 0.68F, 0.06F, age * 6.5F,
                    1.00F, 0.88F, 0.60F, inAlpha * 0.78F);

            poseStack.pushPose();
            poseStack.mulPose(Axis.XP.rotationDegrees(54.0F));
            MagicMesh.emitFlatXZ(poseStack, ringBuf, shrinkR * 0.82F, 0.0F, age * 11.0F,
                    1.00F, 0.66F, 0.18F, inAlpha * 0.70F);
            poseStack.popPose();

            for (int i = 0; i < 6; i++) {
                float a = (Mth.TWO_PI * i) / 6.0F + age * 0.22F;
                float tilt = ((i % 2 == 0) ? 26.0F : -26.0F) + MagicMesh.hashSigned(seed, 30 + i) * 14.0F;
                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(a * Mth.RAD_TO_DEG));
                poseStack.mulPose(Axis.XP.rotationDegrees(tilt));
                MagicMesh.emitCrossedPlanesZ(poseStack, flameBuf, shrinkR * 0.18F, shrinkR * 1.02F,
                        Math.max(0.24F, maxR * 0.095F), 1.0F, 0.0F,
                        1.00F, 0.84F, 0.52F, inAlpha * 0.76F, false, LightTexture.FULL_BRIGHT);
                poseStack.popPose();
            }
            return;
        }

        float blastAge = age - suctionTicks;
        float blastDur = Math.max(6.0F, duration - suctionTicks);
        float t = Mth.clamp(blastAge / blastDur, 0.0F, 1.0F);
        float inv = 1.0F - t;
        float expand = MagicMesh.easeOutCubic(t);
        float alpha = DragonMath.smoothstep(Mth.clamp(t * 9.0F, 0.0F, 1.0F)) * DragonMath.smoothstep(inv);
        if (alpha < 0.01F) {
            return;
        }

        float curR = Mth.lerp(expand, maxR * 0.16F, maxR * 1.22F);
        VertexConsumer ringBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_RING_SHOCKWAVE));
        VertexConsumer domeBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_VORTEX_FIRE));
        ResourceLocation bladeTex = MagicMesh.frame(MagicMesh.TEX_LANCE_FIRE, blastAge, 1.2F, 0);
        VertexConsumer bladeBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(bladeTex));

        MagicMesh.emitFlatXZ(poseStack, ringBuf, curR, 0.05F, blastAge * 6.0F, 1.00F, 0.46F, 0.09F, alpha * 0.86F);
        MagicMesh.emitFlatXZ(poseStack, ringBuf, curR * 0.76F, 0.18F, -blastAge * 9.0F, 1.00F, 0.72F, 0.22F, alpha * 0.78F);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(blastAge * 5.0F));
        MagicMesh.emitFacetedDome(poseStack, domeBuf, curR * 0.84F, curR * 0.84F, curR * 0.84F, false,
                blastAge * 0.03F, -blastAge * 0.06F, 2.0F, 1.6F, 1.00F, 0.78F, 0.42F, alpha * 0.62F);
        poseStack.popPose();

        for (int i = 0; i < 8; i++) {
            float az = i * 45.0F + MagicMesh.hashSigned(seed, 80 + i) * 10.0F;
            float el = ((i % 2 == 0) ? 20.0F : -18.0F);
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(az));
            poseStack.mulPose(Axis.XP.rotationDegrees(el));
            MagicMesh.emitCrossedPlanesZ(poseStack, bladeBuf, curR * 0.12F, curR * 1.05F,
                    Math.max(0.34F, maxR * 0.14F) * (0.45F + 0.55F * inv), 0.0F, 1.0F,
                    1.00F, i % 2 == 0 ? 0.88F : 0.76F, i % 2 == 0 ? 0.56F : 0.40F, alpha * 0.82F, false, LightTexture.FULL_BRIGHT);
            poseStack.popPose();
        }
    }

    private static void renderEmberBrandVfx(
            DragonConstructEntity entity, float age, int duration, PoseStack poseStack, MultiBufferSource buffers
    ) {
        float t = Mth.clamp(age / (float) duration, 0.0F, 1.0F);
        float inT = Mth.clamp(age / 3.0F, 0.0F, 1.0F);
        float alpha = DragonMath.smoothstep(inT);
        if (alpha < 0.01F) {
            return;
        }

        float baseR = entity.getRadius();
        float h = entity.getConstructHeight();
        float pulse = 1.0F + 0.08F * Mth.sin(age * (0.55F + 0.95F * t));
        float tighten = Mth.lerp(t * t, 1.08F, 0.84F);
        float r = baseR * tighten * pulse;
        float heat = Mth.clamp((t - 0.62F) / 0.38F, 0.0F, 1.0F);

        VertexConsumer circleBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_CIRCLE_FIRE));
        VertexConsumer ringBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_RING_SHOCKWAVE));
        ResourceLocation fangTex = MagicMesh.frame(MagicMesh.TEX_LANCE_FIRE, age, 1.5F, 0);
        VertexConsumer fangBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(fangTex));

        MagicMesh.emitFlatXZ(poseStack, circleBuf, r * 1.16F, -h * 0.34F, age * (3.6F + 6.0F * t),
                1.00F, Mth.lerp(heat, 0.80F, 0.92F), Mth.lerp(heat, 0.48F, 0.68F), alpha * 0.86F);
        MagicMesh.emitFlatXZ(poseStack, ringBuf, r * 1.04F, 0.0F, -age * (5.5F + 8.0F * t),
                1.00F, Mth.lerp(heat, 0.52F, 0.80F), Mth.lerp(heat, 0.10F, 0.30F), alpha * 0.82F);

        for (int i = 0; i < 4; i++) {
            float a = age * (0.14F + 0.20F * t) + i * Mth.HALF_PI;
            float ox = Mth.cos(a) * r * 0.92F;
            float oz = Mth.sin(a) * r * 0.92F;
            poseStack.pushPose();
            poseStack.translate(ox, 0.08F * Mth.sin(age * 0.4F + i), oz);
            poseStack.mulPose(Axis.YP.rotationDegrees(-a * Mth.RAD_TO_DEG + 90.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            MagicMesh.emitCrossedPlanesZ(poseStack, fangBuf, -h * 0.32F, h * 0.42F, Math.max(0.18F, r * 0.26F),
                    0.0F, 1.0F, 1.00F, Mth.lerp(heat, 0.78F, 0.92F), Mth.lerp(heat, 0.44F, 0.64F), alpha * 0.78F, false, LightTexture.FULL_BRIGHT);
            poseStack.popPose();
        }
    }

    private static void renderAvalancheSlabSolid(
            DragonConstructEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float inT = Mth.clamp(age / 2.5F, 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / 4.0F, 0.0F, 1.0F);
        if (inT * outT < 0.04F) {
            return;
        }
        int seed = entity.getVisualSeed();
        float r = entity.getRadius() * (0.55F + 0.45F * MagicMesh.easeOutCubic(inT));
        int light = LightTexture.pack(Math.max(13, LightTexture.block(packedLight)), Math.max(13, LightTexture.sky(packedLight)));

        float aspectX = 0.95F + 0.28F * MagicMesh.hash01(seed, 11);
        float aspectY = 0.72F + 0.28F * MagicMesh.hash01(seed, 19);
        float aspectZ = 0.85F + 0.30F * MagicMesh.hash01(seed, 29);
        float spinRate = 6.5F + 4.0F * MagicMesh.hash01(seed, 37);

        poseStack.pushPose();
        try {
            poseStack.mulPose(Axis.YP.rotationDegrees((seed & 255) + age * spinRate * 0.55F));
            poseStack.mulPose(Axis.XP.rotationDegrees(18.0F + age * spinRate));
            poseStack.mulPose(Axis.ZP.rotationDegrees(MagicMesh.hashSigned(seed, 43) * 26.0F));

            VertexConsumer slabBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(MagicMesh.TEX_AVALANCHE_ICE));
            MagicMesh.emitFacetedIceSlab(poseStack, slabBuf, r * aspectX, r * aspectY, r * aspectZ, r * 0.24F,
                    0.95F, 0.99F, 1.00F, light);

            VertexConsumer chunkBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(MagicMesh.TEX_GLACIER_CHUNK));
            poseStack.pushPose();
            poseStack.translate(r * 0.28F, -r * 0.14F, -r * 0.18F);
            poseStack.mulPose(Axis.YP.rotationDegrees(48.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-24.0F));
            MagicMesh.emitFacetedIceSlab(poseStack, chunkBuf, r * 0.62F, r * 0.52F, r * 0.58F, -r * 0.14F,
                    0.86F, 0.96F, 1.00F, light);
            poseStack.popPose();

            VertexConsumer shardBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(MagicMesh.TEX_ICE_CRYSTAL));
            for (int i = 0; i < 4; i++) {
                float az = i * 90.0F + MagicMesh.hashSigned(seed, 60 + i) * 22.0F;
                float el = (i % 2 == 0 ? 32.0F : -26.0F);
                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(az));
                poseStack.mulPose(Axis.XP.rotationDegrees(el));
                MagicMesh.emitIcePrismZ(poseStack, shardBuf, 4, r * 0.40F, r * 0.24F, r * 0.80F, r * 0.13F,
                        0.86F, 0.34F, Mth.HALF_PI * 0.5F, 0.90F, 0.97F, 1.00F, light);
                MagicMesh.emitIcePrismZ(poseStack, shardBuf, 4, r * 0.80F, r * 0.13F, r * 1.18F, 0.0F,
                        0.34F, 0.00F, Mth.HALF_PI * 0.5F, 0.98F, 1.00F, 1.00F, light);
                poseStack.popPose();
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static void renderAvalancheSlabVfx(
            DragonConstructEntity entity, float age, int duration, PoseStack poseStack, MultiBufferSource buffers
    ) {
        float inT = Mth.clamp(age / 2.5F, 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / 4.0F, 0.0F, 1.0F);
        float alpha = DragonMath.smoothstep(inT) * DragonMath.smoothstep(outT);
        if (alpha < 0.01F) {
            return;
        }
        float r = entity.getRadius();
        Vec3 vel = entity.getCurrentSimVelocity();
        poseStack.pushPose();
        try {
            if (vel.lengthSqr() > 1.0E-5D) {
                Vec3 dir = vel.normalize();
                poseStack.mulPose(Axis.YP.rotationDegrees(-DragonMagicCircleEntity.yawFromDirection(dir)));
                poseStack.mulPose(Axis.XP.rotationDegrees(DragonMagicCircleEntity.pitchFromDirection(dir)));
            } else {
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            }
            VertexConsumer wakeBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_VORTEX_ICE));
            float vScroll = age * 0.30F;
            poseStack.mulPose(Axis.ZP.rotationDegrees(age * 10.0F));
            MagicMesh.emitCrossedPlanesZ(poseStack, wakeBuf, -r * 3.1F, r * 0.20F, r * 0.90F,
                    vScroll, vScroll + 1.8F, 0.78F, 0.96F, 1.00F, alpha * 0.42F, false, LightTexture.FULL_BRIGHT);
        } finally {
            poseStack.popPose();
        }
    }
}
