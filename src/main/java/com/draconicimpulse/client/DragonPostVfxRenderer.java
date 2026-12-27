package com.draconicimpulse.client;

import com.draconicimpulse.DraconicImpulse;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DraconicImpulse.MODID, value = Dist.CLIENT)
public final class DragonPostVfxRenderer {
    private static final int MAX_QUEUED = 512;
    private static final List<QueuedDraw> QUEUE = new ArrayList<>(32);
    private static final Set<RenderType> USED_TYPES = new LinkedHashSet<>(16);

    @FunctionalInterface
    public interface DrawTask {
        void render(PoseStack poseStack, MultiBufferSource buffers);
    }

    private record QueuedDraw(double worldX, double worldY, double worldZ, DrawTask task) {
    }

    private DragonPostVfxRenderer() {
    }

    public static void enqueue(double worldX, double worldY, double worldZ, DrawTask task) {
        if (ShaderCompat.isRenderingShadowPass() || QUEUE.size() >= MAX_QUEUED) {
            return;
        }
        QUEUE.add(new QueuedDraw(worldX, worldY, worldZ, task));
    }

    public static void clear() {
        SpellAreaRenderer.clear();
        QUEUE.clear();
        USED_TYPES.clear();
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (ShaderCompat.isRenderingShadowPass()) {
            return;
        }
        RenderLevelStageEvent.Stage stage = event.getStage();
        if (stage == RenderLevelStageEvent.Stage.AFTER_SKY) {
            if (!QUEUE.isEmpty()) {
                QUEUE.clear();
            }
            return;
        }
        if (stage != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            clear();
            return;
        }

        SpellAreaRenderer.enqueue(mc.level, event.getPartialTick());
        if (QUEUE.isEmpty()) {
            return;
        }

        Vec3 camPos = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        USED_TYPES.clear();

        MultiBufferSource tracking = rt -> {
            USED_TYPES.add(rt);
            return bufferSource.getBuffer(rt);
        };

        RenderSystem.depthMask(false);
        try {
            for (int i = 0; i < QUEUE.size(); i++) {
                QueuedDraw draw = QUEUE.get(i);
                poseStack.pushPose();
                try {
                    poseStack.translate(draw.worldX - camPos.x, draw.worldY - camPos.y, draw.worldZ - camPos.z);
                    draw.task.render(poseStack, tracking);
                } finally {
                    poseStack.popPose();
                }
            }
            for (RenderType rt : USED_TYPES) {
                bufferSource.endBatch(rt);
            }
        } finally {
            QUEUE.clear();
            USED_TYPES.clear();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.enableCull();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }
}
