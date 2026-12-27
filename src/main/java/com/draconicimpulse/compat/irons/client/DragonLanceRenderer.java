package com.draconicimpulse.compat.irons.client;

import com.draconicimpulse.client.DraconicRenderTypes;
import com.draconicimpulse.client.ShaderCompat;
import com.draconicimpulse.compat.irons.entity.DragonLanceEntity;
import com.draconicimpulse.entity.DragonMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import org.joml.Vector3f;

public class DragonLanceRenderer extends EntityRenderer<DragonLanceEntity> {
    private final DragonMagicModels.FireCometBoltModel fireCometBoltModel;
    private final DragonMagicModels.FireMagmaPillarModel fireMagmaPillarModel;
    private final DragonMagicModels.IceLanceModel iceLanceModel;
    private final DragonMagicModels.IceCrystalPillarModel iceCrystalPillarModel;

    public DragonLanceRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
        this.shadowStrength = 0.0F;
        this.fireCometBoltModel = new DragonMagicModels.FireCometBoltModel(context.bakeLayer(DragonMagicModels.FIRE_COMET_BOLT));
        this.fireMagmaPillarModel = new DragonMagicModels.FireMagmaPillarModel(context.bakeLayer(DragonMagicModels.FIRE_MAGMA_PILLAR));
        this.iceLanceModel = new DragonMagicModels.IceLanceModel(context.bakeLayer(DragonMagicModels.ICE_LANCE));
        this.iceCrystalPillarModel = new DragonMagicModels.IceCrystalPillarModel(context.bakeLayer(DragonMagicModels.ICE_CRYSTAL_PILLAR));
    }

    @Override
    public ResourceLocation getTextureLocation(DragonLanceEntity entity) {
        return entity.getMode() == DragonLanceEntity.MODE_GROUND_ERUPT
                ? MagicMesh.getCrystalTexture(entity.getElement())
                : MagicMesh.getLanceTexture(entity.getElement());
    }

    @Override
    public void render(
            DragonLanceEntity entity, float entityYaw, float partialTick,
            PoseStack poseStack, MultiBufferSource bufferSource, int packedLight
    ) {
        int duration = Math.max(2, entity.getDuration());
        float age = entity.tickCount + partialTick;
        if (age >= duration || ShaderCompat.isRenderingShadowPass()) {
            return;
        }

        if (entity.getElement() != DragonLanceEntity.ELEMENT_LIGHTNING) {
            if (entity.getMode() == DragonLanceEntity.MODE_GROUND_ERUPT) {
                renderGroundSpireBody(entity, age, duration, poseStack, bufferSource, packedLight);
            } else {
                renderFlyingLanceBody(entity, age, duration, poseStack, bufferSource, packedLight);
            }
        }

        renderLanceTranslucent(entity, age, duration, poseStack, bufferSource, packedLight);
    }

    private void renderFlyingLanceBody(
            DragonLanceEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        int element = entity.getElement();
        float length = entity.getLanceLength();
        float radius = entity.getLanceRadius();
        int impactTick = entity.getImpactTick();
        boolean embedded = impactTick >= 0;

        float inT = Mth.clamp(age / 4.0F, 0.0F, 1.0F);
        float outTicks = Math.min(5.0F, duration * 0.55F);
        float outT = Mth.clamp((duration - age) / outTicks, 0.0F, 1.0F);
        if (inT * outT < 0.04F) {
            return;
        }

        float scalePop = DragonMath.spellScale(age, duration);
        float curLen = length * scalePop;
        float curRad = radius * scalePop;
        int light = MagicMesh.magicLight(element, packedLight);

        float spinRad = ((embedded ? impactTick : age) * entity.getSpinSpeed() + (entity.getVisualSeed() & 255)) * Mth.DEG_TO_RAD;
        float sinceImpact = embedded ? Math.max(0.0F, age - impactTick) : 0.0F;
        float recoil = embedded
                ? -1.4F * (float) Math.exp(-sinceImpact * 0.55F) * Mth.cos(sinceImpact * 3.4F)
                : (1.0F - inT) * 1.2F;
        float flareRad = embedded
                ? 0.22F * (float) Math.exp(-sinceImpact * 0.40F)
                : 0.14F * (1.0F - inT) + 0.04F * Mth.sin(age * 1.6F);

        VertexConsumer buf = buffers.getBuffer(DraconicRenderTypes.magicTranslucent(MagicMesh.getLanceTexture(element), element));

        poseStack.pushPose();
        applyLanceTransform(entity, age, impactTick, embedded, curLen, poseStack);
        if (!embedded && inT < 1.0F) {
            poseStack.translate(0.0D, 0.0D, (1.0F - inT) * curLen * 0.46F);
        }
        if (element == DragonLanceEntity.ELEMENT_ICE) {
            poseStack.scale(curRad * 4.2F, curRad * 4.2F, curLen * 0.80F);
            this.iceLanceModel.pose(age, spinRad, flareRad, recoil);
            this.iceLanceModel.render(poseStack, buf, light, 1.0F, 1.0F, 1.0F, 1.0F);
        } else {
            poseStack.scale(curRad * 4.4F, curRad * 4.4F, curLen * 0.88F);
            this.fireCometBoltModel.pose(age, spinRad, flareRad, recoil);
            this.fireCometBoltModel.render(poseStack, buf, light, 1.0F, 1.0F, 1.0F, 1.0F);
        }
        poseStack.popPose();
    }

    private void renderGroundSpireBody(
            DragonLanceEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float height = entity.getLanceLength();
        float radius = entity.getLanceRadius();
        int seed = entity.getVisualSeed();
        float outT = Mth.clamp((duration - age) / Math.min(6.0F, duration * 0.28F), 0.0F, 1.0F);
        if (outT < 0.04F) {
            return;
        }

        float shrinkOut = DragonMath.smoothstep(outT);
        int element = entity.getElement();
        int light = MagicMesh.magicLight(element, packedLight);
        float settleVib = age < 7.0F ? Mth.sin(age * 4.4F) * 0.06F * (1.0F - age / 7.0F) : 0.0F;
        VertexConsumer buf = buffers.getBuffer(DraconicRenderTypes.magicTranslucent(MagicMesh.getCrystalTexture(element), element));

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getLanceYaw() + (seed & 127) * 2.8F));
        poseStack.mulPose(Axis.XP.rotationDegrees(entity.getLancePitch() * 0.35F));
        if (element == DragonLanceEntity.ELEMENT_ICE) {
            poseStack.scale(radius * 2.9F, height * 0.94F, radius * 2.9F);
            this.iceCrystalPillarModel.poseErupt(age, 4.2F, shrinkOut, settleVib);
            this.iceCrystalPillarModel.render(poseStack, buf, light, 1.0F, 1.0F, 1.0F, 1.0F);
        } else {
            poseStack.scale(radius * 3.2F, height * 0.98F, radius * 3.2F);
            this.fireMagmaPillarModel.poseErupt(age, 4.2F, shrinkOut, settleVib);
            this.fireMagmaPillarModel.render(poseStack, buf, light, 1.0F, 1.0F, 1.0F, 1.0F);
        }
        poseStack.popPose();
    }

    private void renderLanceTranslucent(
            DragonLanceEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        int element = entity.getElement();
        int bodyLight = MagicMesh.magicLight(element, packedLight);

        if (entity.getMode() == DragonLanceEntity.MODE_GROUND_ERUPT) {
            float height = entity.getLanceLength();
            float radius = entity.getLanceRadius();
            float outT = Mth.clamp((duration - age) / Math.min(6.0F, duration * 0.28F), 0.0F, 1.0F);
            if (outT >= 0.04F) {
                float shrinkOut = DragonMath.smoothstep(outT);
                float[] shellRgb = MagicMesh.getAccentRgb(element);
                VertexConsumer shellBuf = buffers.getBuffer(DraconicRenderTypes.magicTranslucent(MagicMesh.getCrystalTexture(element), element));
                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getLanceYaw() + (entity.getVisualSeed() & 127) * 2.8F));
                poseStack.mulPose(Axis.XP.rotationDegrees(entity.getLancePitch() * 0.35F));
                if (element == DragonLanceEntity.ELEMENT_LIGHTNING) {
                    float rise = DragonMath.easeOutBack(Mth.clamp(age / 4.2F, 0.0F, 1.0F)) * shrinkOut;
                    MagicMesh.emitJaggedBolt(poseStack, shellBuf, new Vector3f(), new Vector3f(0.0F, height * rise, 0.0F),
                            radius * 0.48F, radius, 9, 3, entity.getVisualSeed(), entity.tickCount / 2, outT);
                } else if (element == DragonLanceEntity.ELEMENT_ICE) {
                    poseStack.scale(radius * 3.18F, height * 0.99F, radius * 3.18F);
                    this.iceCrystalPillarModel.poseErupt(age, 4.2F, shrinkOut, 0.0F);
                    this.iceCrystalPillarModel.render(poseStack, shellBuf, bodyLight, shellRgb[0], shellRgb[1], shellRgb[2], 0.30F * outT);
                } else {
                    poseStack.scale(radius * 3.52F, height * 1.03F, radius * 3.52F);
                    this.fireMagmaPillarModel.poseErupt(age, 4.2F, shrinkOut, 0.0F);
                    this.fireMagmaPillarModel.render(poseStack, shellBuf, bodyLight, shellRgb[0], shellRgb[1], shellRgb[2], 0.30F * outT);
                }
                poseStack.popPose();
            }

            int life = Math.min(10, duration);
            if (age < life) {
                float t = age / life;
                float r = radius * 2.2F * DragonMath.easeOutBack(age / Math.min(4.0F, life * 0.45F));
                MagicMesh.emitCircle(poseStack, buffers, element, r, 0.10F, age, 1.7F,
                        DragonMath.smoothstep(1.0F - t) * 0.78F);
            }
            return;
        }

        float length = entity.getLanceLength();
        float radius = entity.getLanceRadius();
        int impactTick = entity.getImpactTick();
        boolean embedded = impactTick >= 0;
        float inT = Mth.clamp(age / 4.0F, 0.0F, 1.0F);
        float outTicks = Math.min(5.0F, duration * 0.55F);
        float outT = Mth.clamp((duration - age) / outTicks, 0.0F, 1.0F);
        float alpha = DragonMath.smoothstep(inT) * DragonMath.smoothstep(outT);
        if (alpha < 0.01F) {
            return;
        }

        float scalePop = DragonMath.spellScale(age, duration);
        float curLen = length * scalePop;
        float curRad = radius * scalePop;
        float[] accentRgb = MagicMesh.getAccentRgb(element);

        poseStack.pushPose();
        applyLanceTransform(entity, age, impactTick, embedded, curLen, poseStack);
        if (!embedded && inT < 1.0F) {
            poseStack.translate(0.0D, 0.0D, (1.0F - inT) * curLen * 0.46F);
        }

        float spinRad = ((embedded ? impactTick : age) * entity.getSpinSpeed() + (entity.getVisualSeed() & 255)) * Mth.DEG_TO_RAD;
        float shellAlpha = element == DragonLanceEntity.ELEMENT_ICE ? alpha * 0.34F : alpha * 0.42F;
        VertexConsumer shellBuf = buffers.getBuffer(DraconicRenderTypes.magicTranslucent(MagicMesh.getLanceTexture(element), element));
        poseStack.pushPose();
        if (element == DragonLanceEntity.ELEMENT_LIGHTNING) {
            MagicMesh.emitJaggedBolt(poseStack, shellBuf, new Vector3f(0.0F, 0.0F, -curLen * 0.62F),
                    new Vector3f(0.0F, 0.0F, curLen * 0.62F), curRad * 0.55F, curRad * 0.90F,
                    9, 3, entity.getVisualSeed(), entity.tickCount / 2, alpha);
        } else if (element == DragonLanceEntity.ELEMENT_ICE) {
            poseStack.scale(curRad * 4.72F, curRad * 4.72F, curLen * 0.85F);
            this.iceLanceModel.pose(age + 3.0F, spinRad, 0.16F * (1.0F - inT), 0.0F);
            this.iceLanceModel.render(poseStack, shellBuf, bodyLight, accentRgb[0], accentRgb[1], accentRgb[2], shellAlpha * 0.82F);
        } else {
            poseStack.scale(curRad * 4.95F, curRad * 4.95F, curLen * 0.94F);
            this.fireCometBoltModel.pose(age + 3.0F, spinRad, 0.16F * (1.0F - inT), 0.0F);
            this.fireCometBoltModel.render(poseStack, shellBuf, bodyLight, accentRgb[0], accentRgb[1], accentRgb[2], shellAlpha * 0.78F);
        }
        poseStack.popPose();

        if (entity.hasArcs()) {
                VertexConsumer arcBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_MAGIC_BEAM));
            int phase = Mth.floor(age * 0.5F);
            int seed = entity.getVisualSeed();
            for (int i = 0; i < 2; i++) {
                float a0 = i * Mth.PI + age * 0.38F;
                float a1 = a0 + 1.7F;
                Vector3f s = new Vector3f(Mth.cos(a0) * curRad * 1.45F, Mth.sin(a0) * curRad * 1.45F, -curLen * 0.38F);
                Vector3f e = new Vector3f(Mth.cos(a1) * curRad * 0.30F, Mth.sin(a1) * curRad * 0.30F, curLen * 0.52F);
                MagicMesh.emitJaggedBolt(poseStack, arcBuf, s, e, Math.max(0.06F, curRad * 0.20F), curRad * 0.95F,
                        5, 2, seed + i * 97, phase, alpha * 0.72F);
            }
        }
        poseStack.popPose();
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
}
