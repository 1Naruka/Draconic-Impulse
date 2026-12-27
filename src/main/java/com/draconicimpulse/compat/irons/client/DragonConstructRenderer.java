package com.draconicimpulse.compat.irons.client;

import com.draconicimpulse.client.DraconicRenderTypes;
import com.draconicimpulse.client.ShaderCompat;
import com.draconicimpulse.compat.irons.entity.DragonConstructEntity;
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
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

public class DragonConstructRenderer extends EntityRenderer<DragonConstructEntity> {
    private final DragonMagicModels.FireCometBoltModel fireCometBoltModel;
    private final DragonMagicModels.FireSolarOrbModel fireSolarOrbModel;
    private final DragonMagicModels.FireMagmaMeteorModel fireMagmaMeteorModel;
    private final DragonMagicModels.FireFlameWaveModel fireFlameWaveModel;
    private final DragonMagicModels.LightningStormOrbModel lightningStormOrbModel;
    private final DragonMagicModels.IceCrystalPillarModel iceCrystalPillarModel;
    private final DragonMagicModels.IceGlacierChunkModel iceGlacierChunkModel;

    public DragonConstructRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
        this.shadowStrength = 0.0F;
        this.fireCometBoltModel = new DragonMagicModels.FireCometBoltModel(context.bakeLayer(DragonMagicModels.FIRE_COMET_BOLT));
        this.fireSolarOrbModel = new DragonMagicModels.FireSolarOrbModel(context.bakeLayer(DragonMagicModels.FIRE_SOLAR_ORB));
        this.fireMagmaMeteorModel = new DragonMagicModels.FireMagmaMeteorModel(context.bakeLayer(DragonMagicModels.FIRE_MAGMA_METEOR));
        this.fireFlameWaveModel = new DragonMagicModels.FireFlameWaveModel(context.bakeLayer(DragonMagicModels.FIRE_FLAME_WAVE));
        this.lightningStormOrbModel = new DragonMagicModels.LightningStormOrbModel(context.bakeLayer(DragonMagicModels.LIGHTNING_STORM_ORB));
        this.iceCrystalPillarModel = new DragonMagicModels.IceCrystalPillarModel(context.bakeLayer(DragonMagicModels.ICE_CRYSTAL_PILLAR));
        this.iceGlacierChunkModel = new DragonMagicModels.IceGlacierChunkModel(context.bakeLayer(DragonMagicModels.ICE_GLACIER_CHUNK));
    }

    @Override
    public ResourceLocation getTextureLocation(DragonConstructEntity entity) {
        return switch (entity.getStyle()) {
            case DragonConstructEntity.STYLE_GLACIER_BLOCK, DragonConstructEntity.STYLE_AVALANCHE_SLAB -> MagicMesh.TEX_ICE_GLACIER_CHUNK;
            case DragonConstructEntity.STYLE_EMBER_BRAND -> MagicMesh.TEX_FIRE_COMET_BOLT;
            case DragonConstructEntity.STYLE_MAGMA_METEOR -> entity.getExtraInt() == 1 ? MagicMesh.TEX_FIRE_SOLAR_ORB : MagicMesh.TEX_FIRE_MAGMA_METEOR;
            case DragonConstructEntity.STYLE_FULMINATING_ORB -> MagicMesh.TEX_LIGHTNING_STORM_ORB;
            case DragonConstructEntity.STYLE_TEMPEST_CAGE -> MagicMesh.TEX_MAGIC_BEAM;
            case DragonConstructEntity.STYLE_IMPLOSION_CORE -> MagicMesh.TEX_FIRE_SOLAR_ORB;
            default -> MagicMesh.TEX_MAGIC_BEAM;
        };
    }

    @Override
    public void render(
            DragonConstructEntity entity, float entityYaw, float partialTick,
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

    private void renderBodyPass(
            DragonConstructEntity entity, int style, float age, int duration, float partialTick,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        switch (style) {
            case DragonConstructEntity.STYLE_MAGMA_METEOR ->
                    renderMagmaMeteorBody(entity, age, duration, poseStack, buffers, packedLight);
            case DragonConstructEntity.STYLE_GLACIER_BLOCK ->
                    renderGlacierBlockBody(entity, age, duration, poseStack, buffers, packedLight);
            case DragonConstructEntity.STYLE_AVALANCHE_SLAB ->
                    renderAvalancheSlabBody(entity, age, duration, poseStack, buffers, packedLight);
            case DragonConstructEntity.STYLE_FULMINATING_ORB ->
                    renderFulminatingOrbBody(entity, age, duration, poseStack, buffers, packedLight);
            case DragonConstructEntity.STYLE_IMPLOSION_CORE ->
                    renderImplosionCoreBody(entity, age, duration, poseStack, buffers, packedLight);
            case DragonConstructEntity.STYLE_EMBER_BRAND ->
                    renderEmberBrandBody(entity, age, duration, poseStack, buffers, packedLight);
            case DragonConstructEntity.STYLE_LIGHTNING_BOLT ->
                    renderLightningBoltBody(entity, age, duration, partialTick, poseStack, buffers, packedLight);
            default -> {
            }
        }
    }

    private void renderTranslucentPass(
            DragonConstructEntity entity, int style, float age, int duration, float partialTick,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        switch (style) {
            case DragonConstructEntity.STYLE_MAGMA_METEOR ->
                    renderMagmaMeteorTranslucent(entity, age, duration, poseStack, buffers, packedLight);
            case DragonConstructEntity.STYLE_GLACIER_BLOCK ->
                    renderGlacierBlockTranslucent(entity, age, duration, poseStack, buffers, packedLight);
            case DragonConstructEntity.STYLE_FULMINATING_ORB ->
                    renderFulminatingOrbTranslucent(entity, age, duration, poseStack, buffers, packedLight);
            case DragonConstructEntity.STYLE_TEMPEST_CAGE ->
                    renderTempestCageTranslucent(entity, age, duration, poseStack, buffers, packedLight);
            case DragonConstructEntity.STYLE_LIGHTNING_BOLT ->
                    renderLightningBoltTranslucent(entity, age, duration, partialTick, poseStack, buffers);
            case DragonConstructEntity.STYLE_IMPLOSION_CORE ->
                    renderImplosionCoreTranslucent(entity, age, duration, poseStack, buffers, packedLight);
            case DragonConstructEntity.STYLE_EMBER_BRAND ->
                    renderEmberBrandTranslucent(entity, age, duration, poseStack, buffers);
            case DragonConstructEntity.STYLE_AVALANCHE_SLAB ->
                    renderAvalancheSlabTranslucent(entity, age, duration, poseStack, buffers, packedLight);
            default -> {
            }
        }
    }

    private void renderMagmaMeteorBody(
            DragonConstructEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float radius = entity.getRadius();
        int seed = entity.getVisualSeed();
        boolean solar = entity.getExtraInt() == 1;
        float inT = Mth.clamp(age / Math.min(4.0F, duration * 0.45F), 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / Math.min(5.0F, duration * 0.55F), 0.0F, 1.0F);
        float env = DragonMath.smoothstep(inT) * DragonMath.smoothstep(outT);
        if (env < 0.05F) {
            return;
        }
        float curR = radius * DragonMath.spellScale(age, duration);
        float f = age + (seed & 63);
        int fireLight = LightTexture.FULL_BRIGHT;

        VertexConsumer fireBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(
                solar ? MagicMesh.TEX_FIRE_SOLAR_ORB : MagicMesh.TEX_FIRE_MAGMA_METEOR
        ));

        poseStack.pushPose();
        if (solar) {
            poseStack.mulPose(Axis.YP.rotationDegrees(f * 7.5F));
            poseStack.scale(curR * 1.95F, curR * 1.95F, curR * 1.95F);
            this.fireSolarOrbModel.pose(age, 1.35F, 1.0F + 0.06F * Mth.sin(age * 1.4F), 1.0F);
            this.fireSolarOrbModel.render(poseStack, fireBuf, fireLight, 1.0F, 1.0F, 1.0F, 1.0F);
        } else {
            poseStack.mulPose(Axis.XP.rotationDegrees(f * 8.5F));
            poseStack.mulPose(Axis.YP.rotationDegrees(f * 11.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.sin(f * 0.14F) * 42.0F));
            poseStack.scale(curR * 2.15F, curR * 2.15F, curR * 2.15F);
            this.fireMagmaMeteorModel.pose(age, Mth.sin(age * 3.2F) * 0.18F, Mth.cos(age * 2.8F) * 0.18F, 1.0F + 0.04F * Mth.sin(age * 1.1F));
            this.fireMagmaMeteorModel.render(poseStack, fireBuf, fireLight, 1.0F, 1.0F, 1.0F, 1.0F);
        }
        poseStack.popPose();
    }

    private void renderMagmaMeteorTranslucent(
            DragonConstructEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float radius = entity.getRadius();
        int seed = entity.getVisualSeed();
        boolean solar = entity.getExtraInt() == 1;
        float inT = Mth.clamp(age / Math.min(4.0F, duration * 0.45F), 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / Math.min(5.0F, duration * 0.55F), 0.0F, 1.0F);
        float alpha = DragonMath.smoothstep(inT) * DragonMath.smoothstep(outT);
        if (alpha < 0.01F) {
            return;
        }
        float curR = radius * DragonMath.spellScale(age, duration);
        float f = age + (seed & 63);
        int light = LightTexture.FULL_BRIGHT;

        VertexConsumer shellBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(
                solar ? MagicMesh.TEX_FIRE_SOLAR_ORB : MagicMesh.TEX_FIRE_MAGMA_METEOR
        ));
        poseStack.pushPose();
        if (solar) {
            poseStack.mulPose(Axis.YP.rotationDegrees(-f * 5.5F));
            poseStack.scale(curR * 2.22F, curR * 2.22F, curR * 2.22F);
            this.fireSolarOrbModel.pose(age + 6.0F, -1.10F, 1.06F, 1.08F);
            this.fireSolarOrbModel.render(poseStack, shellBuf, light, 1.00F, 0.80F, 0.44F, alpha * 0.34F);
        } else {
            poseStack.mulPose(Axis.XP.rotationDegrees(-f * 6.5F));
            poseStack.mulPose(Axis.YP.rotationDegrees(f * 9.0F));
            poseStack.scale(curR * 2.42F, curR * 2.42F, curR * 2.42F);
            this.fireMagmaMeteorModel.pose(age + 4.0F, 0.0F, 0.0F, 1.06F);
            this.fireMagmaMeteorModel.render(poseStack, shellBuf, light, 1.00F, 0.72F, 0.34F, alpha * 0.38F);
        }
        poseStack.popPose();

        Vec3 vel = entity.getCurrentSimVelocity();
        if (vel.lengthSqr() <= 1.0E-5D) {
            return;
        }
        Vec3 dir = vel.normalize();
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-DragonMagicCircleEntity.yawFromDirection(dir)));
        poseStack.mulPose(Axis.XP.rotationDegrees(DragonMagicCircleEntity.pitchFromDirection(dir)));
        VertexConsumer wakeBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_VORTEX_FIRE));
        float tailLen = curR * (solar ? 2.5F : 3.0F);
        float vScroll = age * 0.34F;
        poseStack.mulPose(Axis.ZP.rotationDegrees(age * 9.0F));
        MagicMesh.emitStarPlanesZ(poseStack, wakeBuf, 2, -tailLen, curR * 0.25F, curR * 0.34F, curR * 0.78F,
                vScroll, vScroll + 1.6F, 1.00F, solar ? 0.80F : 0.72F, solar ? 0.44F : 0.34F,
                alpha * 0.52F, true, false, LightTexture.FULL_BRIGHT);
        poseStack.popPose();
    }

    private void renderGlacierBlockBody(
            DragonConstructEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float radius = entity.getRadius();
        int hoverTicks = Math.max(4, entity.getExtraInt());
        int seed = entity.getVisualSeed();

        float formT = Mth.clamp(age / Math.min(4.0F, hoverTicks * 0.6F), 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / Math.min(5.0F, duration * 0.55F), 0.0F, 1.0F);
        if (formT * outT < 0.02F) {
            return;
        }
        float scale = DragonMath.spellScale(age, duration);
        boolean falling = age > hoverTicks;
        float preDropVib = !falling ? Mth.clamp((age - hoverTicks * 0.65F) / Math.max(2.0F, hoverTicks * 0.35F), 0.0F, 1.0F) : 0.0F;
        int light = MagicMesh.packMinLight(packedLight, 12);

        poseStack.pushPose();
        if (!falling) {
            poseStack.translate(
                    Mth.sin(age * 6.5F) * preDropVib * 0.10F,
                    Mth.sin(age * 0.45F) * 0.18F,
                    Mth.cos(age * 5.8F) * preDropVib * 0.10F
            );
        }
        poseStack.mulPose(Axis.YP.rotationDegrees(age * (falling ? 5.2F : 2.0F) + (seed & 255)));
        poseStack.mulPose(Axis.XP.rotationDegrees(Mth.sin(age * 0.12F) * 6.0F));

        float r = radius * scale;
        VertexConsumer chunkBuf = buffers.getBuffer(RenderType.entityTranslucent(MagicMesh.TEX_ICE_GLACIER_CHUNK));
        poseStack.pushPose();
        poseStack.scale(r * 1.78F, r * 1.92F, r * 1.74F);
        this.iceGlacierChunkModel.pose(age, Mth.sin(age * 7.0F) * preDropVib * 0.35F, Mth.cos(age * 6.2F) * preDropVib * 0.35F, 1.0F + preDropVib * 0.08F);
        this.iceGlacierChunkModel.render(poseStack, chunkBuf, light, 1.0F, 1.0F, 1.0F, 1.0F);
        poseStack.popPose();

        VertexConsumer crystalBuf = buffers.getBuffer(RenderType.entityTranslucent(MagicMesh.TEX_ICE_CRYSTAL_PILLAR));
        for (int i = 0; i < 2; i++) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.XP.rotationDegrees(i == 0 ? 180.0F : 0.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(i * 65.0F + 25.0F));
            poseStack.translate(0.0D, r * 0.32D, 0.0D);
            poseStack.scale(r * 1.95F, r * 0.96F, r * 1.95F);
            this.iceCrystalPillarModel.poseErupt(age, Math.min(4.0F, hoverTicks * 0.6F), 1.0F, preDropVib * 0.06F);
            this.iceCrystalPillarModel.render(poseStack, crystalBuf, light, 1.0F, 1.0F, 1.0F, 1.0F);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    private void renderGlacierBlockTranslucent(
            DragonConstructEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float radius = entity.getRadius();
        int hoverTicks = Math.max(4, entity.getExtraInt());
        int seed = entity.getVisualSeed();
        float formT = Mth.clamp(age / Math.min(4.0F, hoverTicks * 0.6F), 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / Math.min(5.0F, duration * 0.55F), 0.0F, 1.0F);
        float alpha = DragonMath.smoothstep(formT) * DragonMath.smoothstep(outT);
        if (alpha < 0.01F) {
            return;
        }
        float scale = DragonMath.spellScale(age, duration);
        boolean falling = age > hoverTicks;
        int light = MagicMesh.packMinLight(packedLight, 12);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(age * (falling ? 5.2F : 2.0F) + (seed & 255)));
        poseStack.scale(radius * scale * 1.96F, radius * scale * 2.08F, radius * scale * 1.92F);
        VertexConsumer glazeBuf = buffers.getBuffer(RenderType.entityTranslucent(MagicMesh.TEX_ICE_GLACIER_CHUNK));
        this.iceGlacierChunkModel.pose(age + 2.0F, 0.0F, 0.0F, 1.06F);
        this.iceGlacierChunkModel.render(poseStack, glazeBuf, light, 0.80F, 0.96F, 1.00F, alpha * 0.30F);
        poseStack.popPose();

        poseStack.pushPose();
        if (falling) {
            VertexConsumer windBuf = buffers.getBuffer(RenderType.entityTranslucent(MagicMesh.TEX_VORTEX_ICE));
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(age * 8.0F));
            float vScroll = -age * 0.28F;
            MagicMesh.emitStarPlanesZ(poseStack, windBuf, 2, -radius * 0.3F, radius * 2.9F * scale,
                    radius * 1.00F * scale, radius * 0.40F * scale, vScroll, vScroll + 1.8F,
                    0.74F, 0.94F, 1.00F, alpha * 0.44F, true, false, light);
        } else {
            float fade = DragonMath.smoothstep((hoverTicks - age) / 2.0F);
            MagicMesh.emitCircle(poseStack, buffers, DragonConstructEntity.ELEMENT_ICE,
                    radius * 1.28F * scale, -radius * 0.85F, age, 1.25F, alpha * fade * 0.74F);
        }
        poseStack.popPose();
    }

    private void renderFulminatingOrbBody(
            DragonConstructEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float radius = entity.getRadius();
        float inT = Mth.clamp(age / Math.min(4.0F, duration * 0.45F), 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / Math.min(5.0F, duration * 0.55F), 0.0F, 1.0F);
        if (inT * outT < 0.04F) {
            return;
        }
        float env = DragonMath.spellScale(age, duration);
        float r = radius * env;
        float pulse = 1.0F + 0.08F * Mth.sin(age * 0.95F);
        int light = LightTexture.FULL_BRIGHT;

        VertexConsumer orbBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_LIGHTNING_STORM_ORB));
        poseStack.pushPose();
        poseStack.scale(r * 2.05F, r * 2.05F, r * 2.05F);
        this.lightningStormOrbModel.pose(age, 1.25F, pulse);
        this.lightningStormOrbModel.render(poseStack, orbBuf, light, 1.0F, 1.0F, 1.0F, 0.58F);
        poseStack.popPose();
    }

    private void renderFulminatingOrbTranslucent(
            DragonConstructEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float radius = entity.getRadius();
        int seed = entity.getVisualSeed();
        float inT = Mth.clamp(age / Math.min(4.0F, duration * 0.45F), 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / Math.min(5.0F, duration * 0.55F), 0.0F, 1.0F);
        float alpha = DragonMath.smoothstep(inT) * DragonMath.smoothstep(outT);
        if (alpha < 0.01F) {
            return;
        }
        float r = radius * DragonMath.spellScale(age, duration);
        int light = LightTexture.FULL_BRIGHT;

        VertexConsumer shellBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_LIGHTNING_STORM_ORB));
        poseStack.pushPose();
        poseStack.scale(r * 2.34F, r * 2.34F, r * 2.34F);
        this.lightningStormOrbModel.pose(age + 12.0F, -1.05F, 1.04F);
        this.lightningStormOrbModel.render(poseStack, shellBuf, light, 1.0F, 1.0F, 1.0F, alpha * 0.28F);
        poseStack.popPose();

        VertexConsumer arcBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_MAGIC_BEAM));
        int phase = Mth.floor(age * 0.5F);
        for (int i = 0; i < 4; i++) {
            float a0 = i * Mth.HALF_PI + age * 0.26F;
            float a1 = a0 + 1.35F;
            Vector3f p0 = new Vector3f(Mth.cos(a0) * r * 0.65F, Mth.sin(age * 0.4F + i * 1.7F) * r * 0.55F, Mth.sin(a0) * r * 0.65F);
            Vector3f p1 = new Vector3f(Mth.cos(a1) * r * 1.44F, Mth.cos(age * 0.35F + i * 2.1F) * r * 0.68F, Mth.sin(a1) * r * 1.44F);
            MagicMesh.emitJaggedBolt(poseStack, arcBuf, p0, p1, Math.max(0.07F, r * 0.085F), r * 0.36F,
                    5, 2, seed + i * 53, phase, alpha);
        }
    }

    private void renderTempestCageTranslucent(
            DragonConstructEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float cageR = entity.getRadius();
        float pillarH = entity.getConstructHeight();
        int count = Mth.clamp(entity.getExtraInt(), 4, 12);
        int seed = entity.getVisualSeed();

        float riseT = Mth.clamp(age / 6.0F, 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / Math.min(5.0F, duration * 0.55F), 0.0F, 1.0F);
        float alpha = DragonMath.smoothstep(Mth.clamp(age / 3.0F, 0.0F, 1.0F)) * DragonMath.smoothstep(outT);
        if (alpha < 0.01F) {
            return;
        }
        float curH = pillarH * DragonMath.easeOutBack(riseT);
        float pR = Math.max(0.32F, cageR * 0.068F);
        VertexConsumer arcBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_MAGIC_BEAM));
        int phase = Mth.floor(age * 0.5F);
        Vector3f[] midPts = new Vector3f[count];
        Vector3f[] topPts = new Vector3f[count];
        for (int i = 0; i < count; i++) {
            float angle = (Mth.TWO_PI * i) / count;
            float px = Mth.cos(angle) * cageR;
            float pz = Mth.sin(angle) * cageR;
            float h = curH * (0.92F + 0.16F * DragonMath.hash01(seed, 30 + i)) * DragonMath.smoothstep(outT);
            midPts[i] = new Vector3f(px, h * 0.48F, pz);
            topPts[i] = new Vector3f(px, h, pz);
            MagicMesh.emitJaggedBolt(poseStack, arcBuf, new Vector3f(px, 0.0F, pz), topPts[i],
                    pR * 0.48F, pR, 8, 2, seed + i * 31, phase, alpha);
        }

        if (riseT > 0.40F) {
            float arcAlpha = alpha * DragonMath.smoothstep((riseT - 0.40F) / 0.60F);
            float arcW = Math.max(0.11F, cageR * 0.022F);
            float jitter = Math.max(0.30F, cageR * 0.08F);

            for (int i = 0; i < count; i++) {
                int next = (i + 1) % count;
                MagicMesh.emitJaggedBolt(poseStack, arcBuf, midPts[i], midPts[next], arcW, jitter, 5, 2,
                        seed + i * 67, phase, arcAlpha);
                MagicMesh.emitJaggedBolt(poseStack, arcBuf, topPts[i], topPts[next], arcW * 1.10F, jitter * 1.1F, 5, 2,
                        seed + 500 + i * 83, phase, arcAlpha);
            }
        }
    }

    private void renderLightningBoltBody(
            DragonConstructEntity entity, float age, int duration, float partialTick,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float outT = Mth.clamp((duration - age) / Math.min(5.0F, duration * 0.55F), 0.0F, 1.0F);
        if (outT < 0.10F) {
            return;
        }
        double rx = Mth.lerp(partialTick, entity.xOld, entity.getX());
        double ry = Mth.lerp(partialTick, entity.yOld, entity.getY());
        double rz = Mth.lerp(partialTick, entity.zOld, entity.getZ());
        Vec3 target = entity.getTargetPos();

        float dx = (float) (target.x - rx);
        float dy = (float) (target.y - ry);
        float dz = (float) (target.z - rz);
        if (dx * dx + dy * dy + dz * dz < 0.01F) {
            return;
        }

        float flashR = Math.max(0.30F, entity.getRadius() * 1.8F) * DragonMath.spellScale(age, duration);
        int light = LightTexture.FULL_BRIGHT;
        VertexConsumer orbBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_LIGHTNING_STORM_ORB));

        poseStack.pushPose();
        poseStack.translate(dx, dy, dz);
        poseStack.scale(flashR * 1.8F, flashR * 1.8F, flashR * 1.8F);
        this.lightningStormOrbModel.pose(age, 2.2F, 1.0F);
        this.lightningStormOrbModel.render(poseStack, orbBuf, light, 1.0F, 1.0F, 1.0F, 0.58F);
        poseStack.popPose();
    }

    private void renderLightningBoltTranslucent(
            DragonConstructEntity entity, float age, int duration, float partialTick,
            PoseStack poseStack, MultiBufferSource buffers
    ) {
        float inT = Mth.clamp(age / Math.min(4.0F, duration * 0.45F), 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / Math.min(5.0F, duration * 0.55F), 0.0F, 1.0F);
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

        float width = Math.max(0.12F, entity.getRadius() * 1.50F) * DragonMath.spellScale(age, duration);
        int segments = Mth.clamp((int) (dist * 0.45F), 4, 10);
        float jitter = Mth.clamp(dist * 0.075F, 0.35F, 2.2F);
        int branches = entity.getExtraInt();
        int phase = Mth.floor(age * 0.5F);
        int seed = entity.getVisualSeed();

        VertexConsumer arcBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_MAGIC_BEAM));

        MagicMesh.emitJaggedBolt(poseStack, arcBuf, start, end, width, jitter, segments, branches,
                seed, phase, alpha);

        if (entity.getRadius() >= 0.16F) {
            MagicMesh.emitJaggedBolt(poseStack, arcBuf, start, end, width * 0.62F, jitter * 1.30F,
                    Math.max(4, segments - 2), Math.max(2, branches - 1),
                    seed ^ 0x5A5A5A, phase, alpha * 0.68F);
        }
    }

    private void renderImplosionCoreBody(
            DragonConstructEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        int suctionTicks = Math.max(6, entity.getExtraInt());
        float maxR = entity.getRadius();
        int seed = entity.getVisualSeed();
        int light = LightTexture.FULL_BRIGHT;

        if (age < suctionTicks + 2.0F) {
            float progress = Mth.clamp(age / (float) suctionTicks, 0.0F, 1.0F);
            float coreR = Mth.lerp(progress, maxR * 0.28F, maxR * 0.14F)
                    * DragonMath.spellScale(age, duration);
            float jitter = progress * progress * 0.18F;
            float ringPull = Mth.lerp(progress, 1.55F, 0.72F);

            VertexConsumer coreBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_FIRE_SOLAR_ORB));

            poseStack.pushPose();
            poseStack.translate(Mth.sin(age * 7.2F) * jitter, Mth.cos(age * 6.4F) * jitter, Mth.sin(age * 5.8F) * jitter);
            poseStack.scale(coreR * 2.1F, coreR * 2.1F, coreR * 2.1F);
            this.fireSolarOrbModel.pose(age, 1.0F + 2.2F * progress, 1.0F + 0.14F * progress * Mth.sin(age * 3.8F), ringPull);
            this.fireSolarOrbModel.render(poseStack, coreBuf, light, 1.0F, 1.0F, 1.0F, 1.0F);
            poseStack.popPose();
            return;
        }

        float blastAge = age - suctionTicks;
        float blastDur = Math.max(6.0F, duration - suctionTicks);
        float t = Mth.clamp(blastAge / blastDur, 0.0F, 1.0F);
        float inv = 1.0F - t;
        if (inv < 0.16F) {
            return;
        }
        float curR = Mth.lerp(DragonMath.easeOutCubic(t), maxR * 0.16F, maxR * 1.15F);
        VertexConsumer cometBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_FIRE_COMET_BOLT));
        for (int i = 0; i < 8; i++) {
            float az = i * 45.0F + DragonMath.hashSigned(seed, 80 + i) * 10.0F;
            float el = (i % 2 == 0) ? 20.0F : -18.0F;
            float shardLen = curR * 0.56F * inv;
            float shardRad = Math.max(0.24F, maxR * 0.10F) * (0.45F + 0.55F * inv);
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(az));
            poseStack.mulPose(Axis.XP.rotationDegrees(el));
            poseStack.translate(0.0D, 0.0D, curR * 0.48D);
            poseStack.scale(shardRad * 3.8F, shardRad * 3.8F, shardLen);
            this.fireCometBoltModel.pose(age + i * 2.0F, blastAge * 0.35F + i, 0.20F * t, 0.0F);
            this.fireCometBoltModel.render(poseStack, cometBuf, light, 1.0F, 1.0F, 1.0F, 1.0F);
            poseStack.popPose();
        }
    }

    private void renderImplosionCoreTranslucent(
            DragonConstructEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        int suctionTicks = Math.max(6, entity.getExtraInt());
        float maxR = entity.getRadius();
        int light = LightTexture.FULL_BRIGHT;

        if (age < suctionTicks) {
            float progress = Mth.clamp(age / (float) suctionTicks, 0.0F, 1.0F);
            float inAlpha = DragonMath.smoothstep(Mth.clamp(age / 3.0F, 0.0F, 1.0F));
            float shrinkR = Mth.lerp(progress * progress, maxR * 1.04F, maxR * 0.18F);

            float fade = DragonMath.smoothstep((suctionTicks - age) / 2.0F);
            MagicMesh.emitCircle(poseStack, buffers, DragonConstructEntity.ELEMENT_FIRE,
                    shrinkR * 0.76F * DragonMath.easeOutBack(age / 3.0F), 0.06F, age, 1.8F, inAlpha * fade * 0.78F);

            VertexConsumer shellBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_FIRE_SOLAR_ORB));
            float coreR = Mth.lerp(progress, maxR * 0.34F, maxR * 0.18F);
            poseStack.pushPose();
            poseStack.scale(coreR * 2.3F, coreR * 2.3F, coreR * 2.3F);
            this.fireSolarOrbModel.pose(age + 4.0F, -(1.2F + 2.0F * progress), 1.05F, Mth.lerp(progress, 1.75F, 0.85F));
            this.fireSolarOrbModel.render(poseStack, shellBuf, light, 1.00F, 0.72F, 0.34F, inAlpha * 0.34F);
            poseStack.popPose();
            return;
        }

        float blastAge = age - suctionTicks;
        float blastDur = Math.max(6.0F, duration - suctionTicks);
        float t = Mth.clamp(blastAge / blastDur, 0.0F, 1.0F);
        float inv = 1.0F - t;
        float alpha = DragonMath.smoothstep(Mth.clamp(t * 9.0F, 0.0F, 1.0F)) * DragonMath.smoothstep(inv);
        if (alpha < 0.01F) {
            return;
        }

        float curR = Mth.lerp(DragonMath.easeOutCubic(t), maxR * 0.20F, maxR * 1.12F);
        VertexConsumer shellBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_FIRE_FLAME_WAVE));
        for (int i = 0; i < 4; i++) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(i * 90.0F + blastAge * 6.5F));
            poseStack.mulPose(Axis.XP.rotationDegrees(i % 2 == 0 ? 28.0F : -28.0F));
            poseStack.translate(0.0D, 0.0D, curR * 0.42D);
            poseStack.scale(curR * 1.10F, Math.max(0.45F, curR * 0.22F), curR * 0.90F);
            this.fireFlameWaveModel.pose(age + i * 2.0F, 0.24F * t, 0.0F);
            this.fireFlameWaveModel.render(poseStack, shellBuf, light, 1.00F, 0.74F, 0.34F, alpha * 0.36F);
            poseStack.popPose();
        }
    }

    private void renderEmberBrandBody(
            DragonConstructEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float t = Mth.clamp(age / (float) duration, 0.0F, 1.0F);
        float inT = Mth.clamp(age / Math.min(4.0F, duration * 0.45F), 0.0F, 1.0F);
        if (inT < 0.12F) {
            return;
        }
        float baseR = entity.getRadius() * DragonMath.spellScale(age, duration);
        float h = entity.getConstructHeight() * DragonMath.spellScale(age, duration);
        float pulse = 1.0F + 0.06F * Mth.sin(age * (0.55F + 0.95F * t));
        float tighten = Mth.lerp(t * t, 1.06F, 0.84F);
        float r = baseR * tighten * pulse;
        float heat = Mth.clamp((t - 0.62F) / 0.38F, 0.0F, 1.0F);
        int light = LightTexture.FULL_BRIGHT;

        VertexConsumer fangBuf = buffers.getBuffer(DraconicRenderTypes.magicEmissive(MagicMesh.TEX_FIRE_COMET_BOLT));
        for (int i = 0; i < 4; i++) {
            float a = age * (0.14F + 0.20F * t) + i * Mth.HALF_PI;
            float ox = Mth.cos(a) * r * 0.92F;
            float oz = Mth.sin(a) * r * 0.92F;
            float vib = heat * Mth.sin(age * 6.0F + i * 2.0F) * 0.08F;
            poseStack.pushPose();
            poseStack.translate(ox, 0.08F * Mth.sin(age * 0.4F + i), oz);
            poseStack.mulPose(Axis.YP.rotationDegrees(-a * Mth.RAD_TO_DEG + 90.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.scale(Math.max(0.22F, r * 0.30F) * 2.3F, Math.max(0.22F, r * 0.30F) * 2.3F, Math.max(0.55F, h * 0.62F));
            this.fireCometBoltModel.pose(age + i * 2.0F, age * 0.18F + i, 0.14F + vib, 0.0F);
            this.fireCometBoltModel.render(poseStack, fangBuf, light,
                    0.98F, Mth.lerp(heat, 0.92F, 0.98F), Mth.lerp(heat, 0.86F, 0.92F), 1.0F);
            poseStack.popPose();
        }
    }

    private void renderEmberBrandTranslucent(
            DragonConstructEntity entity, float age, int duration, PoseStack poseStack, MultiBufferSource buffers
    ) {
        float t = Mth.clamp(age / (float) duration, 0.0F, 1.0F);
        float inT = Mth.clamp(age / Math.min(4.0F, duration * 0.45F), 0.0F, 1.0F);
        float alpha = DragonMath.smoothstep(inT) * DragonMath.smoothstep((duration - age) / 5.0F);
        if (alpha < 0.01F) {
            return;
        }
        float baseR = entity.getRadius() * DragonMath.spellScale(age, duration);
        float h = entity.getConstructHeight() * DragonMath.spellScale(age, duration);
        float pulse = 1.0F + 0.06F * Mth.sin(age * (0.55F + 0.95F * t));
        float tighten = Mth.lerp(t * t, 1.06F, 0.84F);
        float r = baseR * tighten * pulse;
        MagicMesh.emitCircle(poseStack, buffers, DragonConstructEntity.ELEMENT_FIRE,
                r * 1.12F, -h * 0.34F, age, 1.2F + 0.6F * t, alpha * 0.82F);
    }

    private void renderAvalancheSlabBody(
            DragonConstructEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float inT = Mth.clamp(age / Math.min(4.0F, duration * 0.45F), 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / Math.min(5.0F, duration * 0.55F), 0.0F, 1.0F);
        if (inT * outT < 0.04F) {
            return;
        }
        int seed = entity.getVisualSeed();
        float r = entity.getRadius() * DragonMath.spellScale(age, duration);
        int light = MagicMesh.packMinLight(packedLight, 12);

        float aspectX = 0.95F + 0.28F * DragonMath.hash01(seed, 11);
        float aspectY = 0.72F + 0.28F * DragonMath.hash01(seed, 19);
        float aspectZ = 0.85F + 0.30F * DragonMath.hash01(seed, 29);
        float spinRate = 6.5F + 4.0F * DragonMath.hash01(seed, 37);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees((seed & 255) + age * spinRate * 0.55F));
        poseStack.mulPose(Axis.XP.rotationDegrees(18.0F + age * spinRate));
        poseStack.mulPose(Axis.ZP.rotationDegrees(DragonMath.hashSigned(seed, 43) * 26.0F));

        VertexConsumer slabBuf = buffers.getBuffer(RenderType.entityTranslucent(MagicMesh.TEX_ICE_GLACIER_CHUNK));
        poseStack.pushPose();
        poseStack.scale(r * 1.75F * aspectX, r * 1.75F * aspectY, r * 1.75F * aspectZ);
        this.iceGlacierChunkModel.pose(age, 0.0F, 0.0F, 1.0F);
        this.iceGlacierChunkModel.render(poseStack, slabBuf, light, 1.0F, 1.0F, 1.0F, 1.0F);
        poseStack.popPose();

        VertexConsumer shardBuf = buffers.getBuffer(RenderType.entityTranslucent(MagicMesh.TEX_ICE_CRYSTAL_PILLAR));
        poseStack.pushPose();
        poseStack.translate(0.0D, r * 0.18D, 0.0D);
        poseStack.scale(r * 1.72F, r * 0.92F, r * 1.72F);
        this.iceCrystalPillarModel.poseErupt(age, 3.0F, 1.0F, 0.0F);
        this.iceCrystalPillarModel.render(poseStack, shardBuf, light, 1.0F, 1.0F, 1.0F, 1.0F);
        poseStack.popPose();

        poseStack.popPose();
    }

    private void renderAvalancheSlabTranslucent(
            DragonConstructEntity entity, float age, int duration,
            PoseStack poseStack, MultiBufferSource buffers, int packedLight
    ) {
        float inT = Mth.clamp(age / Math.min(4.0F, duration * 0.45F), 0.0F, 1.0F);
        float outT = Mth.clamp((duration - age) / Math.min(5.0F, duration * 0.55F), 0.0F, 1.0F);
        float alpha = DragonMath.smoothstep(inT) * DragonMath.smoothstep(outT);
        if (alpha < 0.01F) {
            return;
        }
        float r = entity.getRadius() * DragonMath.spellScale(age, duration);
        Vec3 vel = entity.getCurrentSimVelocity();
        int light = MagicMesh.packMinLight(packedLight, 12);

        poseStack.pushPose();
        if (vel.lengthSqr() > 1.0E-5D) {
            Vec3 dir = vel.normalize();
            poseStack.mulPose(Axis.YP.rotationDegrees(-DragonMagicCircleEntity.yawFromDirection(dir)));
            poseStack.mulPose(Axis.XP.rotationDegrees(DragonMagicCircleEntity.pitchFromDirection(dir)));
        } else {
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
        }
        VertexConsumer wakeBuf = buffers.getBuffer(RenderType.entityTranslucent(MagicMesh.TEX_VORTEX_ICE));
        float vScroll = age * 0.30F;
        poseStack.mulPose(Axis.ZP.rotationDegrees(age * 9.0F));
        MagicMesh.emitStarPlanesZ(poseStack, wakeBuf, 2, -r * 2.8F, r * 0.18F, r * 0.34F, r * 0.80F,
                vScroll, vScroll + 1.6F, 0.78F, 0.96F, 1.00F, alpha * 0.36F, true, false, light);
        poseStack.popPose();
    }
}
