package com.draconicimpulse.compat.irons.client;

import com.draconicimpulse.client.DraconicRenderTypes;
import com.draconicimpulse.client.DragonClientEffects;
import com.draconicimpulse.client.DragonPostVfxRenderer;
import com.draconicimpulse.client.ShaderCompat;
import com.draconicimpulse.compat.irons.entity.DragonLanceEntity;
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

public class DragonLanceRenderer extends EntityRenderer<DragonLanceEntity> {
    public DragonLanceRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
        this.shadowStrength = 0.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(DragonLanceEntity entity) {
        return getLanceTexture(entity.getElement(), entity.tickCount);
    }

    private static ResourceLocation getLanceTexture(int element, float age) {
        return switch (element) {
            case DragonLanceEntity.ELEMENT_ICE -> MagicMesh.TEX_LANCE_ICE;
            case DragonLanceEntity.ELEMENT_LIGHTNING -> MagicMesh.frame(MagicMesh.TEX_LANCE_LIGHTNING, age, 1.2F, 0);
            default -> MagicMesh.frame(MagicMesh.TEX_LANCE_FIRE, age, 1.3F, 0);
        };
    }

    @Override
    public void render(
            DragonLanceEntity entity, float entityYaw, float partialTick,
            PoseStack poseStack, MultiBufferSource bufferSource, int packedLight
    ) {
        int duration = Math.max(2, entity.getDuration());
        float age = entity.tickCount + partialTick;
        if (age >= duration) {
            return;
        }

        if (entity.getMode() == DragonLanceEntity.MODE_GROUND_ERUPT) {
            renderGroundSpireSolid(entity, age, duration, poseStack, bufferSource, packedLight);
        } else {
            renderFlyingLanceSolid(entity, age, duration, poseStack, bufferSource, packedLight);
        }

        if (ShaderCompat.isRenderingShadowPass()) {
            return;
        }
        if (DragonClientEffects.isRenderingScreen()) {
            renderLanceVfx(entity, age, duration, poseStack, bufferSource);
            return;
        }
        double rx = Mth.lerp(partialTick, entity.xOld, entity.getX());
        double ry = Mth.lerp(partialTick, entity.yOld, entity.getY());
        double rz = Mth.lerp(partialTick, entity.zOld, entity.getZ());
        DragonPostVfxRenderer.enqueue(rx, ry, rz,
                (postPose, postBuffers) -> renderLanceVfx(entity, age, duration, postPose, postBuffers));
    }

