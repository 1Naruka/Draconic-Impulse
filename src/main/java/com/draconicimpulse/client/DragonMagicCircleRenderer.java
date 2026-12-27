package com.draconicimpulse.client;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.irons.client.MagicMesh;
import com.draconicimpulse.entity.DragonMagicCircleEntity;
import com.draconicimpulse.entity.DragonMath;
import com.draconicimpulse.entity.ModEntities;

import com.mojang.blaze3d.vertex.PoseStack;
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

@Mod.EventBusSubscriber(modid = DraconicImpulse.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class DragonMagicCircleRenderer extends EntityRenderer<DragonMagicCircleEntity> {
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
        return MagicMesh.getCircleTexture(entity.getElement(), false);
    }

    @Override
    public void render(
            DragonMagicCircleEntity entity, float entityYaw, float partialTick,
            PoseStack poseStack, MultiBufferSource bufferSource, int packedLight
    ) {
        if (ShaderCompat.isRenderingShadowPass()) {
            return;
        }
        float opacity = Mth.clamp(DraconicImpulseConfig.getDragonMagicCircleOpacity(), 0.0F, 1.0F);
        if (opacity <= 0.01F) {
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

        int element = entity.getElement();
        int style = entity.getStyle();
        float radius = Math.max(0.4F, entity.getTargetRadius()) * DraconicImpulseConfig.getDragonMagicCircleScale();
        float fade = DragonMath.smoothstep((duration - age) / Math.min(5.0F, duration * 0.55F));
        float alpha = opacity * fade;
        poseStack.pushPose();
        try {
            TamableAnimal followed = entity.resolveFollowedDragon();
            Vec3 anchor = null;
            if (followed != null && followed.isAlive() && !followed.isRemoved() && !IafCompat.dragon(followed).iaf$isModelDead()) {
                anchor = entity.computeFollowedAnchor(followed, partialTick);
                double rx = Mth.lerp(partialTick, entity.xOld, entity.getX());
                double ry = Mth.lerp(partialTick, entity.yOld, entity.getY());
                double rz = Mth.lerp(partialTick, entity.zOld, entity.getZ());
                poseStack.translate(anchor.x - rx, anchor.y - ry, anchor.z - rz);
            }

            if (style == DragonMagicCircleEntity.STYLE_MULTI_RING_PILLAR) {
                float height = Math.max(1.6F, entity.getColumnHeight());
                for (int i = 0; i < 3; i++) {
                    float localAge = age - i * 1.8F;
                    float open = localAge / 5.0F;
                    float size = radius * (1.04F - 0.11F * i) * DragonMath.easeOutBack(open);
                    MagicMesh.emitCircle(poseStack, bufferSource, element, size, 0.14F + height * 0.5F * i,
                            localAge, i == 1 ? -1.6F : 1.3F, alpha * DragonMath.smoothstep(open) * 0.76F);
                }
                return;
            }

            float open = age / Math.min(4.0F, duration * 0.45F);
            float size = radius * DragonMath.easeOutBack(open);
            alpha *= DragonMath.smoothstep(open);
            switch (style) {
                case DragonMagicCircleEntity.STYLE_CAST_VERTICAL, DragonMagicCircleEntity.STYLE_FORMATION_VERTICAL -> {
                    float yawDeg = entity.getCircleYaw();
                    float pitchDeg = entity.getCirclePitch();
                    if (style == DragonMagicCircleEntity.STYLE_CAST_VERTICAL && anchor != null) {
                        Vec3 aim = entity.computeFollowedAimDirection(followed, partialTick);
                        if (element == DragonMagicCircleEntity.ELEMENT_LIGHTNING && DragonBreathVfxRenderer.deferLightningCircle(
                                followed.getId(), new LightningCircle(anchor, aim, size, age, alpha))) {
                            return;
                        }
                        yawDeg = DragonMagicCircleEntity.yawFromDirection(aim);
                        pitchDeg = DragonMagicCircleEntity.pitchFromDirection(aim);
                    }
                    emitVertical(poseStack, bufferSource, element, size, age, alpha, yawDeg, pitchDeg);
                }
                case DragonMagicCircleEntity.STYLE_EXPANDING_RING ->
                        MagicMesh.emitCircle(poseStack, bufferSource, element, size, 0.12F + 0.06F * DragonMath.easeOutCubic(open),
                                age, 1.5F, alpha * DragonMath.smoothstep(1.0F - age / duration) * 0.84F);
                default -> MagicMesh.emitCircle(poseStack, bufferSource, element, size, 0.13F, age, 1.1F, alpha * 0.86F);
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static void emitVertical(PoseStack poseStack, MultiBufferSource buffers, int element,
                                     float size, float age, float alpha, float yawDeg, float pitchDeg) {
        poseStack.mulPose(Axis.YP.rotationDegrees(-yawDeg));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitchDeg + 90.0F));
        MagicMesh.emitCircle(poseStack, buffers, element, size * 0.88F, 0.0F, age, 1.65F, alpha * 0.88F);
    }

    record LightningCircle(Vec3 center, Vec3 aim, float size, float age, float alpha) {
        void render(PoseStack poseStack, MultiBufferSource.BufferSource buffers, Vec3 camPos) {
            int element = DragonMagicCircleEntity.ELEMENT_LIGHTNING;
            poseStack.pushPose();
            try {
                poseStack.translate(center.x - camPos.x, center.y - camPos.y, center.z - camPos.z);
                emitVertical(poseStack, buffers, element, size, age, alpha,
                        DragonMagicCircleEntity.yawFromDirection(aim), DragonMagicCircleEntity.pitchFromDirection(aim));
                buffers.endBatch(DraconicRenderTypes.magicCircle(MagicMesh.getCircleTexture(element, false)));
                buffers.endBatch(DraconicRenderTypes.magicCircle(MagicMesh.getCircleTexture(element, true)));
            } finally {
                poseStack.popPose();
            }
        }
    }
}
