package com.draconicimpulse.compat.irons.client;

import com.draconicimpulse.client.DraconicRenderTypes;
import com.draconicimpulse.client.ShaderCompat;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.irons.entity.DragonVortexEntity;
import com.draconicimpulse.entity.DragonMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.phys.Vec3;

import org.joml.Quaternionf;

public class DragonVortexRenderer extends EntityRenderer<DragonVortexEntity> {
    private final DragonMagicModels.FireMagmaMeteorModel fireMagmaMeteorModel;
    private final DragonMagicModels.FireFlameWaveModel fireFlameWaveModel;
    private final DragonMagicModels.IceBlizzardWingModel iceBlizzardWingModel;
    private final DragonMagicModels.IceCrystalPillarModel iceCrystalPillarModel;
    private final DragonMagicModels.IceGlacierChunkModel iceGlacierChunkModel;

    public DragonVortexRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
        this.shadowStrength = 0.0F;
        this.fireMagmaMeteorModel = new DragonMagicModels.FireMagmaMeteorModel(context.bakeLayer(DragonMagicModels.FIRE_MAGMA_METEOR));
        this.fireFlameWaveModel = new DragonMagicModels.FireFlameWaveModel(context.bakeLayer(DragonMagicModels.FIRE_FLAME_WAVE));
        this.iceBlizzardWingModel = new DragonMagicModels.IceBlizzardWingModel(context.bakeLayer(DragonMagicModels.ICE_BLIZZARD_WING));
        this.iceCrystalPillarModel = new DragonMagicModels.IceCrystalPillarModel(context.bakeLayer(DragonMagicModels.ICE_CRYSTAL_PILLAR));
        this.iceGlacierChunkModel = new DragonMagicModels.IceGlacierChunkModel(context.bakeLayer(DragonMagicModels.ICE_GLACIER_CHUNK));
    }

    @Override
    public ResourceLocation getTextureLocation(DragonVortexEntity entity) {
        return entity.getElement() == DragonVortexEntity.ELEMENT_ICE
                ? MagicMesh.TEX_ICE_BLIZZARD_WING
                : MagicMesh.TEX_FIRE_MAGMA_METEOR;
    }

    @Override
    public void render(
            DragonVortexEntity entity, float entityYaw, float partialTick,
            PoseStack poseStack, MultiBufferSource bufferSource, int packedLight
    ) {
        int duration = Math.max(4, entity.getDuration());
        float age = entity.tickCount + partialTick;
        if (age >= duration || ShaderCompat.isRenderingShadowPass()) {
            return;
        }

        renderBodyPass(entity, partialTick, duration, age, poseStack, bufferSource, packedLight);

        renderTranslucentPass(entity, partialTick, duration, age, poseStack, bufferSource, packedLight);
    }

    private static float computeAlpha(float age, int duration) {
        float inT = Mth.clamp(age / Math.max(1.0F, Math.min(4.0F, duration * 0.45F)), 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / Math.max(1.0F, Math.min(5.0F, duration * 0.55F)), 0.0F, 1.0F);
        return DragonMath.smoothstep(inT) * DragonMath.smoothstep(outT);
    }

    private static Quaternionf applyFollowOffset(DragonVortexEntity entity, float partialTick, PoseStack poseStack) {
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

    private void renderBodyPass(
            DragonVortexEntity entity, float partialTick, int duration, float age,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float scaleEnv = DragonMath.spellScale(age, duration);
        if (scaleEnv < 0.05F) {
            return;
        }

        float baseR = entity.getBaseRadius() * scaleEnv;
        float topR = entity.getTopRadius() * scaleEnv;
        float height = entity.getVortexHeight() * scaleEnv;
        int style = entity.getStyle();
        int element = entity.getElement();
        boolean ice = element == DragonVortexEntity.ELEMENT_ICE;
        int light = MagicMesh.magicLight(element, packedLight);

        poseStack.pushPose();
        Quaternionf bodyQuat = applyFollowOffset(entity, partialTick, poseStack);

        if (style == DragonVortexEntity.STYLE_BLIZZARD_WING) {
            RenderType wingType = RenderType.entityTranslucent(MagicMesh.TEX_ICE_BLIZZARD_WING);
            RenderType iceType = RenderType.entityTranslucent(MagicMesh.TEX_ICE_CRYSTAL_PILLAR);
            RenderType chunkType = RenderType.entityTranslucent(MagicMesh.TEX_ICE_GLACIER_CHUNK);

            float wingBeat = Mth.sin(age * 0.34F);
            float heroScale = baseR * 0.56F * scaleEnv;
            poseStack.pushPose();
            if (bodyQuat != null) {
                poseStack.mulPose(bodyQuat);
            } else {
                poseStack.mulPose(Axis.YP.rotationDegrees(age * 5.2F));
            }
            poseStack.translate(0.0D, height * 0.06D, -baseR * 0.08D);
            poseStack.mulPose(Axis.XP.rotationDegrees(-14.0F + wingBeat * 8.0F));
            poseStack.scale(heroScale, heroScale * 1.08F, heroScale);
            this.iceBlizzardWingModel.pose(age, 0.24F * wingBeat, 0.14F + 0.14F * Mth.cos(age * 0.34F) - 0.95F * (1.0F - DragonMath.smoothstep(age / 4.0F)), 0.0F);
            this.iceBlizzardWingModel.render(poseStack, buffers.getBuffer(wingType), light, 1.0F, 1.0F, 1.0F, 1.0F);
            poseStack.popPose();

            poseStack.translate(0.0D, -height * 0.5D, 0.0D);
            int crystalCount = 10;
            for (int i = 0; i < crystalCount; i++) {
                float hFrac = ((i + 0.5F) / crystalCount + 0.07F * Mth.sin(age * 0.14F + i)) % 1.0F;
                float y = hFrac * height;
                float rOrb = Mth.lerp(hFrac, baseR * 0.84F, topR * 1.08F) * (0.90F + 0.14F * Mth.cos(i * 1.9F));
                float dir = (i % 2 == 0) ? 1.0F : -1.0F;
                float ang = age * dir * (0.28F + 0.04F * (i % 3)) + i * 1.7F;
                float sz = Math.max(0.36F, baseR * 0.11F) * scaleEnv;

                poseStack.pushPose();
                poseStack.translate(Mth.cos(ang) * rOrb, y, Mth.sin(ang) * rOrb);
                poseStack.mulPose(Axis.YP.rotationDegrees(-ang * Mth.RAD_TO_DEG + 90.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(age * 14.0F * dir + i * 35.0F));
                poseStack.mulPose(Axis.XP.rotationDegrees(28.0F + (i % 4) * 12.0F));
                if (i % 3 == 0) {
                    poseStack.scale(sz * 1.15F, sz * 1.25F, sz * 1.10F);
                    this.iceGlacierChunkModel.pose(age + i * 5.0F, 0.0F, 0.0F, 1.0F);
                    this.iceGlacierChunkModel.render(poseStack, buffers.getBuffer(chunkType), light, 1.0F, 1.0F, 1.0F, 1.0F);
                } else {
                    poseStack.scale(sz * 1.15F, sz * 1.55F, sz * 1.15F);
                    this.iceCrystalPillarModel.poseErupt(10.0F + age * 0.15F, 4.0F, 1.0F, 0.0F);
                    this.iceCrystalPillarModel.render(poseStack, buffers.getBuffer(iceType), light, 1.0F, 1.0F, 1.0F, 1.0F);
                }
                poseStack.popPose();
            }

            renderIceWingTiers(poseStack, buffers.getBuffer(wingType), baseR, topR, height, age, scaleEnv, 3, true, 0.92F, 0.98F, 1.00F, 1.0F, light);
        } else {
            if (style == DragonVortexEntity.STYLE_THERMAL_UPDRAFT) {
                poseStack.translate(0.0D, Mth.clamp(age / 14.0F, 0.0F, 1.0F) * height * 0.14F, 0.0D);
            }
            RenderType magmaType = DraconicRenderTypes.magicTranslucent(
                    ice ? MagicMesh.TEX_ICE_GLACIER_CHUNK : MagicMesh.TEX_FIRE_MAGMA_METEOR, element
            );
            RenderType bladeType = DraconicRenderTypes.magicTranslucent(
                    ice ? MagicMesh.TEX_ICE_BLIZZARD_WING : MagicMesh.TEX_FIRE_FLAME_WAVE, element
            );

            int emberCount = style == DragonVortexEntity.STYLE_FLAME_CYCLONE ? 6 : 8;
            float riseRate = style == DragonVortexEntity.STYLE_THERMAL_UPDRAFT ? 0.065F : 0.052F;
            for (int i = 0; i < emberCount; i++) {
                float cycle = ((age * riseRate) + i / (float) emberCount) % 1.0F;
                float y = cycle * height;
                float rOrb = style == DragonVortexEntity.STYLE_THERMAL_UPDRAFT
                        ? Mth.lerp(cycle, baseR * 0.95F, topR * 0.78F)
                        : Mth.lerp((float) Math.pow(cycle, 0.84D), baseR * 0.80F, topR * 1.10F);
                float ang = age * 0.38F + i * (Mth.TWO_PI / emberCount) + cycle * 6.0F;
                float sz = Math.max(0.16F, baseR * 0.10F) * Mth.sin(cycle * Mth.PI) * scaleEnv;
                if (sz <= 0.03F) {
                    continue;
                }
                poseStack.pushPose();
                poseStack.translate(Mth.cos(ang) * rOrb, y, Mth.sin(ang) * rOrb);
                poseStack.mulPose(Axis.YP.rotationDegrees(age * 18.0F + i * 47.0F));
                poseStack.mulPose(Axis.XP.rotationDegrees(age * 13.0F + i * 31.0F));
                if (ice) {
                    poseStack.scale(sz * 1.75F, sz * 1.75F, sz * 1.65F);
                    this.iceGlacierChunkModel.pose(age + i * 4.0F, Mth.sin(age * 2.2F + i) * 0.15F, 0.0F, 1.0F);
                    this.iceGlacierChunkModel.render(poseStack, buffers.getBuffer(magmaType), light, 1.0F, 1.0F, 1.0F, 1.0F);
                } else {
                    poseStack.scale(sz * 2.1F, sz * 2.1F, sz * 2.0F);
                    this.fireMagmaMeteorModel.pose(age + i * 3.0F, Mth.sin(age * 2.2F + i) * 0.15F, 0.0F, 1.0F);
                    this.fireMagmaMeteorModel.render(poseStack, buffers.getBuffer(magmaType), light, 1.0F, 1.0F, 1.0F, 1.0F);
                }
                poseStack.popPose();
            }

            if (ice) {
                renderIceWingTiers(poseStack, buffers.getBuffer(bladeType), baseR, topR, height, age, scaleEnv, 3, false, 0.90F, 0.98F, 1.00F, 1.0F, light);
            } else {
                renderFlameWaveTiers(
                        poseStack, buffers.getBuffer(bladeType), baseR, topR, height, age, scaleEnv, 4, false,
                        0.98F, 0.95F, 0.90F, 1.0F, light
                );
            }
        }

        poseStack.popPose();
    }

    private void renderIceWingTiers(
            PoseStack poseStack, VertexConsumer buf,
            float baseR, float topR, float height, float age, float scaleEnv,
            int tiers, boolean hourglass,
            float r, float g, float b, float a, int light
    ) {
        for (int i = 0; i < tiers; i++) {
            float hFrac = (i + 0.5F) / tiers;
            float y = hFrac * height;
            float rTier = hourglass
                    ? Mth.lerp(hFrac, baseR * 0.86F, topR * 0.94F) * (0.86F + 0.22F * Mth.sin(hFrac * Mth.PI))
                    : Mth.lerp(hFrac, baseR * 0.82F, topR * 0.96F);
            float spinSpeed = (i % 2 == 0 ? 11.5F : -13.0F) + i * 1.6F;
            float sway = Math.min(0.45F, topR * 0.08F) * hFrac;

            for (int pair = 0; pair < 2; pair++) {
                poseStack.pushPose();
                poseStack.translate(
                        Mth.sin(age * 0.18F + hFrac * 4.0F) * sway,
                        y,
                        Mth.cos(age * 0.16F + hFrac * 4.0F) * sway
                );
                poseStack.mulPose(Axis.YP.rotationDegrees(age * spinSpeed + i * 72.0F + pair * 180.0F));
                poseStack.mulPose(Axis.XP.rotationDegrees(i % 2 == 0 ? 14.0F : -14.0F));
                poseStack.translate(0.0D, 0.0D, rTier * 0.48D);
                float wingScale = rTier * 0.58F * scaleEnv;
                poseStack.scale(wingScale, Math.max(0.55F, height * 0.095F) * scaleEnv, wingScale * 0.82F);
                this.iceBlizzardWingModel.pose(
                        age + i * 3.0F,
                        0.18F * Mth.sin(age * 0.42F + i + pair * 1.4F),
                        0.16F * Mth.sin(age * 0.36F + i) - 0.85F * (1.0F - DragonMath.smoothstep(age / 5.0F)),
                        pair == 0 ? 0.10F : -0.10F
                );
                this.iceBlizzardWingModel.render(poseStack, buf, light, r, g, b, a);
                poseStack.popPose();
            }
        }
    }

    private void renderFlameWaveTiers(
            PoseStack poseStack, VertexConsumer buf,
            float baseR, float topR, float height, float age, float scaleEnv,
            int tiers, boolean hourglass,
            float r, float g, float b, float a, int light
    ) {
        for (int i = 0; i < tiers; i++) {
            float hFrac = (i + 0.5F) / tiers;
            float y = hFrac * height;
            float rTier = hourglass
                    ? Mth.lerp(hFrac, baseR * 0.86F, topR * 0.94F) * (0.86F + 0.22F * Mth.sin(hFrac * Mth.PI))
                    : Mth.lerp(hFrac, baseR * 0.82F, topR * 0.96F);
            float spinSpeed = (i % 2 == 0 ? 12.5F : -14.0F) + i * 1.8F;
            float sway = Math.min(0.45F, topR * 0.08F) * hFrac;

            for (int pair = 0; pair < 2; pair++) {
                poseStack.pushPose();
                poseStack.translate(
                        Mth.sin(age * 0.18F + hFrac * 4.0F) * sway,
                        y,
                        Mth.cos(age * 0.16F + hFrac * 4.0F) * sway
                );
                poseStack.mulPose(Axis.YP.rotationDegrees(age * spinSpeed + i * 72.0F + pair * 180.0F));
                poseStack.mulPose(Axis.XP.rotationDegrees(i % 2 == 0 ? 12.0F : -12.0F));
                poseStack.scale(rTier * 1.45F * scaleEnv, Math.max(0.65F, height * 0.10F) * scaleEnv, rTier * 1.25F * scaleEnv);
                this.fireFlameWaveModel.pose(age + i * 2.5F + pair * 1.5F, 0.14F * Mth.sin(age * 0.45F + i), pair == 0 ? 0.10F : -0.10F);
                this.fireFlameWaveModel.render(poseStack, buf, light, r, g, b, a);
                poseStack.popPose();
            }
        }
    }

    private void renderTranslucentPass(
            DragonVortexEntity entity, float partialTick, int duration, float age,
            PoseStack poseStack, MultiBufferSource bufferSource, int packedLight
    ) {
        float alpha = computeAlpha(age, duration);
        if (alpha < 0.008F) {
            return;
        }

        float scale = DragonMath.spellScale(age, duration);
        float baseR = entity.getBaseRadius() * scale;
        float topR = entity.getTopRadius() * scale;
        float height = entity.getVortexHeight() * scale;

        poseStack.pushPose();
        Quaternionf bodyQuat = applyFollowOffset(entity, partialTick, poseStack);

        switch (entity.getStyle()) {
            case DragonVortexEntity.STYLE_BLIZZARD_WING ->
                    renderBlizzardVortex(poseStack, bufferSource, bodyQuat, baseR, topR, height, age, alpha, packedLight);
            case DragonVortexEntity.STYLE_THERMAL_UPDRAFT ->
                    renderThermalUpdraft(poseStack, bufferSource, baseR, topR, height, age, alpha);
            case DragonVortexEntity.STYLE_FLAME_CYCLONE ->
                    renderFlameCyclone(poseStack, bufferSource, baseR, topR, height, age, alpha);
            default ->
                    renderFlameVortex(poseStack, bufferSource, entity.getElement(), baseR, topR, height, age, alpha, packedLight);
        }

        poseStack.popPose();
    }

    private void renderFlameVortex(
            PoseStack poseStack, MultiBufferSource buffers, int element,
            float baseR, float topR, float height, float age, float alpha, int packedLight
    ) {
        boolean ice = element == DragonVortexEntity.ELEMENT_ICE;
        ResourceLocation tex = ice ? MagicMesh.TEX_VORTEX_ICE : MagicMesh.TEX_VORTEX_FIRE;
        float[] accentRgb = MagicMesh.getAccentRgb(element);
        int light = MagicMesh.magicLight(element, packedLight);

        MagicMesh.emitCircle(poseStack, buffers, element, baseR * 1.12F, 0.08F, age, 1.4F, alpha * 0.76F);

        ResourceLocation shellTex = ice ? MagicMesh.TEX_ICE_BLIZZARD_WING : MagicMesh.TEX_FIRE_FLAME_WAVE;
        VertexConsumer shellBuf = buffers.getBuffer(DraconicRenderTypes.magicTranslucent(shellTex, element));
        if (ice) {
            renderIceWingTiers(poseStack, shellBuf, baseR * 1.06F, topR * 1.06F, height, age + 2.5F, 1.0F, 2, false,
                    accentRgb[0], accentRgb[1], accentRgb[2], alpha * 0.34F, light);
        } else {
            renderFlameWaveTiers(poseStack, shellBuf, baseR * 1.08F, topR * 1.08F, height, age + 2.5F, 1.0F, 3, false,
                    1.00F, 0.72F, 0.34F, alpha * 0.36F, light);
        }

        VertexConsumer funnelBuf = buffers.getBuffer(DraconicRenderTypes.magicTranslucent(tex, element));
        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        for (int i = 0; i < 3; i++) {
            float phase = age * 0.24F + i * (Mth.TWO_PI / 3.0F);
            MagicMesh.emitHelicalRibbonZ(
                    poseStack, funnelBuf,
                    0.25F, height,
                    baseR * 1.04F, topR * 1.20F,
                    Math.max(0.30F, baseR * 0.22F),
                    1.55F, phase, 9, -age * 0.16F,
                    ice ? accentRgb[0] : 1.00F, ice ? accentRgb[1] : 0.78F, ice ? accentRgb[2] : 0.42F,
                    alpha * 0.54F, false, light
            );
        }
        poseStack.popPose();
    }

    private void renderFlameCyclone(
            PoseStack poseStack, MultiBufferSource buffers,
            float baseR, float topR, float height, float age, float alpha
    ) {
        MagicMesh.emitCircle(poseStack, buffers, DragonVortexEntity.ELEMENT_FIRE,
                baseR * 1.16F, 0.08F, age, 1.85F, alpha * 0.78F);

        VertexConsumer shellBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_FIRE_FLAME_WAVE));
        renderFlameWaveTiers(poseStack, shellBuf, baseR * 1.06F, topR * 1.06F, height, age + 1.8F, 1.0F, 3, false,
                1.00F, 0.78F, 0.40F, alpha * 0.38F, LightTexture.FULL_BRIGHT);

        VertexConsumer ribbonBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_VORTEX_FIRE));
        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        for (int i = 0; i < 4; i++) {
            boolean inner = (i & 1) == 0;
            float phase = age * (inner ? 0.34F : 0.24F) + i * Mth.HALF_PI;
            float r0 = inner ? baseR * 0.52F : baseR * 0.96F;
            float r1 = inner ? topR * 0.62F : topR * 1.10F;
            float hw = Math.max(0.24F, baseR * (inner ? 0.20F : 0.24F));
            float turns = inner ? 1.75F : 1.35F;
            MagicMesh.emitHelicalRibbonZ(
                    poseStack, ribbonBuf,
                    0.15F, height * (inner ? 0.96F : 1.02F),
                    r0, r1, hw, turns, phase, 9, -age * 0.22F,
                    1.00F, inner ? 0.84F : 0.70F, inner ? 0.48F : 0.32F,
                    alpha * (inner ? 0.58F : 0.50F), false, LightTexture.FULL_BRIGHT
            );
        }
        poseStack.popPose();
    }

    private void renderBlizzardVortex(
            PoseStack poseStack, MultiBufferSource buffers, Quaternionf bodyQuat,
            float baseR, float topR, float height, float age, float alpha, int packedLight
    ) {
        int light = MagicMesh.packMinLight(packedLight, 12);
        RenderType windType = RenderType.entityTranslucent(MagicMesh.TEX_VORTEX_ICE);
        RenderType shellType = RenderType.entityTranslucent(MagicMesh.TEX_ICE_BLIZZARD_WING);

        float wingBeat = Mth.sin(age * 0.34F);
        float auraScale = baseR * 0.61F;
        poseStack.pushPose();
        if (bodyQuat != null) {
            poseStack.mulPose(bodyQuat);
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(age * 5.2F));
        }
        poseStack.translate(0.0D, height * 0.06D, -baseR * 0.08D);
        poseStack.mulPose(Axis.XP.rotationDegrees(-14.0F + wingBeat * 8.0F));
        poseStack.scale(auraScale, auraScale * 1.12F, auraScale);
        this.iceBlizzardWingModel.pose(age + 1.5F, 0.24F * wingBeat, 0.18F + 0.14F * Mth.cos(age * 0.34F) - 0.95F * (1.0F - DragonMath.smoothstep(age / 4.0F)), 0.0F);
        this.iceBlizzardWingModel.render(poseStack, buffers.getBuffer(shellType), light, 0.76F, 0.96F, 1.00F, alpha * 0.30F);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.translate(0.0D, -height * 0.5D, 0.0D);

        MagicMesh.emitCircle(poseStack, buffers, DragonVortexEntity.ELEMENT_ICE,
                baseR * 1.02F, 0.15F, age, -1.2F, alpha * 0.72F);

        renderIceWingTiers(poseStack, buffers.getBuffer(shellType), baseR * 1.06F, topR * 1.06F, height, age + 2.0F, 1.0F, 2, true,
                0.76F, 0.96F, 1.00F, alpha * 0.32F, light);

        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        for (int i = 0; i < 3; i++) {
            float phase = age * 0.26F + i * (Mth.TWO_PI / 3.0F);
            MagicMesh.emitHelicalRibbonZ(
                    poseStack, buffers.getBuffer(windType),
                    0.2F, height - 0.2F,
                    baseR * 1.04F, topR * 1.12F,
                    Math.max(0.34F, baseR * 0.14F),
                    1.30F, phase, 9, -age * 0.14F,
                    0.82F, 0.96F, 1.00F, alpha * 0.50F, false, light
            );
        }
        poseStack.popPose();
        poseStack.popPose();
    }

    private void renderThermalUpdraft(
            PoseStack poseStack, MultiBufferSource buffers,
            float baseR, float topR, float height, float age, float alpha
    ) {
        RenderType fireType = DraconicRenderTypes.magicEmissive(MagicMesh.TEX_VORTEX_FIRE);
        RenderType shellType = DraconicRenderTypes.magicEmissive(MagicMesh.TEX_FIRE_FLAME_WAVE);

        float yShift = Mth.clamp(age / 14.0F, 0.0F, 1.0F) * height * 0.14F;

        poseStack.pushPose();
        poseStack.translate(0.0D, yShift, 0.0D);

        MagicMesh.emitCircle(poseStack, buffers, DragonVortexEntity.ELEMENT_FIRE,
                baseR * 1.18F, 0.12F, age, 1.55F, alpha * 0.78F);

        renderFlameWaveTiers(poseStack, buffers.getBuffer(shellType), baseR * 1.06F, topR * 0.84F, height, age + 2.0F, 1.0F, 3, false,
                1.00F, 0.74F, 0.36F, alpha * 0.36F, LightTexture.FULL_BRIGHT);

        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        for (int i = 0; i < 3; i++) {
            float phase = age * 0.30F + i * (Mth.TWO_PI / 3.0F);
            MagicMesh.emitHelicalRibbonZ(
                    poseStack, buffers.getBuffer(fireType),
                    0.0F, height * 1.04F,
                    baseR * 1.12F, topR * 0.90F,
                    Math.max(0.30F, baseR * 0.18F),
                    1.65F, phase, 9, -age * 0.22F,
                    1.00F, 0.78F, 0.44F, alpha * 0.52F, false, LightTexture.FULL_BRIGHT
            );
        }
        poseStack.popPose();
        poseStack.popPose();
    }
}