    private static void renderFlyingLanceSolid(
            DragonLanceEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        int element = entity.getElement();
        float length = entity.getLanceLength();
        float radius = entity.getLanceRadius();
        int impactTick = entity.getImpactTick();
        boolean embedded = impactTick >= 0;

        float inT = Mth.clamp(age / 1.8F, 0.0F, 1.0F);
        float outTicks = embedded ? Math.min(4.0F, Math.max(2.0F, (duration - impactTick) * 0.45F)) : 3.0F;
        float outT = Mth.clamp((duration - age) / outTicks, 0.0F, 1.0F);
        if (inT * outT < 0.04F) {
            return;
        }

        float scalePop = 0.48F + 0.52F * MagicMesh.easeOutCubic(inT);
        float curLen = length * scalePop;
        float curRad = radius * scalePop;
        int light = element == DragonLanceEntity.ELEMENT_ICE
                ? LightTexture.pack(Math.max(12, LightTexture.block(packedLight)), Math.max(12, LightTexture.sky(packedLight)))
                : LightTexture.FULL_BRIGHT;

        poseStack.pushPose();
        try {
            applyLanceTransform(entity, age, impactTick, embedded, curLen, poseStack);
            if (!embedded && inT < 1.0F) {
                poseStack.translate(0.0D, 0.0D, (1.0F - inT) * curLen * 0.52F);
            }
            float spinDeg = (embedded ? impactTick : age) * entity.getSpinSpeed() + (entity.getVisualSeed() & 255);
            poseStack.mulPose(Axis.ZP.rotationDegrees(spinDeg));

            ResourceLocation lanceTex = getLanceTexture(element, age);
            if (element == DragonLanceEntity.ELEMENT_ICE) {
                VertexConsumer crystalBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(MagicMesh.TEX_ICE_CRYSTAL));
                boolean isCryoLance = entity.getMode() == DragonLanceEntity.MODE_PROJECTILE && length >= 4.5F;
                if (isCryoLance) {
                    emitCryoLanceSolid(poseStack, crystalBuf, curLen, curRad, light);
                } else {
                    emitIceStakeSolid(poseStack, crystalBuf, curLen, curRad, light);
                }
            } else {
                VertexConsumer solidBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(lanceTex));
                if (element == DragonLanceEntity.ELEMENT_FIRE) {
                    MagicMesh.emitCrossedPlanesZ(poseStack, solidBuf, -curLen * 0.52F, curLen * 0.62F, curRad * 2.15F,
                            0.0F, 1.0F, 1.00F, 0.88F, 0.66F, 1.0F, true, light);

                    VertexConsumer coreBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(MagicMesh.TEX_LANCE_FIRE_CORE));
                    MagicMesh.emitSquarePrismZ(poseStack, coreBuf, -curLen * 0.46F, 0.0F, -curLen * 0.04F, curRad * 0.40F,
                            0.55F, 1.0F, 1.00F, 0.88F, 0.52F, 1.0F, true, LightTexture.FULL_BRIGHT);
                    MagicMesh.emitSquarePrismZ(poseStack, coreBuf, -curLen * 0.04F, curRad * 0.40F, curLen * 0.62F, 0.0F,
                            0.0F, 0.55F, 1.00F, 0.90F, 0.56F, 1.0F, true, LightTexture.FULL_BRIGHT);
                } else {
                    MagicMesh.emitCrossedPlanesZ(poseStack, solidBuf, -curLen * 0.52F, curLen * 0.62F, curRad * 2.15F,
                            0.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, true, light);
                    MagicMesh.emitSquarePrismZ(poseStack, solidBuf, -curLen * 0.36F, 0.0F, -curLen * 0.06F, curRad * 0.55F,
                            0.60F, 0.90F, 1.0F, 1.0F, 1.0F, 1.0F, true, LightTexture.FULL_BRIGHT);
                    MagicMesh.emitSquarePrismZ(poseStack, solidBuf, -curLen * 0.06F, curRad * 0.55F, curLen * 0.54F, 0.0F,
                            0.0F, 0.60F, 1.0F, 1.0F, 1.0F, 1.0F, true, LightTexture.FULL_BRIGHT);
                }
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static void renderGroundSpireSolid(
            DragonLanceEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float height = entity.getLanceLength();
        float radius = entity.getLanceRadius();
        int seed = entity.getVisualSeed();

        float eruptT = Mth.clamp(age / 4.0F, 0.0F, 1.0F);
        float riseFrac = MagicMesh.easeOutBack(eruptT);
        float outT = Mth.clamp((duration - age) / Math.min(6.0F, duration * 0.28F), 0.0F, 1.0F);
        if (outT < 0.04F) {
            return;
        }
        float shrinkOut = 0.25F + 0.75F * DragonMath.smoothstep(outT);
        float ySlide = Mth.lerp(riseFrac, -height * 0.98F, 0.0F) - (1.0F - shrinkOut) * height * 0.35F;
        int light = LightTexture.pack(Math.max(12, LightTexture.block(packedLight)), Math.max(12, LightTexture.sky(packedLight)));

        boolean isIce = entity.getElement() == DragonLanceEntity.ELEMENT_ICE;
        ResourceLocation spireTex = isIce
                ? MagicMesh.TEX_ICE_CRYSTAL
                : getLanceTexture(entity.getElement(), age);
        VertexConsumer solidBuf = buffers.getBuffer(DraconicRenderTypes.solidCutout(spireTex));

        poseStack.pushPose();
        try {
            poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getLanceYaw()));

