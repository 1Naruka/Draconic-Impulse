package com.draconicimpulse.client;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.DragonMath;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.joml.Matrix4f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.ref.WeakReference;
import javax.annotation.Nullable;

public final class SirenAtmosphereClient {
    private static final ResourceLocation IAF_SIREN_SHADER =
            ResourceLocation.fromNamespaceAndPath("iceandfire", "shaders/post/siren.json");
    private static final ResourceLocation SIREN_SONG_ID =
            ResourceLocation.fromNamespaceAndPath("iceandfire", "siren_song");

    private static final int RING_SEGMENTS = 48;
    private static final float MUFFLE_MIN_VOLUME = 0.22F;

    private static float vignetteAlpha = 0.0F;
    private static float prevVignetteAlpha = 0.0F;
    private static float muffleFactor = 0.0F;
    private static boolean audioDirty = false;
    private static int pulseTicks = 0;
    private static WeakReference<RegisterGuiOverlaysEvent> lastHandledOverlayEvent = new WeakReference<>(null);

    private SirenAtmosphereClient() {
    }

    public static boolean isIafSirenShader(@Nullable ResourceLocation location) {
        return IAF_SIREN_SHADER.equals(location);
    }

    public static float getSoundVolumeMultiplier(@Nullable SoundInstance sound) {
        if (muffleFactor <= 0.001F || sound == null) {
            return 1.0F;
        }
        if (isMuffleExempt(sound)) {
            return 1.0F;
        }
        return Mth.lerp(muffleFactor, 1.0F, MUFFLE_MIN_VOLUME);
    }

    public static boolean consumeAudioDirty() {
        if (!audioDirty) {
            return false;
        }
        audioDirty = false;
        return true;
    }

    private static boolean isMuffleExempt(SoundInstance sound) {
        if (sound.getSource() == SoundSource.MASTER) {
            return true;
        }
        ResourceLocation id = sound.getLocation();
        if (SIREN_SONG_ID.equals(id)) {
            return true;
        }
        return "minecraft".equals(id.getNamespace()) && id.getPath().startsWith("ui.");
    }

    private static void resetImmediate() {
        if (muffleFactor > 0.0F) {
            muffleFactor = 0.0F;
            audioDirty = true;
        }
        vignetteAlpha = 0.0F;
        prevVignetteAlpha = 0.0F;
        pulseTicks = 0;
    }

    @Nullable
    private static LivingEntity getActiveCharmingSiren(LocalPlayer player) {
        if (!player.isAlive() || player.isCreative() || player.isSpectator() || IafCompat.isWearingEarplugs(player)) {
            return null;
        }
        LivingEntity siren = IafCompat.getActiveCharmingSiren(player);
        if (siren == null || player.distanceTo(siren) > 64.0F) {
            return null;
        }
        return siren;
    }

    private static void applySmoothCameraPull(LocalPlayer player, LivingEntity siren, float ramp) {
        Vec3 eye = player.getEyePosition();
        Vec3 target = new Vec3(siren.getX(), siren.getY() + siren.getBbHeight() * 0.72D, siren.getZ());
        double dx = target.x - eye.x;
        double dy = target.y - eye.y;
        double dz = target.z - eye.z;
        double horiz = Math.hypot(dx, dz);
        if (horiz < 1.0E-4D) {
            return;
        }

        float targetYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        float targetPitch = Mth.clamp((float) -(Mth.atan2(dy, horiz) * Mth.RAD_TO_DEG), -75.0F, 75.0F);

        float yawDiff = Mth.wrapDegrees(targetYaw - player.getYRot());
        float pitchDiff = targetPitch - player.getXRot();

        float strength = 0.11F * Mth.clamp(ramp, 0.2F, 1.0F);
        float yawStep = Mth.clamp(yawDiff * strength, -5.2F, 5.2F);
        float pitchStep = Mth.clamp(pitchDiff * (strength * 0.85F), -3.2F, 3.2F);

        float nextYaw = player.getYRot() + yawStep;
        float nextPitch = Mth.clamp(player.getXRot() + pitchStep, -89.0F, 89.0F);
        player.setYRot(nextYaw);
        player.setXRot(nextPitch);
        player.yHeadRot = nextYaw;
    }

    private static void renderVignette(GuiGraphics guiGraphics, float partialTick, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.level == null) {
            return;
        }
        float raw = Mth.lerp(partialTick, prevVignetteAlpha, vignetteAlpha);
        if (raw <= 0.002F) {
            return;
        }

