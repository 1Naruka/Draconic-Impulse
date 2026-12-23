package com.draconicimpulse.client;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.DragonKind;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.DragonFlightAnimAccess;
import com.draconicimpulse.entity.DragonMath;
import com.draconicimpulse.entity.DragonMomentumAccess;
import com.draconicimpulse.entity.DragonRescueAccess;
import com.draconicimpulse.entity.DragonRollAccess;
import com.draconicimpulse.entity.LightMountFlightAccess;
import com.draconicimpulse.entity.LightMounts;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

@Mod.EventBusSubscriber(modid = DraconicImpulse.MODID, value = Dist.CLIENT)
public final class DragonWindTrailRenderer {
    public static final int SURFACE_GROUND = 0;
    public static final int SURFACE_WATER = 1;
    public static final int SURFACE_LAVA = 2;

    private static final ResourceLocation WIND_TEXTURE =
            ResourceLocation.tryBuild(DraconicImpulse.MODID, "textures/misc/wind_trail.png");

    private static final float OUTER_SHADER_BLOOM = 0.36F;
    private static final float INNER_SHADER_BLOOM = 0.44F;
    private static final float SURFACE_OUTER_SHADER_BLOOM = 1.45F;
    private static final float SURFACE_INNER_SHADER_BLOOM = 1.65F;
    private static float activeShaderBloom = OUTER_SHADER_BLOOM;

    private static final int RING_CAPACITY = 28;
    private static final int WAKE_CAPACITY = 30;
    private static final float MAX_POINT_AGE = 26.0F;
    private static final float MAX_WATER_WAKE_AGE = 22.0F;
    private static final float MAX_LAVA_WAKE_AGE = 26.0F;
    private static final double MAX_SEGMENT_JUMP_SQR = 144.0D;
    private static final int SHOCKWAVE_SEGMENTS = 36;

    private static final Map<Integer, DragonTrailState> TRAILS = new HashMap<>();
    private static final Map<Integer, SurfaceWakeState> WAKES = new HashMap<>();
    private static final Map<Integer, Integer> LAST_LANDING_SEQ = new HashMap<>();
    private static final Map<Integer, Boolean> LAST_IN_WATER = new HashMap<>();
    private static final List<GroundRing> GROUND_RINGS = new ArrayList<>();
    private static final DustParticleOptions WIND_MICRO_DUST =
            new DustParticleOptions(new Vector3f(0.88F, 0.96F, 1.0F), 0.42F);
    private static ClientLevel lastLevel = null;
    private static long clientTickCounter = 0L;

    private static final int MAX_POLYLINE = RING_CAPACITY + 2;
    private static final Vec3[] SCRATCH_POS = new Vec3[MAX_POLYLINE];
    private static final float[] SCRATCH_AGE = new float[MAX_POLYLINE];
    private static final float[] SCRATCH_WIDTH = new float[MAX_POLYLINE];
    private static final float[] SCRATCH_ALPHA = new float[MAX_POLYLINE];
    private static final Vec3[] SCRATCH_SIDE = new Vec3[MAX_POLYLINE];

    private DragonWindTrailRenderer() {
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        clearAll();
    }

    public static void clearAll() {
        TRAILS.clear();
        WAKES.clear();
        LAST_LANDING_SEQ.clear();
        LAST_IN_WATER.clear();
        GROUND_RINGS.clear();
        lastLevel = null;
        DownwashFX.clear();
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            if (!TRAILS.isEmpty() || !WAKES.isEmpty() || !GROUND_RINGS.isEmpty() || lastLevel != null) {
                clearAll();
            }
            return;
        }
        if (level != lastLevel) {
            TRAILS.clear();
            WAKES.clear();
            LAST_LANDING_SEQ.clear();
            LAST_IN_WATER.clear();
            GROUND_RINGS.clear();
            lastLevel = level;
        }
        if (mc.isPaused()) {
            return;
        }

        clientTickCounter++;

        boolean windTrailsEnabled = DraconicImpulseConfig.isWindTrailsEnabled();
        boolean shockwaveEnabled = DraconicImpulseConfig.isHeavyLandingShockwaveEnabled();
        boolean anyDownwashEnabled = DraconicImpulseConfig.isDragonDownwashEnabled()
                || DraconicImpulseConfig.isLightMountFlightEffectsEnabled();

        if (!windTrailsEnabled && !TRAILS.isEmpty()) {
            TRAILS.clear();
        }
        if (!anyDownwashEnabled && !WAKES.isEmpty()) {
            WAKES.clear();
        }

        if (!GROUND_RINGS.isEmpty()) {
            Iterator<GroundRing> ringIt = GROUND_RINGS.iterator();
            while (ringIt.hasNext()) {
                GroundRing ring = ringIt.next();
                if ((!ring.isDownwash && !shockwaveEnabled) || (ring.isDownwash && !anyDownwashEnabled)) {
                    ringIt.remove();
                    continue;
                }
                ring.prevAge = ring.age;
                ring.age += 1.0F;
                if (ring.age >= ring.maxAge) {
                    ringIt.remove();
                }
            }
        }

        if (!WAKES.isEmpty()) {
            Iterator<Map.Entry<Integer, SurfaceWakeState>> wakeIt = WAKES.entrySet().iterator();
            while (wakeIt.hasNext()) {
                SurfaceWakeState wake = wakeIt.next().getValue();
                wake.advanceAges(1.0F);
                if (wake.isEmpty() && clientTickCounter - wake.lastPushTick > 2L) {
                    wakeIt.remove();
                }
            }
        }

        // Tick downwash after aging existing rings/wakes so new ones don't age on spawn tick
        DownwashFX.tickDownwash(mc);

