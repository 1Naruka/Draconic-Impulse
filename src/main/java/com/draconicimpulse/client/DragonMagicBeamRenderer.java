package com.draconicimpulse.client;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.irons.client.MagicMesh;
import com.draconicimpulse.entity.DragonMagicBeamEntity;
import com.draconicimpulse.entity.DragonMagicCircleEntity;
import com.draconicimpulse.entity.DragonMath;
import com.draconicimpulse.entity.ModEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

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

import org.joml.Vector3f;

@Mod.EventBusSubscriber(modid = DraconicImpulse.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class DragonMagicBeamRenderer extends EntityRenderer<DragonMagicBeamEntity> {
    public DragonMagicBeamRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
        this.shadowStrength = 0.0F;
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.DRAGON_MAGIC_BEAM.get(), DragonMagicBeamRenderer::new);
    }

    @Override
    public ResourceLocation getTextureLocation(DragonMagicBeamEntity entity) {
        return MagicMesh.TEX_MAGIC_BEAM;
    }

    @Override
    public void render(
            DragonMagicBeamEntity entity, float entityYaw, float partialTick,
            PoseStack poseStack, MultiBufferSource bufferSource, int packedLight
    ) {
        if (ShaderCompat.isRenderingShadowPass()) {
            return;
        }
        int duration = Math.max(2, entity.getDuration());
        float age = entity.tickCount + partialTick;
        if (age >= duration) {
            return;
        }

        renderBeamBody(entity, partialTick, duration, age, poseStack, bufferSource, packedLight);
        if (entity.getElement() == DragonMagicBeamEntity.ELEMENT_LIGHTNING) {
            return;
        }

        if (DragonClientEffects.isRenderingScreen()) {
            renderBeamCore(entity, partialTick, duration, age, poseStack, bufferSource, packedLight);
            return;
        }
        double rx = Mth.lerp(partialTick, entity.xOld, entity.getX());
        double ry = Mth.lerp(partialTick, entity.yOld, entity.getY());
        double rz = Mth.lerp(partialTick, entity.zOld, entity.getZ());
        DragonPostVfxRenderer.enqueue(rx, ry, rz,
                (postPose, postBuffers) -> renderBeamCore(entity, partialTick, duration, age, postPose, postBuffers, packedLight));
    }

    private static float computeAlpha(int style, int duration, float age) {
        float fadeIn = style == DragonMagicBeamEntity.STYLE_RAPID
                ? Math.min(1.5F, duration * 0.20F)
                : Math.min(3.0F, duration * 0.20F);
        float fadeOut = style == DragonMagicBeamEntity.STYLE_RAPID
                ? Math.min(5.0F, duration * 0.55F)
                : Math.min(5.0F, duration * 0.55F);
        float inT = Mth.clamp(age / Math.max(0.5F, fadeIn), 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / Math.max(1.0F, fadeOut), 0.0F, 1.0F);
        return DragonMath.smoothstep(inT) * DragonMath.smoothstep(outT);
    }

    private static float computeRadius(DragonMagicBeamEntity entity, int style, int duration, float age) {
        float pulse = 1.0F + 0.07F * Mth.sin(age * 1.4F);
        if (entity.getElement() == DragonMagicBeamEntity.ELEMENT_LIGHTNING && style == DragonMagicBeamEntity.STYLE_BEAM) {
            pulse += 0.55F * (1.0F - DragonMath.smoothstep(2.0F, 6.0F, age));
        }
        return Math.max(0.08F, entity.getBeamRadius()) * DragonMath.spellScale(age, duration) * pulse;
    }

    private static float applyBeamTransformAndLength(
            DragonMagicBeamEntity entity, float partialTick, int style, float age, PoseStack poseStack
    ) {
        float yawDeg = entity.getBeamYaw();
        float pitchDeg = entity.getBeamPitch();
        float targetLen = entity.getInterpolatedLength(partialTick);

        TamableAnimal followed = entity.resolveFollowedDragon();
        if (followed != null && followed.isAlive() && !followed.isRemoved() && !IafCompat.dragon(followed).iaf$isModelDead()) {
            Vec3 origin = entity.computeFollowedOrigin(followed, partialTick);
            double rx = Mth.lerp(partialTick, entity.xOld, entity.getX());
            double ry = Mth.lerp(partialTick, entity.yOld, entity.getY());
            double rz = Mth.lerp(partialTick, entity.zOld, entity.getZ());
            poseStack.translate(origin.x - rx, origin.y - ry, origin.z - rz);
            Vec3 aim = entity.computeFollowedAimDirection(followed, partialTick);
            yawDeg = DragonMagicCircleEntity.yawFromDirection(aim);
            pitchDeg = DragonMagicCircleEntity.pitchFromDirection(aim);
            targetLen = entity.raycastLengthClient(followed, origin, aim);
        }

        float extendT = DragonMath.easeOutCubic(
                Mth.clamp(age / (style == DragonMagicBeamEntity.STYLE_RAPID ? 1.2F : 2.0F), 0.0F, 1.0F)
        );
        poseStack.mulPose(Axis.YP.rotationDegrees(-yawDeg));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitchDeg));
        return Math.max(0.4F, targetLen * extendT);
    }

    private static void renderBeamBody(
            DragonMagicBeamEntity entity, float partialTick, int duration, float age,
            PoseStack poseStack, MultiBufferSource bufferSource, int packedLight
    ) {
        int style = entity.getStyle();
        float alpha = computeAlpha(style, duration, age);
        if (alpha < 0.008F) {
            return;
        }

        int element = entity.getElement();
        int seed = entity.getId() * 31;
        float baseRadius = Math.max(0.08F, entity.getBeamRadius());
        float r = computeRadius(entity, style, duration, age);
        int prismSides = style == DragonMagicBeamEntity.STYLE_RAPID ? 4 : 6;
        int bodyLight = MagicMesh.magicLight(element, packedLight);

        poseStack.pushPose();
        try {
            float length = applyBeamTransformAndLength(entity, partialTick, style, age, poseStack);
            float extendT = DragonMath.easeOutCubic(
                    Mth.clamp(age / (style == DragonMagicBeamEntity.STYLE_RAPID ? 1.2F : 2.0F), 0.0F, 1.0F)
            );

            float[] primaryRgb = MagicMesh.getPrimaryRgb(element);
            float tileUnit = Math.max(2.2F, baseRadius * 4.2F);
            float vSpan = length / tileUnit;
            float mainScroll = -age * 0.36F;
            float outerScroll = -age * 0.20F;
            float spinRad = age * 0.08F;
            if (element == DragonMagicBeamEntity.ELEMENT_LIGHTNING) {
                int phase = Mth.floor(age * 0.5F);
                VertexConsumer bolts = bufferSource.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_MAGIC_BEAM));
                int segments = Mth.clamp(Mth.ceil(length * 0.55F), 5, 32);
                MagicMesh.emitJaggedBolt(poseStack, bolts, new Vector3f(), new Vector3f(0.0F, 0.0F, length),
                        r * 0.34F, r * 0.80F, segments, 3, seed, phase, alpha);
                for (int i = 0; i < 3; i++) {
                    float a = Mth.TWO_PI * i / 3.0F + DragonMath.hashSigned(seed, phase) * 0.65F;
                    Vector3f start = new Vector3f(r * Mth.cos(a), r * Mth.sin(a), 0.0F);
                    Vector3f end = new Vector3f(-start.y, start.x, length);
                    MagicMesh.emitJaggedBolt(poseStack, bolts, start, end, r * 0.16F, r * 1.18F,
                            segments, 2, seed + (i + 1) * 97, phase, alpha * 0.78F);
                }
            } else {
                VertexConsumer beamBuf = bufferSource.getBuffer(DraconicRenderTypes.magicTranslucent(MagicMesh.TEX_MAGIC_BEAM, element));
                MagicMesh.emitPolygonalPrismZ(
                        poseStack, beamBuf, prismSides,
                        0.0F, r * 0.72F, length, r * 0.62F,
                        mainScroll, mainScroll + vSpan, spinRad, spinRad + 0.45F,
                        seed, 0.06F,
                        primaryRgb[0], primaryRgb[1], primaryRgb[2], alpha * 0.76F,
                        false, false, bodyLight
                );

                VertexConsumer ribbonBuf = bufferSource.getBuffer(
                        DraconicRenderTypes.magicTranslucent(MagicMesh.getRibbonTexture(element), element)
                );
                poseStack.pushPose();
                poseStack.mulPose(Axis.ZP.rotationDegrees(45.0F - age * 5.5F));
                MagicMesh.emitCrossedPlanesZ(
                        poseStack, ribbonBuf, 0.0F, length, r * 1.18F,
                        outerScroll, outerScroll + vSpan * 0.75F,
                        1.0F, 1.0F, 1.0F, alpha * 0.56F,
                        false, false, bodyLight
                );
                poseStack.popPose();
            }

            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            if (style == DragonMagicBeamEntity.STYLE_PILLAR) {
                for (int i = 0; i < 3; i++) {
                    float zPos = length * (0.18F + 0.30F * i);
                    if (zPos < length - 0.6F) {
                        float ringR = r * (1.32F - i * 0.12F);
                        MagicMesh.emitCircle(poseStack, bufferSource, element, ringR, zPos,
                                age, i == 1 ? -1.8F : 1.45F, alpha * 0.72F);
                    }
                }
            }

            if (entity.shouldShowImpact() && extendT > 0.75F) {
                float impAlpha = alpha * DragonMath.smoothstep((extendT - 0.75F) / 0.25F);
                float impSize = r * (style == DragonMagicBeamEntity.STYLE_PILLAR ? 1.95F : 1.55F);
                MagicMesh.emitCircle(poseStack, bufferSource, element, impSize, length - 0.08F,
                        age, -1.9F, impAlpha * 0.80F);
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static void renderBeamCore(
            DragonMagicBeamEntity entity, float partialTick, int duration, float age,
            PoseStack poseStack, MultiBufferSource bufferSource, int packedLight
    ) {
        int style = entity.getStyle();
        float alpha = computeAlpha(style, duration, age);
        if (alpha < 0.008F) {
            return;
        }

        int element = entity.getElement();
        int light = MagicMesh.magicLight(element, packedLight);
        float baseRadius = Math.max(0.08F, entity.getBeamRadius());
        float r = computeRadius(entity, style, duration, age);
        float[] coreRgb = MagicMesh.getCoreRgb(element);

        poseStack.pushPose();
        try {
            float length = applyBeamTransformAndLength(entity, partialTick, style, age, poseStack);
            float tileUnit = Math.max(2.2F, baseRadius * 4.2F);
            float vSpan = length / tileUnit;
            float coreScroll = -age * 0.42F;

            VertexConsumer coreBuf = bufferSource.getBuffer(DraconicRenderTypes.magicTranslucent(MagicMesh.TEX_MAGIC_BEAM, element));
            MagicMesh.emitSquarePrismZ(
                    poseStack, coreBuf, 0.0F, r * 0.28F, length, r * 0.22F,
                    coreScroll, coreScroll + vSpan,
                    coreRgb[0], coreRgb[1], coreRgb[2], alpha * 0.38F,
                    false, false, light
            );
        } finally {
            poseStack.popPose();
        }
    }
}
