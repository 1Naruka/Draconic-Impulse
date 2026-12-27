package com.draconicimpulse.compat.irons.client;

import com.draconicimpulse.client.DraconicRenderTypes;
import com.draconicimpulse.client.ShaderCompat;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.irons.entity.DragonWaveEntity;
import com.draconicimpulse.entity.DragonMagicCircleEntity;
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
import org.joml.Vector3f;

public class DragonWaveRenderer extends EntityRenderer<DragonWaveEntity> {
    private final DragonMagicModels.FireCometBoltModel fireCometBoltModel;
    private final DragonMagicModels.FireMagmaPillarModel fireMagmaPillarModel;
    private final DragonMagicModels.FireSolarOrbModel fireSolarOrbModel;
    private final DragonMagicModels.FireFlameWaveModel fireFlameWaveModel;
    private final DragonMagicModels.LightningStormOrbModel lightningStormOrbModel;
    private final DragonMagicModels.IceBlizzardWingModel iceBlizzardWingModel;
    private final DragonMagicModels.IceCrystalPillarModel iceCrystalPillarModel;
    private final DragonMagicModels.IceFrostOrbModel iceFrostOrbModel;
    private final DragonMagicModels.IceLanceModel iceLanceModel;

    public DragonWaveRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
        this.shadowStrength = 0.0F;
        this.fireCometBoltModel = new DragonMagicModels.FireCometBoltModel(context.bakeLayer(DragonMagicModels.FIRE_COMET_BOLT));
        this.fireMagmaPillarModel = new DragonMagicModels.FireMagmaPillarModel(context.bakeLayer(DragonMagicModels.FIRE_MAGMA_PILLAR));
        this.fireSolarOrbModel = new DragonMagicModels.FireSolarOrbModel(context.bakeLayer(DragonMagicModels.FIRE_SOLAR_ORB));
        this.fireFlameWaveModel = new DragonMagicModels.FireFlameWaveModel(context.bakeLayer(DragonMagicModels.FIRE_FLAME_WAVE));
        this.lightningStormOrbModel = new DragonMagicModels.LightningStormOrbModel(context.bakeLayer(DragonMagicModels.LIGHTNING_STORM_ORB));
        this.iceBlizzardWingModel = new DragonMagicModels.IceBlizzardWingModel(context.bakeLayer(DragonMagicModels.ICE_BLIZZARD_WING));
        this.iceCrystalPillarModel = new DragonMagicModels.IceCrystalPillarModel(context.bakeLayer(DragonMagicModels.ICE_CRYSTAL_PILLAR));
        this.iceFrostOrbModel = new DragonMagicModels.IceFrostOrbModel(context.bakeLayer(DragonMagicModels.ICE_FROST_ORB));
        this.iceLanceModel = new DragonMagicModels.IceLanceModel(context.bakeLayer(DragonMagicModels.ICE_LANCE));
    }

    @Override
    public ResourceLocation getTextureLocation(DragonWaveEntity entity) {
        return MagicMesh.getSlashTexture(entity.getElement());
    }

    @Override
    public void render(
            DragonWaveEntity entity, float entityYaw, float partialTick,
            PoseStack poseStack, MultiBufferSource bufferSource, int packedLight
    ) {
        int duration = Math.max(2, entity.getDuration());
        float age = entity.tickCount + partialTick;
        if (age >= duration || ShaderCompat.isRenderingShadowPass()) {
            return;
        }

        int style = entity.getStyle();
        renderBodyPass(entity, style, age, duration, partialTick, poseStack, bufferSource, packedLight);

        renderTranslucentPass(entity, style, age, duration, partialTick, poseStack, bufferSource, packedLight);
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

    private void renderBodyPass(
            DragonWaveEntity entity, int style, float age, int duration, float partialTick,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        if (entity.getElement() == DragonWaveEntity.ELEMENT_LIGHTNING
                && (style == DragonWaveEntity.STYLE_SPHERE_DOME || style == DragonWaveEntity.STYLE_GUST_ARC)) {
            return;
        }
        switch (style) {
            case DragonWaveEntity.STYLE_SPHERE_DOME ->
                    renderSphereDomeBody(entity, age, duration, poseStack, buffers, packedLight);
            case DragonWaveEntity.STYLE_DRAGON_COCOON ->
                    renderDragonCocoonBody(entity, age, duration, partialTick, poseStack, buffers, packedLight);
            case DragonWaveEntity.STYLE_GUST_ARC ->
                    renderGustArcBody(entity, age, duration, poseStack, buffers, packedLight);
            case DragonWaveEntity.STYLE_HELIX_PILLAR ->
                    renderHelixPillarBody(entity, age, duration, partialTick, poseStack, buffers, packedLight);
            default -> {
            }
        }
    }

    private void renderTranslucentPass(
            DragonWaveEntity entity, int style, float age, int duration, float partialTick,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        switch (style) {
            case DragonWaveEntity.STYLE_SPHERE_DOME ->
                    renderSphereDomeTranslucent(entity, age, duration, poseStack, buffers, packedLight);
            case DragonWaveEntity.STYLE_DRAGON_COCOON ->
                    renderDragonCocoonTranslucent(entity, age, duration, partialTick, poseStack, buffers, packedLight);
            case DragonWaveEntity.STYLE_GUST_ARC ->
                    renderGustArcTranslucent(entity, age, duration, poseStack, buffers, packedLight);
            case DragonWaveEntity.STYLE_HELIX_PILLAR ->
                    renderHelixPillarTranslucent(entity, age, duration, partialTick, poseStack, buffers, packedLight);
            default -> {
            }
        }
    }

    private void renderSphereDomeBody(
            DragonWaveEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float burstFade = DragonMath.spellScale(age, duration);
        if (burstFade <= 0.06F) {
            return;
        }

        int element = entity.getElement();
        int seed = entity.getId() * 31;
        float maxR = entity.getRadius();
        boolean hemisphere = entity.getSecondarySize() > 0.5F;
        float curR = maxR * DragonMath.easeOutCubic(age / 4.0F);
        int light = MagicMesh.magicLight(element, packedLight);

        VertexConsumer bodyBuf = buffers.getBuffer(DraconicRenderTypes.magicTranslucent(MagicMesh.getCrystalTexture(element), element));
        for (int i = 0; i < 6; i++) {
            float az = i * 60.0F + DragonMath.hashSigned(seed, i * 11) * 14.0F;
            float tilt = hemisphere ? (34.0F + (i % 3) * 14.0F) : ((i % 2 == 0 ? 54.0F : 124.0F));
            float spikeH = curR * (0.68F + 0.20F * DragonMath.hash01(seed, i * 17)) * burstFade;
            float spikeR = Math.max(0.20F, curR * 0.16F) * burstFade;

            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(az));
            poseStack.mulPose(Axis.XP.rotationDegrees(tilt));
            poseStack.translate(0.0D, curR * 0.16D, 0.0D);
            if (element == DragonWaveEntity.ELEMENT_ICE) {
                poseStack.scale(spikeR * 2.65F, spikeH * 0.92F, spikeR * 2.65F);
                this.iceCrystalPillarModel.poseErupt(age, 4.0F, burstFade, 0.0F);
                this.iceCrystalPillarModel.render(poseStack, bodyBuf, light, 1.0F, 1.0F, 1.0F, 1.0F);
            } else {
                poseStack.scale(spikeR * 2.9F, spikeH * 0.94F, spikeR * 2.9F);
                this.fireMagmaPillarModel.poseErupt(age, 4.0F, burstFade, 0.0F);
                this.fireMagmaPillarModel.render(poseStack, bodyBuf, light, 1.0F, 1.0F, 1.0F, 1.0F);
            }
            poseStack.popPose();
        }
        if (element == DragonWaveEntity.ELEMENT_ICE) {
            VertexConsumer orbBuf = buffers.getBuffer(RenderType.entityTranslucent(MagicMesh.TEX_ICE_FROST_ORB));
            poseStack.pushPose();
            poseStack.scale(curR * 0.85F * burstFade, curR * 0.85F * burstFade, curR * 0.85F * burstFade);
            this.iceFrostOrbModel.pose(age, 1.35F, 1.0F + 0.08F * Mth.sin(age * 0.9F), 1.0F + 0.35F * (1.0F - burstFade));
            this.iceFrostOrbModel.render(poseStack, orbBuf, light, 1.0F, 1.0F, 1.0F, 1.0F);
            poseStack.popPose();
        }
    }

    private void renderSphereDomeTranslucent(
            DragonWaveEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float t = Mth.clamp(age / (float) duration, 0.0F, 1.0F);
        float expand = DragonMath.easeOutCubic(age / 4.0F);
        float alpha = DragonMath.smoothstep(age / 3.0F) * DragonMath.smoothstep((duration - age) / 5.0F);
        if (alpha < 0.01F) {
            return;
        }

        int element = entity.getElement();
        float maxR = entity.getRadius();
        boolean hemisphere = entity.getSecondarySize() > 0.5F;
        float curR = maxR * expand;
        float[] accentRgb = MagicMesh.getAccentRgb(element);
        int light = MagicMesh.magicLight(element, packedLight);

        if (element == DragonWaveEntity.ELEMENT_ICE) {
            VertexConsumer orbShellBuf = buffers.getBuffer(RenderType.entityTranslucent(MagicMesh.TEX_ICE_FROST_ORB));
            poseStack.pushPose();
            poseStack.translate(0.0D, hemisphere ? curR * 0.14D : 0.0D, 0.0D);
            poseStack.scale(curR * 1.48F, curR * (hemisphere ? 1.15F : 1.48F), curR * 1.48F);
            this.iceFrostOrbModel.pose(age + 3.0F, -1.15F, 1.04F, 1.12F + 0.35F * t);
            this.iceFrostOrbModel.render(poseStack, orbShellBuf, light,
                    accentRgb[0], accentRgb[1], accentRgb[2], alpha * 0.32F);
            poseStack.popPose();
            return;
        }

        if (element == DragonWaveEntity.ELEMENT_LIGHTNING) {
            VertexConsumer arcs = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_MAGIC_BEAM));
            int seed = entity.getId() * 31;
            Vector3f center = new Vector3f(0.0F, curR * 0.12F, 0.0F);
            for (int i = 0; i < 8; i++) {
                float angle = Mth.TWO_PI * i / 8.0F + (seed & 255) * Mth.DEG_TO_RAD;
                float y = curR * (hemisphere ? 0.45F : 0.55F * Mth.sin(angle * 3.0F));
                Vector3f tip = new Vector3f(curR * Mth.cos(angle), y, curR * Mth.sin(angle));
                MagicMesh.emitJaggedBolt(poseStack, arcs, center, tip, Math.max(0.06F, curR * 0.038F),
                        curR * 0.22F, 6, 2, seed + i, entity.tickCount / 2, alpha);
            }
            return;
        }

        VertexConsumer shellBuf = buffers.getBuffer(DraconicRenderTypes.magicTranslucent(MagicMesh.getSlashTexture(element), element));
        for (int i = 0; i < 4; i++) {
            float yaw = i * 90.0F + age * 4.2F;
            float bank = hemisphere ? 26.0F : (i % 2 == 0 ? 34.0F : -34.0F);
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(bank));
            poseStack.translate(0.0D, hemisphere ? curR * 0.18D : 0.0D, curR * 0.44D);
            poseStack.scale(curR * 1.15F, Math.max(0.45F, curR * 0.24F), curR * 0.92F);
            this.fireFlameWaveModel.pose(age + i * 2.5F, 0.24F * t, 0.0F);
            this.fireFlameWaveModel.render(poseStack, shellBuf, light,
                    accentRgb[0], accentRgb[1], accentRgb[2], alpha * 0.36F);
            poseStack.popPose();
        }
    }

    private void renderDragonCocoonBody(
            DragonWaveEntity entity, float age, int duration, float partialTick,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float env = DragonMath.spellScale(age, duration);
        if (env < 0.05F) {
            return;
        }

        int element = entity.getElement();
        float r = entity.getRadius();
        float len = entity.getSecondarySize();

        poseStack.pushPose();
        Quaternionf bodyQuat = applyFollowAndBody(entity, partialTick, poseStack);
        if (bodyQuat != null) {
            poseStack.mulPose(bodyQuat);
        }

        if (element == DragonWaveEntity.ELEMENT_ICE) {
            int iceLight = MagicMesh.packMinLight(packedLight, 12);
            RenderType shardType = RenderType.entityTranslucent(MagicMesh.TEX_ICE_CRYSTAL_PILLAR);
            RenderType orbType = RenderType.entityTranslucent(MagicMesh.TEX_ICE_FROST_ORB);
            for (int i = 0; i < 6; i++) {
                float a = age * 0.12F + (Mth.TWO_PI * i) / 6.0F;
                float ox = Mth.cos(a) * r * 1.22F;
                float oz = Mth.sin(a) * len * 0.82F;
                float oy = Mth.sin(a * 2.0F) * r * 0.30F - r * 0.12F;
                float sLen = Math.max(0.30F, r * 0.20F) * env;
                poseStack.pushPose();
                poseStack.translate(ox, oy, oz);
                poseStack.mulPose(Axis.YP.rotationDegrees(-a * Mth.RAD_TO_DEG));
                poseStack.mulPose(Axis.XP.rotationDegrees(age * 6.0F + i * 30.0F));
                if (i % 2 == 0) {
                    poseStack.scale(sLen * 1.45F, sLen * 1.85F, sLen * 1.45F);
                    this.iceCrystalPillarModel.poseErupt(age, 5.0F, env, 0.0F);
                    this.iceCrystalPillarModel.render(poseStack, buffers.getBuffer(shardType), iceLight, 1.0F, 1.0F, 1.0F, 1.0F);
                } else {
                    poseStack.scale(sLen * 1.55F, sLen * 1.55F, sLen * 1.55F);
                    this.iceFrostOrbModel.pose(age + i * 4.0F, 1.15F, 1.0F, 1.05F);
                    this.iceFrostOrbModel.render(poseStack, buffers.getBuffer(orbType), iceLight, 1.0F, 1.0F, 1.0F, 1.0F);
                }
                poseStack.popPose();
            }
        } else if (element == DragonWaveEntity.ELEMENT_FIRE) {
            int fireLight = LightTexture.FULL_BRIGHT;
            VertexConsumer fireBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_FIRE_COMET_BOLT));
            for (int i = 0; i < 4; i++) {
                float a = (Mth.HALF_PI * i) + age * 0.18F;
                poseStack.pushPose();
                poseStack.translate(Mth.cos(a) * r * 0.96F, Mth.sin(a) * r * 0.78F, len * 0.10F);
                poseStack.mulPose(Axis.ZP.rotationDegrees(a * Mth.RAD_TO_DEG));
                poseStack.scale(r * 0.82F * env, r * 0.82F * env, len * 0.82F * env);
                this.fireCometBoltModel.pose(age + i * 2.0F, age * 0.16F + i, 0.12F, 0.0F);
                this.fireCometBoltModel.render(poseStack, fireBuf, fireLight, 1.0F, 1.0F, 1.0F, 1.0F);
                poseStack.popPose();
            }
        } else {
            int boltLight = LightTexture.FULL_BRIGHT;
            VertexConsumer orbBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_LIGHTNING_STORM_ORB));
            for (int i = 0; i < 4; i++) {
                float a = age * 0.28F + i * Mth.HALF_PI;
                float sz = Math.max(0.18F, r * 0.14F) * env;
                poseStack.pushPose();
                poseStack.translate(Mth.cos(a) * r * 1.18F, Mth.sin(a * 2.0F) * r * 0.38F, Mth.sin(a) * len * 0.68F);
                poseStack.scale(sz * 2.2F, sz * 2.2F, sz * 2.2F);
                this.lightningStormOrbModel.pose(age + i * 11.0F, 1.25F, 1.0F);
                this.lightningStormOrbModel.render(poseStack, orbBuf, boltLight, 1.0F, 1.0F, 1.0F, 0.58F);
                poseStack.popPose();
            }
        }

        poseStack.popPose();
    }

    private void renderDragonCocoonTranslucent(
            DragonWaveEntity entity, float age, int duration, float partialTick,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float alpha = DragonMath.smoothstep(age / 4.0F) * DragonMath.smoothstep((duration - age) / 5.0F);
        if (alpha < 0.008F) {
            return;
        }

        int element = entity.getElement();
        int seed = entity.getId() * 31;
        float r = entity.getRadius() * DragonMath.spellScale(age, duration);
        float len = entity.getSecondarySize() * DragonMath.spellScale(age, duration);
        float pulse = 1.0F + 0.035F * Mth.sin(age * 0.25F);
        int light = MagicMesh.magicLight(element, packedLight);

        poseStack.pushPose();
        Quaternionf bodyQuat = applyFollowAndBody(entity, partialTick, poseStack);
        if (bodyQuat != null) {
            poseStack.mulPose(bodyQuat);
        }

        if (element == DragonWaveEntity.ELEMENT_FIRE) {
            VertexConsumer fireShellBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_FIRE_FLAME_WAVE));
            for (int i = 0; i < 3; i++) {
                poseStack.pushPose();
                poseStack.translate(0.0D, 0.0D, Mth.lerp(i / 2.0F, -len * 0.45F, len * 0.35F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(age * 11.0F + i * 120.0F));
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
                poseStack.scale(r * 1.45F * pulse, r * 0.55F, r * 1.25F * pulse);
                this.fireFlameWaveModel.pose(age + i * 3.0F, 0.18F, 0.0F);
                this.fireFlameWaveModel.render(poseStack, fireShellBuf, light, 1.00F, 0.74F, 0.36F, alpha * 0.36F);
                poseStack.popPose();
            }
        } else if (element == DragonWaveEntity.ELEMENT_ICE) {
            MagicMesh.emitCircle(poseStack, buffers, element, r * 1.20F * pulse, -r * 0.32F,
                    age, 1.25F, alpha * 0.76F);
        } else {
                VertexConsumer arcBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_MAGIC_BEAM));
            int phase = Mth.floor(age * 0.5F);
            for (int i = 0; i < 4; i++) {
                float a0 = i * Mth.HALF_PI + age * 0.22F;
                float a1 = a0 + 1.65F;
                Vector3f p0 = new Vector3f(Mth.cos(a0) * r * 1.12F, Mth.sin(a0 * 2.0F) * r * 0.42F, Mth.sin(a0) * len * 0.68F);
                Vector3f p1 = new Vector3f(Mth.cos(a1) * r * 1.12F, Mth.cos(a1 * 2.0F) * r * 0.42F, Mth.sin(a1) * len * 0.68F);
                MagicMesh.emitJaggedBolt(poseStack, arcBuf, p0, p1,
                        Math.max(0.055F, r * 0.032F), r * 0.34F,
                        5, 2, seed + i * 71, phase, alpha);
            }
        }

        poseStack.popPose();
    }

    private void renderGustArcBody(
            DragonWaveEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float t = Mth.clamp(age / (float) duration, 0.0F, 1.0F);
        float alpha = DragonMath.smoothstep(age / 3.0F) * DragonMath.smoothstep((duration - age) / 5.0F);
        if (alpha < 0.14F) {
            return;
        }
        int element = entity.getElement();
        float progress = DragonMath.easeOutCubic(t);
        float arcR = Mth.lerp(progress, entity.getRadius(), entity.getSecondarySize()) * DragonMath.spellScale(age, duration);
        float curZ = entity.gustDistance(age);
        float thickness = Math.max(0.45F, arcR * 0.24F) * alpha;
        int light = MagicMesh.magicLight(element, packedLight);

        VertexConsumer slashBuf = buffers.getBuffer(DraconicRenderTypes.magicTranslucent(MagicMesh.getSlashTexture(element), element));
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getWaveYaw()));
        poseStack.mulPose(Axis.XP.rotationDegrees(entity.getWavePitch()));
        poseStack.translate(0.0D, 0.0D, curZ);
        if (element == DragonWaveEntity.ELEMENT_ICE) {
            poseStack.scale(arcR * 0.82F, thickness * 1.15F, arcR * 0.68F);
            this.iceBlizzardWingModel.pose(age, 0.18F * Mth.sin(t * Mth.PI), -0.85F + 1.10F * progress, Mth.sin(t * Mth.PI) * 0.08F);
            this.iceBlizzardWingModel.render(poseStack, slashBuf, light, 1.0F, 1.0F, 1.0F, 1.0F);
        } else {
            poseStack.scale(arcR * 1.45F, thickness, arcR * 1.15F);
            this.fireFlameWaveModel.pose(age, -0.95F + 1.20F * progress, Mth.sin(t * Mth.PI) * 0.08F);
            this.fireFlameWaveModel.render(poseStack, slashBuf, light, 1.0F, 1.0F, 1.0F, 1.0F);
        }
        poseStack.popPose();
    }

    private void renderGustArcTranslucent(
            DragonWaveEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float t = Mth.clamp(age / (float) duration, 0.0F, 1.0F);
        float alpha = DragonMath.smoothstep(age / 3.0F) * DragonMath.smoothstep((duration - age) / 5.0F);
        if (alpha < 0.008F) {
            return;
        }

        int element = entity.getElement();
        float progress = DragonMath.easeOutCubic(t);
        float arcR = Mth.lerp(progress, entity.getRadius(), entity.getSecondarySize()) * DragonMath.spellScale(age, duration);
        float curZ = entity.gustDistance(age);
        float slashDepth = Math.max(0.75F, arcR * 0.40F);
        float[] accentRgb = MagicMesh.getAccentRgb(element);
        int light = MagicMesh.magicLight(element, packedLight);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getWaveYaw()));
        poseStack.mulPose(Axis.XP.rotationDegrees(entity.getWavePitch()));
        poseStack.translate(0.0D, 0.0D, curZ);

        if (element != DragonWaveEntity.ELEMENT_LIGHTNING) {
            VertexConsumer shellBuf = buffers.getBuffer(DraconicRenderTypes.magicTranslucent(MagicMesh.getSlashTexture(element), element));
            for (int tilt = -1; tilt <= 1; tilt += 2) {
                poseStack.pushPose();
                poseStack.translate(0.0D, 0.0D, -0.26D);
                poseStack.mulPose(Axis.ZP.rotationDegrees(tilt * 18.0F));
                if (element == DragonWaveEntity.ELEMENT_ICE) {
                    poseStack.scale(arcR * 0.88F, Math.max(0.35F, arcR * 0.24F), arcR * 0.72F);
                    this.iceBlizzardWingModel.pose(age + tilt * 2.0F, 0.16F * Mth.sin(t * Mth.PI), -0.08F + 0.34F * progress, tilt * 0.08F);
                    this.iceBlizzardWingModel.render(poseStack, shellBuf, light,
                            accentRgb[0], accentRgb[1], accentRgb[2], alpha * 0.34F);
                } else {
                    poseStack.scale(arcR * 1.56F, Math.max(0.35F, arcR * 0.22F), arcR * 1.24F);
                    this.fireFlameWaveModel.pose(age + tilt * 2.0F, -0.08F + 0.36F * progress, tilt * 0.08F);
                    this.fireFlameWaveModel.render(poseStack, shellBuf, light,
                            accentRgb[0], accentRgb[1], accentRgb[2], alpha * 0.34F);
                }
                poseStack.popPose();
            }
        } else {
                VertexConsumer arcBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_MAGIC_BEAM));
            int phase = Mth.floor(age * 0.5F);
            float halfSpan = arcR * 0.86F;
            Vector3f left = new Vector3f(-halfSpan, 0.0F, -slashDepth * 0.25F);
            Vector3f mid = new Vector3f(0.0F, 0.0F, arcR * 0.62F);
            Vector3f right = new Vector3f(halfSpan, 0.0F, -slashDepth * 0.25F);
            MagicMesh.emitJaggedBolt(poseStack, arcBuf, left, mid, Math.max(0.08F, arcR * 0.032F), arcR * 0.18F,
                    6, 2, entity.getId() * 13, phase, alpha);
            MagicMesh.emitJaggedBolt(poseStack, arcBuf, mid, right, Math.max(0.08F, arcR * 0.032F), arcR * 0.18F,
                    6, 2, entity.getId() * 29, phase, alpha);
        }

        poseStack.popPose();
    }

    private static float applyHelixTransformAndLength(
            DragonWaveEntity entity, float partialTick, float age, PoseStack poseStack
    ) {
        float length = entity.getSecondarySize();
        float yawDeg = entity.getWaveYaw();
        float pitchDeg = entity.getWavePitch();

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

        poseStack.mulPose(Axis.YP.rotationDegrees(-yawDeg));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitchDeg));
        return Math.max(1.0F, length * DragonMath.easeOutCubic(Mth.clamp(age / 3.0F, 0.0F, 1.0F)));
    }

    private void renderHelixPillarBody(
            DragonWaveEntity entity, float age, int duration, float partialTick,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float env = DragonMath.spellScale(age, duration);
        if (env < 0.06F) {
            return;
        }

        int element = entity.getElement();
        float helixR = entity.getRadius() * env;
        int light = MagicMesh.magicLight(element, packedLight);

        poseStack.pushPose();
        float curLen = applyHelixTransformAndLength(entity, partialTick, age, poseStack);
        if (element != DragonWaveEntity.ELEMENT_LIGHTNING) {
            RenderType lanceType = DraconicRenderTypes.magicTranslucent(MagicMesh.getLanceTexture(element), element);

            poseStack.pushPose();
            poseStack.translate(0.0D, 0.0D, curLen * 0.5D);
            if (element == DragonWaveEntity.ELEMENT_ICE) {
                poseStack.scale(helixR * 1.18F, helixR * 1.18F, curLen * 0.72F);
                this.iceLanceModel.pose(age, age * 0.28F, 0.12F * Mth.sin(age * 0.9F), 0.0F);
                this.iceLanceModel.render(poseStack, buffers.getBuffer(lanceType), light, 1.0F, 1.0F, 1.0F, 1.0F);
            } else {
                poseStack.scale(helixR * 1.25F, helixR * 1.25F, curLen * 0.85F);
                this.fireCometBoltModel.pose(age, age * 0.28F, 0.12F * Mth.sin(age * 0.9F), 0.0F);
                this.fireCometBoltModel.render(poseStack, buffers.getBuffer(lanceType), light, 1.0F, 1.0F, 1.0F, 1.0F);
            }
            poseStack.popPose();
        }

        RenderType orbType = DraconicRenderTypes.magicTranslucent(MagicMesh.getOrbTexture(element), element);
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.0D, 0.55D);
        if (element == DragonWaveEntity.ELEMENT_LIGHTNING) {
            float scale = helixR * (entity.getFollowDragonId() >= 0 ? 0.95F : 1.4F);
            poseStack.scale(scale, scale, scale);
            this.lightningStormOrbModel.pose(age, 1.35F, 1.0F + 0.08F * Mth.sin(age * 1.2F));
            this.lightningStormOrbModel.render(poseStack, buffers.getBuffer(orbType), light, 1.0F, 1.0F, 1.0F, 0.58F);
        } else if (element == DragonWaveEntity.ELEMENT_ICE) {
            poseStack.scale(helixR * 1.32F, helixR * 1.32F, helixR * 1.32F);
            this.iceFrostOrbModel.pose(age, 1.35F, 1.0F + 0.08F * Mth.sin(age * 1.2F), 1.0F);
            this.iceFrostOrbModel.render(poseStack, buffers.getBuffer(orbType), light, 1.0F, 1.0F, 1.0F, 1.0F);
        } else {
            poseStack.scale(helixR * 1.35F, helixR * 1.35F, helixR * 1.35F);
            this.fireSolarOrbModel.pose(age, 1.35F, 1.0F + 0.08F * Mth.sin(age * 1.2F), 1.0F);
            this.fireSolarOrbModel.render(poseStack, buffers.getBuffer(orbType), light, 1.0F, 1.0F, 1.0F, 1.0F);
        }
        poseStack.popPose();

        poseStack.popPose();
    }

    private void renderHelixPillarTranslucent(
            DragonWaveEntity entity, float age, int duration, float partialTick,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float alpha = DragonMath.smoothstep(age / 4.0F) * DragonMath.smoothstep((duration - age) / 5.0F);
        if (alpha < 0.008F) {
            return;
        }

        int element = entity.getElement();
        float helixR = entity.getRadius() * DragonMath.spellScale(age, duration);
        int light = MagicMesh.magicLight(element, packedLight);

        poseStack.pushPose();
        float curLen = applyHelixTransformAndLength(entity, partialTick, age, poseStack);
        if (element == DragonWaveEntity.ELEMENT_LIGHTNING) {
            VertexConsumer arcs = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_MAGIC_BEAM));
            int segments = Mth.clamp(Mth.ceil(curLen * 0.65F), 6, 32);
            MagicMesh.emitJaggedBolt(poseStack, arcs, new Vector3f(), new Vector3f(0.0F, 0.0F, curLen),
                    helixR * 0.30F, helixR * 0.90F, segments, 4, entity.getId(), entity.tickCount / 2, alpha);
            if (entity.getFollowDragonId() >= 0) {
                Vector3f tip = new Vector3f(0.0F, 0.0F, curLen);
                for (int i = 0; i < 5; i++) {
                    float angle = Mth.TWO_PI * i / 5.0F + age * 0.18F;
                    Vector3f edge = new Vector3f(helixR * Mth.cos(angle), helixR * Mth.sin(angle), curLen - helixR * 0.4F);
                    MagicMesh.emitJaggedBolt(poseStack, arcs, tip, edge, helixR * 0.08F, helixR * 0.24F,
                            5, 2, entity.getId() + i * 67, entity.tickCount / 2, alpha);
                }
            }
        } else {
            float[] primaryRgb = MagicMesh.getPrimaryRgb(element);
            float[] accentRgb = MagicMesh.getAccentRgb(element);

            VertexConsumer ribbonBuf = buffers.getBuffer(
                    DraconicRenderTypes.magicTranslucent(MagicMesh.getRibbonTexture(element), element)
            );
            float turns = Mth.clamp(curLen * 0.085F, 1.4F, 3.6F);
            int steps = Mth.clamp((int) (curLen * 0.45F), 8, 12);
            float ribbonHalfW = Math.max(0.26F, helixR * 0.24F);

            for (int i = 0; i < 3; i++) {
                float phase = -age * 0.30F + i * (Mth.TWO_PI / 3.0F);
                float[] rgb = (i % 2 == 0) ? primaryRgb : accentRgb;
                MagicMesh.emitHelicalRibbonZ(poseStack, ribbonBuf,
                        0.2F, curLen, helixR * 0.90F, helixR * 1.04F,
                        ribbonHalfW, turns, phase, steps, -age * 0.22F,
                        rgb[0], rgb[1], rgb[2], alpha * 0.58F, false, light);
            }
        }

        poseStack.popPose();
    }
}