        float smooth = DragonMath.smoothstep(raw);
        float pulse = 0.88F + 0.12F * Mth.sin((pulseTicks + partialTick) * 0.11F);
        float eff = smooth * pulse;

        float cx = w * 0.5F;
        float cy = h * 0.5F;
        float rxIn = w * 0.34F;
        float ryIn = h * 0.34F;
        float rxMid = w * 0.52F;
        float ryMid = h * 0.52F;
        float rxOut = w * 0.78F;
        float ryOut = h * 0.78F;

        float midA = 0.18F * eff;
        float outA = 0.58F * eff;
        Matrix4f mat = guiGraphics.pose().last().pose();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        try {
            BufferBuilder buf = Tesselator.getInstance().getBuilder();
            buf.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
            for (int i = 0; i <= RING_SEGMENTS; i++) {
                float a = (float) (Mth.TWO_PI * i / RING_SEGMENTS);
                float cos = Mth.cos(a);
                float sin = Mth.sin(a);
                buf.vertex(mat, cx + cos * rxIn, cy + sin * ryIn, 0.0F).color(0.03F, 0.14F, 0.18F, 0.0F).endVertex();
                buf.vertex(mat, cx + cos * rxMid, cy + sin * ryMid, 0.0F).color(0.03F, 0.14F, 0.18F, midA).endVertex();
            }
            BufferUploader.drawWithShader(buf.end());

            buf.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
            for (int i = 0; i <= RING_SEGMENTS; i++) {
                float a = (float) (Mth.TWO_PI * i / RING_SEGMENTS);
                float cos = Mth.cos(a);
                float sin = Mth.sin(a);
                buf.vertex(mat, cx + cos * rxMid, cy + sin * ryMid, 0.0F).color(0.03F, 0.14F, 0.18F, midA).endVertex();
                buf.vertex(mat, cx + cos * rxOut, cy + sin * ryOut, 0.0F).color(0.015F, 0.075F, 0.105F, outA).endVertex();
            }
            BufferUploader.drawWithShader(buf.end());
        } finally {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
        }
    }

    public static void registerModBusListeners(IEventBus modEventBus) {
        modEventBus.addListener(SirenAtmosphereClient::onRegisterGuiOverlays);
    }

    public static void onRegisterGuiOverlays(RegisterGuiOverlaysEvent event) {
        if (lastHandledOverlayEvent.get() == event) {
            return;
        }
        lastHandledOverlayEvent = new WeakReference<>(event);
        event.registerAbove(
                VanillaGuiOverlay.VIGNETTE.id(),
                "siren_vignette",
                (gui, guiGraphics, partialTick, width, height) -> renderVignette(guiGraphics, partialTick, width, height)
        );
    }

    @Mod.EventBusSubscriber(modid = DraconicImpulse.MODID, value = Dist.CLIENT)
    public static final class ForgeBusEvents {
        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (player == null || mc.level == null) {
                resetImmediate();
                return;
            }
            if (!player.isAlive()) {
                resetImmediate();
                return;
            }

            prevVignetteAlpha = vignetteAlpha;
            LivingEntity siren = getActiveCharmingSiren(player);
            float prevMuffle = muffleFactor;

            if (siren != null) {
                pulseTicks++;
                vignetteAlpha = Mth.clamp(vignetteAlpha + 0.045F, 0.0F, 1.0F);
                muffleFactor = Mth.clamp(muffleFactor + 0.06F, 0.0F, 1.0F);
                if (!mc.isPaused()) {
                    applySmoothCameraPull(player, siren, vignetteAlpha);
                }
            } else {
                vignetteAlpha = Mth.clamp(vignetteAlpha - 0.06F, 0.0F, 1.0F);
                if (muffleFactor > 0.0F) {
                    muffleFactor = 0.0F;
                }
                if (vignetteAlpha <= 0.0F) {
                    pulseTicks = 0;
                }
            }

            if (Math.abs(muffleFactor - prevMuffle) > 1.0E-4F) {
                audioDirty = true;
            }
        }

        @SubscribeEvent
        public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
            resetImmediate();
        }

        @SubscribeEvent
        public static void onRespawn(ClientPlayerNetworkEvent.Clone event) {
            resetImmediate();
        }
    }
}
