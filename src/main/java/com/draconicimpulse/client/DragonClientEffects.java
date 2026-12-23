package com.draconicimpulse.client;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.DragonKind;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.DragonMath;
import com.draconicimpulse.entity.DragonMomentumAccess;
import com.draconicimpulse.entity.DragonPlatform;
import com.draconicimpulse.entity.DragonRescueAccess;
import com.draconicimpulse.entity.DragonRollAccess;
import com.draconicimpulse.entity.DragonSeats;
import com.draconicimpulse.entity.LightMountFlightAccess;
import com.draconicimpulse.entity.LightMounts;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RenderBlockScreenEffectEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import javax.annotation.Nullable;

public final class DragonClientEffects {
    private static final ResourceLocation SOUND_FIRE_BREATH = ResourceLocation.fromNamespaceAndPath("iceandfire", "firedragon_breath");
    private static final ResourceLocation SOUND_ICE_BREATH = ResourceLocation.fromNamespaceAndPath("iceandfire", "icedragon_breath");
    private static final ResourceLocation SOUND_LIGHTNING_BREATH = ResourceLocation.fromNamespaceAndPath("iceandfire", "lightningdragon_breath");
    private static final float WILD_BREATH_OPENAL_VOLUME = 2.25F;
    private static final double WILD_BREATH_MAX_DIST = 36.0D;
    private static final double WILD_BREATH_MAX_DIST_SQR = WILD_BREATH_MAX_DIST * WILD_BREATH_MAX_DIST;
    private static final float WILD_BREATH_BASE_GAIN = 0.56F;

    private static final Map<Integer, WildDragonBreathSound> WILD_BREATH_SOUNDS = new HashMap<>();
    private static DragonWindSoundInstance windSound = null;
    private static DragonWaterWakeSoundInstance waterWakeSound = null;
    private static DragonWaterWakeSoundInstance waterWakeWindSound = null;
    private static int waterSprayCooldown = 0;
    private static boolean wasHoldingForward = false;
    private static boolean wasRidingDragon = false;
    private static boolean renderingScreen = false;
    private static int inventoryEntityRenderDepth = 0;
    private static ClientLevel lastLevel = null;

    public static boolean isRenderingScreen() {
        return renderingScreen;
    }

    public static void beginInventoryEntityRender() {
        inventoryEntityRenderDepth++;
    }

    public static void endInventoryEntityRender() {
        if (inventoryEntityRenderDepth > 0) {
            inventoryEntityRenderDepth--;
        }
    }

    public static boolean isRenderingInventoryEntity() {
        return inventoryEntityRenderDepth > 0;
    }

    private DragonClientEffects() {
    }