            poseStack.pushPose();
            poseStack.translate(0.0D, ySlide, 0.0D);
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F + entity.getLancePitch()));
            poseStack.mulPose(Axis.ZP.rotationDegrees((seed & 127) * 2.8F));
            if (isIce) {
                emitIceSpire(poseStack, solidBuf, 6, height * shrinkOut, radius * shrinkOut, 0.96F, 0.99F, 1.00F, light);
            } else {
                emitVoxelSpire(poseStack, solidBuf, height * shrinkOut, radius * shrinkOut, 0.94F, 0.98F, 1.00F, light);
            }
            poseStack.popPose();

            for (int i = 0; i < 3; i++) {
                float spurT = Mth.clamp((age - i * 0.8F) / 4.0F, 0.0F, 1.0F);
                if (spurT <= 0.02F) {
                    continue;
                }
                float az = i * 120.0F + MagicMesh.hashSigned(seed, 31 + i) * 24.0F;
                float tilt = (isIce ? 25.0F : 22.0F) + MagicMesh.hash01(seed, 47 + i) * 14.0F;
                float sH = height * (isIce ? (0.36F + 0.16F * MagicMesh.hash01(seed, 61 + i)) : (0.46F + 0.20F * MagicMesh.hash01(seed, 61 + i))) * shrinkOut;
                float sR = radius * (isIce ? (0.38F + 0.12F * MagicMesh.hash01(seed, 79 + i)) : (0.48F + 0.14F * MagicMesh.hash01(seed, 79 + i))) * shrinkOut;
                float sY = Mth.lerp(MagicMesh.easeOutBack(spurT), -sH * 0.90F, -0.10F);

                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(az));
                poseStack.translate(0.0D, sY, radius * 0.44F);
                poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F + tilt));
                if (isIce) {
                    emitIceSpire(poseStack, solidBuf, 4, sH, sR, 0.88F, 0.96F, 1.00F, light);
                } else {
                    emitVoxelSpire(poseStack, solidBuf, sH, sR, 0.84F, 0.95F, 1.00F, light);
                }
                poseStack.popPose();
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static void renderLanceVfx(
            DragonLanceEntity entity, float age, int duration, PoseStack poseStack, MultiBufferSource buffers
    ) {
        int element = entity.getElement();
        if (entity.getMode() == DragonLanceEntity.MODE_GROUND_ERUPT) {
            if (age < 10.0F) {
                float t = age / 10.0F;
                float alpha = DragonMath.smoothstep(1.0F - t) * 0.82F;
                float r = entity.getLanceRadius() * Mth.lerp(MagicMesh.easeOutCubic(t), 0.7F, 2.8F);
                float[] rgb = MagicMesh.getPrimaryRgb(element);
                VertexConsumer ringBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_RING_SHOCKWAVE));
                MagicMesh.emitFlatXZ(poseStack, ringBuf, r, 0.10F, age * 6.0F, rgb[0], rgb[1], rgb[2], alpha);
            }
            return;
        }

        float length = entity.getLanceLength();
        float radius = entity.getLanceRadius();
        int impactTick = entity.getImpactTick();
        boolean embedded = impactTick >= 0;
        float inT = Mth.clamp(age / 1.8F, 0.0F, 1.0F);
        float outTicks = embedded ? Math.min(4.0F, Math.max(2.0F, (duration - impactTick) * 0.45F)) : 3.0F;
        float outT = Mth.clamp((duration - age) / outTicks, 0.0F, 1.0F);
        float alpha = DragonMath.smoothstep(inT) * DragonMath.smoothstep(outT);
        if (alpha < 0.01F) {
            return;
        }

        float scalePop = 0.48F + 0.52F * MagicMesh.easeOutCubic(inT);
        float curLen = length * scalePop;
        float curRad = radius * scalePop;

        poseStack.pushPose();
        try {
            applyLanceTransform(entity, age, impactTick, embedded, curLen, poseStack);
            if (!embedded && inT < 1.0F) {
                poseStack.translate(0.0D, 0.0D, (1.0F - inT) * curLen * 0.52F);
            }
            float[] coreRgb = MagicMesh.getCoreRgb(element);
            float[] accentRgb = MagicMesh.getAccentRgb(element);

            ResourceLocation lanceTex = getLanceTexture(element, age);
            VertexConsumer glowBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(lanceTex));
            boolean isIce = element == DragonLanceEntity.ELEMENT_ICE;
            boolean isFire = element == DragonLanceEntity.ELEMENT_FIRE;
            boolean isCryoLance = isIce && entity.getMode() == DragonLanceEntity.MODE_PROJECTILE && length >= 4.5F;
            poseStack.pushPose();
            poseStack.mulPose(Axis.ZP.rotationDegrees((embedded ? impactTick : age) * entity.getSpinSpeed() + 45.0F));
            float glowRad = isIce ? curRad * (isCryoLance ? 1.24F : 1.02F) : (isFire ? curRad * 2.15F : curRad * 2.35F);
            float glowAlpha = isIce ? alpha * (isCryoLance ? 0.36F : 0.24F) : (isFire ? alpha * 0.62F : alpha * 0.55F);
            float glowZ0 = isCryoLance ? -curLen * 0.44F : -curLen * 0.46F;
            float glowZ1 = isCryoLance ? curLen * 0.66F : curLen * 0.62F;
            MagicMesh.emitCrossedPlanesZ(poseStack, glowBuf, glowZ0, glowZ1, glowRad,
                    0.0F, 1.0F, isFire ? 1.00F : coreRgb[0], isFire ? 0.84F : coreRgb[1], isFire ? 0.52F : coreRgb[2], glowAlpha, false, LightTexture.FULL_BRIGHT);
            poseStack.popPose();

            if (!embedded) {
                ResourceLocation wakeTex = switch (element) {
                    case DragonLanceEntity.ELEMENT_ICE -> MagicMesh.TEX_VORTEX_ICE;
                    case DragonLanceEntity.ELEMENT_LIGHTNING -> MagicMesh.frame(MagicMesh.TEX_LIGHTNING_ARC, age, 1.2F, 0);
                    default -> MagicMesh.TEX_VORTEX_FIRE;
                };
                VertexConsumer wakeBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(wakeTex));
                float vScroll = age * 0.28F;
                poseStack.pushPose();
                poseStack.mulPose(Axis.ZP.rotationDegrees(age * 11.0F));
                float wakeW = isIce ? curRad * (isCryoLance ? 0.96F : 0.78F) : (isFire ? curRad * 1.40F : curRad * 1.45F);
                float wakeA = isIce ? alpha * (isCryoLance ? 0.40F : 0.30F) : (isFire ? alpha * 0.66F : alpha * 0.62F);
                float wakeTail = isIce ? -curLen * (isCryoLance ? 1.12F : 0.85F) : -curLen * 1.05F;
                MagicMesh.emitCrossedPlanesZ(poseStack, wakeBuf, wakeTail, -curLen * 0.18F, wakeW,
                        vScroll, vScroll + 1.6F, isFire ? 1.00F : accentRgb[0], isFire ? 0.84F : accentRgb[1], isFire ? 0.52F : accentRgb[2], wakeA, false, LightTexture.FULL_BRIGHT);
                poseStack.popPose();
            }

            if (entity.hasArcs()) {
                ResourceLocation arcTex = MagicMesh.frame(MagicMesh.TEX_LIGHTNING_ARC, age, 1.1F, 1);
                VertexConsumer arcBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(arcTex));
                int phase = Mth.floor(age * 0.55F);
                int seed = entity.getVisualSeed();
                for (int i = 0; i < 2; i++) {
                    float a0 = i * Mth.PI + age * 0.38F;
                    float a1 = a0 + 1.7F;
                    Vector3f s = new Vector3f(Mth.cos(a0) * curRad * 1.55F, Mth.sin(a0) * curRad * 1.55F, -curLen * 0.40F);
                    Vector3f e = new Vector3f(Mth.cos(a1) * curRad * 0.30F, Mth.sin(a1) * curRad * 0.30F, curLen * 0.55F);
                    MagicMesh.emitJaggedBolt(poseStack, arcBuf, s, e, Math.max(0.08F, curRad * 0.24F), curRad * 1.10F,
                            5, 1, seed + i * 97, phase, -age * 0.30F, 0.56F, 0.40F, 1.00F, alpha * 0.90F);
                }
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static void applyLanceTransform(
            DragonLanceEntity entity, float age, int impactTick, boolean embedded, float curLen, PoseStack poseStack
    ) {
        poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getLanceYaw()));
        poseStack.mulPose(Axis.XP.rotationDegrees(entity.getLancePitch()));
        if (embedded) {
            float since = Math.max(0.0F, age - impactTick);
            float vib = Mth.sin(since * 3.8F) * 3.0F * (float) Math.exp(-since * 0.45F);
            poseStack.mulPose(Axis.XP.rotationDegrees(vib));
            poseStack.mulPose(Axis.YP.rotationDegrees(vib * 0.7F));
            poseStack.translate(0.0D, 0.0D, -curLen * 0.22D);
        }
    }

    private static void emitIceStakeSolid(
            PoseStack poseStack, VertexConsumer buf, float len, float rad, int light
    ) {
        float twist = Mth.HALF_PI * 0.5F;
        MagicMesh.emitIcePrismZ(poseStack, buf, 4, -len * 0.44F, 0.0F, -len * 0.18F, rad * 0.92F,
                1.00F, 0.68F, twist, 0.88F, 0.96F, 1.00F, light);
        MagicMesh.emitIcePrismZ(poseStack, buf, 4, -len * 0.18F, rad * 0.92F, len * 0.18F, rad * 0.62F,
                0.68F, 0.34F, twist, 0.95F, 0.99F, 1.00F, light);
        MagicMesh.emitIcePrismZ(poseStack, buf, 4, len * 0.18F, rad * 0.62F, len * 0.62F, 0.0F,
                0.34F, 0.00F, twist, 1.00F, 1.00F, 1.00F, light);

        MagicMesh.emitIcePrismZ(poseStack, buf, 4, -len * 0.34F, 0.0F, -len * 0.14F, rad * 1.04F,
                0.92F, 0.58F, 0.0F, 0.84F, 0.94F, 1.00F, light);
        MagicMesh.emitIcePrismZ(poseStack, buf, 4, -len * 0.14F, rad * 1.04F, len * 0.08F, 0.0F,
                0.58F, 0.14F, 0.0F, 0.94F, 0.98F, 1.00F, light);
    }

    private static void emitCryoLanceSolid(
            PoseStack poseStack, VertexConsumer buf, float len, float rad, int light
    ) {
        MagicMesh.emitIcePrismZ(poseStack, buf, 6, -len * 0.50F, 0.0F, -len * 0.24F, rad * 0.68F,
                1.00F, 0.72F, 0.0F, 0.86F, 0.95F, 1.00F, light);
        MagicMesh.emitIcePrismZ(poseStack, buf, 6, -len * 0.24F, rad * 0.68F, -len * 0.08F, rad * 1.02F,
                0.72F, 0.54F, 0.0F, 0.92F, 0.98F, 1.00F, light);
        MagicMesh.emitIcePrismZ(poseStack, buf, 6, -len * 0.08F, rad * 1.02F, len * 0.30F, rad * 0.52F,
                0.54F, 0.22F, 0.0F, 0.97F, 0.99F, 1.00F, light);
        MagicMesh.emitIcePrismZ(poseStack, buf, 6, len * 0.30F, rad * 0.52F, len * 0.68F, 0.0F,
                0.22F, 0.00F, 0.0F, 1.00F, 1.00F, 1.00F, light);

        float finLen = len * 0.26F;
        float finRad = rad * 0.32F;
        for (int i = 0; i < 4; i++) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.ZP.rotationDegrees(i * 90.0F + 45.0F));
            poseStack.translate(0.0D, rad * 0.74D, -len * 0.12D);
            poseStack.mulPose(Axis.XP.rotationDegrees(-24.0F));
            MagicMesh.emitIcePrismZ(poseStack, buf, 4, -finLen * 0.95F, 0.0F, -finLen * 0.12F, finRad,
                    0.88F, 0.36F, Mth.HALF_PI * 0.5F, 0.86F, 0.96F, 1.00F, light);
            MagicMesh.emitIcePrismZ(poseStack, buf, 4, -finLen * 0.12F, finRad, finLen * 0.42F, 0.0F,
                    0.36F, 0.00F, Mth.HALF_PI * 0.5F, 0.98F, 1.00F, 1.00F, light);
            poseStack.popPose();
        }
    }

    private static void emitIceSpire(
            PoseStack poseStack, VertexConsumer buf, int sides, float height, float radius,
            float r, float g, float b, int packedLight
    ) {
        float twist = sides == 4 ? Mth.HALF_PI * 0.5F : 0.0F;
        MagicMesh.emitIcePrismZ(poseStack, buf, sides, -height * 0.12F, radius * 1.06F, height * 0.26F, radius * 0.84F,
                1.00F, 0.66F, twist, r * 0.88F, g * 0.94F, b, packedLight);
        MagicMesh.emitIcePrismZ(poseStack, buf, sides, height * 0.26F, radius * 0.84F, height * 0.68F, radius * 0.44F,
                0.66F, 0.28F, twist, r * 0.96F, g * 0.98F, b, packedLight);
        MagicMesh.emitIcePrismZ(poseStack, buf, sides, height * 0.68F, radius * 0.44F, height * 1.04F, 0.0F,
                0.28F, 0.00F, twist, 1.00F, 1.00F, 1.00F, packedLight);
    }

    private static void emitVoxelSpire(
            PoseStack poseStack, VertexConsumer buf, float height, float radius,
            float r, float g, float b, int packedLight
    ) {
        MagicMesh.emitSquarePrismZ(poseStack, buf, -height * 0.10F, radius * 1.14F, height * 0.34F, radius * 0.78F,
                1.00F, 0.58F, r * 0.84F, g * 0.92F, b, 1.0F, true, packedLight);
        MagicMesh.emitSquarePrismZ(poseStack, buf, height * 0.34F, radius * 0.78F, height * 0.78F, radius * 0.34F,
                0.58F, 0.18F, r * 0.94F, g * 0.97F, b, 1.0F, true, packedLight);
        MagicMesh.emitSquarePrismZ(poseStack, buf, height * 0.78F, radius * 0.34F, height, 0.0F,
                0.18F, 0.00F, 0.98F, 0.99F, 1.00F, 1.0F, true, packedLight);
    }
}