        boolean lightEffectsEnabled = windTrailsEnabled && DraconicImpulseConfig.isLightMountFlightEffectsEnabled();

        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof LivingEntity mount && LightMounts.isLightMount(mount)) {
                tickLightMountTrail(mount, lightEffectsEnabled);
                continue;
            }
            if (!(IafCompat.asDragonObj(entity) instanceof TamableAnimal dragon)) {
                continue;
            }
            if (!dragon.isAlive() || dragon.isRemoved() || IafCompat.dragon(dragon).iaf$isModelDead()) {
                TRAILS.remove(dragon.getId());
                LAST_LANDING_SEQ.remove(dragon.getId());
                LAST_IN_WATER.remove(dragon.getId());
                continue;
            }

            if (IafCompat.dragon(dragon).iaf$getDragonKind() != DragonKind.FIRE) {
                tickAquaticDiveFx(level, dragon);
            }

            if (dragon instanceof DragonFlightAnimAccess anim) {
                int seq = anim.draconicimpulse$getHeavyLandingSeq();
                Integer prevSeq = LAST_LANDING_SEQ.put(dragon.getId(), seq);
                if (shockwaveEnabled && prevSeq != null && seq != prevSeq) {
                    float strength = anim.draconicimpulse$getLastHeavyLandingStrength();
                    if (strength > 0.08F) {
                        float scale = Mth.clamp(IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0F, 0.55F, 2.8F);
                        Vec3 center = new Vec3(
                                anim.draconicimpulse$getLastHeavyLandingX(),
                                anim.draconicimpulse$getLastHeavyLandingY() + 0.09D,
                                anim.draconicimpulse$getLastHeavyLandingZ()
                        );
                        spawnLandingShockwave(dragon.getId(), center, scale, strength);

                        if (mc.player.getVehicle() == dragon) {
                            DragonCameraDynamics.triggerLandingShake(strength, scale, 1.0F);
                        } else {
                            double dist = mc.player.position().distanceTo(center);
                            double maxRange = 14.0D + scale * 8.0D;
                            if (dist < maxRange) {
                                float falloff = (float) Math.pow(1.0D - dist / maxRange, 1.5D);
                                DragonCameraDynamics.triggerLandingShake(strength, scale, falloff);
                            }
                        }
                    }
                }
            }

            if (!windTrailsEnabled) {
                continue;
            }

            boolean airborne = (IafCompat.dragon(dragon).iaf$isFlying() || IafCompat.dragon(dragon).iaf$isHovering() || IafCompat.dragon(dragon).iaf$getFlyProgress() > 1.0F)
                    && !dragon.onGround()
                    && !dragon.isInWater()
                    && !dragon.isInLava();

            float speedIntensity = 0.0F;
            float boostFactor = 0.0F;
            float diveMomentum = 0.0F;
            boolean diving = false;
            if (dragon instanceof DragonMomentumAccess momentum) {
                speedIntensity = Mth.clamp(momentum.draconicimpulse$getSpeedIntensity(), 0.0F, 1.0F);
                boostFactor = Mth.clamp(momentum.draconicimpulse$getBoostFactor(), 0.0F, 1.0F);
                diveMomentum = Mth.clamp(momentum.draconicimpulse$getDiveMomentum(), 0.0F, 1.0F);
                diving = momentum.draconicimpulse$isDiving();
            }
            boolean maneuvering = dragon instanceof DragonRollAccess roll && roll.draconicimpulse$isBarrelRolling();
            float rescueBurst = (dragon instanceof DragonRescueAccess rescue)
                    ? Mth.clamp(rescue.draconicimpulse$getInterpolatedRescueWindBurst(1.0F), 0.0F, 1.0F)
                    : 0.0F;

            float emitStrength = 0.0F;
            if (airborne) {
                if (boostFactor > 0.05F && speedIntensity > 0.14F) {
                    emitStrength = Mth.clamp((speedIntensity - 0.14F) / 0.86F, 0.0F, 1.0F) * boostFactor;
                }
                if (diveMomentum > 0.10F || (diving && speedIntensity > 0.18F)) {
                    float diveEmit = Math.max(
                            Mth.clamp((diveMomentum - 0.10F) / 0.90F, 0.0F, 1.0F),
                            speedIntensity * 0.75F
                    );
                    emitStrength = Math.max(emitStrength, diveEmit);
                }
                if (maneuvering && boostFactor > 0.05F) {
                    emitStrength = Math.max(emitStrength, 0.90F * boostFactor);
                }
            }
            if (rescueBurst > 0.04F) {
                emitStrength = Math.max(emitStrength, rescueBurst);
            }

            DragonTrailState state = TRAILS.get(dragon.getId());
            if (emitStrength > 0.01F) {
                if (state == null) {
                    state = new DragonTrailState();
                    TRAILS.put(dragon.getId(), state);
                }
                state.lastSeenTick = clientTickCounter;
                state.active = true;
                state.advanceAges(1.0F);

                DragonBasis basis = computeBasis(dragon, 1.0F);
                float scale = basis.scale;
                float rescueWidthBoost = 1.0F + 0.35F * rescueBurst;
                float widthScale = Math.max(0.18F, scale * (0.115F + 0.080F * emitStrength) * rescueWidthBoost);
                float alphaScale = Mth.clamp(0.45F + 0.55F * emitStrength, 0.0F, 1.0F);

                state.leftWing.push(basis.leftTip, widthScale, alphaScale);
                state.rightWing.push(basis.rightTip, widthScale, alphaScale);

                if (airborne && (diveMomentum > 0.16F || speedIntensity > 0.48F)) {
                    spawnDiveWingParticles(level, dragon, basis, Math.max(diveMomentum, speedIntensity));
                }
            } else if (state != null) {
                state.lastSeenTick = clientTickCounter;
                state.active = false;
                state.advanceAges(airborne ? 1.55F : 2.6F);
                if (state.isEmpty()) {
                    TRAILS.remove(dragon.getId());
                }
            }
        }

        if (!TRAILS.isEmpty()) {
            Iterator<Map.Entry<Integer, DragonTrailState>> it = TRAILS.entrySet().iterator();
            while (it.hasNext()) {
                DragonTrailState state = it.next().getValue();
                if (clientTickCounter - state.lastSeenTick > 1L || state.isEmpty()) {
                    it.remove();
                }
            }
        }
    }

    public static void spawnLandingShockwave(int dragonId, Vec3 center, float scale, float strength) {
        if (GROUND_RINGS.size() >= 36) {
            GROUND_RINGS.remove(0);
        }
        double startRadius = Math.max(0.75D, scale * 0.95D);
        double maxRadius = scale * (4.2D + 4.8D * strength);
        float maxAge = 14.0F + 7.0F * strength;
        GROUND_RINGS.add(new GroundRing(dragonId, center, startRadius, maxRadius, scale, strength, maxAge, false, SURFACE_GROUND));
    }

    public static void spawnDeathCrashShockwave(int dragonId, Vec3 center, float scale, float power, boolean waterImpact) {
        int surface = waterImpact ? SURFACE_WATER : SURFACE_GROUND;
        float clampedPower = Mth.clamp(power, 0.35F, 1.35F);
        if (GROUND_RINGS.size() >= 35) {
            GROUND_RINGS.remove(0);
        }
        double startRadius = Math.max(1.0D, scale * 1.1D);
        double maxRadius = scale * (5.5D + 6.5D * clampedPower);
        float maxAge = 18.0F + 9.0F * clampedPower;
        GROUND_RINGS.add(new GroundRing(dragonId, center, startRadius, maxRadius, scale * 1.15F, clampedPower, maxAge, false, surface));

        if (GROUND_RINGS.size() >= 36) {
            GROUND_RINGS.remove(0);
        }
        GROUND_RINGS.add(new GroundRing(
                dragonId,
                center.add(0.0D, 0.12D, 0.0D),
                startRadius * 0.7D,
                maxRadius * 1.35D,
                scale * 0.95F,
                clampedPower * 0.75F,
                maxAge + 6.0F,
                false,
                surface
        ));
    }

    public static void spawnDownwashRing(int dragonId, Vec3 center, float scale, float strength, boolean isWater) {
        spawnDownwashRing(dragonId, center, scale, strength, isWater ? SURFACE_WATER : SURFACE_GROUND);
    }

    public static void spawnDownwashRing(int dragonId, Vec3 center, float scale, float strength, int surfaceType) {
        if (GROUND_RINGS.size() >= 36) {
            GROUND_RINGS.remove(0);
        }
        double startRadius;
        double maxRadius;
        float maxAge;
        if (surfaceType == SURFACE_WATER) {
            startRadius = Math.max(0.65D, scale * 0.65D);
            maxRadius = 2.6D + scale * (2.2D + 1.5D * strength);
            maxAge = 18.0F + 8.0F * strength;
        } else if (surfaceType == SURFACE_LAVA) {
            startRadius = Math.max(0.60D, scale * 0.62D);
            maxRadius = 2.0D + scale * (1.7D + 1.1D * strength);
            maxAge = 16.0F + 6.0F * strength;
        } else {
            startRadius = Math.max(0.70D, scale * 0.72D);
            maxRadius = 2.4D + scale * (2.1D + 1.4D * strength);
            maxAge = 15.0F + 6.0F * strength;
        }
        GroundRing ring = new GroundRing(dragonId, center, startRadius, maxRadius, scale, strength, maxAge, true, surfaceType);
        ring.age = 0.65F;
        ring.prevAge = 0.0F;
        GROUND_RINGS.add(ring);
    }

    public static void pushSurfaceWake(
            int dragonId,
            Vec3 surfaceCenter,
            Vec3 forwardHoriz,
            float scale,
            float strength,
            boolean isLava
    ) {
        double lenSqr = forwardHoriz.x * forwardHoriz.x + forwardHoriz.z * forwardHoriz.z;
        if (lenSqr < 1.0E-5D || strength < 0.04F) {
            return;
        }
        double invLen = 1.0D / Math.sqrt(lenSqr);
        double fx = forwardHoriz.x * invLen;
        double fz = forwardHoriz.z * invLen;
        Vec3 right = new Vec3(-fz, 0.0D, fx);

        SurfaceWakeState state = WAKES.computeIfAbsent(dragonId, id -> new SurfaceWakeState());
        boolean breakChain = (clientTickCounter - state.lastPushTick) > 2L;
        state.lastPushTick = clientTickCounter;
        state.push(surfaceCenter, right, scale, Mth.clamp(strength, 0.0F, 1.25F), isLava, breakChain);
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
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }

        boolean windTrailsEnabled = DraconicImpulseConfig.isWindTrailsEnabled();
        boolean shockwaveEnabled = DraconicImpulseConfig.isHeavyLandingShockwaveEnabled();
        boolean hasTrails = windTrailsEnabled && !TRAILS.isEmpty();
        boolean hasWakes = !WAKES.isEmpty();
        boolean hasRings = !GROUND_RINGS.isEmpty();

        if (!hasTrails && !hasWakes && !hasRings) {
            return;
        }

        float partialTick = event.getPartialTick();
        Vec3 camPos = event.getCamera().getPosition();
        double animTime = level.getGameTime() + partialTick;

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        poseStack.pushPose();
        try {
            PoseStack.Pose pose = poseStack.last();
            Matrix4f matrix = pose.pose();
            Matrix3f normalMatrix = pose.normal();

            RenderType outerType = DraconicRenderTypes.translucentVfx(WIND_TEXTURE);
            RenderType innerType = DraconicRenderTypes.emissiveVfx(WIND_TEXTURE);

            activeShaderBloom = OUTER_SHADER_BLOOM;
            VertexConsumer translucentBuf = bufferSource.getBuffer(outerType);
            emitAllEffects(translucentBuf, matrix, normalMatrix, level, mc, camPos, partialTick, animTime,
                    hasTrails, hasWakes, hasRings, shockwaveEnabled, false);

            activeShaderBloom = INNER_SHADER_BLOOM;
            VertexConsumer emissiveBuf = bufferSource.getBuffer(innerType);
            emitAllEffects(emissiveBuf, matrix, normalMatrix, level, mc, camPos, partialTick, animTime,
                    hasTrails, hasWakes, hasRings, shockwaveEnabled, true);

            bufferSource.endBatch(outerType);
            if (innerType != outerType) {
                bufferSource.endBatch(innerType);
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static void emitAllEffects(
            VertexConsumer buf,
            Matrix4f matrix,
            Matrix3f normalMatrix,
            ClientLevel level,
            Minecraft mc,
            Vec3 camPos,
            float partialTick,
            double animTime,
            boolean hasTrails,
            boolean hasWakes,
            boolean hasRings,
            boolean shockwaveEnabled,
            boolean emissivePass
    ) {
        if (hasTrails) {
            for (Map.Entry<Integer, DragonTrailState> entry : TRAILS.entrySet()) {
                DragonTrailState trailState = entry.getValue();
                if (trailState.isEmpty()) {
                    continue;
                }
                Entity entity = level.getEntity(entry.getKey());
                if (entity instanceof LivingEntity mount && LightMounts.isLightMount(mount) && mount.isAlive()) {
                    Vec3[] tips = trailState.active ? computeLightMountWingTips(mount, partialTick) : null;
                    Vec3 leftTip = tips != null ? tips[0] : null;
                    Vec3 rightTip = tips != null ? tips[1] : null;
                    if (!emissivePass) {
                        emitWingRibbon(buf, matrix, normalMatrix, camPos, camPos,
                                trailState.leftWing, leftTip, partialTick,
                                1.02F, 0.56F, 0.93F, 0.97F, 1.0F, 0.78F, 0.91F, 1.0F);
                        emitWingRibbon(buf, matrix, normalMatrix, camPos, camPos,
                                trailState.rightWing, rightTip, partialTick,
                                1.02F, 0.56F, 0.93F, 0.97F, 1.0F, 0.78F, 0.91F, 1.0F);
                    } else {
                        emitWingRibbon(buf, matrix, normalMatrix, camPos, camPos,
                                trailState.leftWing, leftTip, partialTick,
                                0.42F, 0.44F, 1.0F, 1.0F, 1.0F, 0.86F, 0.95F, 1.0F);
                        emitWingRibbon(buf, matrix, normalMatrix, camPos, camPos,
                                trailState.rightWing, rightTip, partialTick,
                                0.42F, 0.44F, 1.0F, 1.0F, 1.0F, 0.86F, 0.95F, 1.0F);
                    }
                    continue;
                }
                if (!(IafCompat.asDragonObj(entity) instanceof TamableAnimal dragon) || !dragon.isAlive() || IafCompat.dragon(dragon).iaf$isModelDead()) {
                    continue;
                }

                DragonBasis basis = computeBasis(dragon, partialTick);
                float speedIntensity = 0.0F;
                float boostFactor = 0.0F;
                float diveMomentum = 0.0F;
                boolean diving = false;
                if (dragon instanceof DragonMomentumAccess momentum) {
                    speedIntensity = Mth.clamp(momentum.draconicimpulse$getInterpolatedSpeedIntensity(partialTick), 0.0F, 1.0F);
                    boostFactor = Mth.clamp(momentum.draconicimpulse$getInterpolatedBoostFactor(partialTick), 0.0F, 1.0F);
                    diveMomentum = Mth.clamp(momentum.draconicimpulse$getDiveMomentum(), 0.0F, 1.0F);
                    diving = momentum.draconicimpulse$isDiving();
                }
                boolean maneuvering = dragon instanceof DragonRollAccess roll && roll.draconicimpulse$isBarrelRolling();
                float rescueBurst = (dragon instanceof DragonRescueAccess rescue)
                        ? Mth.clamp(rescue.draconicimpulse$getInterpolatedRescueWindBurst(partialTick), 0.0F, 1.0F)
                        : 0.0F;
                float windBreak = computeWindBreakStrength(speedIntensity, boostFactor, diveMomentum, diving, maneuvering, rescueBurst);
                boolean isLocalFirstPerson = mc.options.getCameraType().isFirstPerson()
                        && mc.player != null
                        && mc.player.getVehicle() == dragon;

                if (!emissivePass) {
                    emitWingRibbon(buf, matrix, normalMatrix, camPos, camPos,
                            trailState.leftWing, trailState.active ? basis.leftTip : null,
                            partialTick, 1.28F, 0.84F, 0.92F, 0.97F, 1.0F, 0.72F, 0.89F, 1.0F);
                    emitWingRibbon(buf, matrix, normalMatrix, camPos, camPos,
                            trailState.rightWing, trailState.active ? basis.rightTip : null,
                            partialTick, 1.28F, 0.84F, 0.92F, 0.97F, 1.0F, 0.72F, 0.89F, 1.0F);
                } else {
                    emitWingRibbon(buf, matrix, normalMatrix, camPos, camPos,
                            trailState.leftWing, trailState.active ? basis.leftTip : null,
                            partialTick, 0.56F, 0.72F, 1.0F, 1.0F, 1.0F, 0.84F, 0.95F, 1.0F);
                    emitWingRibbon(buf, matrix, normalMatrix, camPos, camPos,
                            trailState.rightWing, trailState.active ? basis.rightTip : null,
                            partialTick, 0.56F, 0.72F, 1.0F, 1.0F, 1.0F, 0.84F, 0.95F, 1.0F);
                }

                if (windBreak > 0.01F && trailState.active) {
                    emitDiveAeroEffects(buf, matrix, normalMatrix, camPos, camPos,
                            dragon, basis, windBreak, animTime, isLocalFirstPerson, emissivePass);
                }
            }
        }

        if (hasRings || hasWakes) {
            float prevBloom = activeShaderBloom;
            activeShaderBloom = emissivePass ? SURFACE_INNER_SHADER_BLOOM : SURFACE_OUTER_SHADER_BLOOM;
            if (hasRings) {
                for (int i = 0; i < GROUND_RINGS.size(); i++) {
                    GroundRing ring = GROUND_RINGS.get(i);
                    if (ring.isDownwash || shockwaveEnabled) {
                        emitGroundRing(buf, matrix, normalMatrix, camPos, ring, partialTick, emissivePass);
                    }
                }
            }
            if (hasWakes) {
                for (SurfaceWakeState wake : WAKES.values()) {
                    if (!wake.isEmpty()) {
                        emitSurfaceWake(buf, matrix, normalMatrix, camPos, wake, partialTick, emissivePass);
                    }
                }
            }
            activeShaderBloom = prevBloom;
        }
    }

    private static void emitSurfaceWake(
            VertexConsumer buf,
            Matrix4f matrix,
            Matrix3f normalMatrix,
            Vec3 originWorld,
            SurfaceWakeState wake,
            float partialTick,
            boolean emissivePass
    ) {
        int count = wake.size;
        if (count < 2) {
            return;
        }

        for (int i = 0; i < count - 1; i++) {
            WakeSample s0 = wake.getFromNewest(i);
            WakeSample s1 = wake.getFromNewest(i + 1);
            if (s0 == null || s1 == null || s0.breakAfter || s0.isLava != s1.isLava) {
                continue;
            }
            if (s0.center.distanceToSqr(s1.center) > MAX_SEGMENT_JUMP_SQR) {
                continue;
            }

            float maxAge = s0.isLava ? MAX_LAVA_WAKE_AGE : MAX_WATER_WAKE_AGE;
            float age0 = s0.age + partialTick;
            float age1 = s1.age + partialTick;
            if (age0 >= maxAge || age1 >= maxAge) {
                continue;
            }

            float t0 = Mth.clamp(age0 / maxAge, 0.0F, 1.0F);
            float t1 = Mth.clamp(age1 / maxAge, 0.0F, 1.0F);

            if (s0.isLava) {
                emitLavaWakeSegment(buf, matrix, normalMatrix, originWorld, s0, s1, age0, age1, t0, t1, emissivePass);
            } else {
                emitWaterWakeSegment(buf, matrix, normalMatrix, originWorld, s0, s1, age0, age1, t0, t1, emissivePass);
            }
        }
    }

    private static void emitWaterWakeSegment(
            VertexConsumer buf,
            Matrix4f matrix,
            Matrix3f normalMatrix,
            Vec3 originWorld,
            WakeSample s0,
            WakeSample s1,
            float age0,
            float age1,
            float t0,
            float t1,
            boolean emissivePass
    ) {
        float env0 = Mth.sin(Mth.clamp(t0 * 1.15F, 0.0F, 1.0F) * Mth.PI) * (1.0F - t0 * 0.45F);
        float env1 = Mth.sin(Mth.clamp(t1 * 1.15F, 0.0F, 1.0F) * Mth.PI) * (1.0F - t1 * 0.45F);
        float str0 = Mth.clamp(s0.strength, 0.1F, 1.25F);
        float str1 = Mth.clamp(s1.strength, 0.1F, 1.25F);

        double baseLat0 = s0.scale * 0.48D;
        double baseLat1 = s1.scale * 0.48D;
        double lat0 = baseLat0 + s0.scale * (0.28D + 0.22D * str0) * age0;
        double lat1 = baseLat1 + s1.scale * (0.28D + 0.22D * str1) * age1;

        double bandW0 = s0.scale * (emissivePass ? (0.26D + 0.34D * t0) : (0.68D + 1.05D * t0));
        double bandW1 = s1.scale * (emissivePass ? (0.26D + 0.34D * t1) : (0.68D + 1.05D * t1));

        double crestH0 = 0.05D + s0.scale * (emissivePass ? 0.34D : 0.46D) * str0 * env0;
        double crestH1 = 0.05D + s1.scale * (emissivePass ? 0.34D : 0.46D) * str1 * env1;

        float a0 = Mth.clamp(env0 * (emissivePass ? 0.68F : 0.84F) * (0.55F + 0.45F * str0), 0.0F, 0.96F);
        float a1 = Mth.clamp(env1 * (emissivePass ? 0.68F : 0.84F) * (0.55F + 0.45F * str1), 0.0F, 0.96F);
        if (a0 < 0.008F && a1 < 0.008F) {
            return;
        }

        float r = emissivePass ? 0.95F : 0.82F;
        float g = emissivePass ? 0.99F : 0.95F;
        float b = 1.00F;

        for (int sideSign = -1; sideSign <= 1; sideSign += 2) {
            double innerLat0 = Math.max(0.10D, lat0 - bandW0 * 0.72D);
            double outerLat0 = lat0 + bandW0 * 0.28D;
            double innerLat1 = Math.max(0.10D, lat1 - bandW1 * 0.72D);
            double outerLat1 = lat1 + bandW1 * 0.28D;

            Vec3 in0 = s0.center.add(s0.right.scale(sideSign * innerLat0));
            Vec3 mid0 = s0.center.add(s0.right.scale(sideSign * lat0)).add(0.0D, crestH0, 0.0D);
            Vec3 out0 = s0.center.add(s0.right.scale(sideSign * outerLat0)).add(0.0D, 0.04D, 0.0D);

            Vec3 in1 = s1.center.add(s1.right.scale(sideSign * innerLat1));
            Vec3 mid1 = s1.center.add(s1.right.scale(sideSign * lat1)).add(0.0D, crestH1, 0.0D);
            Vec3 out1 = s1.center.add(s1.right.scale(sideSign * outerLat1)).add(0.0D, 0.04D, 0.0D);

            // Texture wind_trail.png already fades alpha to 0 at v=0/1; keep edge vertex alpha > 0 to avoid squaring falloff
            emitSurfaceStrip(buf, matrix, normalMatrix, originWorld, in0, mid0, in1, mid1,
                    t0, t1, 0.08F, 0.5F, r, g, b, a0 * 0.22F, a0, a1 * 0.22F, a1);
            emitSurfaceStrip(buf, matrix, normalMatrix, originWorld, mid0, out0, mid1, out1,
                    t0, t1, 0.5F, 0.92F, r, g, b, a0, a0 * 0.18F, a1, a1 * 0.18F);
        }

        if (!emissivePass) {
            float ca0 = a0 * 0.45F * (1.0F - t0 * 0.55F);
            float ca1 = a1 * 0.45F * (1.0F - t1 * 0.55F);
            if (ca0 > 0.01F || ca1 > 0.01F) {
                double cw0 = s0.scale * (0.42D + 0.55D * t0);
                double cw1 = s1.scale * (0.42D + 0.55D * t1);
                Vec3 l0 = s0.center.add(s0.right.scale(-cw0)).add(0.0D, 0.03D, 0.0D);
                Vec3 r0 = s0.center.add(s0.right.scale(cw0)).add(0.0D, 0.03D, 0.0D);
                Vec3 l1 = s1.center.add(s1.right.scale(-cw1)).add(0.0D, 0.03D, 0.0D);
                Vec3 r1 = s1.center.add(s1.right.scale(cw1)).add(0.0D, 0.03D, 0.0D);
                emitSurfaceStrip(buf, matrix, normalMatrix, originWorld, l0, r0, l1, r1,
                        t0, t1, 0.0F, 1.0F, 0.86F, 0.96F, 1.0F, ca0, ca0, ca1, ca1);
            }
        }
    }

    private static void emitLavaWakeSegment(
            VertexConsumer buf,
            Matrix4f matrix,
            Matrix3f normalMatrix,
            Vec3 originWorld,
            WakeSample s0,
            WakeSample s1,
            float age0,
            float age1,
            float t0,
            float t1,
            boolean emissivePass
    ) {
        float env0 = Mth.sin(Mth.clamp(t0 * 1.08F, 0.0F, 1.0F) * Mth.PI) * (1.0F - t0 * 0.35F);
        float env1 = Mth.sin(Mth.clamp(t1 * 1.08F, 0.0F, 1.0F) * Mth.PI) * (1.0F - t1 * 0.35F);
        float str0 = Mth.clamp(s0.strength, 0.1F, 1.0F);
        float str1 = Mth.clamp(s1.strength, 0.1F, 1.0F);

        double lat0 = s0.scale * 0.44D + s0.scale * (0.11D + 0.09D * str0) * age0;
        double lat1 = s1.scale * 0.44D + s1.scale * (0.11D + 0.09D * str1) * age1;

        double bandW0 = s0.scale * (emissivePass ? (0.24D + 0.24D * t0) : (0.58D + 0.56D * t0));
        double bandW1 = s1.scale * (emissivePass ? (0.24D + 0.24D * t1) : (0.58D + 0.56D * t1));

        double crestH0 = 0.03D + s0.scale * (emissivePass ? 0.10D : 0.14D) * str0 * env0;
        double crestH1 = 0.03D + s1.scale * (emissivePass ? 0.10D : 0.14D) * str1 * env1;

        float a0 = Mth.clamp(env0 * (emissivePass ? 0.42F : 0.50F) * (0.45F + 0.55F * str0), 0.0F, 0.68F);
        float a1 = Mth.clamp(env1 * (emissivePass ? 0.42F : 0.50F) * (0.45F + 0.55F * str1), 0.0F, 0.68F);
        if (a0 < 0.008F && a1 < 0.008F) {
            return;
        }

        float r = 1.00F;
        float g = emissivePass ? 0.66F : 0.34F;
        float b = emissivePass ? 0.18F : 0.05F;

        for (int sideSign = -1; sideSign <= 1; sideSign += 2) {
            double innerLat0 = Math.max(0.08D, lat0 - bandW0 * 0.68D);
            double outerLat0 = lat0 + bandW0 * 0.32D;
            double innerLat1 = Math.max(0.08D, lat1 - bandW1 * 0.68D);
            double outerLat1 = lat1 + bandW1 * 0.32D;

            Vec3 in0 = s0.center.add(s0.right.scale(sideSign * innerLat0)).add(0.0D, 0.015D, 0.0D);
            Vec3 mid0 = s0.center.add(s0.right.scale(sideSign * lat0)).add(0.0D, crestH0, 0.0D);
            Vec3 out0 = s0.center.add(s0.right.scale(sideSign * outerLat0)).add(0.0D, 0.015D, 0.0D);

            Vec3 in1 = s1.center.add(s1.right.scale(sideSign * innerLat1)).add(0.0D, 0.015D, 0.0D);
            Vec3 mid1 = s1.center.add(s1.right.scale(sideSign * lat1)).add(0.0D, crestH1, 0.0D);
            Vec3 out1 = s1.center.add(s1.right.scale(sideSign * outerLat1)).add(0.0D, 0.015D, 0.0D);

            emitSurfaceStrip(buf, matrix, normalMatrix, originWorld, in0, mid0, in1, mid1,
                    t0, t1, 0.0F, 0.5F, r, g, b, 0.0F, a0, 0.0F, a1);
            emitSurfaceStrip(buf, matrix, normalMatrix, originWorld, mid0, out0, mid1, out1,
                    t0, t1, 0.5F, 1.0F, r, g, b, a0, 0.0F, a1, 0.0F);
        }
    }

    private static void emitSurfaceStrip(
            VertexConsumer buf,
            Matrix4f matrix,
            Matrix3f normalMatrix,
            Vec3 originWorld,
            Vec3 a0, Vec3 b0,
            Vec3 a1, Vec3 b1,
            float u0, float u1,
            float vA, float vB,
            float r, float g, float b,
            float alphaA0, float alphaB0,
            float alphaA1, float alphaB1
    ) {
        DraconicRenderTypes.emitVfxVertex(buf, matrix, normalMatrix,
                (float) (a0.x - originWorld.x), (float) (a0.y - originWorld.y), (float) (a0.z - originWorld.z),
                r, g, b, alphaA0, u0, vA, 0.0F, 1.0F, 0.0F, activeShaderBloom);
        DraconicRenderTypes.emitVfxVertex(buf, matrix, normalMatrix,
                (float) (b0.x - originWorld.x), (float) (b0.y - originWorld.y), (float) (b0.z - originWorld.z),
                r, g, b, alphaB0, u0, vB, 0.0F, 1.0F, 0.0F, activeShaderBloom);
        DraconicRenderTypes.emitVfxVertex(buf, matrix, normalMatrix,
                (float) (b1.x - originWorld.x), (float) (b1.y - originWorld.y), (float) (b1.z - originWorld.z),
                r, g, b, alphaB1, u1, vB, 0.0F, 1.0F, 0.0F, activeShaderBloom);
        DraconicRenderTypes.emitVfxVertex(buf, matrix, normalMatrix,
                (float) (a1.x - originWorld.x), (float) (a1.y - originWorld.y), (float) (a1.z - originWorld.z),
                r, g, b, alphaA1, u1, vA, 0.0F, 1.0F, 0.0F, activeShaderBloom);
    }

    private static void emitGroundRing(
            VertexConsumer buf,
            Matrix4f matrix,
            Matrix3f normalMatrix,
            Vec3 originWorld,
            GroundRing ring,
            float partialTick,
            boolean emissiveCrest
    ) {
        float interpAge = Mth.lerp(partialTick, ring.prevAge, ring.age);
        float t = Mth.clamp(interpAge / ring.maxAge, 0.0F, 1.0F);
        if (t >= 1.0F) {
            return;
        }

        double cx = ring.center.x - originWorld.x;
        double cy = ring.center.y - originWorld.y;
        double cz = ring.center.z - originWorld.z;

        if (ring.isDownwash && ring.surfaceType == SURFACE_WATER) {
            emitWaterRippleRings(buf, matrix, normalMatrix, cx, cy, cz, ring, t, emissiveCrest);
            return;
        }

        if (ring.isDownwash && ring.surfaceType == SURFACE_LAVA) {
            emitLavaRippleRing(buf, matrix, normalMatrix, cx, cy, cz, ring, t, emissiveCrest);
            return;
        }

        if (ring.isDownwash) {
            float lInv = 1.0F - t;
            float lExpand = 1.0F - lInv * lInv * lInv;
            double rOuter = Mth.lerp(lExpand, ring.startRadius, ring.maxRadius);
            double bw = ring.scale * (emissiveCrest ? (0.34D + 0.36D * lExpand) : (0.72D + 0.86D * lExpand));
            double rInner = Math.max(0.15D, rOuter - bw);
            float env = Mth.sin(Mth.clamp(t * 1.12F, 0.0F, 1.0F) * Mth.PI) * (1.0F - t * 0.36F);
            float lFade = env * (emissiveCrest ? 0.72F : 0.90F) * (0.65F + 0.35F * ring.strength);
            if (lFade >= 0.008F) {
                double hInner = 0.04D;
                double hOuter = hInner + 0.12D + ring.scale * (emissiveCrest ? 0.22D : 0.28D) * env;
                float cr = emissiveCrest ? 0.98F : 0.92F;
                float cg = emissiveCrest ? 0.96F : 0.88F;
                float cb = emissiveCrest ? 0.92F : 0.82F;
                emitAnnulusRing(buf, matrix, normalMatrix, cx, cy, cz, rInner, rOuter, hInner, hOuter, cr, cg, cb, lFade * 0.24F, lFade);
            }
            return;
        }

        float inv = 1.0F - t;
        float expand = 1.0F - inv * inv * inv;
        double outerR = Mth.lerp(expand, ring.startRadius, ring.maxRadius);
        double bandWidth = ring.scale * (emissiveCrest ? (0.46D + 0.58D * expand) : (1.10D + 1.60D * expand));
        float fade;
        float r;
        float g;
        float b;
        double outerH;
        double innerH;
        if (emissiveCrest) {
            float crestT = Mth.clamp(t / 0.76F, 0.0F, 1.0F);
            if (crestT >= 1.0F) {
                return;
            }
            fade = (1.0F - crestT) * (1.0F - crestT) * (0.68F + 0.30F * ring.strength);
            r = 0.95F;
            g = 0.98F;
            b = 1.00F;
            outerH = 0.06D + ring.scale * (0.36D * (1.0F - crestT) * (0.5F + 0.5F * ring.strength));
            innerH = 0.04D;
        } else {
            fade = (1.0F - t) * (1.0F - t * 0.50F) * (0.66F + 0.32F * ring.strength);
            r = 0.87F;
            g = 0.83F;
            b = 0.77F;
            outerH = 0.05D + ring.scale * (0.44D * Mth.sin(Mth.clamp(t * 1.15F, 0.0F, 1.0F) * Mth.PI) * (0.55F + 0.45F * ring.strength));
            innerH = 0.03D;
        }

        if (fade < 0.008F) {
            return;
        }

        double innerR = Math.max(0.15D, outerR - bandWidth);
        emitAnnulusRing(buf, matrix, normalMatrix, cx, cy, cz, innerR, outerR, innerH, outerH, r, g, b, 0.0F, fade);

        if (!ring.isDownwash && !emissiveCrest && t > 0.08F && t < 0.92F) {
            float t2 = Mth.clamp((t - 0.08F) / 0.84F, 0.0F, 1.0F);
            float inv2 = 1.0F - t2;
            float expand2 = 1.0F - inv2 * inv2;
            double outerR2 = Mth.lerp(expand2, ring.startRadius * 0.8D, ring.maxRadius * 0.72D);
            double innerR2 = Math.max(0.10D, outerR2 - ring.scale * (0.85D + 0.98D * expand2));
            float fade2 = (1.0F - t2) * (0.46F + 0.32F * ring.strength);
            double crestH2 = 0.06D + ring.scale * 0.28D * Mth.sin(t2 * Mth.PI);
            if (fade2 > 0.008F) {
                emitAnnulusRing(buf, matrix, normalMatrix, cx, cy, cz, innerR2, outerR2, 0.02D, crestH2,
                        0.82F, 0.78F, 0.72F, 0.0F, fade2);
            }
        }
    }

    private static void emitWaterRippleRings(
            VertexConsumer buf,
            Matrix4f matrix,
            Matrix3f normalMatrix,
            double cx, double cy, double cz,
            GroundRing ring,
            float t,
            boolean emissiveCrest
    ) {
        float inv = 1.0F - t;
        float expand = 1.0F - inv * inv;
        float env = Mth.sin(Mth.clamp(t * 1.12F, 0.0F, 1.0F) * Mth.PI) * (1.0F - t * 0.40F);

        double outerR = Mth.lerp(expand, ring.startRadius * 0.85D, ring.maxRadius);
        double bandW = ring.scale * (emissiveCrest ? (0.28D + 0.32D * expand) : (0.60D + 0.72D * expand));
        double innerR = Math.max(0.12D, outerR - bandW);

        float fade = env * (emissiveCrest ? 0.82F : 0.92F) * (0.64F + 0.36F * ring.strength);
        if (fade < 0.008F) {
            return;
        }

        double yOffset = 0.04D;
        double crestH = yOffset + 0.08D + ring.scale * (emissiveCrest ? 0.14D : 0.20D) * env;
        float r = emissiveCrest ? 0.96F : 0.82F;
        float g = emissiveCrest ? 0.99F : 0.96F;
        float b = 1.00F;

        emitAnnulusRing(buf, matrix, normalMatrix, cx, cy, cz, innerR, outerR, yOffset, crestH, r, g, b, fade * 0.28F, fade);
    }

    private static void emitLavaRippleRing(
            VertexConsumer buf,
            Matrix4f matrix,
            Matrix3f normalMatrix,
            double cx, double cy, double cz,
            GroundRing ring,
            float t,
            boolean emissiveCrest
    ) {
        float inv = 1.0F - t;
        float expand = 1.0F - inv * inv;
        float env = Mth.sin(Mth.clamp(t * 1.08F, 0.0F, 1.0F) * Mth.PI) * (1.0F - t * 0.35F);

        double outerR = Mth.lerp(expand, ring.startRadius, ring.maxRadius);
        double bandW = ring.scale * (emissiveCrest ? (0.24D + 0.22D * expand) : (0.56D + 0.50D * expand));
        double innerR = Math.max(0.12D, outerR - bandW);

        float fade = env * (emissiveCrest ? 0.36F : 0.46F) * (0.45F + 0.55F * ring.strength);
        if (fade < 0.008F) {
            return;
        }

        double crestH = 0.025D + ring.scale * 0.065D * env;
        float r = 1.00F;
        float g = emissiveCrest ? 0.68F : 0.34F;
        float b = emissiveCrest ? 0.18F : 0.05F;
        emitAnnulusRing(buf, matrix, normalMatrix, cx, cy, cz, innerR, outerR, 0.015D, crestH, r, g, b, 0.0F, fade);
    }

    private static void emitAnnulusRing(
            VertexConsumer buf,
            Matrix4f matrix,
            Matrix3f normalMatrix,
            double cx, double cy, double cz,
            double innerR, double outerR,
            double innerH, double outerH,
            float r, float g, float b,
            float innerAlpha, float outerAlpha
    ) {
        double midR = innerR + (outerR - innerR) * 0.78D;
        double midH = outerH;

        for (int i = 0; i < SHOCKWAVE_SEGMENTS; i++) {
            float u0 = i / (float) SHOCKWAVE_SEGMENTS;
            float u1 = (i + 1) / (float) SHOCKWAVE_SEGMENTS;
            float a0 = u0 * Mth.TWO_PI;
            float a1 = u1 * Mth.TWO_PI;

            float c0 = Mth.cos(a0);
            float s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1);
            float s1 = Mth.sin(a1);

            float edgeInnerA = Math.max(innerAlpha, outerAlpha * 0.30F);
            float edgeOuterA = outerAlpha * 0.26F;
            DraconicRenderTypes.emitVfxVertex(buf, matrix, normalMatrix, (float) (cx + c0 * innerR), (float) (cy + innerH), (float) (cz + s0 * innerR),
                    r, g, b, edgeInnerA, u0, 0.18F, 0.0F, 1.0F, 0.0F, activeShaderBloom);
            DraconicRenderTypes.emitVfxVertex(buf, matrix, normalMatrix, (float) (cx + c0 * midR), (float) (cy + midH), (float) (cz + s0 * midR),
                    r, g, b, outerAlpha, u0, 0.5F, 0.0F, 1.0F, 0.0F, activeShaderBloom);
            DraconicRenderTypes.emitVfxVertex(buf, matrix, normalMatrix, (float) (cx + c1 * midR), (float) (cy + midH), (float) (cz + s1 * midR),
                    r, g, b, outerAlpha, u1, 0.5F, 0.0F, 1.0F, 0.0F, activeShaderBloom);
            DraconicRenderTypes.emitVfxVertex(buf, matrix, normalMatrix, (float) (cx + c1 * innerR), (float) (cy + innerH), (float) (cz + s1 * innerR),
                    r, g, b, edgeInnerA, u1, 0.18F, 0.0F, 1.0F, 0.0F, activeShaderBloom);

            DraconicRenderTypes.emitVfxVertex(buf, matrix, normalMatrix, (float) (cx + c0 * midR), (float) (cy + midH), (float) (cz + s0 * midR),
                    r, g, b, outerAlpha, u0, 0.5F, 0.0F, 1.0F, 0.0F, activeShaderBloom);
            DraconicRenderTypes.emitVfxVertex(buf, matrix, normalMatrix, (float) (cx + c0 * outerR), (float) (cy + innerH), (float) (cz + s0 * outerR),
                    r, g, b, edgeOuterA, u0, 0.82F, 0.0F, 1.0F, 0.0F, activeShaderBloom);
            DraconicRenderTypes.emitVfxVertex(buf, matrix, normalMatrix, (float) (cx + c1 * outerR), (float) (cy + innerH), (float) (cz + s1 * outerR),
                    r, g, b, edgeOuterA, u1, 0.82F, 0.0F, 1.0F, 0.0F, activeShaderBloom);
            DraconicRenderTypes.emitVfxVertex(buf, matrix, normalMatrix, (float) (cx + c1 * midR), (float) (cy + midH), (float) (cz + s1 * midR),
                    r, g, b, outerAlpha, u1, 0.5F, 0.0F, 1.0F, 0.0F, activeShaderBloom);
        }
    }

    private static float computeWindBreakStrength(
            float speedIntensity,
            float boostFactor,
            float diveMomentum,
            boolean diving,
            boolean maneuvering,
            float rescueBurst
    ) {
        float strength = 0.0F;
        if (boostFactor > 0.05F) {
            if (speedIntensity > 0.50F) {
                strength = Mth.clamp((speedIntensity - 0.50F) / 0.50F, 0.0F, 1.0F) * boostFactor;
            }
            if (maneuvering) {
                strength = Math.max(strength, 0.78F * boostFactor);
            }
        }
        if (diveMomentum > 0.14F || (diving && speedIntensity > 0.30F)) {
            float diveCone = Mth.clamp((diveMomentum - 0.14F) / 0.82F, 0.0F, 1.0F);
            if (diving) {
                diveCone = Math.max(diveCone, Mth.clamp((speedIntensity - 0.25F) / 0.65F, 0.0F, 0.85F));
            }
            strength = Math.max(strength, diveCone);
        }
        if (rescueBurst > 0.05F) {
            strength = Math.max(strength, rescueBurst * 0.95F);
        }
        return strength;
    }

    private static void emitWingRibbon(
            VertexConsumer buf,
            Matrix4f matrix,
            Matrix3f normalMatrix,
            Vec3 originWorld,
            Vec3 camPos,
            TrailRingBuffer ring,
            Vec3 liveTip,
            float partialTick,
            float widthMult,
            float alphaMult,
            float startR, float startG, float startB,
            float endR, float endG, float endB
    ) {
        int stored = ring.size;
        if (stored < 1 || (stored == 1 && liveTip == null)) {
            return;
        }

        int count = 0;
        if (liveTip != null) {
            TrailSample newest = ring.getFromNewest(0);
            if (newest != null && liveTip.distanceToSqr(newest.pos) < MAX_SEGMENT_JUMP_SQR) {
                SCRATCH_POS[count] = liveTip;
                SCRATCH_AGE[count] = 0.0F;
                SCRATCH_WIDTH[count] = newest.widthScale;
                SCRATCH_ALPHA[count] = newest.alphaScale;
                count++;
            }
        }

        for (int i = 0; i < stored && count < MAX_POLYLINE; i++) {
            TrailSample sample = ring.getFromNewest(i);
            if (sample == null) {
                continue;
            }
            if (count > 0 && SCRATCH_POS[count - 1].distanceToSqr(sample.pos) < 1.0E-4D) {
                continue;
            }
            float interpAge = sample.age + partialTick;
            if (interpAge >= MAX_POINT_AGE) {
                break;
            }
            SCRATCH_POS[count] = sample.pos;
            SCRATCH_AGE[count] = interpAge;
            SCRATCH_WIDTH[count] = sample.widthScale;
            SCRATCH_ALPHA[count] = sample.alphaScale;
            count++;
        }

        if (count < 2) {
            return;
        }

        Vec3 prevSide = null;
        for (int i = 0; i < count; i++) {
            Vec3 pPrev = SCRATCH_POS[Math.max(0, i - 1)];
            Vec3 pNext = SCRATCH_POS[Math.min(count - 1, i + 1)];
            Vec3 tangent = pPrev.subtract(pNext);
            double tLenSqr = tangent.lengthSqr();
            if (tLenSqr < 1.0E-8D) {
                SCRATCH_SIDE[i] = prevSide != null ? prevSide : new Vec3(0.0D, 1.0D, 0.0D);
                continue;
            }
            tangent = tangent.scale(1.0D / Math.sqrt(tLenSqr));

            Vec3 toCam = camPos.subtract(SCRATCH_POS[i]);
            double vLenSqr = toCam.lengthSqr();
            if (vLenSqr > 1.0E-6D) {
                toCam = toCam.scale(1.0D / Math.sqrt(vLenSqr));
            } else {
                toCam = new Vec3(0.0D, 1.0D, 0.0D);
            }

            Vec3 side = tangent.cross(toCam);
            double sLenSqr = side.lengthSqr();
            if (sLenSqr < 1.0E-8D) {
                side = tangent.cross(new Vec3(0.0D, 1.0D, 0.0D));
                sLenSqr = side.lengthSqr();
                if (sLenSqr < 1.0E-8D) {
                    side = tangent.cross(new Vec3(1.0D, 0.0D, 0.0D));
                    sLenSqr = side.lengthSqr();
                }
            }
            side = sLenSqr > 1.0E-10D ? side.scale(1.0D / Math.sqrt(sLenSqr)) : new Vec3(0.0D, 1.0D, 0.0D);

            if (prevSide != null && side.dot(prevSide) < 0.0D) {
                side = side.scale(-1.0D);
            }
            SCRATCH_SIDE[i] = side;
            prevSide = side;
        }

        float invMaxIdx = 1.0F / (count - 1);
        for (int i = 0; i < count - 1; i++) {
            float t0 = i * invMaxIdx;
            float t1 = (i + 1) * invMaxIdx;

            float ageFade0 = Mth.clamp(1.0F - SCRATCH_AGE[i] / MAX_POINT_AGE, 0.0F, 1.0F);
            float ageFade1 = Mth.clamp(1.0F - SCRATCH_AGE[i + 1] / MAX_POINT_AGE, 0.0F, 1.0F);

            float shape0 = Math.min(1.0F, t0 * 10.0F + 0.18F) * (1.0F - t0 * 0.92F) * ageFade0;
            float shape1 = Math.min(1.0F, t1 * 10.0F + 0.18F) * (1.0F - t1 * 0.92F) * ageFade1;

            double w0 = SCRATCH_WIDTH[i] * widthMult * shape0;
            double w1 = SCRATCH_WIDTH[i + 1] * widthMult * shape1;

            float a0 = Mth.clamp(alphaMult * SCRATCH_ALPHA[i] * Math.min(1.0F, t0 * 8.0F + 0.34F)
                    * (float) Math.pow(1.0F - t0, 1.38D) * ageFade0, 0.0F, 0.96F);
            float a1 = Mth.clamp(alphaMult * SCRATCH_ALPHA[i + 1] * Math.min(1.0F, t1 * 8.0F + 0.34F)
                    * (float) Math.pow(1.0F - t1, 1.38D) * ageFade1, 0.0F, 0.96F);

            if (a0 < 0.005F && a1 < 0.005F) {
                continue;
            }

            float r0 = Mth.lerp(t0, startR, endR);
            float g0 = Mth.lerp(t0, startG, endG);
            float b0 = Mth.lerp(t0, startB, endB);

            float r1 = Mth.lerp(t1, startR, endR);
            float g1 = Mth.lerp(t1, startG, endG);
            float b1 = Mth.lerp(t1, startB, endB);

            emitQuad(buf, matrix, normalMatrix, originWorld, camPos, SCRATCH_POS[i], SCRATCH_POS[i + 1],
                    SCRATCH_SIDE[i], SCRATCH_SIDE[i + 1], w0, w1,
                    t0, t1, r0, g0, b0, a0, r1, g1, b1, a1);
        }
    }

    private static void emitDiveAeroEffects(
            VertexConsumer buf,
            Matrix4f matrix,
            Matrix3f normalMatrix,
            Vec3 originWorld,
            Vec3 camPos,
            TamableAnimal dragon,
            DragonBasis basis,
            float strength,
            double time,
            boolean isLocalFirstPerson,
            boolean emissiveCore
    ) {
        double scale = basis.scale;
        float eased = strength * strength * (3.0F - 2.0F * strength);

        Vec3 vel = new Vec3(dragon.getX() - dragon.xo, dragon.getY() - dragon.yo, dragon.getZ() - dragon.zo);
        double velLenSq = vel.lengthSqr();
        Vec3 flowFwd = velLenSq > 0.04D && velLenSq < 64.0D
                ? basis.fwd.lerp(vel.scale(1.0D / Math.sqrt(velLenSq)), 0.72D).normalize()
                : basis.fwd;
        Vec3 flowRight = flowFwd.cross(basis.up);
        if (flowRight.lengthSqr() < 1.0E-5D) {
            flowRight = basis.right;
        } else {
            flowRight = flowRight.normalize();
        }
        Vec3 flowUp = flowRight.cross(flowFwd).normalize();

        if (DraconicImpulseConfig.isDragonSpeedHaloEnabled()) {
            int segments = 16;
            float coneAlpha = (emissiveCore ? 0.34F : 0.44F) * eased;
            double frontRadius = scale * (0.48D + 0.16D * eased) * (1.0D - 0.18D * basis.wingFold);
            double backRadius = scale * (1.22D + 0.45D * eased) * (1.0D - 0.18D * basis.wingFold);
            double coneFrontZ = scale * (emissiveCore ? 0.92D : 0.86D);
            double coneBackZ = coneFrontZ - scale * (emissiveCore ? 0.65D : 1.35D) * (0.75D + 0.35D * eased);
            float pulse = 0.92F + 0.08F * Mth.sin((float) (time * 0.75D));

            Vec3 prevFront = null;
            Vec3 prevBack = null;
            float prevClear = 0.0F;
            float prevU = 0.0F;

            for (int s = 0; s <= segments; s++) {
                float u = s / (float) segments;
                float theta = u * Mth.TWO_PI;
                float sinT = Mth.sin(theta);
                float cosT = Mth.cos(theta);

                // Clear upper-center wedge in 1st person so the rider's view stays clean
                float fpClear = 1.0F;
                if (isLocalFirstPerson && cosT > 0.10F) {
                    fpClear = Mth.clamp(1.0F - (cosT - 0.10F) * 1.12F, 0.0F, 1.0F);
                }

                Vec3 radial = flowRight.scale(sinT).add(flowUp.scale(cosT));
                Vec3 ptFront = basis.spineCenter
                        .add(flowFwd.scale(coneFrontZ))
                        .add(radial.scale(frontRadius * pulse));
                Vec3 ptBack = basis.spineCenter
                        .add(flowFwd.scale(coneBackZ))
                        .add(radial.scale(backRadius * pulse));

                if (prevFront != null && (fpClear > 0.01F || prevClear > 0.01F)) {
                    float aFront0 = coneAlpha * prevClear * (emissiveCore ? 0.92F : 0.75F);
                    float aFront1 = coneAlpha * fpClear * (emissiveCore ? 0.92F : 0.75F);
                    float aBack0 = coneAlpha * prevClear * (emissiveCore ? 0.04F : 0.02F);
                    float aBack1 = coneAlpha * fpClear * (emissiveCore ? 0.04F : 0.02F);

                    Vec3 n0 = prevBack.subtract(prevFront).cross(ptFront.subtract(prevFront));
                    double nLen = n0.lengthSqr();
                    float nx = 0.0F, ny = 1.0F, nz = 0.0F;
                    if (nLen > 1.0E-8D) {
                        double inv = 1.0D / Math.sqrt(nLen);
                        nx = (float) (n0.x * inv);
                        ny = (float) (n0.y * inv);
                        nz = (float) (n0.z * inv);
                    }

                    DraconicRenderTypes.emitVfxVertex(buf, matrix, normalMatrix,
                            (float) (prevFront.x - originWorld.x), (float) (prevFront.y - originWorld.y), (float) (prevFront.z - originWorld.z),
                            0.96F, 0.99F, 1.0F, aFront0, prevU, 0.0F, nx, ny, nz, activeShaderBloom);
                    DraconicRenderTypes.emitVfxVertex(buf, matrix, normalMatrix,
                            (float) (ptFront.x - originWorld.x), (float) (ptFront.y - originWorld.y), (float) (ptFront.z - originWorld.z),
                            0.96F, 0.99F, 1.0F, aFront1, u, 0.0F, nx, ny, nz, activeShaderBloom);
                    DraconicRenderTypes.emitVfxVertex(buf, matrix, normalMatrix,
                            (float) (ptBack.x - originWorld.x), (float) (ptBack.y - originWorld.y), (float) (ptBack.z - originWorld.z),
                            0.76F, 0.93F, 1.0F, aBack1, u, 1.0F, nx, ny, nz, activeShaderBloom);
                    DraconicRenderTypes.emitVfxVertex(buf, matrix, normalMatrix,
                            (float) (prevBack.x - originWorld.x), (float) (prevBack.y - originWorld.y), (float) (prevBack.z - originWorld.z),
                            0.76F, 0.93F, 1.0F, aBack0, prevU, 1.0F, nx, ny, nz, activeShaderBloom);
                }

                prevFront = ptFront;
                prevBack = ptBack;
                prevClear = fpClear;
                prevU = u;
            }
        }

        int streakSteps = 7;
        float streakBaseAlpha = (emissiveCore ? 0.42F : 0.54F) * eased;
        double streakHalfWidth = scale * (emissiveCore ? 0.032D : 0.068D);

        for (int sideSign = -1; sideSign <= 1; sideSign += 2) {
            for (int f = 0; f < 3; f++) {
                float phase = (float) ((time * 0.24D + f * 0.33D + (sideSign > 0 ? 0.17D : 0.0D)) % 1.0D);
                float streakPulse = 0.50F + 0.50F * Mth.sin(phase * Mth.TWO_PI);

                double latBase = (isLocalFirstPerson ? 1.10D : 0.58D) + f * 0.58D;
                double startLat = sideSign * scale * latBase * (1.0D - 0.22D * basis.wingFold);
                double endLat = sideSign * scale * (latBase + 0.28D) * (1.0D - 0.28D * basis.wingFold);
                double startFwd = scale * (0.76D - f * 0.28D - phase * 0.45D);
                double length = scale * (2.35D + 1.10D * eased);
                double baseUp = scale * (0.14D + (f == 1 ? 0.24D : -0.06D));

                Vec3 prevPt = null;
                Vec3 prevSide = null;
                float prevAlpha = 0.0F;
                double prevWidth = 0.0D;
                float prevStreakU = 0.0F;

                for (int i = 0; i <= streakSteps; i++) {
                    float u = i / (float) streakSteps;
                    double lat = Mth.lerp(u, startLat, endLat);
                    double fwd = startFwd - u * length;
                    double wave = Mth.sin((float) (u * 4.5F - time * 1.05F + f * 2.0F)) * scale * 0.035D * u;
                    double up = baseUp + wave;

                    Vec3 pt = basis.spineCenter
                            .add(flowRight.scale(lat))
                            .add(flowUp.scale(up))
                            .add(flowFwd.scale(fwd));

                    Vec3 toCam = camPos.subtract(pt);
                    double lenSqr = toCam.lengthSqr();
                    toCam = lenSqr > 1.0E-6D ? toCam.scale(1.0D / Math.sqrt(lenSqr)) : flowUp;
                    Vec3 side = flowFwd.cross(toCam);
                    double sLenSqr = side.lengthSqr();
                    side = sLenSqr > 1.0E-8D ? side.scale(1.0D / Math.sqrt(sLenSqr)) : flowUp;
                    if (prevSide != null && side.dot(prevSide) < 0.0D) {
                        side = side.scale(-1.0D);
                    }

                    float shape = Mth.sin(u * Mth.PI);
                    float alpha = streakBaseAlpha * streakPulse * shape * (1.0F - u * 0.35F);
                    double width = streakHalfWidth * shape;

                    if (prevPt != null && (alpha > 0.005F || prevAlpha > 0.005F)) {
                        emitQuad(buf, matrix, normalMatrix, originWorld, camPos, prevPt, pt, prevSide, side, prevWidth, width,
                                prevStreakU, u,
                                0.96F, 0.99F, 1.0F, prevAlpha,
                                0.72F, 0.92F, 1.0F, alpha);
                    }

                    prevPt = pt;
                    prevSide = side;
                    prevAlpha = alpha;
                    prevWidth = width;
                    prevStreakU = u;
                }
            }
        }
    }

    private static void spawnDiveWingParticles(ClientLevel level, TamableAnimal dragon, DragonBasis basis, float strength) {
        RandomSource rand = level.random;
        if (rand.nextFloat() > Mth.clamp(0.32F + strength * 0.55F, 0.30F, 0.90F)) {
            return;
        }
        Vec3 drift = basis.fwd.scale(-0.18D - 0.14D * strength);
        Vec3[] tips = {basis.leftTip, basis.rightTip};
        for (Vec3 tip : tips) {
            double jx = (rand.nextDouble() - 0.5D) * 0.22D * basis.scale;
            double jy = (rand.nextDouble() - 0.5D) * 0.22D * basis.scale;
            double jz = (rand.nextDouble() - 0.5D) * 0.22D * basis.scale;
            level.addParticle(WIND_MICRO_DUST,
                    tip.x + jx, tip.y + jy, tip.z + jz,
                    drift.x, drift.y, drift.z);
        }
    }

    private static void tickAquaticDiveFx(ClientLevel level, TamableAnimal dragon) {
        boolean inWater = dragon.isInWater();
        Boolean prevObj = LAST_IN_WATER.put(dragon.getId(), inWater);
        boolean wasInWater = prevObj != null && prevObj;
        RandomSource rand = level.random;
        float scale = Mth.clamp(IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0F, 0.55F, 2.8F);

        if (prevObj != null && inWater != wasInWater) {
            double dx = dragon.getX() - dragon.xo;
            double dy = dragon.getY() - dragon.yo;
            double dz = dragon.getZ() - dragon.zo;
            double speed = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (speed > 0.18D) {
                double surfaceY = findSurfaceWaterY(level, dragon);
                float splashStrength = Mth.clamp((float) (speed * 0.95D), 0.35F, 1.0F);
                spawnDownwashRing(dragon.getId(), new Vec3(dragon.getX(), surfaceY + 0.05D, dragon.getZ()),
                        scale * 1.15F, splashStrength, SURFACE_WATER);

                int droplets = 14 + (int) (splashStrength * 18);
                for (int i = 0; i < droplets; i++) {
                    double angle = (i / (double) droplets) * Mth.TWO_PI + rand.nextDouble() * 0.3D;
                    double rad = (0.45D + rand.nextDouble() * 1.35D) * scale;
                    double sx = dragon.getX() + Math.cos(angle) * rad;
                    double sz = dragon.getZ() + Math.sin(angle) * rad;
                    double outSpeed = (0.09D + rand.nextDouble() * 0.14D) * (0.75D + splashStrength * 0.5D);
                    double upSpeed = (0.16D + rand.nextDouble() * 0.26D) * (0.75D + splashStrength * 0.65D);
                    level.addParticle(ParticleTypes.SPLASH, sx, surfaceY + 0.08D, sz,
                            Math.cos(angle) * outSpeed, upSpeed, Math.sin(angle) * outSpeed);
                    if ((i & 1) == 0) {
                        level.addParticle(ParticleTypes.BUBBLE_POP, sx, surfaceY + 0.05D, sz,
                                Math.cos(angle) * outSpeed * 0.5D, upSpeed * 0.35D, Math.sin(angle) * outSpeed * 0.5D);
                    }
                }
            }
        }

        if (!inWater) {
            return;
        }

        Vec3 vel = new Vec3(dragon.getX() - dragon.xo, dragon.getY() - dragon.yo, dragon.getZ() - dragon.zo);
        double swimSpeed = vel.length();
        if (swimSpeed < 0.08D || swimSpeed > 6.0D) {
            return;
        }

        Vec3 back = vel.scale(-1.0D / swimSpeed);
        DragonBasis basis = computeBasis(dragon, 1.0F);
        int count = Mth.clamp(2 + (int) (swimSpeed * 6.0D), 2, 7);

        for (int i = 0; i < count; i++) {
            Vec3 anchor;
            if (i == 0) {
                anchor = basis.leftTip;
            } else if (i == 1) {
                anchor = basis.rightTip;
            } else {
                double lat = (rand.nextDouble() - 0.5D) * 1.5D * scale;
                double vert = (rand.nextDouble() - 0.5D) * 0.7D * scale;
                double along = (rand.nextDouble() - 0.35D) * 1.8D * scale;
                anchor = basis.spineCenter
                        .add(basis.right.scale(lat))
                        .add(basis.up.scale(vert))
                        .add(back.scale(along));
            }
            if (!level.getFluidState(BlockPos.containing(anchor)).is(FluidTags.WATER)) {
                continue;
            }
            double drift = 0.06D + swimSpeed * 0.22D;
            level.addParticle(ParticleTypes.BUBBLE,
                    anchor.x, anchor.y, anchor.z,
                    back.x * drift + (rand.nextDouble() - 0.5D) * 0.04D,
                    back.y * drift + 0.025D,
                    back.z * drift + (rand.nextDouble() - 0.5D) * 0.04D);
        }
    }

    private static double findSurfaceWaterY(ClientLevel level, TamableAnimal dragon) {
        int bx = Mth.floor(dragon.getX());
        int bz = Mth.floor(dragon.getZ());
        int baseY = Mth.floor(dragon.getY());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dy = 4; dy >= -3; dy--) {
            pos.set(bx, baseY + dy, bz);
            FluidState fs = level.getFluidState(pos);
            if (fs.is(FluidTags.WATER)) {
                return (baseY + dy) + Math.max(0.85D, fs.getHeight(level, pos));
            }
        }
        return dragon.getY() + 0.5D;
    }

    private static void emitQuad(
            VertexConsumer buf,
            Matrix4f matrix,
            Matrix3f normalMatrix,
            Vec3 originWorld,
            Vec3 camPos,
            Vec3 p0, Vec3 p1,
            Vec3 s0, Vec3 s1,
            double w0, double w1,
            float u0, float u1,
            float r0, float g0, float b0, float a0,
            float r1, float g1, float b1, float a1
    ) {
        double mx = (p0.x + p1.x) * 0.5D;
        double my = (p0.y + p1.y) * 0.5D;
        double mz = (p0.z + p1.z) * 0.5D;
        double nx = camPos.x - mx;
        double ny = camPos.y - my;
        double nz = camPos.z - mz;
        double nLen = Math.sqrt(nx * nx + ny * ny + nz * nz);
        float fnx;
        float fny;
        float fnz;
        if (nLen > 1.0E-5D) {
            fnx = (float) (nx / nLen);
            fny = (float) (ny / nLen);
            fnz = (float) (nz / nLen);
        } else {
            fnx = 0.0F;
            fny = 1.0F;
            fnz = 0.0F;
        }

        DraconicRenderTypes.emitVfxVertex(buf, matrix, normalMatrix,
                (float) (p0.x + s0.x * w0 - originWorld.x),
                (float) (p0.y + s0.y * w0 - originWorld.y),
                (float) (p0.z + s0.z * w0 - originWorld.z),
                r0, g0, b0, a0, u0, 0.0F, fnx, fny, fnz, activeShaderBloom);
        DraconicRenderTypes.emitVfxVertex(buf, matrix, normalMatrix,
                (float) (p0.x - s0.x * w0 - originWorld.x),
                (float) (p0.y - s0.y * w0 - originWorld.y),
                (float) (p0.z - s0.z * w0 - originWorld.z),
                r0, g0, b0, a0, u0, 1.0F, fnx, fny, fnz, activeShaderBloom);
        DraconicRenderTypes.emitVfxVertex(buf, matrix, normalMatrix,
                (float) (p1.x - s1.x * w1 - originWorld.x),
                (float) (p1.y - s1.y * w1 - originWorld.y),
                (float) (p1.z - s1.z * w1 - originWorld.z),
                r1, g1, b1, a1, u1, 1.0F, fnx, fny, fnz, activeShaderBloom);
        DraconicRenderTypes.emitVfxVertex(buf, matrix, normalMatrix,
                (float) (p1.x + s1.x * w1 - originWorld.x),
                (float) (p1.y + s1.y * w1 - originWorld.y),
                (float) (p1.z + s1.z * w1 - originWorld.z),
                r1, g1, b1, a1, u1, 0.0F, fnx, fny, fnz, activeShaderBloom);
    }

    private static DragonBasis computeBasis(TamableAnimal dragon, float partialTick) {
        float scale = IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0F;
        Vec3 spineCenter = DragonMath.computeSpinePivotPos(dragon, partialTick);
        Quaternionf bodyQuat = DragonMath.computeDragonBodyQuaternion(dragon, partialTick, 1.0F, 1.0F);

        Vector3f fwdV = new Vector3f(0.0F, 0.0F, 1.0F).rotate(bodyQuat);
        Vector3f upV = new Vector3f(0.0F, 1.0F, 0.0F).rotate(bodyQuat);
        Vector3f leftV = new Vector3f(1.0F, 0.0F, 0.0F).rotate(bodyQuat);

        Vec3 fwd = new Vec3(fwdV.x(), fwdV.y(), fwdV.z());
        Vec3 up = new Vec3(upV.x(), upV.y(), upV.z());
        Vec3 right = new Vec3(-leftV.x(), -leftV.y(), -leftV.z());

        float wingFold = 0.0F;
        if (dragon instanceof DragonMomentumAccess momentum) {
            wingFold = Mth.clamp(momentum.draconicimpulse$getInterpolatedWingFold(partialTick), 0.0F, 1.0F);
        }
        float flare = 0.0F;
        float flapY = 0.0F;
        if (dragon instanceof DragonFlightAnimAccess anim) {
            flare = Mth.clamp(anim.draconicimpulse$getInterpolatedFlareFactor(partialTick), 0.0F, 1.0F);
            float phase = anim.draconicimpulse$getInterpolatedWingPhase(partialTick);
            float amp = anim.draconicimpulse$getInterpolatedFlapAmplitude(partialTick);
            flapY = Mth.sin(phase) * 0.65F * amp;
        }
        if (dragon instanceof DragonRescueAccess rescue) {
            if (rescue.draconicimpulse$isAerialRescueDiving()) {
                wingFold = Math.max(wingFold, 0.92F);
            }
            float rescueFlare = rescue.draconicimpulse$getInterpolatedRescueFlare(partialTick);
            if (rescueFlare > 0.01F) {
                flare = Math.max(flare, rescueFlare);
                wingFold *= (1.0F - rescueFlare * 0.90F);
            }
        }

        double span = scale * Mth.lerp(wingFold, 3.05D, 1.35D) * (1.0D + 0.12D * flare);
        double fwdOff = scale * (0.12D - 1.25D * wingFold + 0.58D * flare);
        double upOff = scale * (0.44D - 0.14D * wingFold + 0.18D * flare + flapY);

        Vec3 wingCenter = spineCenter.add(fwd.scale(fwdOff)).add(up.scale(upOff));
        Vec3 rightTip = wingCenter.add(right.scale(span));
        Vec3 leftTip = wingCenter.subtract(right.scale(span));

        return new DragonBasis(spineCenter, fwd, right, up, leftTip, rightTip, scale, wingFold);
    }

    private static void tickLightMountTrail(LivingEntity mount, boolean enabled) {
        if (!mount.isAlive() || mount.isRemoved()) {
            TRAILS.remove(mount.getId());
            return;
        }
        DragonTrailState state = TRAILS.get(mount.getId());
        boolean mountedAir = enabled
                && LightMounts.isControlledLightMount(mount)
                && LightMounts.isLightMountAirborne(mount);

        float emitStrength = 0.0F;
        if (mountedAir && mount instanceof LightMountFlightAccess flight) {
            float speedInt = Mth.clamp(flight.draconicimpulse$getSpeedIntensity(1.0F), 0.0F, 1.0F);
            float dive = Mth.clamp(flight.draconicimpulse$getDiveFactor(1.0F), 0.0F, 1.0F);
            if (speedInt > 0.22F) {
                emitStrength = Mth.clamp((speedInt - 0.22F) / 0.78F, 0.0F, 1.0F);
            }
            if (dive > 0.28F) {
                emitStrength = Math.max(emitStrength, dive * 0.78F);
            }
        }

        if (emitStrength > 0.02F) {
            if (state == null) {
                state = new DragonTrailState();
                TRAILS.put(mount.getId(), state);
            }
            state.lastSeenTick = clientTickCounter;
            state.active = true;
            state.advanceAges(1.30F);

            Vec3[] tips = computeLightMountWingTips(mount, 1.0F);
            float widthScale = 0.050F + 0.038F * emitStrength;
            float alphaScale = Mth.clamp(0.30F + 0.36F * emitStrength, 0.0F, 0.68F);
            state.leftWing.push(tips[0], widthScale, alphaScale);
            state.rightWing.push(tips[1], widthScale, alphaScale);
        } else if (state != null) {
            state.lastSeenTick = clientTickCounter;
            state.active = false;
            state.advanceAges(mountedAir ? 1.85F : 2.80F);
            if (state.isEmpty()) {
                TRAILS.remove(mount.getId());
            }
        }
    }

    private static Vec3[] computeLightMountWingTips(LivingEntity mount, float partialTick) {
        boolean isAmp = IafCompat.isAmphithere(mount);
        double mx = Mth.lerp(partialTick, mount.xo, mount.getX());
        double my = Mth.lerp(partialTick, mount.yo, mount.getY());
        double mz = Mth.lerp(partialTick, mount.zo, mount.getZ());

        float yaw = Mth.rotLerp(partialTick, mount.yBodyRotO, mount.yBodyRot);
        float pitch = 0.0F;
        float bank = 0.0F;
        float dive = 0.0F;
        float flapY = 0.0F;
        if (mount instanceof LightMountFlightAccess flight) {
            pitch = flight.draconicimpulse$getPitchAngle(partialTick);
            bank = flight.draconicimpulse$getBankAngle(partialTick);
            dive = Mth.clamp(flight.draconicimpulse$getDiveFactor(partialTick), 0.0F, 1.0F);
            float phase = flight.draconicimpulse$getWingPhase(partialTick);
            float amp = flight.draconicimpulse$getFlapAmp(partialTick);
            flapY = Mth.sin(phase) * (isAmp ? 0.56F : 0.48F) * amp;
        }

        Quaternionf q = new Quaternionf().rotationYXZ(-yaw * Mth.DEG_TO_RAD, pitch * Mth.DEG_TO_RAD, bank * Mth.DEG_TO_RAD);
        Vector3f fwdV = new Vector3f(0.0F, 0.0F, 1.0F).rotate(q);
        Vector3f upV = new Vector3f(0.0F, 1.0F, 0.0F).rotate(q);
        Vector3f leftV = new Vector3f(1.0F, 0.0F, 0.0F).rotate(q);

        Vec3 fwd = new Vec3(fwdV.x(), fwdV.y(), fwdV.z());
        Vec3 up = new Vec3(upV.x(), upV.y(), upV.z());
        Vec3 right = new Vec3(-leftV.x(), -leftV.y(), -leftV.z());

        double pivotUp = isAmp ? 1.02D : 1.38D;
        double span = isAmp ? Mth.lerp(dive, 2.75D, 1.35D) : Mth.lerp(dive, 2.30D, 1.25D);
        double fwdOff = isAmp ? (0.05D - 0.80D * dive) : (0.14D - 0.62D * dive);
        double upOff = (isAmp ? 0.14D : 0.16D) + flapY;

        Vec3 center = new Vec3(mx, my + pivotUp, mz).add(fwd.scale(fwdOff)).add(up.scale(upOff));
        return new Vec3[] { center.subtract(right.scale(span)), center.add(right.scale(span)) };
    }

    private static final class GroundRing {
        final int ownerDragonId;
        final Vec3 center;
        final double startRadius;
        final double maxRadius;
        final float scale;
        final float strength;
        final float maxAge;
        final boolean isDownwash;
        final int surfaceType;
        float age = 0.0F;
        float prevAge = 0.0F;

        GroundRing(
                int ownerDragonId,
                Vec3 center,
                double startRadius,
                double maxRadius,
                float scale,
                float strength,
                float maxAge,
                boolean isDownwash,
                int surfaceType
        ) {
            this.ownerDragonId = ownerDragonId;
            this.center = center;
            this.startRadius = startRadius;
            this.maxRadius = maxRadius;
            this.scale = scale;
            this.strength = strength;
            this.maxAge = maxAge;
            this.isDownwash = isDownwash;
            this.surfaceType = surfaceType;
        }
    }

    private static final class WakeSample {
        Vec3 center;
        Vec3 right;
        float scale;
        float strength;
        boolean isLava;
        boolean breakAfter;
        float age;
    }

    private static final class SurfaceWakeState {
        private final WakeSample[] samples = new WakeSample[WAKE_CAPACITY];
        private int head = 0;
        private int size = 0;
        long lastPushTick = 0L;

        SurfaceWakeState() {
            for (int i = 0; i < WAKE_CAPACITY; i++) {
                this.samples[i] = new WakeSample();
            }
        }

        void push(Vec3 center, Vec3 right, float scale, float strength, boolean isLava, boolean breakFromPrev) {
            boolean disconnect = breakFromPrev;
            if (!disconnect && this.size > 0) {
                WakeSample prev = this.samples[this.head];
                if (prev.isLava != isLava || prev.center.distanceToSqr(center) > MAX_SEGMENT_JUMP_SQR) {
                    disconnect = true;
                }
            }
            this.head = (this.head + 1) % WAKE_CAPACITY;
            WakeSample slot = this.samples[this.head];
            slot.center = center;
            slot.right = right;
            slot.scale = scale;
            slot.strength = strength;
            slot.isLava = isLava;
            slot.breakAfter = disconnect;
            slot.age = 0.0F;
            if (this.size < WAKE_CAPACITY) {
                this.size++;
            }
        }

        void advanceAges(float delta) {
            int valid = 0;
            for (int i = 0; i < this.size; i++) {
                WakeSample s = getFromNewest(i);
                s.age += delta;
                float limit = s.isLava ? MAX_LAVA_WAKE_AGE : MAX_WATER_WAKE_AGE;
                if (s.age < limit) {
                    valid = i + 1;
                }
            }
            this.size = valid;
        }

        WakeSample getFromNewest(int offset) {
            if (offset < 0 || offset >= this.size) {
                return null;
            }
            int idx = (this.head - offset + WAKE_CAPACITY) % WAKE_CAPACITY;
            return this.samples[idx];
        }

        boolean isEmpty() {
            return this.size == 0;
        }
    }

    private static final class DragonBasis {
        final Vec3 spineCenter;
        final Vec3 fwd;
        final Vec3 right;
        final Vec3 up;
        final Vec3 leftTip;
        final Vec3 rightTip;
        final float scale;
        final float wingFold;

        DragonBasis(Vec3 spineCenter, Vec3 fwd, Vec3 right, Vec3 up,
                    Vec3 leftTip, Vec3 rightTip, float scale, float wingFold) {
            this.spineCenter = spineCenter;
            this.fwd = fwd;
            this.right = right;
            this.up = up;
            this.leftTip = leftTip;
            this.rightTip = rightTip;
            this.scale = scale;
            this.wingFold = wingFold;
        }
    }

    private static final class TrailSample {
        Vec3 pos;
        float age;
        float widthScale;
        float alphaScale;
    }

    private static final class TrailRingBuffer {
        private final TrailSample[] samples = new TrailSample[RING_CAPACITY];
        private int head = 0;
        private int size = 0;

        TrailRingBuffer() {
            for (int i = 0; i < RING_CAPACITY; i++) {
                this.samples[i] = new TrailSample();
            }
        }

        void push(Vec3 pos, float widthScale, float alphaScale) {
            if (this.size > 0) {
                TrailSample prev = this.samples[this.head];
                if (prev.pos.distanceToSqr(pos) > MAX_SEGMENT_JUMP_SQR) {
                    clear();
                }
            }
            this.head = (this.head + 1) % RING_CAPACITY;
            TrailSample slot = this.samples[this.head];
            slot.pos = pos;
            slot.age = 0.0F;
            slot.widthScale = widthScale;
            slot.alphaScale = alphaScale;
            if (this.size < RING_CAPACITY) {
                this.size++;
            }
        }

        void advanceAges(float delta) {
            int valid = 0;
            for (int i = 0; i < this.size; i++) {
                TrailSample s = getFromNewest(i);
                s.age += delta;
                if (s.age < MAX_POINT_AGE) {
                    valid = i + 1;
                }
            }
            this.size = valid;
        }

        TrailSample getFromNewest(int offset) {
            if (offset < 0 || offset >= this.size) {
                return null;
            }
            int idx = (this.head - offset + RING_CAPACITY) % RING_CAPACITY;
            return this.samples[idx];
        }

        void clear() {
            this.size = 0;
        }

        boolean isEmpty() {
            return this.size == 0;
        }
    }

    private static final class DragonTrailState {
        final TrailRingBuffer leftWing = new TrailRingBuffer();
        final TrailRingBuffer rightWing = new TrailRingBuffer();
        long lastSeenTick = 0L;
        boolean active = false;

        void advanceAges(float delta) {
            this.leftWing.advanceAges(delta);
            this.rightWing.advanceAges(delta);
        }

        boolean isEmpty() {
            return this.leftWing.isEmpty() && this.rightWing.isEmpty();
        }
    }
}
