package com.draconicimpulse.compat.irons.client;

import com.draconicimpulse.client.DraconicRenderTypes;
import com.draconicimpulse.client.ShaderCompat;
import com.draconicimpulse.compat.irons.entity.DragonUltimateEntity;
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

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class DragonUltimateRenderer extends EntityRenderer<DragonUltimateEntity> {
    private final DragonMagicModels.FireCometBoltModel fireCometBoltModel;
    private final DragonMagicModels.FireMagmaPillarModel fireMagmaPillarModel;
    private final DragonMagicModels.FireMagmaMeteorModel fireMagmaMeteorModel;
    private final DragonMagicModels.FireFlameWaveModel fireFlameWaveModel;
    private final DragonMagicModels.IceBlizzardWingModel iceBlizzardWingModel;
    private final DragonMagicModels.IceCrystalPillarModel iceCrystalPillarModel;
    private final DragonMagicModels.IceUltimateModel iceUltimateModel;
    private final DragonMagicModels.FireUltimateModel fireUltimateModel;
    private final DragonMagicModels.LightningUltimateModel lightningUltimateModel;

    public DragonUltimateRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
        this.shadowStrength = 0.0F;
        this.fireCometBoltModel = new DragonMagicModels.FireCometBoltModel(context.bakeLayer(DragonMagicModels.FIRE_COMET_BOLT));
        this.fireMagmaPillarModel = new DragonMagicModels.FireMagmaPillarModel(context.bakeLayer(DragonMagicModels.FIRE_MAGMA_PILLAR));
        this.fireMagmaMeteorModel = new DragonMagicModels.FireMagmaMeteorModel(context.bakeLayer(DragonMagicModels.FIRE_MAGMA_METEOR));
        this.fireFlameWaveModel = new DragonMagicModels.FireFlameWaveModel(context.bakeLayer(DragonMagicModels.FIRE_FLAME_WAVE));
        this.iceBlizzardWingModel = new DragonMagicModels.IceBlizzardWingModel(context.bakeLayer(DragonMagicModels.ICE_BLIZZARD_WING));
        this.iceCrystalPillarModel = new DragonMagicModels.IceCrystalPillarModel(context.bakeLayer(DragonMagicModels.ICE_CRYSTAL_PILLAR));
        this.iceUltimateModel = new DragonMagicModels.IceUltimateModel(context.bakeLayer(DragonMagicModels.ICE_ULTIMATE));
        this.fireUltimateModel = new DragonMagicModels.FireUltimateModel(context.bakeLayer(DragonMagicModels.FIRE_ULTIMATE));
        this.lightningUltimateModel = new DragonMagicModels.LightningUltimateModel(context.bakeLayer(DragonMagicModels.LIGHTNING_ULTIMATE));
    }

    @Override
    public ResourceLocation getTextureLocation(DragonUltimateEntity entity) {
        return MagicMesh.getCircleTexture(entity.getElement(), false);
    }

    @Override
    public void render(
            DragonUltimateEntity entity, float entityYaw, float partialTick,
            PoseStack poseStack, MultiBufferSource bufferSource, int packedLight
    ) {
        int duration = entity.getDuration();
        float age = entity.tickCount + partialTick;
        if (age >= duration || ShaderCompat.isRenderingShadowPass()) {
            return;
        }

        renderBodyPass(entity, age, duration, poseStack, bufferSource, packedLight);

        renderTranslucentPass(entity, age, duration, poseStack, bufferSource, packedLight);
    }

    private void renderBodyPass(
            DragonUltimateEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        switch (entity.getElement()) {
            case DragonUltimateEntity.ELEMENT_ICE ->
                    renderEternalWinterBody(entity, age, duration, poseStack, buffers, packedLight);
            case DragonUltimateEntity.ELEMENT_LIGHTNING ->
                    renderHeavensRuinBody(entity, age, duration, poseStack, buffers, packedLight);
            default ->
                    renderSupernovaBody(entity, age, duration, poseStack, buffers, packedLight);
        }
    }

    private void renderTranslucentPass(
            DragonUltimateEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        switch (entity.getElement()) {
            case DragonUltimateEntity.ELEMENT_ICE ->
                    renderEternalWinterTranslucent(entity, age, duration, poseStack, buffers, packedLight);
            case DragonUltimateEntity.ELEMENT_LIGHTNING ->
                    renderHeavensRuinTranslucent(entity, age, duration, poseStack, buffers, packedLight);
            default ->
                    renderSupernovaTranslucent(entity, age, duration, poseStack, buffers, packedLight);
        }
    }

    private void renderSupernovaBody(
            DragonUltimateEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float radius = entity.getRadius();
        float rScale = Mth.clamp(radius / 45.0F, 1.0F, 2.2F);
        int seed = entity.getVisualSeed();
        int fireLight = LightTexture.FULL_BRIGHT;

        if (age < 63.0F) {
            float chargeT = Mth.clamp(age / 60.0F, 0.0F, 1.0F);
            float pinchT = Mth.clamp((age - 51.0F) / 9.0F, 0.0F, 1.0F);
            float starGrow = DragonMath.easeOutCubic(Mth.clamp(age / 4.0F, 0.0F, 1.0F));
            float starR = Mth.lerp(pinchT, (0.55F + 4.4F * starGrow) * rScale, 1.9F * rScale);
            float jitter = chargeT * 0.24F;

            poseStack.pushPose();
            poseStack.translate(
                    entity.getFocalX() + Mth.sin(age * 5.7F) * jitter,
                    entity.getFocalY() + Mth.cos(age * 6.3F) * jitter,
                    entity.getFocalZ() + Mth.sin(age * 4.9F + 1.2F) * jitter
            );

            VertexConsumer coreBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_FIRE_ULTIMATE));
            poseStack.pushPose();
            poseStack.scale(starR * 1.65F, starR * 1.65F, starR * 1.65F);
            this.fireUltimateModel.pose(age, chargeT, pinchT);
            this.fireUltimateModel.render(poseStack, coreBuf, fireLight, 1.0F, 1.0F, 1.0F, 1.0F);
            poseStack.popPose();

            VertexConsumer magmaBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_FIRE_MAGMA_METEOR));
            for (int i = 0; i < 6; i++) {
                float ang = age * (0.14F + 0.12F * chargeT) + (Mth.TWO_PI * i) / 6.0F;
                float dist = starR * (1.85F - 0.55F * pinchT);
                float sz = starR * 0.24F;
                poseStack.pushPose();
                poseStack.translate(Mth.cos(ang) * dist, Mth.sin(ang * 2.0F) * starR * 0.55F, Mth.sin(ang) * dist);
                poseStack.mulPose(Axis.YP.rotationDegrees(age * 16.0F + i * 50.0F));
                poseStack.mulPose(Axis.XP.rotationDegrees(age * 11.0F));
                poseStack.scale(sz * 2.1F, sz * 2.0F, sz * 2.2F);
                this.fireMagmaMeteorModel.pose(age + i * 3.0F, Mth.sin(age * 4.0F + i) * pinchT * 0.25F, 0.0F, 1.0F);
                this.fireMagmaMeteorModel.render(poseStack, magmaBuf, fireLight, 1.0F, 1.0F, 1.0F, 1.0F);
                poseStack.popPose();
            }

            VertexConsumer flareBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_FIRE_COMET_BOLT));
            for (int i = 0; i < 8; i++) {
                float az = i * 45.0F + age * 3.5F;
                float el = ((i % 2 == 0) ? 28.0F : -28.0F) + Mth.sin(age * 0.28F + i) * 18.0F;
                float flareLen = starR * (1.35F + 0.34F * Mth.sin(age * 0.6F + i * 1.7F));
                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(az));
                poseStack.mulPose(Axis.XP.rotationDegrees(el));
                poseStack.translate(0.0D, 0.0D, starR * 0.85D);
                poseStack.scale(starR * 0.82F, starR * 0.82F, flareLen);
                this.fireCometBoltModel.pose(age + i * 2.0F, age * 0.22F + i, 0.14F, 0.0F);
                this.fireCometBoltModel.render(poseStack, flareBuf, fireLight, 1.0F, 1.0F, 1.0F, 1.0F);
                poseStack.popPose();
            }
            poseStack.popPose();
            return;
        }

        float blastAge = age - 60.0F;
        float coreFade = DragonMath.smoothstep(Mth.clamp((24.0F - blastAge) / 16.0F, 0.0F, 1.0F));
        if (coreFade > 0.08F) {
            float blastScale = Mth.lerp(DragonMath.easeOutCubic(Mth.clamp(blastAge / 18.0F, 0.0F, 1.0F)), 2.2F, 5.4F) * rScale * coreFade;
            VertexConsumer coreBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_FIRE_ULTIMATE));
            poseStack.pushPose();
            poseStack.translate(entity.getFocalX(), entity.getFocalY(), entity.getFocalZ());
            poseStack.scale(blastScale, blastScale, blastScale);
            this.fireUltimateModel.pose(age * 1.3F, 1.0F, 1.0F - coreFade);
            this.fireUltimateModel.render(poseStack, coreBuf, fireLight, 1.0F, 1.0F, 1.0F, 1.0F);
            poseStack.popPose();
        }
        float flareFade = DragonMath.smoothstep(Mth.clamp((48.0F - blastAge) / 28.0F, 0.0F, 1.0F));
        if (flareFade > 0.12F) {
            float expand = DragonMath.easeOutCubic(Mth.clamp(blastAge / 30.0F, 0.0F, 1.0F));
            VertexConsumer cometBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_FIRE_COMET_BOLT));
            poseStack.pushPose();
            poseStack.translate(entity.getFocalX(), entity.getFocalY(), entity.getFocalZ());
            for (int i = 0; i < 10; i++) {
                float az = (360.0F * i) / 10.0F + DragonMath.hashSigned(seed, i * 13) * 14.0F;
                float el = DragonMath.hashSigned(seed, i * 29 + 5) * 58.0F;
                float len = Mth.lerp(expand, 4.0F, radius * (0.80F + 0.18F * DragonMath.hash01(seed, i * 37)));
                float rad = 1.35F * rScale * flareFade;
                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(az));
                poseStack.mulPose(Axis.XP.rotationDegrees(el));
                poseStack.translate(0.0D, 0.0D, len * 0.45D);
                poseStack.scale(rad * 3.2F, rad * 3.2F, len * 0.58F);
                this.fireCometBoltModel.pose(age + i * 2.0F, blastAge * 0.24F + i, 0.22F * expand, 0.0F);
                this.fireCometBoltModel.render(poseStack, cometBuf, fireLight, 1.0F, 1.0F, 1.0F, 1.0F);
                poseStack.popPose();
            }
            poseStack.popPose();
        }

        VertexConsumer pillarBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_FIRE_MAGMA_PILLAR));
        for (int i = 0; i < 12; i++) {
            boolean inner = i < 4;
            float delay = inner ? (i * 1.8F) : (5.0F + (i - 4) * 1.4F);
            float pAge = blastAge - delay;
            if (pAge <= 0.0F) {
                continue;
            }
            float pOut = DragonMath.smoothstep(Mth.clamp((duration - age) / 6.0F, 0.0F, 1.0F));
            if (pOut <= 0.05F) {
                continue;
            }
            float angle = inner ? (Mth.TWO_PI * i) / 4.0F + 0.35F : (Mth.TWO_PI * (i - 4)) / 8.0F + 0.18F;
            float dist = inner ? (radius * 0.36F) : (radius * 0.74F);
            float pillarH = (inner ? 54.0F : 46.0F) * rScale;
            float pillarR = (inner ? 3.4F : 2.8F) * rScale;

            poseStack.pushPose();
            poseStack.translate(Mth.cos(angle) * dist, 0.0D, Mth.sin(angle) * dist);
            poseStack.mulPose(Axis.YP.rotationDegrees(i * 42.0F + pAge * 1.6F));
            poseStack.scale(pillarR * 2.8F, pillarH * 0.94F, pillarR * 2.8F);
            this.fireMagmaPillarModel.poseErupt(pAge, 4.0F, pOut, 0.0F);
            this.fireMagmaPillarModel.render(poseStack, pillarBuf, fireLight, 1.0F, 1.0F, 1.0F, 1.0F);
            poseStack.popPose();
        }
    }

    private void renderSupernovaTranslucent(
            DragonUltimateEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float radius = entity.getRadius();
        float rScale = Mth.clamp(radius / 45.0F, 1.0F, 2.2F);
        float skyH = entity.getSkyHeight();
        float sx = entity.getFocalX();
        float sy = entity.getFocalY();
        float sz = entity.getFocalZ();

        float openT = DragonMath.easeOutCubic(Mth.clamp(age / 5.0F, 0.0F, 1.0F));
        float endFade = DragonMath.smoothstep(Mth.clamp((duration - age) / 6.0F, 0.0F, 1.0F));
        if (endFade <= 0.008F) {
            return;
        }

        float circleR = radius * openT;
        int fireLight = LightTexture.FULL_BRIGHT;

        RenderType fireType = DraconicRenderTypes.magicEmissive(MagicMesh.TEX_VORTEX_FIRE);
        RenderType ultimateShellType = DraconicRenderTypes.magicEmissive(MagicMesh.TEX_FIRE_ULTIMATE);
        RenderType flameWaveShellType = DraconicRenderTypes.magicEmissive(MagicMesh.TEX_FIRE_FLAME_WAVE);

        float sealSize = radius * DragonMath.easeOutBack(age / 5.0F);
        int element = entity.getElement();
        MagicMesh.emitCircle(poseStack, buffers, element, sealSize, 0.36F, age, 0.75F, endFade * 0.84F);
        MagicMesh.emitCircle(poseStack, buffers, element, sealSize, skyH, age, -0.85F, endFade * 0.78F);

        if (age < 63.0F) {
            float chargeT = Mth.clamp(age / 60.0F, 0.0F, 1.0F);
            float pinchT = Mth.clamp((age - 51.0F) / 9.0F, 0.0F, 1.0F);
            float starGrow = DragonMath.easeOutCubic(Mth.clamp(age / 4.0F, 0.0F, 1.0F));
            float starR = Mth.lerp(pinchT, (0.55F + 4.8F * starGrow) * rScale, 2.0F * rScale);
            float jitter = chargeT * 0.22F;
            Vector3f starCenter = new Vector3f(
                    sx + Mth.sin(age * 5.7F) * jitter,
                    sy + Mth.cos(age * 6.3F) * jitter,
                    sz + Mth.sin(age * 4.9F + 1.2F) * jitter
            );
            float starAlpha = DragonMath.smoothstep(Mth.clamp(age / 6.0F, 0.0F, 1.0F))
                    * DragonMath.smoothstep(Mth.clamp((63.0F - age) / 3.0F, 0.0F, 1.0F));

            poseStack.pushPose();
            poseStack.translate(starCenter.x, starCenter.y, starCenter.z);
            poseStack.scale(starR * 1.80F, starR * 1.80F, starR * 1.80F);
            this.fireUltimateModel.pose(age + 8.0F, chargeT, pinchT);
            this.fireUltimateModel.render(poseStack, buffers.getBuffer(ultimateShellType), fireLight, 1.00F, 0.62F, 0.24F, starAlpha * 0.28F);
            poseStack.popPose();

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
                float hw = 0.36F + 0.46F * chargeT;
                MagicMesh.emitCrossedRibbonSeg(buffers.getBuffer(fireType), mat, nm, p0, mid, hw, age * 0.2F, age * 0.2F + 2.0F,
                        1.00F, 0.74F, 0.38F, starAlpha * 0.56F, false, LightTexture.FULL_BRIGHT);
                MagicMesh.emitCrossedRibbonSeg(buffers.getBuffer(fireType), mat, nm, mid, starCenter, hw * 0.82F, age * 0.2F + 2.0F, age * 0.2F + 4.0F,
                        1.00F, 0.84F, 0.50F, starAlpha * 0.62F, false, LightTexture.FULL_BRIGHT);
            }
            return;
        }

        float blastAge = age - 60.0F;
        float expand = DragonMath.easeOutCubic(Mth.clamp(blastAge / 30.0F, 0.0F, 1.0F));
        float waveFade = DragonMath.smoothstep(Mth.clamp(blastAge / 3.0F, 0.0F, 1.0F))
                * DragonMath.smoothstep(Mth.clamp((132.0F - blastAge) / 40.0F, 0.0F, 1.0F));

        if (waveFade > 0.01F) {
            float waveR = Mth.lerp(expand, 3.0F, radius);
            poseStack.pushPose();
            poseStack.translate(sx, sy, sz);
            for (int i = 0; i < 6; i++) {
                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(i * 60.0F + blastAge * 2.8F));
                poseStack.mulPose(Axis.XP.rotationDegrees(i % 2 == 0 ? 22.0F : -22.0F));
                poseStack.translate(0.0D, 0.0D, waveR * 0.46D);
                poseStack.scale(waveR * 0.88F, Math.max(1.2F, waveR * 0.16F), waveR * 0.72F);
                this.fireFlameWaveModel.pose(age + i * 2.5F, 0.24F * expand, 0.0F);
                this.fireFlameWaveModel.render(poseStack, buffers.getBuffer(flameWaveShellType), fireLight, 1.00F, 0.72F, 0.34F, waveFade * 0.36F);
                poseStack.popPose();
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
            float pIn = DragonMath.easeOutCubic(Mth.clamp(pAge / 10.0F, 0.0F, 1.0F));
            float pOut = DragonMath.smoothstep(Mth.clamp((duration - age) / 6.0F, 0.0F, 1.0F));
            float pAlpha = DragonMath.smoothstep(Mth.clamp(pAge / 5.0F, 0.0F, 1.0F)) * pOut;
            if (pAlpha <= 0.008F) {
                continue;
            }

            float angle = inner ? (Mth.TWO_PI * i) / 4.0F + 0.35F : (Mth.TWO_PI * (i - 4)) / 8.0F + 0.18F;
            float dist = inner ? (radius * 0.36F) : (radius * 0.74F);
            float pillarH = (inner ? 54.0F : 46.0F) * rScale * pIn;
            float pillarR = (inner ? 3.8F : 3.1F) * rScale * (0.55F + 0.45F * pIn) * (0.45F + 0.55F * pOut);

            poseStack.pushPose();
            poseStack.translate(Mth.cos(angle) * dist, 0.0D, Mth.sin(angle) * dist);
            MagicMesh.emitCircle(poseStack, buffers, element, pillarR * 2.2F * DragonMath.easeOutBack(pAge / 5.0F),
                    0.32F, pAge, inner ? 1.5F : -1.3F, pAlpha * 0.70F);

            poseStack.pushPose();
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            float vScroll = -pAge * 0.30F;
            MagicMesh.emitHelicalRibbonZ(poseStack, buffers.getBuffer(fireType), 0.5F, pillarH, pillarR * 1.24F, pillarR * 1.40F,
                    pillarR * 0.40F, 2.2F, -pAge * 0.24F + i, 10, vScroll,
                    1.00F, 0.80F, 0.46F, pAlpha * 0.54F, false, LightTexture.FULL_BRIGHT);
            poseStack.popPose();
            poseStack.popPose();
        }
    }

    private void renderEternalWinterBody(
            DragonUltimateEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float radius = entity.getRadius();
        float rScale = Mth.clamp(radius / 45.0F, 1.0F, 2.2F);
        float skyH = entity.getSkyHeight();
        float openT = DragonMath.easeOutCubic(Mth.clamp(age / 5.0F, 0.0F, 1.0F));
        float endFade = DragonMath.smoothstep(Mth.clamp((duration - age) / 6.0F, 0.0F, 1.0F));
        if (endFade <= 0.05F) {
            return;
        }
        float sealR = radius * openT;
        int iceLight = MagicMesh.packMinLight(packedLight, 12);

        RenderType ultimateType = RenderType.entityTranslucent(MagicMesh.TEX_ICE_ULTIMATE);
        RenderType crystalType = RenderType.entityTranslucent(MagicMesh.TEX_ICE_CRYSTAL_PILLAR);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(age * 0.45F));
        for (int i = 0; i < 6; i++) {
            float a = (Mth.TWO_PI * i) / 6.0F;
            poseStack.pushPose();
            poseStack.translate(Mth.cos(a) * sealR, 1.2F + Mth.sin(age * 0.14F + i) * 0.6F, Mth.sin(a) * sealR);
            poseStack.mulPose(Axis.YP.rotationDegrees(age * 3.0F + i * 60.0F));
            poseStack.scale(3.6F * endFade, 9.8F * endFade, 3.6F * endFade);
            this.iceCrystalPillarModel.poseErupt(age, 4.0F, endFade, 0.0F);
            this.iceCrystalPillarModel.render(poseStack, buffers.getBuffer(crystalType), iceLight, 1.0F, 1.0F, 1.0F, 1.0F);
            poseStack.popPose();
        }
        poseStack.popPose();

        if (age >= 6.0F && age < 64.0F) {
            float formT = Mth.clamp((age - 6.0F) / 28.0F, 0.0F, 1.0F);
            float scale = DragonMath.easeOutBack((age - 6.0F) / 4.0F);
            float fallT = Mth.clamp((age - 42.0F) / 16.0F, 0.0F, 1.0F);
            float glacierY = Mth.lerp(fallT * fallT, skyH, 2.5F);
            float shatter = DragonMath.smoothstep(Mth.clamp((64.0F - age) / 6.0F, 0.0F, 1.0F));
            float gRad = 11.4F * rScale * scale * shatter;
            if (gRad >= 0.2F) {
                poseStack.pushPose();
                poseStack.translate(0.0D, glacierY, 0.0D);
                poseStack.mulPose(Axis.YP.rotationDegrees(age * (fallT > 0.0F ? 4.4F : 1.3F)));

                poseStack.pushPose();
                poseStack.scale(gRad * 1.15F, gRad * 1.18F, gRad * 1.15F);
                this.iceUltimateModel.poseDescent(age, formT, fallT);
                this.iceUltimateModel.render(poseStack, buffers.getBuffer(ultimateType), iceLight, 1.0F, 1.0F, 1.0F, 1.0F);
                poseStack.popPose();

                poseStack.pushPose();
                poseStack.mulPose(Axis.XP.rotationDegrees(180.0F));
                poseStack.mulPose(Axis.YP.rotationDegrees(36.0F));
                poseStack.scale(gRad * 0.95F, gRad * 0.88F, gRad * 0.95F);
                this.iceUltimateModel.poseDescent(age + 4.0F, formT, fallT);
                this.iceUltimateModel.render(poseStack, buffers.getBuffer(ultimateType), iceLight, 1.0F, 1.0F, 1.0F, 1.0F);
                poseStack.popPose();

                poseStack.popPose();
            }
        }

        if (age >= 58.0F) {
            float impAge = age - 58.0F;
            float ringFade = DragonMath.smoothstep(Mth.clamp((duration - age) / 6.0F, 0.0F, 1.0F));
            if (ringFade > 0.05F) {
                float centerVib = impAge < 14.0F ? Mth.sin(impAge * 3.8F) * 0.045F * (1.0F - impAge / 14.0F) : 0.0F;
                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(impAge * 0.35F));
                poseStack.scale(8.8F * rScale, 15.5F * rScale, 8.8F * rScale);
                this.iceUltimateModel.poseErupt(impAge, 4.0F, ringFade, centerVib);
                this.iceUltimateModel.render(poseStack, buffers.getBuffer(ultimateType), iceLight, 1.0F, 1.0F, 1.0F, 1.0F);
                poseStack.popPose();

                int ringCount = 8;
                for (int i = 0; i < ringCount; i++) {
                    float a = (Mth.TWO_PI * i) / ringCount + 0.20F;
                    float dist = radius * (0.48F + 0.32F * (i % 2));
                    float h = (12.0F + (i % 3) * 3.2F) * rScale;
                    float rad = (2.4F + (i % 2) * 0.7F) * rScale;
                    poseStack.pushPose();
                    poseStack.translate(Mth.cos(a) * dist, 0.0D, Mth.sin(a) * dist);
                    poseStack.mulPose(Axis.YP.rotationDegrees(-a * Mth.RAD_TO_DEG + 90.0F));
                    poseStack.mulPose(Axis.XP.rotationDegrees(-14.0F));
                    poseStack.scale(rad * 1.65F, h * 0.68F, rad * 1.65F);
                    this.iceUltimateModel.poseErupt(impAge - (1 + i % 2) * 1.5F, 4.0F, ringFade, 0.0F);
                    this.iceUltimateModel.render(poseStack, buffers.getBuffer(ultimateType), iceLight, 1.0F, 1.0F, 1.0F, 1.0F);
                    poseStack.popPose();
                }
            }
        }
    }

    private void renderEternalWinterTranslucent(
            DragonUltimateEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float radius = entity.getRadius();
        float rScale = Mth.clamp(radius / 45.0F, 1.0F, 2.2F);
        float skyH = entity.getSkyHeight();
        float openT = DragonMath.easeOutCubic(Mth.clamp(age / 5.0F, 0.0F, 1.0F));
        float endFade = DragonMath.smoothstep(Mth.clamp((duration - age) / 6.0F, 0.0F, 1.0F));
        if (endFade <= 0.008F) {
            return;
        }
        float sealR = radius * openT;
        int iceLight = MagicMesh.packMinLight(packedLight, 12);

        RenderType iceRibType = RenderType.entityTranslucent(MagicMesh.TEX_VORTEX_ICE);
        RenderType glazeType = RenderType.entityTranslucent(MagicMesh.TEX_ICE_BLIZZARD_WING);
        RenderType ultAuraType = RenderType.entityTranslucent(MagicMesh.TEX_ICE_ULTIMATE);

        int element = entity.getElement();
        MagicMesh.emitCircle(poseStack, buffers, element, radius * DragonMath.easeOutBack(age / 5.0F),
                0.38F, age, 0.65F, endFade * 0.84F);

        emitHexCrystalFrame(poseStack, buffers.getBuffer(iceRibType), sealR, 0.95F, 0.54F, age * 0.45F, 0.52F, 0.90F, 1.00F, endFade * 0.64F, iceLight);
        emitHexCrystalFrame(poseStack, buffers.getBuffer(iceRibType), sealR * 0.72F, 1.25F, 0.44F, 30.0F - age * 0.65F, 0.84F, 0.96F, 1.00F, endFade * 0.58F, iceLight);
        emitHexSpokes(poseStack, buffers.getBuffer(iceRibType), sealR, 1.05F, age, endFade * 0.60F, iceLight);

        for (int i = 0; i < 4; i++) {
            float cycle = ((age * 0.016F) + i / 4.0F) % 1.0F;
            float ringY = 1.5F + cycle * (skyH - 4.0F);
            float ringR = sealR * (0.34F + 0.54F * Mth.sin(cycle * Mth.PI * 0.85F + 0.25F));
            float ringAlpha = Mth.sin(cycle * Mth.PI) * endFade * 0.54F;
            if (ringAlpha > 0.01F) {
                emitHexCrystalFrame(poseStack, buffers.getBuffer(iceRibType), ringR, ringY, 0.34F,
                        age * (i % 2 == 0 ? 2.4F : -3.0F) + i * 30.0F,
                        i % 2 == 0 ? 0.64F : 0.86F, 0.95F, 1.00F, ringAlpha, iceLight);
            }
        }

        if (age >= 6.0F && age < 64.0F) {
            float formT = Mth.clamp((age - 6.0F) / 28.0F, 0.0F, 1.0F);
            float scale = DragonMath.easeOutBack((age - 6.0F) / 4.0F);
            float fallT = Mth.clamp((age - 42.0F) / 16.0F, 0.0F, 1.0F);
            float glacierY = Mth.lerp(fallT * fallT, skyH, 2.5F);
            float shatter = DragonMath.smoothstep(Mth.clamp((64.0F - age) / 6.0F, 0.0F, 1.0F));
            float gRad = 11.4F * rScale * scale * shatter;
            if (gRad >= 0.2F) {
                poseStack.pushPose();
                poseStack.translate(0.0D, glacierY, 0.0D);
                poseStack.mulPose(Axis.YP.rotationDegrees(age * (fallT > 0.0F ? 4.4F : 1.3F)));
                poseStack.scale(gRad * 1.26F, gRad * 1.28F, gRad * 1.26F);
                this.iceUltimateModel.poseDescent(age + 3.0F, formT, fallT);
                this.iceUltimateModel.render(poseStack, buffers.getBuffer(ultAuraType), iceLight, 0.72F, 0.95F, 1.00F, shatter * 0.26F);
                poseStack.popPose();
            }
        }

        float stormR = radius * DragonMath.easeOutCubic(Mth.clamp(age / 32.0F, 0.0F, 1.0F));
        MagicMesh.emitCircle(poseStack, buffers, element, stormR * 0.82F * DragonMath.easeOutBack(age / 5.0F),
                skyH + 3.5F, age, -1.2F, endFade * 0.74F);

        for (int i = 0; i < 6; i++) {
            float yaw = age * 4.2F + i * 60.0F;
            poseStack.pushPose();
            poseStack.translate(0.0D, skyH - 2.0D + (i % 2) * 3.5D, 0.0D);
            poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
            poseStack.translate(0.0D, 0.0D, stormR * 0.56D);
            poseStack.scale(stormR * 0.34F, 1.5F * rScale, stormR * 0.28F);
            this.iceBlizzardWingModel.pose(age + i * 2.5F, 0.16F * Mth.sin(age * 0.28F + i), 0.16F, 0.10F);
            this.iceBlizzardWingModel.render(poseStack, buffers.getBuffer(glazeType), iceLight, 0.72F, 0.95F, 1.00F, endFade * 0.34F);
            poseStack.popPose();
        }

        if (age >= 58.0F) {
            float impAge = age - 58.0F;
            float waveExpand = DragonMath.easeOutCubic(Mth.clamp(impAge / 26.0F, 0.0F, 1.0F));
            float waveFade = DragonMath.smoothstep(Mth.clamp(impAge / 4.0F, 0.0F, 1.0F))
                    * DragonMath.smoothstep(Mth.clamp((duration - age) / 6.0F, 0.0F, 1.0F));
            if (waveFade > 0.01F) {
                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(impAge * 0.35F));
                poseStack.scale(9.6F * rScale, 16.4F * rScale, 9.6F * rScale);
                this.iceUltimateModel.poseErupt(impAge, 4.0F, waveFade, 0.0F);
                this.iceUltimateModel.render(poseStack, buffers.getBuffer(ultAuraType), iceLight, 0.68F, 0.95F, 1.00F, waveFade * 0.24F);
                poseStack.popPose();

                float curR = Mth.lerp(waveExpand, 5.0F, radius);
                for (int i = 0; i < 6; i++) {
                    poseStack.pushPose();
                    poseStack.translate(0.0D, 2.2D, 0.0D);
                    poseStack.mulPose(Axis.YP.rotationDegrees(i * 60.0F + impAge * 1.8F));
                    poseStack.translate(0.0D, 0.0D, curR * 0.52D);
                    poseStack.scale(curR * 0.46F, 2.2F * rScale, curR * 0.38F);
                    this.iceBlizzardWingModel.pose(age + i * 2.0F, 0.14F * Mth.sin(impAge * 0.3F + i), 0.20F * waveExpand, 0.0F);
                    this.iceBlizzardWingModel.render(poseStack, buffers.getBuffer(glazeType), iceLight, 0.64F, 0.94F, 1.00F, waveFade * 0.32F);
                    poseStack.popPose();
                }
            }
        }
    }

    private void renderHeavensRuinBody(
            DragonUltimateEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        int boltLight = LightTexture.FULL_BRIGHT;
        float radius = entity.getRadius();
        float rScale = Mth.clamp(radius / 45.0F, 1.0F, 2.2F);
        float skyH = entity.getSkyHeight();

        if (age >= 6.0F && age < 68.0F) {
            float chargeT = Mth.clamp((age - 6.0F) / 58.0F, 0.0F, 1.0F);
            float fade = DragonMath.smoothstep(Mth.clamp((age - 6.0F) / 6.0F, 0.0F, 1.0F))
                    * DragonMath.smoothstep(Mth.clamp((68.0F - age) / 4.0F, 0.0F, 1.0F));
            float coreScale = (1.6F + 4.4F * chargeT) * rScale * fade;
            if (coreScale >= 0.15F) {
                VertexConsumer ultimateBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_LIGHTNING_ULTIMATE));
                poseStack.pushPose();
                poseStack.translate(0.0D, skyH - 12.0D, 0.0D);
                poseStack.scale(coreScale, coreScale, coreScale);
                this.lightningUltimateModel.poseCharge(age, chargeT);
                this.lightningUltimateModel.render(poseStack, ultimateBuf, boltLight, 1.0F, 1.0F, 1.0F, 0.58F);
                poseStack.popPose();
            }
        }

        if (age >= 64.0F) {
            float strikeAge = age - 64.0F;
            float strikeIn = DragonMath.easeOutCubic(Mth.clamp(strikeAge / 4.0F, 0.0F, 1.0F));
            float strikeOut = DragonMath.smoothstep(Mth.clamp((duration - age) / 6.0F, 0.0F, 1.0F));
            float env = strikeIn * strikeOut;
            if (env > 0.05F) {
                float topY = Math.max(18.0F, skyH - 8.0F);
                float punch = 1.0F + 0.22F * DragonMath.smoothstep(Mth.clamp((18.0F - strikeAge) / 18.0F, 0.0F, 1.0F));
                float beamR = 5.4F * rScale * punch * (0.40F + 0.60F * strikeOut);
                float ultScale = beamR * 1.45F;
                RenderType ultimateType = DraconicRenderTypes.magicEmissive(MagicMesh.TEX_LIGHTNING_ULTIMATE);

                poseStack.pushPose();
                poseStack.translate(0.0D, topY, 0.0D);
                poseStack.scale(ultScale, ultScale, ultScale);
                this.lightningUltimateModel.poseStrike(age, strikeOut);
                this.lightningUltimateModel.render(poseStack, buffers.getBuffer(ultimateType), boltLight, 1.0F, 1.0F, 1.0F, 0.58F);
                poseStack.popPose();
            }
        }
    }

    private void renderHeavensRuinTranslucent(
            DragonUltimateEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float radius = entity.getRadius();
        float rScale = Mth.clamp(radius / 45.0F, 1.0F, 2.2F);
        float skyH = entity.getSkyHeight();
        int seed = entity.getVisualSeed();

        float openT = DragonMath.easeOutCubic(Mth.clamp(age / 5.0F, 0.0F, 1.0F));
        float endFade = DragonMath.smoothstep(Mth.clamp((duration - age) / 6.0F, 0.0F, 1.0F));
        if (endFade <= 0.008F) {
            return;
        }
        float circleR = radius * openT;
        int boltLight = LightTexture.FULL_BRIGHT;

        RenderType arcType = DraconicRenderTypes.magicEmissive(MagicMesh.TEX_MAGIC_BEAM);
        RenderType ultimateShellType = DraconicRenderTypes.magicEmissive(MagicMesh.TEX_LIGHTNING_ULTIMATE);

        int element = entity.getElement();
        float sealSize = radius * DragonMath.easeOutBack(age / 5.0F);
        MagicMesh.emitCircle(poseStack, buffers, element, sealSize, 0.40F, age, 0.95F, endFade * 0.84F);
        MagicMesh.emitCircle(poseStack, buffers, element, sealSize, skyH, age, -1.05F, endFade * 0.78F);
        MagicMesh.emitCircle(poseStack, buffers, element, sealSize * 0.68F, skyH - 4.5F, age, 1.2F, endFade * 0.70F);
        MagicMesh.emitCircle(poseStack, buffers, element, sealSize * 0.42F, skyH - 9.5F, age, -1.5F, endFade * 0.70F);
        MagicMesh.emitCircle(poseStack, buffers, element, sealSize * 0.24F, skyH - 14.5F, age, 1.8F, endFade * 0.70F);

        int phase = Mth.floor(age * 0.5F);
        if (openT > 0.35F) {
            float rimAlpha = DragonMath.smoothstep((openT - 0.35F) / 0.65F) * endFade * 0.64F;
            for (int i = 0; i < 8; i++) {
                float a = (Mth.TWO_PI * i) / 8.0F + age * 0.015F;
                float rx = Mth.cos(a) * circleR * 0.96F;
                float rz = Mth.sin(a) * circleR * 0.96F;
                MagicMesh.emitJaggedBolt(poseStack, buffers.getBuffer(arcType),
                        new Vector3f(rx, skyH - 0.5F, rz), new Vector3f(rx, 0.6F, rz),
                        0.38F, 2.2F, 12, 2, seed + i * 73, phase, rimAlpha);
            }
        }

        if (age >= 6.0F && age < 68.0F) {
            float chargeT = Mth.clamp((age - 6.0F) / 58.0F, 0.0F, 1.0F);
            float chargeFade = DragonMath.smoothstep(Mth.clamp((age - 6.0F) / 6.0F, 0.0F, 1.0F))
                    * DragonMath.smoothstep(Mth.clamp((68.0F - age) / 4.0F, 0.0F, 1.0F));
            Vector3f skyFocus = new Vector3f(0.0F, skyH - 12.0F, 0.0F);
            Vector3f groundFocus = new Vector3f(0.0F, 2.5F, 0.0F);

            float auraScale = (1.75F + 4.8F * chargeT) * rScale * chargeFade;
            if (auraScale >= 0.15F) {
                poseStack.pushPose();
                poseStack.translate(0.0D, skyH - 12.0D, 0.0D);
                poseStack.scale(auraScale, auraScale, auraScale);
                this.lightningUltimateModel.poseCharge(age + 6.0F, chargeT);
                this.lightningUltimateModel.render(poseStack, buffers.getBuffer(ultimateShellType), boltLight, 1.0F, 1.0F, 1.0F, chargeFade * 0.24F);
                poseStack.popPose();
            }

            int boltCount = 6 + (int) (chargeT * 6.0F);
            for (int i = 0; i < boltCount; i++) {
                float a = (Mth.TWO_PI * i) / boltCount + phase * 0.42F;
                float d = circleR * (0.45F + 0.50F * DragonMath.hash01(seed + phase * 17, i * 31));
                boolean fromSky = (i % 2 == 0);
                Vector3f src = new Vector3f(Mth.cos(a) * d, fromSky ? (skyH - 1.0F) : 1.0F, Mth.sin(a) * d);
                MagicMesh.emitJaggedBolt(poseStack, buffers.getBuffer(arcType), src, fromSky ? skyFocus : groundFocus,
                        0.28F + 0.22F * chargeT, 2.4F, 7, 2, seed + i * 97, phase, chargeFade);
            }
        }

        if (age >= 64.0F) {
            float strikeAge = age - 64.0F;
            float strikeIn = DragonMath.easeOutCubic(Mth.clamp(strikeAge / 4.0F, 0.0F, 1.0F));
            float strikeOut = DragonMath.smoothstep(Mth.clamp((duration - age) / 6.0F, 0.0F, 1.0F));
            float strikeAlpha = strikeIn * strikeOut;

            if (strikeAlpha > 0.008F) {
                float beamHeight = skyH + 46.0F;
                float punch = 1.0F + 0.24F * DragonMath.smoothstep(Mth.clamp((18.0F - strikeAge) / 18.0F, 0.0F, 1.0F));
                float beamR = 7.2F * rScale * punch * (0.40F + 0.60F * strikeOut);
                float topY = Math.max(18.0F, skyH - 8.0F);
                float ultScale = 5.4F * rScale * punch * (0.40F + 0.60F * strikeOut) * 1.58F;
                poseStack.pushPose();
                poseStack.translate(0.0D, topY, 0.0D);
                poseStack.scale(ultScale, ultScale, ultScale);
                this.lightningUltimateModel.poseStrike(age + 5.0F, strikeOut);
                this.lightningUltimateModel.render(poseStack, buffers.getBuffer(ultimateShellType), boltLight, 1.0F, 1.0F, 1.0F, strikeAlpha * 0.24F);
                poseStack.popPose();
                MagicMesh.emitJaggedBolt(poseStack, buffers.getBuffer(arcType),
                        new Vector3f(0.0F, beamHeight, 0.0F), new Vector3f(),
                        beamR * 0.46F, beamR * 0.80F, 28, 4, seed, phase, strikeAlpha);
                for (int i = 0; i < 6; i++) {
                    float a0 = (Mth.TWO_PI * i) / 6.0F + strikeAge * 0.08F;
                    float a1 = a0 + 0.95F;
                    float outR = beamR * 1.42F;
                    Vector3f top = new Vector3f(Mth.cos(a0) * outR, skyH + 14.0F, Mth.sin(a0) * outR);
                    Vector3f bot = new Vector3f(Mth.cos(a1) * (outR * 1.18F), 0.5F, Mth.sin(a1) * (outR * 1.18F));
                    MagicMesh.emitJaggedBolt(poseStack, buffers.getBuffer(arcType), top, bot, 0.56F, 3.2F, 9, 2,
                            seed + 400 + i * 59, phase, strikeAlpha);
                }

                if (strikeAge < 95.0F) {
                    float webFade = DragonMath.smoothstep(Mth.clamp((95.0F - strikeAge) / 26.0F, 0.0F, 1.0F)) * strikeAlpha;
                    for (int i = 0; i < 8; i++) {
                        float a = (Mth.TWO_PI * i) / 8.0F + phase * 0.25F;
                        Vector3f p0 = new Vector3f(Mth.cos(a) * beamR * 0.9F, 1.6F, Mth.sin(a) * beamR * 0.9F);
                        Vector3f p1 = new Vector3f(Mth.cos(a) * radius * 0.95F, 1.2F + (i % 3) * 1.4F, Mth.sin(a) * radius * 0.95F);
                        MagicMesh.emitJaggedBolt(poseStack, buffers.getBuffer(arcType), p0, p1, 0.40F, 2.6F, 8, 2,
                                seed + 800 + i * 47, phase, webFade);
                    }
                }
            }
        }
    }

    private static void emitHexCrystalFrame(
            PoseStack poseStack, VertexConsumer buf,
            float radius, float yOffset, float halfWidth, float spinDeg,
            float r, float g, float b, float alpha, int packedLight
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
                    halfWidth, 0.0F, 3.0F, r, g, b, alpha, false, packedLight);
        }
        poseStack.popPose();
    }

    private static void emitHexSpokes(
            PoseStack poseStack, VertexConsumer buf,
            float radius, float yOffset, float age, float alpha, int packedLight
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
                    0.42F, 0.0F, 2.5F, 0.76F, 0.95F, 1.00F, alpha, false, packedLight);
        }
        poseStack.popPose();
    }
}
