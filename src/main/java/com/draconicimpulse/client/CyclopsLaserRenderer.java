package com.draconicimpulse.client;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.CyclopsEyeLaser;
import com.draconicimpulse.entity.CyclopsLaserAccess;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DraconicImpulse.MODID, value = Dist.CLIENT)
public final class CyclopsLaserRenderer {
    private static final ResourceLocation TEX_LASER =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "textures/misc/cyclops_laser.png");
    private static final ResourceLocation TEX_RING =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "textures/misc/magic/ring_shockwave.png");

    private static final float SHADER_BLOOM = 0.44F;

    private CyclopsLaserRenderer() {
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        if (ShaderCompat.isRenderingShadowPass()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }

        Camera camera = event.getCamera();
        Vec3 camPos = camera.getPosition();
        float partialTick = event.getPartialTick();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();

        boolean drewBeam = false;
        boolean drewFlare = false;
        RenderType beamType = DraconicRenderTypes.emissiveVfx(TEX_LASER);
        RenderType flareType = DraconicRenderTypes.emissiveVfx(TEX_RING);

        for (Entity entity : mc.level.entitiesForRendering()) {
            Mob cyclops = IafCompat.asCyclops(entity);
            if (cyclops == null || !cyclops.isAlive()) {
                continue;
            }
            if (!(cyclops instanceof CyclopsLaserAccess access)) {
                continue;
            }
            int state = access.draconicimpulse$getLaserState();
            if (state == CyclopsEyeLaser.STATE_IDLE) {
                continue;
            }

            Vec3 origin = CyclopsEyeLaser.getEyeOrigin(cyclops, partialTick);
            float progress = access.draconicimpulse$getLaserProgress(partialTick);
            float time = cyclops.tickCount + partialTick;

            if (state == CyclopsEyeLaser.STATE_CHARGING) {
                float pulse = 0.20F + 0.52F * progress + 0.06F * Mth.sin(time * 1.4F);
                drawBillboard(poseStack, buffers.getBuffer(flareType), camera, origin, camPos,
                        pulse, 1.0F, 0.45F + 0.45F * progress, 0.12F + 0.25F * progress,
                        0.40F + 0.55F * progress, time * 8.0F);
                drawBillboard(poseStack, buffers.getBuffer(flareType), camera, origin, camPos,
                        pulse * 0.45F, 1.0F, 0.96F, 0.78F, 0.55F + 0.45F * progress, -time * 12.0F);
                drewFlare = true;
            } else if (state == CyclopsEyeLaser.STATE_FIRING) {
                Vec3 end = access.draconicimpulse$getLaserEnd(partialTick);
                if (end.distanceToSqr(origin) < 0.04D) {
                    continue;
                }
                float fadeOut = progress > 0.85F ? Mth.clamp((1.0F - progress) / 0.15F, 0.0F, 1.0F) : 1.0F;
                float pulse = 1.0F + 0.08F * Mth.sin(time * 1.8F);

                drawSquareBeam(poseStack, buffers.getBuffer(beamType), origin, end, camPos,
                        0.15F * pulse, time, 1.0F, 0.96F, 0.82F, 0.95F * fadeOut, 0.0F);
                drawSquareBeam(poseStack, buffers.getBuffer(beamType), origin, end, camPos,
                        0.32F * pulse, time * 1.25F, 1.0F, 0.36F, 0.08F, 0.62F * fadeOut, 45.0F);
                drewBeam = true;

                drawBillboard(poseStack, buffers.getBuffer(flareType), camera, origin, camPos,
                        0.62F * pulse, 1.0F, 0.80F, 0.35F, 0.85F * fadeOut, time * 10.0F);
                drawBillboard(poseStack, buffers.getBuffer(flareType), camera, end, camPos,
                        0.82F * pulse, 1.0F, 0.45F, 0.10F, 0.82F * fadeOut, -time * 9.0F);
                drewFlare = true;
            }
        }

        if (drewBeam) {
            buffers.endBatch(beamType);
        }
        if (drewFlare) {
            buffers.endBatch(flareType);
        }
    }

    private static void drawSquareBeam(
            PoseStack poseStack,
            VertexConsumer buf,
            Vec3 start,
            Vec3 end,
            Vec3 camPos,
            float halfWidth,
            float time,
            float r, float g, float b, float a,
            float rollOffsetDeg
    ) {
        Vec3 delta = end.subtract(start);
        float length = (float) delta.length();
        if (length < 0.05F) {
            return;
        }
        Vec3 dir = delta.scale(1.0D / length);
        float yawDeg = (float) (Math.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG);
        float horiz = Mth.sqrt((float) (dir.x * dir.x + dir.z * dir.z));
        float pitchDeg = (float) (-Math.atan2(dir.y, horiz) * Mth.RAD_TO_DEG);

        poseStack.pushPose();
        try {
            poseStack.translate(start.x - camPos.x, start.y - camPos.y, start.z - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(-yawDeg));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitchDeg));
            poseStack.mulPose(Axis.ZP.rotationDegrees(rollOffsetDeg + time * 4.5F));

            Matrix4f mat = poseStack.last().pose();
            Matrix3f norm = poseStack.last().normal();

            float vScroll = -time * 0.22F;
            float vEnd = vScroll + length * 0.65F;

            emitQuad(buf, mat, norm, -halfWidth, -halfWidth, 0, halfWidth, -halfWidth, 0,
                    halfWidth, -halfWidth, length, -halfWidth, -halfWidth, length,
                    0, -1, 0, r, g, b, a, vScroll, vEnd);
            emitQuad(buf, mat, norm, -halfWidth, halfWidth, length, halfWidth, halfWidth, length,
                    halfWidth, halfWidth, 0, -halfWidth, halfWidth, 0,
                    0, 1, 0, r, g, b, a, vEnd, vScroll);
            emitQuad(buf, mat, norm, halfWidth, -halfWidth, 0, halfWidth, halfWidth, 0,
                    halfWidth, halfWidth, length, halfWidth, -halfWidth, length,
                    1, 0, 0, r, g, b, a, vScroll, vEnd);
            emitQuad(buf, mat, norm, -halfWidth, -halfWidth, length, -halfWidth, halfWidth, length,
                    -halfWidth, halfWidth, 0, -halfWidth, -halfWidth, 0,
                    -1, 0, 0, r, g, b, a, vEnd, vScroll);
        } finally {
            poseStack.popPose();
        }
    }

    private static void emitQuad(
            VertexConsumer buf, Matrix4f mat, Matrix3f norm,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float nx, float ny, float nz,
            float r, float g, float b, float a,
            float v0, float v1
    ) {
        DraconicRenderTypes.emitVfxVertex(buf, mat, norm, x0, y0, z0, r, g, b, a, 0.0F, v0, nx, ny, nz, SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, norm, x1, y1, z1, r, g, b, a, 1.0F, v0, nx, ny, nz, SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, norm, x2, y2, z2, r, g, b, a, 1.0F, v1, nx, ny, nz, SHADER_BLOOM);
        DraconicRenderTypes.emitVfxVertex(buf, mat, norm, x3, y3, z3, r, g, b, a, 0.0F, v1, nx, ny, nz, SHADER_BLOOM);
    }

    private static void drawBillboard(
            PoseStack poseStack,
            VertexConsumer buf,
            Camera camera,
            Vec3 worldPos,
            Vec3 camPos,
            float radius,
            float r, float g, float b, float a,
            float spinDeg
    ) {
        poseStack.pushPose();
        try {
            poseStack.translate(worldPos.x - camPos.x, worldPos.y - camPos.y, worldPos.z - camPos.z);
            poseStack.mulPose(new Quaternionf(camera.rotation()));
            poseStack.mulPose(Axis.ZP.rotationDegrees(spinDeg));

            Matrix4f mat = poseStack.last().pose();
            Matrix3f norm = poseStack.last().normal();
            DraconicRenderTypes.emitVfxVertex(buf, mat, norm, -radius, -radius, 0, r, g, b, a, 0, 0, 0, 0, 1, SHADER_BLOOM);
            DraconicRenderTypes.emitVfxVertex(buf, mat, norm, radius, -radius, 0, r, g, b, a, 1, 0, 0, 0, 1, SHADER_BLOOM);
            DraconicRenderTypes.emitVfxVertex(buf, mat, norm, radius, radius, 0, r, g, b, a, 1, 1, 0, 0, 1, SHADER_BLOOM);
            DraconicRenderTypes.emitVfxVertex(buf, mat, norm, -radius, radius, 0, r, g, b, a, 0, 1, 0, 0, 1, SHADER_BLOOM);
        } finally {
            poseStack.popPose();
        }
    }
}
