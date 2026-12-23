package com.draconicimpulse.client;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.DragonMagicBeamEntity;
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
public class DragonMagicBeamRenderer extends EntityRenderer<DragonMagicBeamEntity> {
    private static final ResourceLocation TEX_MAGIC_BEAM =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "textures/misc/magic/magic_beam.png");
    private static final ResourceLocation TEX_RING_SHOCKWAVE =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "textures/misc/magic/ring_shockwave.png");
    private static final ResourceLocation TEX_VORTEX_FIRE =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "textures/misc/magic/vortex_fire.png");
    private static final ResourceLocation TEX_VORTEX_ICE =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "textures/misc/magic/vortex_ice.png");
    private static final ResourceLocation[] TEX_LIGHTNING_ARC = {
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "textures/misc/magic/lightning_arc_0.png"),
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "textures/misc/magic/lightning_arc_1.png"),
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "textures/misc/magic/lightning_arc_2.png"),
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "textures/misc/magic/lightning_arc_3.png")
    };

    private static final float DOUBLE_FACE_EPS = 0.004F;
    private static final float BEAM_SHADER_BLOOM = 0.44F;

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
        return TEX_MAGIC_BEAM;
    }

    private static float[] getCoreRgb(int element) {
        return switch (element) {
            case DragonMagicBeamEntity.ELEMENT_ICE -> new float[]{0.94F, 0.99F, 1.00F};
            case DragonMagicBeamEntity.ELEMENT_LIGHTNING -> new float[]{0.96F, 0.94F, 1.00F};
            default -> new float[]{1.00F, 0.86F, 0.46F};
        };
    }

    private static float[] getPrimaryRgb(int element) {
        return switch (element) {
            case DragonMagicBeamEntity.ELEMENT_ICE -> new float[]{0.34F, 0.86F, 1.00F};
            case DragonMagicBeamEntity.ELEMENT_LIGHTNING -> new float[]{0.56F, 0.36F, 1.00F};
            default -> new float[]{1.00F, 0.46F, 0.09F};
        };
    }

    private static float[] getOuterRgb(int element) {
        return switch (element) {
            case DragonMagicBeamEntity.ELEMENT_ICE -> new float[]{0.74F, 0.96F, 1.00F};
            case DragonMagicBeamEntity.ELEMENT_LIGHTNING -> new float[]{0.36F, 0.90F, 1.00F};
            default -> new float[]{1.00F, 0.70F, 0.20F};
        };
    }

    private static ResourceLocation getElementRibbonTex(int element, float age) {
        return switch (element) {
            case DragonMagicBeamEntity.ELEMENT_ICE -> TEX_VORTEX_ICE;
            case DragonMagicBeamEntity.ELEMENT_LIGHTNING -> TEX_LIGHTNING_ARC[Math.floorMod((int) (age * 0.5F), TEX_LIGHTNING_ARC.length)];
            default -> TEX_VORTEX_FIRE;
        };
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
        if (DragonClientEffects.isRenderingScreen()) {
            renderBeam(entity, partialTick, duration, age, poseStack, bufferSource);
            return;
        }
        double rx = Mth.lerp(partialTick, entity.xOld, entity.getX());
        double ry = Mth.lerp(partialTick, entity.yOld, entity.getY());
        double rz = Mth.lerp(partialTick, entity.zOld, entity.getZ());
        DragonPostVfxRenderer.enqueue(rx, ry, rz,
                (postPose, postBuffers) -> renderBeam(entity, partialTick, duration, age, postPose, postBuffers));
    }

    private static void renderBeam(
            DragonMagicBeamEntity entity, float partialTick, int duration, float age,
            PoseStack poseStack, MultiBufferSource bufferSource
    ) {
        int element = entity.getElement();
        int style = entity.getStyle();
        float baseRadius = Math.max(0.08F, entity.getBeamRadius());

        float fadeIn = style == DragonMagicBeamEntity.STYLE_RAPID ? Math.min(1.5F, duration * 0.20F) : Math.min(3.0F, duration * 0.20F);
        float fadeOut = style == DragonMagicBeamEntity.STYLE_RAPID ? Math.min(5.0F, duration * 0.55F) : Math.min(7.0F, duration * 0.30F);
        float inT = Mth.clamp(age / Math.max(0.5F, fadeIn), 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / Math.max(1.0F, fadeOut), 0.0F, 1.0F);
        float alpha = DragonMath.smoothstep(inT) * DragonMath.smoothstep(outT);
        if (alpha < 0.008F) {
            return;
        }

        float pulse = 1.0F + 0.07F * Mth.sin(age * 1.4F);
        float r = baseRadius * (0.35F + 0.65F * easeOutCubic(inT)) * (0.30F + 0.70F * DragonMath.smoothstep(outT)) * pulse;

        poseStack.pushPose();
        try {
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

            float extendT = easeOutCubic(Mth.clamp(age / (style == DragonMagicBeamEntity.STYLE_RAPID ? 1.2F : 2.0F), 0.0F, 1.0F));
            float length = Math.max(0.4F, targetLen * extendT);

            poseStack.mulPose(Axis.YP.rotationDegrees(-yawDeg));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitchDeg));

            float[] coreRgb = getCoreRgb(element);
            float[] primaryRgb = getPrimaryRgb(element);
            float[] outerRgb = getOuterRgb(element);

            float tileUnit = Math.max(2.4F, baseRadius * 4.5F);
            float vSpan = length / tileUnit;
            float coreScroll = -age * 0.38F;
            float outerScroll = -age * 0.22F;

            boolean fire = element == DragonMagicBeamEntity.ELEMENT_FIRE;
            VertexConsumer beamBuf = bufferSource.getBuffer(DraconicRenderTypes.magicEmissive(TEX_MAGIC_BEAM));
            emitSquareHull(poseStack, beamBuf, r * (fire ? 0.44F : 0.46F), length, coreScroll, coreScroll + vSpan,
                    age * 5.0F, coreRgb[0], coreRgb[1], coreRgb[2], alpha * (fire ? 0.90F : 0.98F));
            emitCrossedPlanes(poseStack, beamBuf, r * 1.15F, length, coreScroll * 0.85F, coreScroll * 0.85F + vSpan * 0.9F,
                    age * 8.0F, primaryRgb[0], primaryRgb[1], primaryRgb[2], alpha * (fire ? 0.80F : 0.86F));

            VertexConsumer ribbonBuf = bufferSource.getBuffer(DraconicRenderTypes.magicEmissive(getElementRibbonTex(element, age)));
            float ribR = fire ? 1.00F : outerRgb[0];
            float ribG = fire ? 0.82F : outerRgb[1];
            float ribB = fire ? 0.48F : outerRgb[2];
            emitCrossedPlanes(poseStack, ribbonBuf, r * 1.55F, length, outerScroll, outerScroll + vSpan * 0.72F,
                    45.0F - age * 6.5F, ribR, ribG, ribB, alpha * (fire ? 0.70F : 0.72F));

            VertexConsumer ringBuf = bufferSource.getBuffer(DraconicRenderTypes.magicEmissive(TEX_RING_SHOCKWAVE));
            emitDoubleSidedXYRing(poseStack, ringBuf, r * 1.50F, 0.08F, age * 9.0F,
                    coreRgb[0], coreRgb[1], coreRgb[2], alpha * (fire ? 0.82F : 0.88F));

            if (style == DragonMagicBeamEntity.STYLE_BEAM || style == DragonMagicBeamEntity.STYLE_PILLAR) {
                int count = style == DragonMagicBeamEntity.STYLE_PILLAR ? 4 : 3;
                for (int i = 0; i < count; i++) {
                    float zPos = style == DragonMagicBeamEntity.STYLE_PILLAR
                            ? length * (0.12F + 0.26F * i)
                            : (1.0F + i * 1.6F) * Math.max(0.8F, baseRadius * 1.3F);
                    if (zPos < length - 0.5F) {
                        float[] rgb = (i % 2 == 0) ? primaryRgb : outerRgb;
                        emitDoubleSidedXYRing(poseStack, ringBuf, r * (1.75F - i * 0.14F), zPos,
                                age * (i % 2 == 0 ? 8.5F : -10.5F), rgb[0], rgb[1], rgb[2], alpha * (fire ? 0.76F : 0.82F));
                    }
                }
            }

            if (entity.shouldShowImpact() && extendT > 0.75F) {
                float impAlpha = alpha * DragonMath.smoothstep((extendT - 0.75F) / 0.25F);
                float impSize = r * (style == DragonMagicBeamEntity.STYLE_PILLAR ? 2.5F : 2.1F);
                emitDoubleSidedXYRing(poseStack, ringBuf, impSize, length - 0.06F, -age * 11.0F,
                        primaryRgb[0], primaryRgb[1], primaryRgb[2], impAlpha * (fire ? 0.86F : 0.94F));
                emitDoubleSidedXYRing(poseStack, ringBuf, impSize * 0.55F, length - 0.12F, age * 14.0F,
                        coreRgb[0], coreRgb[1], coreRgb[2], impAlpha * (fire ? 0.90F : 0.98F));
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static void emitSquareHull(
            PoseStack poseStack, VertexConsumer buf, float halfW, float length,
            float vStart, float vEnd, float spinDeg, float cr, float cg, float cb, float ca
    ) {
        if (halfW <= 0.01F || length <= 0.05F || ca <= 0.008F) {
            return;
        }
        poseStack.pushPose();
        poseStack.mulPose(Axis.ZP.rotationDegrees(spinDeg));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f nm = pose.normal();

        float[][] corners = {{-halfW, -halfW}, {halfW, -halfW}, {halfW, halfW}, {-halfW, halfW}};
        float[][] normals = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) & 3;
            float nx = normals[i][0], ny = normals[i][1];
            DraconicRenderTypes.emitVfxVertex(buf, mat, nm, corners[i][0], corners[i][1], 0.0F, cr, cg, cb, ca, 0.0F, vStart, nx, ny, 0.0F, BEAM_SHADER_BLOOM);
            DraconicRenderTypes.emitVfxVertex(buf, mat, nm, corners[j][0], corners[j][1], 0.0F, cr, cg, cb, ca, 1.0F, vStart, nx, ny, 0.0F, BEAM_SHADER_BLOOM);
            DraconicRenderTypes.emitVfxVertex(buf, mat, nm, corners[j][0], corners[j][1], length, cr, cg, cb, ca, 1.0F, vEnd, nx, ny, 0.0F, BEAM_SHADER_BLOOM);
            DraconicRenderTypes.emitVfxVertex(buf, mat, nm, corners[i][0], corners[i][1], length, cr, cg, cb, ca, 0.0F, vEnd, nx, ny, 0.0F, BEAM_SHADER_BLOOM);
        }
        poseStack.popPose();
    }

    private static void emitCrossedPlanes(
            PoseStack poseStack, VertexConsumer buf, float halfW, float length,
            float vStart, float vEnd, float spinDeg, float cr, float cg, float cb, float ca
    ) {
        if (halfW <= 0.01F || length <= 0.05F || ca <= 0.008F) {
            return;
        }
        poseStack.pushPose();
        poseStack.mulPose(Axis.ZP.rotationDegrees(spinDeg));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f nm = pose.normal();

        DraconicRenderTypes.emitVfxVertex(buf, mat, nm, -halfW, 0.0F, 0.0F, cr, cg, cb, ca, 0.0F, vStart, 0.0F, 1.0F, 0.0F, BEAM_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm,  halfW, 0.0F, 0.0F, cr, cg, cb, ca, 1.0F, vStart, 0.0F, 1.0F, 0.0F, BEAM_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm,  halfW, 0.0F, length, cr, cg, cb, ca, 1.0F, vEnd, 0.0F, 1.0F, 0.0F, BEAM_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm, -halfW, 0.0F, length, cr, cg, cb, ca, 0.0F, vEnd, 0.0F, 1.0F, 0.0F, BEAM_SHADER_BLOOM);

        DraconicRenderTypes.emitVfxVertex(buf, mat, nm, 0.0F, -halfW, 0.0F, cr, cg, cb, ca, 0.0F, vStart, 1.0F, 0.0F, 0.0F, BEAM_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm, 0.0F,  halfW, 0.0F, cr, cg, cb, ca, 1.0F, vStart, 1.0F, 0.0F, 0.0F, BEAM_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm, 0.0F,  halfW, length, cr, cg, cb, ca, 1.0F, vEnd, 1.0F, 0.0F, 0.0F, BEAM_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm, 0.0F, -halfW, length, cr, cg, cb, ca, 0.0F, vEnd, 1.0F, 0.0F, 0.0F, BEAM_SHADER_BLOOM);
        poseStack.popPose();
    }

    private static void emitDoubleSidedXYRing(
            PoseStack poseStack, VertexConsumer buf, float radius, float zOffset, float spinDeg,
            float cr, float cg, float cb, float ca
    ) {
        if (radius <= 0.02F || ca <= 0.008F) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.0D, zOffset);
        poseStack.mulPose(Axis.ZP.rotationDegrees(spinDeg));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f nm = pose.normal();

        DraconicRenderTypes.emitVfxVertex(buf, mat, nm, -radius, -radius,  DOUBLE_FACE_EPS, cr, cg, cb, ca, 0.0F, 1.0F, 0.0F, 0.0F, 1.0F, BEAM_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm,  radius, -radius,  DOUBLE_FACE_EPS, cr, cg, cb, ca, 1.0F, 1.0F, 0.0F, 0.0F, 1.0F, BEAM_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm,  radius,  radius,  DOUBLE_FACE_EPS, cr, cg, cb, ca, 1.0F, 0.0F, 0.0F, 0.0F, 1.0F, BEAM_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm, -radius,  radius,  DOUBLE_FACE_EPS, cr, cg, cb, ca, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, BEAM_SHADER_BLOOM);

        DraconicRenderTypes.emitVfxVertex(buf, mat, nm, -radius,  radius, -DOUBLE_FACE_EPS, cr, cg, cb, ca, 0.0F, 0.0F, 0.0F, 0.0F, -1.0F, BEAM_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm,  radius,  radius, -DOUBLE_FACE_EPS, cr, cg, cb, ca, 1.0F, 0.0F, 0.0F, 0.0F, -1.0F, BEAM_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm,  radius, -radius, -DOUBLE_FACE_EPS, cr, cg, cb, ca, 1.0F, 1.0F, 0.0F, 0.0F, -1.0F, BEAM_SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, nm, -radius, -radius, -DOUBLE_FACE_EPS, cr, cg, cb, ca, 0.0F, 1.0F, 0.0F, 0.0F, -1.0F, BEAM_SHADER_BLOOM);
        poseStack.popPose();
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0F - Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - inv * inv * inv;
    }
}
