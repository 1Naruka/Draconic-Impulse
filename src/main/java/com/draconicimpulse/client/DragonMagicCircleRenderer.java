package com.draconicimpulse.client;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.DragonMagicCircleEntity;
import com.draconicimpulse.entity.DragonMath;
import com.draconicimpulse.entity.ModEntities;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DraconicImpulse.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class DragonMagicCircleRenderer extends EntityRenderer<DragonMagicCircleEntity> {
    private static final ResourceLocation TEX_CIRCLE_FIRE =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "textures/misc/magic/circle_fire.png");
    private static final ResourceLocation TEX_CIRCLE_ICE =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "textures/misc/magic/circle_ice.png");
    private static final ResourceLocation TEX_CIRCLE_LIGHTNING =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "textures/misc/magic/circle_lightning.png");
    private static final ResourceLocation TEX_RING_SHOCKWAVE =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "textures/misc/magic/ring_shockwave.png");

    private static final float DOUBLE_FACE_EPS = 0.004F;
    private static final float CIRCLE_SHADER_BLOOM = 0.48F;

    public DragonMagicCircleRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
        this.shadowStrength = 0.0F;
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.DRAGON_MAGIC_CIRCLE.get(), DragonMagicCircleRenderer::new);
    }

    @Override
    public ResourceLocation getTextureLocation(DragonMagicCircleEntity entity) {
        return getCircleTexture(entity.getElement());
    }

    private static ResourceLocation getCircleTexture(int element) {
        return switch (element) {
            case DragonMagicCircleEntity.ELEMENT_ICE -> TEX_CIRCLE_ICE;
            case DragonMagicCircleEntity.ELEMENT_LIGHTNING -> TEX_CIRCLE_LIGHTNING;
            default -> TEX_CIRCLE_FIRE;
        };
    }

    private static float[] getRingPrimaryRgb(int element) {
        return switch (element) {
            case DragonMagicCircleEntity.ELEMENT_ICE -> new float[]{0.40F, 0.90F, 1.00F};
            case DragonMagicCircleEntity.ELEMENT_LIGHTNING -> new float[]{0.64F, 0.40F, 1.00F};
            default -> new float[]{1.00F, 0.46F, 0.09F};
        };
    }

    private static float[] getRingAccentRgb(int element) {
        return switch (element) {
            case DragonMagicCircleEntity.ELEMENT_ICE -> new float[]{0.86F, 0.98F, 1.00F};
            case DragonMagicCircleEntity.ELEMENT_LIGHTNING -> new float[]{0.44F, 0.92F, 1.00F};
            default -> new float[]{1.00F, 0.70F, 0.20F};
        };
    }

    private static float[] getCircleTintRgb(int element) {
        return element == DragonMagicCircleEntity.ELEMENT_FIRE
                ? new float[]{1.00F, 0.90F, 0.72F}
                : new float[]{1.00F, 1.00F, 1.00F};
    }

    @Override
    public void render(
            DragonMagicCircleEntity entity, float entityYaw, float partialTick,
            PoseStack poseStack, MultiBufferSource bufferSource, int packedLight
    ) {
        if (ShaderCompat.isRenderingShadowPass()) {
            return;
        }
        if (DraconicImpulseConfig.getDragonMagicCircleOpacity() <= 0.01F) {
            return;
        }
        if (entity.getStyle() == DragonMagicCircleEntity.STYLE_CAST_VERTICAL
                && !DraconicImpulseConfig.isDragonMouthMagicCircleEnabled()) {
            return;
        }
        int duration = Math.max(2, entity.getDuration());
        float age = entity.tickCount + partialTick;
        if (age >= duration) {
            return;
        }
        if (DragonClientEffects.isRenderingScreen()) {
            renderCircle(entity, partialTick, duration, age, poseStack, bufferSource);
            return;
        }
        double rx = Mth.lerp(partialTick, entity.xOld, entity.getX());
        double ry = Mth.lerp(partialTick, entity.yOld, entity.getY());
        double rz = Mth.lerp(partialTick, entity.zOld, entity.getZ());
        DragonPostVfxRenderer.enqueue(rx, ry, rz,
                (postPose, postBuffers) -> renderCircle(entity, partialTick, duration, age, postPose, postBuffers));
    }

    private static void renderCircle(
            DragonMagicCircleEntity entity, float partialTick, int duration, float age,
            PoseStack poseStack, MultiBufferSource bufferSource
    ) {
        float opacity = Mth.clamp(DraconicImpulseConfig.getDragonMagicCircleOpacity(), 0.0F, 1.0F);
        if (opacity <= 0.01F) {
            return;
        }
        float lifeT = Mth.clamp(age / (float) duration, 0.0F, 1.0F);
        int element = entity.getElement();
        int style = entity.getStyle();
        float targetRadius = Math.max(0.4F, entity.getTargetRadius()) * DraconicImpulseConfig.getDragonMagicCircleScale();
        ResourceLocation circleTex = getCircleTexture(element);
        float[] circleTint = getCircleTintRgb(element);
        float[] ringRgb = getRingPrimaryRgb(element);
        float[] accentRgb = getRingAccentRgb(element);

        poseStack.pushPose();
        try {
            float yawDeg = entity.getCircleYaw();
            float pitchDeg = entity.getCirclePitch();
            TamableAnimal followed = entity.resolveFollowedDragon();
            if (followed != null && followed.isAlive() && !followed.isRemoved() && !IafCompat.dragon(followed).iaf$isModelDead()) {
                Vec3 anchor = entity.computeFollowedAnchor(followed, partialTick);
                double rx = Mth.lerp(partialTick, entity.xOld, entity.getX());
                double ry = Mth.lerp(partialTick, entity.yOld, entity.getY());
                double rz = Mth.lerp(partialTick, entity.zOld, entity.getZ());
                poseStack.translate(anchor.x - rx, anchor.y - ry, anchor.z - rz);

                if (style == DragonMagicCircleEntity.STYLE_CAST_VERTICAL) {
                    Vec3 aim = entity.computeFollowedAimDirection(followed, partialTick);
                    yawDeg = DragonMagicCircleEntity.yawFromDirection(aim);
                    pitchDeg = DragonMagicCircleEntity.pitchFromDirection(aim);
                }
            }

            switch (style) {
                case DragonMagicCircleEntity.STYLE_CAST_VERTICAL, DragonMagicCircleEntity.STYLE_FORMATION_VERTICAL ->
                        renderCastVertical(poseStack, bufferSource, circleTex, circleTint, ringRgb, targetRadius, opacity, age, duration, yawDeg, pitchDeg);
                case DragonMagicCircleEntity.STYLE_EXPANDING_RING ->
                        renderExpandingRing(poseStack, bufferSource, circleTex, circleTint, ringRgb, accentRgb, targetRadius, opacity, age, lifeT);
                case DragonMagicCircleEntity.STYLE_MULTI_RING_PILLAR ->
                        renderMultiRingPillar(poseStack, bufferSource, circleTex, circleTint, ringRgb, accentRgb, targetRadius, entity.getColumnHeight(), opacity, age, duration);
                default ->
                        renderGroundSeal(poseStack, bufferSource, circleTex, circleTint, ringRgb, accentRgb, targetRadius, opacity, age, duration);
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static void renderCastVertical(
            PoseStack poseStack, MultiBufferSource bufferSource, ResourceLocation circleTex,
            float[] circleTint, float[] ringRgb, float targetRadius, float opacity, float age, int duration,
            float yawDeg, float pitchDeg
    ) {
        float inT = Mth.clamp(age / Math.min(3.5F, duration * 0.25F), 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / Math.min(5.0F, duration * 0.30F), 0.0F, 1.0F);
        float alpha = DragonMath.smoothstep(inT) * DragonMath.smoothstep(outT) * opacity;
        if (alpha < 0.008F) {
            return;
        }

        float scale = easeOutBack(inT) * (0.92F + 0.08F * outT);
        float r = targetRadius * 0.88F * scale;
        float sep = Math.max(0.05F, 0.09F * r);

        poseStack.mulPose(Axis.YP.rotationDegrees(-yawDeg));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitchDeg));

        emitEmissiveXYQuad(poseStack, bufferSource, circleTex, r, 0.0F, age * 4.2F,
                circleTint[0], circleTint[1], circleTint[2], alpha * 0.96F);
        emitEmissiveXYQuad(poseStack, bufferSource, TEX_RING_SHOCKWAVE, r * 1.12F, sep, -age * 6.5F,
                ringRgb[0], ringRgb[1], ringRgb[2], alpha * 0.78F);
    }

    private static void renderGroundSeal(
            PoseStack poseStack, MultiBufferSource bufferSource, ResourceLocation circleTex,
            float[] circleTint, float[] ringRgb, float[] accentRgb, float targetRadius, float opacity, float age, int duration
    ) {
        float inT = Mth.clamp(age / Math.min(6.0F, duration * 0.22F), 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / Math.min(9.0F, duration * 0.26F), 0.0F, 1.0F);
        float alpha = DragonMath.smoothstep(inT) * DragonMath.smoothstep(outT) * opacity;
        if (alpha < 0.008F) {
            return;
        }

        float scale = easeOutBack(inT) * (1.0F + 0.04F * (1.0F - outT));
        float pulse = 0.92F + 0.08F * Mth.sin(age * 0.42F);

        emitEmissiveXZQuad(poseStack, bufferSource, circleTex, targetRadius * scale, 0.14F, age * 1.8F,
                circleTint[0], circleTint[1], circleTint[2], alpha * 0.96F * pulse);
        emitEmissiveXZQuad(poseStack, bufferSource, TEX_RING_SHOCKWAVE, targetRadius * 1.08F * scale, 0.20F, -age * 3.0F,
                ringRgb[0], ringRgb[1], ringRgb[2], alpha * 0.80F);
        emitEmissiveXZQuad(poseStack, bufferSource, circleTex, targetRadius * 0.48F * scale, 0.26F, -age * 4.4F,
                accentRgb[0], accentRgb[1], accentRgb[2], alpha * 0.84F);
    }

    private static void renderExpandingRing(
            PoseStack poseStack, MultiBufferSource bufferSource, ResourceLocation circleTex,
            float[] circleTint, float[] ringRgb, float[] accentRgb, float targetRadius, float opacity, float age, float t
    ) {
        float inv = 1.0F - t;
        float expand = 1.0F - inv * inv * inv;
        float rOuter = Mth.lerp(expand, targetRadius * 0.14F, targetRadius);
        float mainAlpha = DragonMath.smoothstep(Mth.clamp(t * 8.0F, 0.0F, 1.0F)) * DragonMath.smoothstep(inv) * opacity;

        if (mainAlpha > 0.008F) {
            float y = 0.12F + 0.10F * expand;
            emitEmissiveXZQuad(poseStack, bufferSource, TEX_RING_SHOCKWAVE, rOuter, y, age * 3.2F,
                    ringRgb[0], ringRgb[1], ringRgb[2], mainAlpha * 0.98F);
            emitEmissiveXZQuad(poseStack, bufferSource, TEX_RING_SHOCKWAVE, rOuter * 0.92F, y + 0.04F, -age * 4.5F,
                    accentRgb[0], accentRgb[1], accentRgb[2], mainAlpha * 0.72F);
        }

        if (t < 0.55F) {
            float ft = t / 0.55F;
            float flashAlpha = DragonMath.smoothstep(1.0F - ft) * opacity * 0.75F;
            emitEmissiveXZQuad(poseStack, bufferSource, circleTex, rOuter * 0.72F, 0.18F, -age * 5.0F,
                    circleTint[0], circleTint[1], circleTint[2], flashAlpha);
        }
    }

    private static void renderMultiRingPillar(
            PoseStack poseStack, MultiBufferSource bufferSource, ResourceLocation circleTex,
            float[] circleTint, float[] ringRgb, float[] accentRgb, float targetRadius, float columnHeight,
            float opacity, float age, int duration
    ) {
        float outT = Mth.clamp((duration - age) / Math.min(10.0F, duration * 0.28F), 0.0F, 1.0F);
        float globalAlpha = DragonMath.smoothstep(outT) * opacity;
        if (globalAlpha < 0.008F) {
            return;
        }

        float safeH = Math.max(1.6F, columnHeight);
        int ringCount = 4;
        for (int i = 0; i < ringCount; i++) {
            float localAge = age - i * 1.4F;
            if (localAge <= 0.0F) {
                continue;
            }
            float inT = Mth.clamp(localAge / 5.0F, 0.0F, 1.0F);
            float frac = i / (float) (ringCount - 1);
            float scale = easeOutBack(inT) * (1.06F - 0.18F * Mth.sin(frac * Mth.PI)) * targetRadius;
            float alpha = DragonMath.smoothstep(inT) * globalAlpha * 0.88F;
            float y = 0.14F + safeH * frac;
            float spin = age * (i % 2 == 0 ? 3.2F : -4.4F) + i * 45.0F;

            if (i % 2 == 0) {
                emitEmissiveXZQuad(poseStack, bufferSource, circleTex, scale, y, spin,
                        circleTint[0], circleTint[1], circleTint[2], alpha);
            } else {
                emitEmissiveXZQuad(poseStack, bufferSource, TEX_RING_SHOCKWAVE, scale, y, spin,
                        i == 1 ? ringRgb[0] : accentRgb[0],
                        i == 1 ? ringRgb[1] : accentRgb[1],
                        i == 1 ? ringRgb[2] : accentRgb[2], alpha);
            }
        }
    }

    private static void emitEmissiveXYQuad(
            PoseStack poseStack, MultiBufferSource bufferSource, ResourceLocation texture,
            float radius, float zOffset, float spinDeg, float r, float g, float b, float alpha
    ) {
        if (radius <= 0.02F || alpha <= 0.008F) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.0D, zOffset);
        poseStack.mulPose(Axis.ZP.rotationDegrees(spinDeg));
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer buf = bufferSource.getBuffer(DraconicRenderTypes.magicEmissive(texture));
        emitDoubleSidedXY(buf, pose.pose(), pose.normal(), radius, r, g, b, Mth.clamp(alpha, 0.0F, 1.0F));
        poseStack.popPose();
    }

    private static void emitEmissiveXZQuad(
            PoseStack poseStack, MultiBufferSource bufferSource, ResourceLocation texture,
            float radius, float yOffset, float spinDeg, float r, float g, float b, float alpha
    ) {
        if (radius <= 0.02F || alpha <= 0.008F) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.0D, yOffset, 0.0D);
        poseStack.mulPose(Axis.YP.rotationDegrees(spinDeg));
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer buf = bufferSource.getBuffer(DraconicRenderTypes.magicEmissive(texture));
        emitDoubleSidedXZ(buf, pose.pose(), pose.normal(), radius, r, g, b, Mth.clamp(alpha, 0.0F, 1.0F));
        poseStack.popPose();
    }

    private static void emitDoubleSidedXY(
            VertexConsumer buf, Matrix4f mat, Matrix3f nm, float r, float cr, float cg, float cb, float ca
    ) {
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm, -r, -r,  DOUBLE_FACE_EPS, cr, cg, cb, ca, 0.0F, 1.0F, 0.0F, 0.0F, 1.0F, CIRCLE_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm,  r, -r,  DOUBLE_FACE_EPS, cr, cg, cb, ca, 1.0F, 1.0F, 0.0F, 0.0F, 1.0F, CIRCLE_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm,  r,  r,  DOUBLE_FACE_EPS, cr, cg, cb, ca, 1.0F, 0.0F, 0.0F, 0.0F, 1.0F, CIRCLE_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm, -r,  r,  DOUBLE_FACE_EPS, cr, cg, cb, ca, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, CIRCLE_SHADER_BLOOM);

        DraconicRenderTypes.emitVfxVertex(buf, mat, nm, -r,  r, -DOUBLE_FACE_EPS, cr, cg, cb, ca, 0.0F, 0.0F, 0.0F, 0.0F, -1.0F, CIRCLE_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm,  r,  r, -DOUBLE_FACE_EPS, cr, cg, cb, ca, 1.0F, 0.0F, 0.0F, 0.0F, -1.0F, CIRCLE_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm,  r, -r, -DOUBLE_FACE_EPS, cr, cg, cb, ca, 1.0F, 1.0F, 0.0F, 0.0F, -1.0F, CIRCLE_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm, -r, -r, -DOUBLE_FACE_EPS, cr, cg, cb, ca, 0.0F, 1.0F, 0.0F, 0.0F, -1.0F, CIRCLE_SHADER_BLOOM);
    }

    private static void emitDoubleSidedXZ(
            VertexConsumer buf, Matrix4f mat, Matrix3f nm, float r, float cr, float cg, float cb, float ca
    ) {
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm, -r,  DOUBLE_FACE_EPS, -r, cr, cg, cb, ca, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, CIRCLE_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm, -r,  DOUBLE_FACE_EPS,  r, cr, cg, cb, ca, 0.0F, 1.0F, 0.0F, 1.0F, 0.0F, CIRCLE_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm,  r,  DOUBLE_FACE_EPS,  r, cr, cg, cb, ca, 1.0F, 1.0F, 0.0F, 1.0F, 0.0F, CIRCLE_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm,  r,  DOUBLE_FACE_EPS, -r, cr, cg, cb, ca, 1.0F, 0.0F, 0.0F, 1.0F, 0.0F, CIRCLE_SHADER_BLOOM);

        DraconicRenderTypes.emitVfxVertex(buf, mat, nm,  r, -DOUBLE_FACE_EPS, -r, cr, cg, cb, ca, 1.0F, 0.0F, 0.0F, -1.0F, 0.0F, CIRCLE_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm,  r, -DOUBLE_FACE_EPS,  r, cr, cg, cb, ca, 1.0F, 1.0F, 0.0F, -1.0F, 0.0F, CIRCLE_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm, -r, -DOUBLE_FACE_EPS,  r, cr, cg, cb, ca, 0.0F, 1.0F, 0.0F, -1.0F, 0.0F, CIRCLE_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm, -r, -DOUBLE_FACE_EPS, -r, cr, cg, cb, ca, 0.0F, 0.0F, 0.0F, -1.0F, 0.0F, CIRCLE_SHADER_BLOOM);
    }

    private static float easeOutBack(float t) {
        float c1 = 1.45F;
        float c3 = c1 + 1.0F;
        float x = Mth.clamp(t, 0.0F, 1.0F) - 1.0F;
        return 1.0F + c3 * x * x * x + c1 * x * x;
    }
}