    private static TamableAnimal getRiddenDragon() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null
                && IafCompat.asDragonObj(mc.player.getVehicle()) instanceof TamableAnimal dragon
                && DragonSeats.isPlayerSeatPassenger(dragon, mc.player)) {
            return dragon;
        }
        return null;
    }

    public static SoundInstance adjustOccupiedDragonSound(SoundInstance sound) {
        if (sound == null
                || sound.isRelative()
                || sound.getAttenuation() != SoundInstance.Attenuation.LINEAR
                || sound instanceof TickableSoundInstance) {
            return sound;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.gameRenderer == null) {
            return sound;
        }
        TamableAnimal dragon = IafCompat.asDragon(mc.player.getVehicle());
        if (dragon == null && !mc.player.isPassenger()) {
            dragon = DragonPlatform.findSupportingDragon(mc.player);
        }
        if (dragon == null || !isDragonAudio(sound.getLocation())) {
            return sound;
        }
        double sx = sound.getX();
        double sy = sound.getY();
        double sz = sound.getZ();
        float scale = Math.max(0.5F, IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0F);
        double pad = Mth.clamp(scale * 1.4D, 2.5D, 8.0D);
        boolean nearDragon = dragon.getBoundingBox().inflate(pad).contains(sx, sy, sz);
        if (!nearDragon) {
            Vec3 head = IafCompat.dragon(dragon).iaf$getHeadPosition();
            double headReach = pad + 2.5D;
            nearDragon = head != null && head.distanceToSqr(sx, sy, sz) <= headReach * headReach;
        }
        if (!nearDragon) {
            return sound;
        }
        Vec3 camPos = mc.gameRenderer.getMainCamera().getPosition();
        Vec3 playerEye = mc.player.getEyePosition();
        Vec3 rel = new Vec3(sx - playerEye.x, sy - playerEye.y, sz - playerEye.z);
        double relLen = rel.length();
        if (relLen > 3.0D) {
            rel = rel.scale(3.0D / relLen);
        }
        Vec3 adjusted = camPos.add(rel);
        if (camPos.distanceToSqr(sx, sy, sz) <= camPos.distanceToSqr(adjusted) + 0.25D) {
            return sound;
        }
        return new LocalDragonSound(sound, adjusted.x, adjusted.y, adjusted.z);
    }

    private static boolean isDragonAudio(ResourceLocation id) {
        String ns = id.getNamespace();
        if ("iceandfire".equals(ns)) {
            return true;
        }
        if (!"minecraft".equals(ns)) {
            return false;
        }
        String path = id.getPath();
        return path.equals("entity.ravager.step")
                || path.equals("entity.warden.step")
                || path.equals("entity.ender_dragon.flap")
                || path.equals("entity.ender_dragon.growl")
                || path.equals("entity.generic.big_fall")
                || path.equals("entity.generic.explode")
                || path.equals("entity.iron_golem.hurt")
                || path.equals("entity.generic.eat")
                || path.equals("entity.generic.splash")
                || (path.startsWith("block.") && path.endsWith(".step"));
    }

    private static final class LocalDragonSound implements SoundInstance {
        private final SoundInstance delegate;
        private final double x;
        private final double y;
        private final double z;

        private LocalDragonSound(SoundInstance delegate, double x, double y, double z) {
            this.delegate = delegate;
            this.x = x;
            this.y = y;
            this.z = z;
        }

        @Override public ResourceLocation getLocation() { return this.delegate.getLocation(); }
        @Override @Nullable public WeighedSoundEvents resolve(SoundManager manager) { return this.delegate.resolve(manager); }
        @Override public Sound getSound() { return this.delegate.getSound(); }
        @Override public SoundSource getSource() { return this.delegate.getSource(); }
        @Override public boolean isLooping() { return this.delegate.isLooping(); }
        @Override public boolean isRelative() { return this.delegate.isRelative(); }
        @Override public int getDelay() { return this.delegate.getDelay(); }
        @Override public float getVolume() { return this.delegate.getVolume(); }
        @Override public float getPitch() { return this.delegate.getPitch(); }
        @Override public double getX() { return this.x; }
        @Override public double getY() { return this.y; }
        @Override public double getZ() { return this.z; }
        @Override public Attenuation getAttenuation() { return this.delegate.getAttenuation(); }
        @Override public boolean canStartSilent() { return this.delegate.canStartSilent(); }
        @Override public boolean canPlaySound() { return this.delegate.canPlaySound(); }
        @Override public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers, Sound sound, boolean looping) {
            return this.delegate.getStream(buffers, sound, looping);
        }
    }

    public static float getBreathSoundVolumeMultiplier(@Nullable SoundInstance sound) {
        if (sound instanceof WildDragonBreathSound wild) {
            return wild.getGainMultiplier();
        }
        return 1.0F;
    }

    public static void beginWildBreathAudioTick() {
        for (WildDragonBreathSound sound : WILD_BREATH_SOUNDS.values()) {
            sound.activeThisTick = false;
        }
    }

    public static void trackWildDragonBreath(TamableAnimal dragon, DragonKind kind, Vec3 mouthPos, Vec3 camPos) {
        if (mouthPos.distanceToSqr(camPos) >= WILD_BREATH_MAX_DIST_SQR) {
            return;
        }
        int id = dragon.getId();
        WildDragonBreathSound existing = WILD_BREATH_SOUNDS.get(id);
        if (existing == null || existing.isStopped() || existing.kind != kind) {
            if (existing != null && !existing.isStopped()) {
                existing.forceStop();
            }
            SoundEvent event = resolveWildBreathSoundEvent(kind);
            if (event == null) {
                return;
            }
            existing = new WildDragonBreathSound(id, kind, event, mouthPos);
            WILD_BREATH_SOUNDS.put(id, existing);
            Minecraft.getInstance().getSoundManager().play(existing);
        }
        existing.refresh(mouthPos);
    }

    public static void finishWildBreathAudioTick(Minecraft mc) {
        if (WILD_BREATH_SOUNDS.isEmpty()) {
            return;
        }
        int activeCount = 0;
        for (WildDragonBreathSound sound : WILD_BREATH_SOUNDS.values()) {
            if (sound.activeThisTick && !sound.isStopped()) {
                activeCount++;
            }
        }
        float overlapScale = activeCount > 1 ? (1.0F / Mth.sqrt(activeCount)) : 1.0F;
        Iterator<WildDragonBreathSound> it = WILD_BREATH_SOUNDS.values().iterator();
        while (it.hasNext()) {
            WildDragonBreathSound sound = it.next();
            if (sound.isStopped()) {
                it.remove();
                continue;
            }
            if (!sound.activeThisTick) {
                Entity entity = mc.level != null ? mc.level.getEntity(sound.dragonId) : null;
                if (!(entity instanceof TamableAnimal dragon)
                        || !dragon.isAlive()
                        || dragon.isRemoved()
                        || !IafCompat.isDragon(dragon)
                        || IafCompat.dragon(dragon).iaf$isModelDead()
                        || DragonSeats.isOwnerPiloting(dragon)) {
                    sound.forceStop();
                    it.remove();
                } else {
                    sound.markInactive();
                }
            } else {
                sound.setOverlapScale(overlapScale);
            }
        }
    }

    public static void stopWildBreathSounds() {
        for (WildDragonBreathSound sound : WILD_BREATH_SOUNDS.values()) {
            sound.forceStop();
        }
        WILD_BREATH_SOUNDS.clear();
    }

    @Nullable
    private static SoundEvent resolveWildBreathSoundEvent(DragonKind kind) {
        ResourceLocation id = switch (kind) {
            case ICE -> SOUND_ICE_BREATH;
            case LIGHTNING -> SOUND_LIGHTNING_BREATH;
            case FIRE -> SOUND_FIRE_BREATH;
        };
        return ForgeRegistries.SOUND_EVENTS.getValue(id);
    }

    private static final class WildDragonBreathSound extends AbstractTickableSoundInstance {
        final int dragonId;
        final DragonKind kind;
        boolean activeThisTick;
        private boolean active;
        private float fade;
        private float overlapScale = 1.0F;
        private float gainMult;

        private WildDragonBreathSound(int dragonId, DragonKind kind, SoundEvent sound, Vec3 mouthPos) {
            super(sound, SoundSource.HOSTILE, RandomSource.create());
            this.dragonId = dragonId;
            this.kind = kind;
            this.looping = true;
            this.delay = 0;
            this.relative = false;
            this.attenuation = Attenuation.LINEAR;
            // Fixed volume sets OpenAL linear attenuation max distance to 36 blocks.
            this.volume = WILD_BREATH_OPENAL_VOLUME;
            this.pitch = 1.0F;
            this.x = mouthPos.x;
            this.y = mouthPos.y;
            this.z = mouthPos.z;
            this.activeThisTick = true;
            this.active = true;
            this.fade = 0.25F;
            this.gainMult = 0.08F;
        }

        void refresh(Vec3 mouthPos) {
            this.x = mouthPos.x;
            this.y = mouthPos.y;
            this.z = mouthPos.z;
            this.activeThisTick = true;
            this.active = true;
        }

        void markInactive() {
            this.active = false;
        }

        void setOverlapScale(float scale) {
            this.overlapScale = scale;
        }

        float getGainMultiplier() {
            return this.gainMult;
        }

        void forceStop() {
            this.active = false;
            this.activeThisTick = false;
            this.fade = 0.0F;
            this.gainMult = 0.0F;
            this.volume = 0.0F;
            this.stop();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null) {
                forceStop();
                return;
            }
            if (mc.isPaused()) {
                return;
            }
            if (this.active) {
                this.fade = Math.min(1.0F, this.fade + 0.34F);
            } else {
                this.fade = Math.max(0.0F, this.fade - 0.34F);
                if (this.fade <= 0.01F) {
                    forceStop();
                    return;
                }
            }
            Vec3 camPos = mc.gameRenderer != null
                    ? mc.gameRenderer.getMainCamera().getPosition()
                    : mc.player.getEyePosition();
            double dist = Math.sqrt(camPos.distanceToSqr(this.x, this.y, this.z));
            if (dist >= WILD_BREATH_MAX_DIST) {
                this.gainMult = 0.0F;
                if (!this.active) {
                    forceStop();
                }
                return;
            }
            float prox = 1.0F - (float) (dist / WILD_BREATH_MAX_DIST);
            float distAtten = Mth.lerp(DragonMath.smoothstep(prox), 0.42F, 1.0F);
            this.gainMult = Mth.clamp(WILD_BREATH_BASE_GAIN * distAtten * this.fade * this.overlapScale, 0.0F, WILD_BREATH_BASE_GAIN);
        }
    }

    private static LivingEntity getRiddenLightMount() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null
                && mc.player.getVehicle() instanceof LivingEntity mount
                && LightMounts.isControlledLightMount(mount)) {
            return mount;
        }
        return null;
    }

    private static boolean isLocalController(Minecraft mc, TamableAnimal dragon) {
        return mc.player != null && DragonSeats.isControllingPilot(dragon, mc.player);
    }

    private static void stopWindSound() {
        if (windSound != null) {
            windSound.forceStop();
            windSound = null;
        }
    }

    private static void stopWaterWakeSounds() {
        if (waterWakeSound != null) {
            waterWakeSound.forceStop();
            waterWakeSound = null;
        }
        if (waterWakeWindSound != null) {
            waterWakeWindSound.forceStop();
            waterWakeWindSound = null;
        }
        waterSprayCooldown = 0;
    }

    private static void tryToggleAerialSprint(Minecraft mc) {
        if (mc.player == null || mc.screen != null || mc.isPaused()) {
            return;
        }
        TamableAnimal dragon = getRiddenDragon();
        if (!(dragon instanceof DragonMomentumAccess momentum) || !isLocalController(mc, dragon)) {
            return;
        }
        boolean airborne = (IafCompat.dragon(dragon).iaf$isFlying() || IafCompat.dragon(dragon).iaf$isHovering())
                && !dragon.onGround()
                && !dragon.isInWater()
                && !dragon.isInLava()
                && !IafCompat.dragon(dragon).iaf$isModelDead();
        if (!airborne) {
            momentum.draconicimpulse$setAerialSprinting(false);
            return;
        }

        if (momentum.draconicimpulse$isAerialSprinting()) {
            momentum.draconicimpulse$setAerialSprinting(false);
        } else {
            boolean movingForward = mc.player.zza > 0.05F || mc.options.keyUp.isDown();
            if (movingForward) {
                momentum.draconicimpulse$setAerialSprinting(true);
                dragon.level().playLocalSound(dragon.getX(), dragon.getY(), dragon.getZ(),
                        SoundEvents.ENDER_DRAGON_FLAP, SoundSource.NEUTRAL, 0.90F, 1.38F, false);
            }
        }
    }

    private static void tryTriggerBarrelRoll(Minecraft mc) {
        if (mc.player == null || mc.screen != null || mc.isPaused()) {
            return;
        }
        TamableAnimal dragon = getRiddenDragon();
        if (dragon instanceof DragonRollAccess roll && isLocalController(mc, dragon)) {
            int dir = 1;
            if (mc.options.keyLeft.isDown() && !mc.options.keyRight.isDown()) {
                dir = -1;
            }
            roll.draconicimpulse$tryStartBarrelRoll(dir);
        }
    }

    public static boolean isRidingAirborneDragon() {
        TamableAnimal dragon = getRiddenDragon();
        if (dragon == null || !dragon.isAlive() || dragon.isRemoved() || dragon.onGround()
                || dragon.isInWater() || dragon.isInLava() || dragon.isOrderedToSit()) {
            return false;
        }
        var iaf = IafCompat.dragon(dragon);
        return !iaf.iaf$isModelDead() && !iaf.iaf$isSleeping() && (iaf.iaf$isFlying() || iaf.iaf$isHovering());
    }

    public static float getCurrentIntensity(float partialTicks) {
        TamableAnimal dragon = getRiddenDragon();
        float intensity = 0.0F;
        if (dragon instanceof DragonMomentumAccess access) {
            intensity = Mth.clamp(access.draconicimpulse$getInterpolatedSpeedIntensity(partialTicks), 0.0F, 1.0F);
        }
        if (dragon instanceof DragonRescueAccess rescue && rescue.draconicimpulse$isRescueCatchActive()) {
            float burst = rescue.draconicimpulse$getInterpolatedRescueWindBurst(partialTicks);
            intensity = Math.max(intensity, burst * 0.78F);
        }
        return intensity;
    }

    @Mod.EventBusSubscriber(modid = DraconicImpulse.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBusEvents {
        @SubscribeEvent
        public static void onRegisterGuiOverlays(RegisterGuiOverlaysEvent event) {
            event.registerAbove(VanillaGuiOverlay.VIGNETTE.id(), "speed_lines",
                    (gui, guiGraphics, partialTick, width, height) ->
                            renderSpeedLines(guiGraphics, partialTick, width, height));
        }
    }

    private static void renderSpeedLines(GuiGraphics guiGraphics, float partialTick, int w, int h) {
        if (!DraconicImpulseConfig.isSpeedLinesEnabled()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.screen != null || mc.options.getCameraType() != CameraType.FIRST_PERSON) {
            return;
        }
        float intensity = getCurrentIntensity(partialTick);
        if (intensity <= 0.10F) {
            return;
        }
        float s = Mth.clamp((intensity - 0.10F) / 0.90F, 0.0F, 1.0F);
        float easedS = s * s * (3.0F - 2.0F * s);
        float cx = w * 0.5F;
        float cy = h * 0.5F;
        float maxR = Mth.sqrt(cx * cx + cy * cy);

        int count = 14 + (int) (easedS * 38);
        double time = mc.level != null ? mc.level.getGameTime() + partialTick : 0.0D;
        float rate = 1.1F + 1.9F * easedS;

        guiGraphics.flush();

        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        if (buf.building()) {
            return;
        }

        Matrix4f poseMatrix = guiGraphics.pose().last().pose();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        try {
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

            for (int i = 0; i < count; i++) {
                float h1 = hash(i * 7 + 1);
                float h2 = hash(i * 13 + 5);
                float h3 = hash(i * 29 + 11);
                float cycle = (float) (time * 0.055D * rate * (0.72F + h3 * 0.58F) + h2);
                int cycleIndex = Mth.floor(cycle);
                float phase = cycle - cycleIndex;
                float angle = hash(i * 3 + cycleIndex * 101) * Mth.TWO_PI;
                float cosA = Mth.cos(angle);
                float sinA = Mth.sin(angle);

                float inner = maxR * (0.50F + 0.28F * phase);
                float length = maxR * (0.18F + 0.28F * easedS) * (0.62F + h1 * 0.76F);
                float outer = Math.min(maxR * 1.18F, inner + length);
                float fade = Mth.sin(phase * Mth.PI);
                float alpha = Mth.clamp(0.58F * easedS * fade, 0.0F, 0.68F);
                if (alpha < 0.008F) {
                    continue;
                }
                float halfWidth = 0.85F + 1.15F * h1 + 1.15F * easedS;

                float ix = cx + cosA * inner;
                float iy = cy + sinA * inner;
                float ox = cx + cosA * outer;
                float oy = cy + sinA * outer;
                float px = -sinA * halfWidth;
                float py = cosA * halfWidth;
                float tipPx = px * 0.12F;
                float tipPy = py * 0.12F;

                buf.vertex(poseMatrix, ix + tipPx, iy + tipPy, 0.0F).color(0.92F, 0.97F, 1.0F, 0.0F).endVertex();
                buf.vertex(poseMatrix, ix - tipPx, iy - tipPy, 0.0F).color(0.92F, 0.97F, 1.0F, 0.0F).endVertex();
                buf.vertex(poseMatrix, ox - px, oy - py, 0.0F).color(1.0F, 1.0F, 1.0F, alpha).endVertex();
                buf.vertex(poseMatrix, ox + px, oy + py, 0.0F).color(1.0F, 1.0F, 1.0F, alpha).endVertex();
            }

            BufferBuilder.RenderedBuffer rendered = buf.endOrDiscardIfEmpty();
            if (rendered != null) {
                BufferUploader.drawWithShader(rendered);
            }
        } finally {
            if (buf.building()) {
                buf.endOrDiscardIfEmpty();
            }
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
        }
    }

    private static float hash(int n) {
        int x = n * 374761393 + 668265263;
        x = (x ^ (x >>> 13)) * 1274126177;
        x = x ^ (x >>> 16);
        return (x & 0xFFFF) / 65535.0F;
    }

    @Mod.EventBusSubscriber(modid = DraconicImpulse.MODID, value = Dist.CLIENT)
    public static final class ForgeBusEvents {
        @SubscribeEvent
        public static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
            stopWindSound();
            stopWaterWakeSounds();
            stopWildBreathSounds();
            DragonCameraDynamics.reset();
            wasHoldingForward = false;
            wasRidingDragon = false;
        }

        @SubscribeEvent
        public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
            stopWindSound();
            stopWaterWakeSounds();
            stopWildBreathSounds();
            DragonCameraDynamics.reset();
            DownwashFX.clear();
            DraconicImpulseConfig.clearSyncedServerConfig();
            wasHoldingForward = false;
            wasRidingDragon = false;
            renderingScreen = false;
            inventoryEntityRenderDepth = 0;
            lastLevel = null;
        }

        @SubscribeEvent
        public static void onPlayerClone(ClientPlayerNetworkEvent.Clone event) {
            stopWindSound();
            stopWaterWakeSounds();
            stopWildBreathSounds();
            DragonCameraDynamics.reset();
            wasHoldingForward = false;
            wasRidingDragon = false;
        }

        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public static void onScreenRenderPre(ScreenEvent.Render.Pre event) {
            renderingScreen = true;
        }

        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void onScreenRenderPost(ScreenEvent.Render.Post event) {
            renderingScreen = false;
        }

        @SubscribeEvent
        public static void onRenderBlockOverlay(RenderBlockScreenEffectEvent event) {
            if (event.getOverlayType() != RenderBlockScreenEffectEvent.OverlayType.FIRE) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null
                    && IafCompat.asDragonObj(mc.player.getVehicle()) instanceof TamableAnimal dragon
                    && DragonSeats.isPlayerSeatPassenger(dragon, mc.player)
                    && !IafCompat.dragon(dragon).iaf$isModelDead()
                    && IafCompat.dragon(dragon).iaf$getDragonKind() == DragonKind.FIRE) {
                event.setCanceled(true);
            }
        }

        @SubscribeEvent
        public static void onKeyInput(InputEvent.Key event) {
            if (event.getAction() != GLFW.GLFW_PRESS) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen != null || mc.isPaused()) {
                return;
            }
            if (mc.options.keySprint.matches(event.getKey(), event.getScanCode())) {
                tryToggleAerialSprint(mc);
            }
            if (DragonKeybinds.BARREL_ROLL_KEY.matches(event.getKey(), event.getScanCode())) {
                tryTriggerBarrelRoll(mc);
            }
        }

        @SubscribeEvent
        public static void onMouseButton(InputEvent.MouseButton.Post event) {
            if (event.getAction() != GLFW.GLFW_PRESS) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen != null || mc.isPaused()) {
                return;
            }
            if (mc.options.keySprint.matchesMouse(event.getButton())) {
                tryToggleAerialSprint(mc);
            }
            if (DragonKeybinds.BARREL_ROLL_KEY.matchesMouse(event.getButton())) {
                tryTriggerBarrelRoll(mc);
            }
        }

        @SubscribeEvent
        public static void onComputeFov(ComputeFovModifierEvent event) {
            Minecraft mc = Minecraft.getInstance();
            if (event.getPlayer() != mc.player) {
                return;
            }
            float partialTick = mc.getPartialTick();
            float fovBonus = Math.max(
                    DragonCameraDynamics.getInterpolatedFovBonus(partialTick),
                    DragonCameraDynamics.getInterpolatedLightFovBonus(partialTick)
            );
            if (fovBonus > 0.002F) {
                event.setNewFovModifier(event.getNewFovModifier() * (1.0F + fovBonus));
            }
        }

        @SubscribeEvent
        public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || !mc.player.isAlive() || mc.player.isDeadOrDying()) {
                DragonCameraDynamics.resetShakes();
                return;
            }
            if (mc.isPaused() || event.getCamera().getEntity() != mc.player) {
                return;
            }

            if (event.getCamera() instanceof DragonCameraAccess access && access.draconicimpulse$isUsingQuaternionCamera()) {
                return;
            }

            float partialTick = Mth.clamp((float) event.getPartialTick(), 0.0F, 1.0F);
            float rollIntensity = DraconicImpulseConfig.getCameraRollIntensity();
            boolean screenshake = DraconicImpulseConfig.isScreenshakeEnabled();

            float landingShake = (screenshake && DraconicImpulseConfig.isHeavyLandingShockwaveEnabled())
                    ? DragonCameraDynamics.getInterpolatedLandingShake(partialTick)
                    : 0.0F;
            float ultShake = screenshake
                    ? DragonCameraDynamics.getInterpolatedUltimateShake(partialTick)
                    : 0.0F;

            float lightRollDelta = 0.0F;
            LivingEntity lightMount = getRiddenLightMount();
            if (lightMount instanceof LightMountFlightAccess flight && DraconicImpulseConfig.isLightMountFlightEffectsEnabled()) {
                float bank = flight.draconicimpulse$getBankAngle(partialTick);
                boolean firstPerson = mc.options.getCameraType().isFirstPerson();
                float reverseSign = mc.options.getCameraType() == net.minecraft.client.CameraType.THIRD_PERSON_FRONT ? -1.0F : 1.0F;
                float mult = firstPerson ? 0.42F : (0.24F * reverseSign);
                lightRollDelta = bank * mult * rollIntensity;
            }

            if (landingShake <= DragonCameraDynamics.SHAKE_EPSILON
                    && ultShake <= DragonCameraDynamics.SHAKE_EPSILON
                    && Math.abs(lightRollDelta) <= 0.01F) {
                return;
            }

            float pitchDelta = 0.0F;
            float yawDelta = 0.0F;
            float rollDelta = Float.isFinite(lightRollDelta) ? lightRollDelta : 0.0F;

            if (landingShake > DragonCameraDynamics.SHAKE_EPSILON) {
                float time = DragonCameraDynamics.getLandingShakeTick() + partialTick;
                float amp = landingShake * 2.8F * DragonCameraDynamics.DRAGON_SHAKE_SCALE;
                pitchDelta += Mth.sin(time * 3.9F) * amp * 0.85F;
                yawDelta += Mth.cos(time * 3.1F + 0.8F) * amp * 0.50F;
                rollDelta += Mth.sin(time * 4.7F + 1.4F) * amp * rollIntensity;
            }

            if (ultShake > DragonCameraDynamics.SHAKE_EPSILON) {
                float time = DragonCameraDynamics.getUltimateShakeTick() + partialTick;
                float amp = ultShake * 2.6F * DragonCameraDynamics.DRAGON_SHAKE_SCALE;
                pitchDelta += Mth.sin(time * 3.4F) * amp * 0.90F;
                yawDelta += Mth.cos(time * 2.8F + 1.1F) * amp * 0.60F;
                rollDelta += Mth.sin(time * 4.1F + 0.5F) * amp * 0.95F * rollIntensity;
            }

            if (!Float.isFinite(pitchDelta) || !Float.isFinite(yawDelta) || !Float.isFinite(rollDelta)) {
                DragonCameraDynamics.resetShakes();
                return;
            }

            event.setPitch(Mth.clamp(event.getPitch() + pitchDelta, -89.0F, 89.0F));
            event.setYaw(event.getYaw() + yawDelta);
            event.setRoll(event.getRoll() + rollDelta);
        }

        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) {
                stopWindSound();
                stopWaterWakeSounds();
                stopWildBreathSounds();
                DragonCameraDynamics.reset();
                wasHoldingForward = false;
                wasRidingDragon = false;
                lastLevel = null;
                return;
            }
            if (mc.level != lastLevel) {
                lastLevel = mc.level;
                stopWindSound();
                stopWaterWakeSounds();
                stopWildBreathSounds();
                DragonCameraDynamics.reset();
                wasHoldingForward = false;
                wasRidingDragon = false;
            }
            if (mc.screen == null) {
                renderingScreen = false;
            }
            if (mc.isPaused()) {
                stopWaterWakeSounds();
                DownwashFX.resetWaterWakeAudio();
                return;
            }
            if (!mc.player.isAlive() || mc.player.isDeadOrDying()) {
                DragonCameraDynamics.reset();
                stopWindSound();
                stopWaterWakeSounds();
                wasHoldingForward = false;
                wasRidingDragon = false;
                return;
            }

            DragonCameraDynamics.tickShakes();

            TamableAnimal dragon = getRiddenDragon();

            if (wasRidingDragon && dragon == null) {
                float cleanPitch = Mth.clamp(mc.player.getXRot(), -89.9F, 89.9F);
                mc.player.setXRot(cleanPitch);
                mc.player.xRotO = cleanPitch;
                mc.player.yRotO = mc.player.getYRot();
                DragonCameraDynamics.reset();
                stopWindSound();
            }
            wasRidingDragon = (dragon != null);

            while (DragonKeybinds.BARREL_ROLL_KEY.consumeClick()) {
                tryTriggerBarrelRoll(mc);
            }

            boolean holdingForward = mc.player.zza > 0.05F || mc.options.keyUp.isDown();
            if (dragon instanceof DragonMomentumAccess momentum && isLocalController(mc, dragon)) {
                boolean airborne = (IafCompat.dragon(dragon).iaf$isFlying() || IafCompat.dragon(dragon).iaf$isHovering())
                        && !dragon.onGround()
                        && !dragon.isInWater()
                        && !dragon.isInLava()
                        && !IafCompat.dragon(dragon).iaf$isModelDead();
                if (airborne && holdingForward && !wasHoldingForward
                        && mc.options.keySprint.isDown()
                        && !momentum.draconicimpulse$isAerialSprinting()) {
                    momentum.draconicimpulse$setAerialSprinting(true);
                    dragon.level().playLocalSound(dragon.getX(), dragon.getY(), dragon.getZ(),
                            SoundEvents.ENDER_DRAGON_FLAP, SoundSource.NEUTRAL, 0.90F, 1.38F, false);
                }
            }
            wasHoldingForward = holdingForward;

            DragonCameraDynamics.tick(dragon);
            DragonCameraDynamics.tickLightMount(getRiddenLightMount());

            float intensity = isRidingAirborneDragon() ? getCurrentIntensity(1.0F) : 0.0F;

            if (intensity >= 0.08F && (windSound == null || windSound.isStopped())) {
                windSound = new DragonWindSoundInstance();
                mc.getSoundManager().play(windSound);
            } else if (intensity < 0.05F && windSound != null) {
                stopWindSound();
            }

            float wakeStrength = DownwashFX.getWaterWakeAudioStrength();
            if (wakeStrength >= 0.04F) {
                if (waterWakeSound == null || waterWakeSound.isStopped()) {
                    waterWakeSound = new DragonWaterWakeSoundInstance(SoundEvents.WATER_AMBIENT, false);
                    mc.getSoundManager().play(waterWakeSound);
                }
                if (waterWakeWindSound == null || waterWakeWindSound.isStopped()) {
                    waterWakeWindSound = new DragonWaterWakeSoundInstance(SoundEvents.ELYTRA_FLYING, true);
                    mc.getSoundManager().play(waterWakeWindSound);
                }
                if (waterSprayCooldown > 0) {
                    waterSprayCooldown--;
                } else {
                    float speedNorm = DownwashFX.getWaterWakeSpeedNorm();
                    float prox = DownwashFX.getWaterWakeProx();
                    float sprayVol = Mth.clamp(wakeStrength * (0.16F + 0.22F * prox), 0.04F, 0.38F);
                    float sprayPitch = Mth.clamp(1.08F + 0.44F * speedNorm + (mc.level.random.nextFloat() - 0.5F) * 0.12F, 0.95F, 1.65F);
                    mc.level.playLocalSound(
                            DownwashFX.getWaterWakeX(),
                            DownwashFX.getWaterWakeY(),
                            DownwashFX.getWaterWakeZ(),
                            SoundEvents.GENERIC_SWIM,
                            SoundSource.AMBIENT,
                            sprayVol,
                            sprayPitch,
                            false
                    );
                    waterSprayCooldown = wakeStrength > 0.55F ? 3 : 5;
                }
            } else if (waterWakeSound != null || waterWakeWindSound != null) {
                stopWaterWakeSounds();
            }

            DragonSleep.tickSleepingDragonParticles(mc);

            DragonSacrificeClientHandler.tickSacrificeParticles(mc);
        }
    }
}
