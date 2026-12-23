package com.draconicimpulse.client;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafDragon;
import com.draconicimpulse.entity.DragonFlightAnimAccess;
import com.draconicimpulse.entity.DragonMomentumAccess;
import com.draconicimpulse.entity.DragonPlatformAccess;
import com.draconicimpulse.entity.LightMountFlightAccess;
import com.draconicimpulse.entity.LightMounts;

import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public final class DownwashFX {
    private static final double MAX_EFFECT_DIST_SQR = 48.0D * 48.0D;

    private static final Map<Integer, DownwashTracker> TRACKERS = new HashMap<>();
    private static ClientLevel lastLevel = null;
    private static long tickCounter = 0L;
    private static float waterWakeAudioStrength = 0.0F;
    private static float waterWakeSpeedNorm = 0.0F;
    private static float waterWakeProx = 0.0F;
    private static double waterWakeX = 0.0D;
    private static double waterWakeY = 0.0D;
    private static double waterWakeZ = 0.0D;

    private DownwashFX() {
    }

    public static void clear() {
        TRACKERS.clear();
        lastLevel = null;
        resetWaterWakeAudio();
    }

    public static void resetWaterWakeAudio() {
        waterWakeAudioStrength = 0.0F;
        waterWakeSpeedNorm = 0.0F;
        waterWakeProx = 0.0F;
    }

    public static float getWaterWakeAudioStrength() {
        return waterWakeAudioStrength;
    }

    public static float getWaterWakeSpeedNorm() {
        return waterWakeSpeedNorm;
    }

    public static float getWaterWakeProx() {
        return waterWakeProx;
    }

    public static double getWaterWakeX() {
        return waterWakeX;
    }

    public static double getWaterWakeY() {
        return waterWakeY;
    }

    public static double getWaterWakeZ() {
        return waterWakeZ;
    }

    private static void recordWaterWakeAudio(
            Minecraft mc,
            Entity mount,
            double x,
            double y,
            double z,
            float strength,
            float speedNorm,
            float prox
    ) {
        if (mc.player == null || strength <= 0.0F) {
            return;
        }
        float distAtten = 1.0F;
        if (mount != mc.player.getVehicle()) {
            double dist = Math.sqrt(mount.distanceToSqr(mc.player));
            distAtten = Mth.clamp((float) (1.0D - dist / 28.0D), 0.0F, 1.0F);
        }
        float eff = Mth.clamp(strength * distAtten, 0.0F, 1.0F);
        if (eff > waterWakeAudioStrength) {
            waterWakeAudioStrength = eff;
            waterWakeSpeedNorm = speedNorm;
            waterWakeProx = prox;
            waterWakeX = x;
            waterWakeY = y;
            waterWakeZ = z;
        }
    }

    public static void tickDownwash(Minecraft mc) {
        resetWaterWakeAudio();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        if (level != lastLevel) {
            TRACKERS.clear();
            lastLevel = level;
        }
        tickCounter++;

        RandomSource rand = level.random;
        Entity ridden = mc.player.getVehicle();

        boolean dragonDownwash = DraconicImpulseConfig.isDragonDownwashEnabled();
        boolean lightEffects = DraconicImpulseConfig.isLightMountFlightEffectsEnabled();
        if (!dragonDownwash && !lightEffects) {
            if (!TRACKERS.isEmpty()) {
                TRACKERS.clear();
            }
            return;
        }

        for (Entity entity : level.entitiesForRendering()) {
            if (lightEffects && entity instanceof LivingEntity mount && LightMounts.isControlledLightMount(mount)) {
                if (mount != ridden && mount.distanceToSqr(mc.player) > MAX_EFFECT_DIST_SQR) {
                    continue;
                }
                if (LightMounts.isLightMountAirborne(mount)) {
                    spawnLightMountDownwash(level, mount, rand);
                }
                continue;
            }
            if (!dragonDownwash || !(IafCompat.asDragonObj(entity) instanceof TamableAnimal dragon)) {
                continue;
            }
            IafDragon iaf = IafCompat.dragon(dragon);
            if (!dragon.isAlive() || dragon.isRemoved() || iaf.iaf$isModelDead() || iaf.iaf$isSleeping()) {
                TRACKERS.remove(dragon.getId());
                continue;
            }
            if (dragon != ridden && dragon.distanceToSqr(mc.player) > MAX_EFFECT_DIST_SQR) {
                continue;
            }

            boolean groundedOrResting = dragon.onGround()
                    || dragon.isOrderedToSit()
                    || dragon.isPassenger();
            boolean flyingFlag = !groundedOrResting && (iaf.iaf$isFlying() || iaf.iaf$isHovering());
            boolean syncedAirborne = !groundedOrResting
                    && dragon instanceof DragonPlatformAccess platform
                    && platform.draconicimpulse$isAirborneHovering();
            float airBlend = dragon instanceof DragonFlightAnimAccess anim
                    ? anim.draconicimpulse$getInterpolatedAirBlend(1.0F)
                    : 0.0F;
            boolean animAirborne = !groundedOrResting
                    && (iaf.iaf$getFlyProgress() > 0.25F || iaf.iaf$getHoverProgress() > 0.25F || airBlend > 0.25F);
            boolean submerged = (dragon.isInWater() || dragon.isInLava()) && !flyingFlag && !syncedAirborne && !animAirborne;
            boolean airborne = !groundedOrResting && !submerged && (syncedAirborne || flyingFlag || animAirborne);
            if (!airborne) {
                continue;
            }

            spawnDragonDownwash(level, dragon, rand);
        }

        if (!TRACKERS.isEmpty() && (tickCounter & 31L) == 0L) {
            Iterator<Map.Entry<Integer, DownwashTracker>> it = TRACKERS.entrySet().iterator();
            while (it.hasNext()) {
                if (tickCounter - it.next().getValue().lastSeenTick > 40L) {
                    it.remove();
                }
            }
        }
    }

    private static void spawnDragonDownwash(ClientLevel level, TamableAnimal dragon, RandomSource rand) {
        float renderSize = Math.max(0.5F, IafCompat.dragon(dragon).iaf$getRenderSize());
        float dragonScale = Mth.clamp(renderSize / 3.0F, 0.55F, 5.5F);
        float visualScale = Mth.clamp(0.75F + dragonScale * 0.52F, 0.85F, 2.90F);

        double maxAltitude = Mth.clamp(10.0D + renderSize * 0.50D, 12.0D, 24.0D);
        SurfaceHit hit = probeSurface(level, dragon, dragon.getX(), dragon.getY(), dragon.getZ(), maxAltitude, dragonScale);
        if (hit == null) {
            return;
        }

        int surfaceType = hit.surfaceType;
        BlockState foundSolid = hit.solidState;
        double surfaceY = hit.surfaceY;

        double altitude = dragon.getY() - surfaceY;
        if (altitude < -1.5D || altitude > maxAltitude) {
            return;
        }

        float linearProx = Mth.clamp(1.0F - (float) (Math.max(0.0D, altitude) / maxAltitude), 0.0F, 1.0F);
        float proximity = linearProx * (0.52F + 0.48F * linearProx);

        DownwashTracker tracker = TRACKERS.computeIfAbsent(dragon.getId(), id -> new DownwashTracker());
        tracker.lastSeenTick = tickCounter;

        float downstrokePulse;
        boolean downstrokePeak = false;
        boolean flapping = true;
        if (dragon instanceof DragonFlightAnimAccess anim) {
            float prevPhase = anim.draconicimpulse$getInterpolatedWingPhase(0.0F);
            float currPhase = anim.draconicimpulse$getInterpolatedWingPhase(1.0F);
            float flapAmp = Mth.clamp(anim.draconicimpulse$getInterpolatedFlapAmplitude(1.0F), 0.0F, 1.0F);
            flapping = flapAmp > 0.25F;

            float prevDown = Mth.sin(prevPhase - 0.55F);
            float currDown = Mth.sin(currPhase - 0.55F);
            float posDown = Mth.clamp(currDown, 0.0F, 1.0F);
            downstrokePulse = flapping ? (posDown * posDown * flapAmp) : 0.0F;

            if (flapping && prevDown < 0.70F && currDown >= 0.70F && (tickCounter - tracker.lastRingTick) >= 16L) {
                downstrokePeak = true;
            }
        } else {
            float fallbackPhase = dragon.tickCount * 0.31F;
            float prevDown = Mth.sin((dragon.tickCount - 1) * 0.31F);
            float currDown = Mth.sin(fallbackPhase);
            downstrokePulse = Mth.clamp(currDown, 0.0F, 1.0F);
            if (prevDown < 0.75F && currDown >= 0.75F && (tickCounter - tracker.lastRingTick) >= 18L) {
                downstrokePeak = true;
            }
        }

        double dx = dragon.getX() - dragon.xo;
        double dz = dragon.getZ() - dragon.zo;
        double dispHoriz = (dx * dx + dz * dz < 100.0D) ? Math.sqrt(dx * dx + dz * dz) : 0.0D;
        double horizSpeed = dispHoriz;
        float sprintIntensity = 0.0F;
        float boostFactor = 0.0F;
        boolean aerialSprinting = false;
        if (dragon instanceof DragonMomentumAccess momentum) {
            horizSpeed = Math.max(momentum.draconicimpulse$getRealHorizSpeed(), dispHoriz);
            sprintIntensity = Mth.clamp(momentum.draconicimpulse$getSpeedIntensity(), 0.0F, 1.0F);
            boostFactor = Mth.clamp(momentum.draconicimpulse$getBoostFactor(), 0.0F, 1.0F);
            aerialSprinting = momentum.draconicimpulse$isAerialSprinting();
        }

        double centerX = dragon.getX() - dx * 0.35D;
        double centerZ = dragon.getZ() - dz * 0.35D;

        double maxWakeAltitude = Mth.clamp(7.5D + renderSize * 0.35D, 8.5D, 16.0D);
        boolean isFluidSurface = surfaceType == DragonWindTrailRenderer.SURFACE_WATER
                || surfaceType == DragonWindTrailRenderer.SURFACE_LAVA;
        boolean fastSkim = isFluidSurface
                && altitude <= maxWakeAltitude
                && (horizSpeed >= 0.12D || (boostFactor > 0.05F && horizSpeed >= 0.08D));

        if (fastSkim) {
            Vec3 fwdHoriz = resolveHorizontalForward(dragon, dx, dz);
            float wakeProx = Mth.clamp(1.0F - (float) (Math.max(0.0D, altitude) / maxWakeAltitude), 0.0F, 1.0F);
            float speedNorm = Mth.clamp((float) ((horizSpeed - 0.10D) / 0.75D), 0.0F, 1.0F);
            float wakeStrength = wakeProx * (0.55F + 0.45F * speedNorm) * (1.0F + 0.35F * boostFactor);
            boolean isLava = surfaceType == DragonWindTrailRenderer.SURFACE_LAVA;

            // Lift wake above fluid top so animated shader waves do not z-cull it
            DragonWindTrailRenderer.pushSurfaceWake(
                    dragon.getId(),
                    new Vec3(centerX, surfaceY + 0.20D, centerZ),
                    fwdHoriz,
                    visualScale,
                    wakeStrength,
                    isLava
            );

            if (isLava) {
                spawnLavaWakeParticles(level, centerX, surfaceY, centerZ, fwdHoriz, visualScale, wakeStrength, rand);
            } else {
                spawnWaterWakeParticles(level, centerX, surfaceY, centerZ, fwdHoriz, visualScale, wakeStrength, rand);
                recordWaterWakeAudio(Minecraft.getInstance(), dragon, centerX, surfaceY, centerZ,
                        wakeStrength * Mth.clamp(0.70F + visualScale * 0.18F, 0.70F, 1.15F), speedNorm, wakeProx);
            }
        }

        boolean riderMoving = dragon.getControllingPassenger() instanceof net.minecraft.world.entity.player.Player rider
                && rider.isLocalPlayer()
                && (Math.abs(rider.zza) > 0.05F || Math.abs(rider.xxa) > 0.05F);
        if (horizSpeed > 0.12D || aerialSprinting || boostFactor > 0.02F || sprintIntensity > 0.08F || riderMoving) {
            return;
        }

        if (flapping && !downstrokePeak && proximity > 0.10F && (tickCounter - tracker.lastRingTick) >= 24L) {
            downstrokePeak = true;
        }

        float sizeFactor = Mth.clamp(0.72F + visualScale * 0.42F, 0.72F, 2.05F);
        float flapFactor = flapping ? (0.45F + 0.75F * downstrokePulse) : 0.22F;
        float windStrength = proximity * sizeFactor * flapFactor;

        double baseRingRadius = (1.10D + visualScale * 1.15D) * (0.82D + 0.30D * (1.0D - linearProx));
        float pulseMultiplier = downstrokePeak ? 1.35F : (flapping ? (0.50F + 0.65F * downstrokePulse) : 0.35F);

        if (flapping && downstrokePeak && windStrength > 0.08F) {
            boolean allowRing = surfaceType != DragonWindTrailRenderer.SURFACE_LAVA || windStrength > 0.22F;
            if (allowRing) {
                tracker.lastRingTick = tickCounter;
                float ringStrength = Mth.clamp(windStrength * (surfaceType == DragonWindTrailRenderer.SURFACE_LAVA ? 0.65F : 0.92F), 0.38F, 1.0F);
                double ringLift = surfaceType == DragonWindTrailRenderer.SURFACE_WATER ? 0.22D : 0.15D;
                DragonWindTrailRenderer.spawnDownwashRing(
                        dragon.getId(),
                        new Vec3(centerX, surfaceY + ringLift, centerZ),
                        visualScale,
                        ringStrength,
                        surfaceType
                );
            }
        }

        boolean emitParticles = downstrokePeak || (flapping ? (downstrokePulse > 0.15F || (tickCounter & 1L) == 0L) : ((tickCounter % 3L) == 0L));
        if (!emitParticles) {
            return;
        }

        if (surfaceType == DragonWindTrailRenderer.SURFACE_WATER) {
            spawnWaterDownwash(level, centerX, surfaceY, centerZ, baseRingRadius, visualScale, windStrength, pulseMultiplier, rand);
        } else if (surfaceType == DragonWindTrailRenderer.SURFACE_LAVA) {
            spawnLavaDownwash(level, centerX, surfaceY, centerZ, baseRingRadius, windStrength, pulseMultiplier, rand);
        } else if (foundSolid != null) {
            spawnSolidGroundDownwash(level, centerX, surfaceY, centerZ, foundSolid, baseRingRadius, visualScale, windStrength, pulseMultiplier, rand);
        }
    }

    private static SurfaceHit probeSurface(
            ClientLevel level,
            Entity entity,
            double x,
            double y,
            double z,
            double maxAltitude,
            float lateralSpan
    ) {
        SurfaceHit center = probeColumn(level, entity, x, y, z, maxAltitude);
        if (center != null && (y - center.surfaceY) <= 4.0D) {
            return center;
        }
        double probeOffset = Mth.clamp(lateralSpan * 0.65D, 1.2D, 3.2D);
        double[][] offsets = {{probeOffset, 0.0D}, {-probeOffset, 0.0D}, {0.0D, probeOffset}, {0.0D, -probeOffset}};
        SurfaceHit best = center;
        for (double[] off : offsets) {
            SurfaceHit candidate = probeColumn(level, entity, x + off[0], y, z + off[1], maxAltitude);
            if (candidate != null && (best == null || candidate.surfaceY > best.surfaceY)) {
                best = candidate;
            }
        }
        return best;
    }

    private static SurfaceHit probeColumn(
            ClientLevel level,
            Entity entity,
            double x,
            double y,
            double z,
            double maxAltitude
    ) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        int startY = Mth.floor(y + 1.0D);

        pos.set(bx, startY, bz);
        FluidState startFluid = level.getFluidState(pos);
        if (startFluid.is(FluidTags.WATER) || startFluid.is(FluidTags.LAVA)) {
            int topY = startY;
            for (int up = 1; up <= 3; up++) {
                pos.set(bx, startY + up, bz);
                FluidState above = level.getFluidState(pos);
                if (above.is(FluidTags.WATER) || above.is(FluidTags.LAVA)) {
                    topY = startY + up;
                    startFluid = above;
                } else {
                    break;
                }
            }
            pos.set(bx, topY, bz);
            int type = startFluid.is(FluidTags.LAVA)
                    ? DragonWindTrailRenderer.SURFACE_LAVA
                    : DragonWindTrailRenderer.SURFACE_WATER;
            double sy = topY + Math.max(0.85D, startFluid.getHeight(level, pos));
            return new SurfaceHit(type, null, sy);
        }

        Vec3 rayStart = new Vec3(x, y + 1.0D, z);
        Vec3 rayEnd = new Vec3(x, y - maxAltitude - 2.0D, z);
        BlockHitResult clipHit = level.clip(new ClipContext(rayStart, rayEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, entity));
        if (clipHit.getType() == HitResult.Type.BLOCK) {
            BlockPos hitPos = clipHit.getBlockPos();
            FluidState fluid = level.getFluidState(hitPos);
            if (fluid.is(FluidTags.WATER)) {
                double sy = hitPos.getY() + Math.max(0.85D, fluid.getHeight(level, hitPos));
                return new SurfaceHit(DragonWindTrailRenderer.SURFACE_WATER, null, sy);
            }
            if (fluid.is(FluidTags.LAVA)) {
                double sy = hitPos.getY() + Math.max(0.85D, fluid.getHeight(level, hitPos));
                return new SurfaceHit(DragonWindTrailRenderer.SURFACE_LAVA, null, sy);
            }
            BlockState state = level.getBlockState(hitPos);
            if (!state.isAir()) {
                VoxelShape shape = state.getCollisionShape(level, hitPos);
                double sy = shape.isEmpty() ? clipHit.getLocation().y : hitPos.getY() + shape.max(Direction.Axis.Y);
                return new SurfaceHit(DragonWindTrailRenderer.SURFACE_GROUND, state, sy);
            }
        }

        int scanDepth = (int) Math.ceil(maxAltitude) + 2;
        for (int dy = 0; dy <= scanDepth; dy++) {
            pos.set(bx, startY - dy, bz);
            FluidState fluid = level.getFluidState(pos);
            if (fluid.is(FluidTags.WATER)) {
                return new SurfaceHit(DragonWindTrailRenderer.SURFACE_WATER, null, pos.getY() + Math.max(0.85D, fluid.getHeight(level, pos)));
            }
            if (fluid.is(FluidTags.LAVA)) {
                return new SurfaceHit(DragonWindTrailRenderer.SURFACE_LAVA, null, pos.getY() + Math.max(0.85D, fluid.getHeight(level, pos)));
            }
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && state.getFluidState().isEmpty()) {
                VoxelShape shape = state.getCollisionShape(level, pos);
                if (!shape.isEmpty()) {
                    return new SurfaceHit(DragonWindTrailRenderer.SURFACE_GROUND, state, pos.getY() + shape.max(Direction.Axis.Y));
                }
            }
        }
        return null;
    }

    private record SurfaceHit(int surfaceType, BlockState solidState, double surfaceY) {
    }

    private static void spawnLightMountDownwash(ClientLevel level, LivingEntity mount, RandomSource rand) {
        float scale = IafCompat.isAmphithere(mount) ? 0.50F : 0.46F;
        double maxAltitude = 6.0D;
        int scanDepth = 7;

        BlockPos.MutableBlockPos checkPos = new BlockPos.MutableBlockPos();
        int baseX = Mth.floor(mount.getX());
        int baseZ = Mth.floor(mount.getZ());
        int startY = Mth.floor(mount.getY());

        int surfaceType = -1;
        BlockState foundSolid = null;
        double surfaceY = 0.0D;

        for (int dy = 0; dy <= scanDepth; dy++) {
            checkPos.set(baseX, startY - dy, baseZ);
            FluidState fluidState = level.getFluidState(checkPos);
            if (fluidState.is(FluidTags.WATER)) {
                surfaceType = DragonWindTrailRenderer.SURFACE_WATER;
                surfaceY = checkPos.getY() + Math.max(0.85D, fluidState.getHeight(level, checkPos));
                break;
            }
            if (fluidState.is(FluidTags.LAVA)) {
                surfaceType = DragonWindTrailRenderer.SURFACE_LAVA;
                surfaceY = checkPos.getY() + Math.max(0.85D, fluidState.getHeight(level, checkPos));
                break;
            }
            BlockState state = level.getBlockState(checkPos);
            if (!state.isAir() && state.getFluidState().isEmpty() && !state.getCollisionShape(level, checkPos).isEmpty()) {
                surfaceType = DragonWindTrailRenderer.SURFACE_GROUND;
                foundSolid = state;
                surfaceY = checkPos.getY() + 1.0D;
                break;
            }
        }

        if (surfaceType < 0) {
            return;
        }

        double altitude = mount.getY() - surfaceY;
        if (altitude < -0.4D || altitude > maxAltitude) {
            return;
        }

        float linearProx = Mth.clamp(1.0F - (float) (Math.max(0.0D, altitude) / maxAltitude), 0.0F, 1.0F);
        float proximity = linearProx * (0.45F + 0.55F * linearProx);

        DownwashTracker tracker = TRACKERS.computeIfAbsent(mount.getId(), id -> new DownwashTracker());
        tracker.lastSeenTick = tickCounter;

        float downstrokePulse = 0.0F;
        boolean downstrokePeak = false;
        boolean flapping = false;
        double horizSpeed = 0.0D;
        if (mount instanceof LightMountFlightAccess flight) {
            float prevPhase = flight.draconicimpulse$getWingPhase(0.0F);
            float currPhase = flight.draconicimpulse$getWingPhase(1.0F);
            float flapAmp = Mth.clamp(flight.draconicimpulse$getFlapAmp(1.0F), 0.0F, 1.0F);
            flapping = flapAmp > 0.25F;
            float prevDown = Mth.sin(prevPhase - 0.55F);
            float currDown = Mth.sin(currPhase - 0.55F);
            float posDown = Mth.clamp(currDown, 0.0F, 1.0F);
            downstrokePulse = flapping ? (posDown * posDown * flapAmp) : 0.0F;
            if (flapping && prevDown < 0.72F && currDown >= 0.72F && (tickCounter - tracker.lastRingTick) >= 16L) {
                downstrokePeak = true;
            }
            horizSpeed = flight.draconicimpulse$getHorizSpeed(1.0F);
        }

        double dx = mount.getX() - mount.xo;
        double dz = mount.getZ() - mount.zo;
        double centerX = mount.getX() - dx * 0.40D;
        double centerZ = mount.getZ() - dz * 0.40D;

        double maxWakeAltitude = 4.2D;
        boolean isFluid = surfaceType == DragonWindTrailRenderer.SURFACE_WATER
                || surfaceType == DragonWindTrailRenderer.SURFACE_LAVA;
        boolean fastSkim = isFluid && altitude <= maxWakeAltitude && horizSpeed >= 0.40D;

        if (fastSkim) {
            Vec3 fwdHoriz = resolveHorizontalForward(mount, dx, dz);
            float wakeProx = Mth.clamp(1.0F - (float) (Math.max(0.0D, altitude) / maxWakeAltitude), 0.0F, 1.0F);
            float speedNorm = Mth.clamp((float) ((horizSpeed - 0.36D) / 0.54D), 0.0F, 1.0F);
            float wakeStrength = wakeProx * (0.34F + 0.52F * speedNorm);
            boolean isLava = surfaceType == DragonWindTrailRenderer.SURFACE_LAVA;

            DragonWindTrailRenderer.pushSurfaceWake(
                    mount.getId(),
                    new Vec3(centerX, surfaceY + 0.11D, centerZ),
                    fwdHoriz,
                    scale,
                    wakeStrength * 0.65F,
                    isLava
            );

            if (isLava) {
                spawnLightLavaWakeParticles(level, centerX, surfaceY, centerZ, fwdHoriz, scale, wakeStrength, rand);
            } else {
                spawnLightWaterWakeParticles(level, centerX, surfaceY, centerZ, fwdHoriz, scale, wakeStrength, rand);
                recordWaterWakeAudio(Minecraft.getInstance(), mount, centerX, surfaceY, centerZ,
                        wakeStrength * 0.56F, speedNorm, wakeProx);
            }
            return;
        }

        double dispHoriz = (dx * dx + dz * dz < 100.0D) ? Math.sqrt(dx * dx + dz * dz) : 0.0D;
        if (Math.max(horizSpeed, dispHoriz) > 0.12D) {
            return;
        }

        float windStrength = proximity * 0.50F * (flapping ? (0.35F + 0.65F * downstrokePulse) : 0.20F);
        double baseRingRadius = (0.75D + scale * 0.90D) * (0.78D + 0.30D * (1.0D - linearProx));
        float pulseMult = downstrokePeak ? 1.20F : (flapping ? (0.45F + 0.55F * downstrokePulse) : 0.32F);

        if (flapping && downstrokePeak && windStrength > 0.12F) {
            boolean allowRing = surfaceType != DragonWindTrailRenderer.SURFACE_LAVA || windStrength > 0.22F;
            if (allowRing) {
                tracker.lastRingTick = tickCounter;
                float ringStrength = Mth.clamp(windStrength * 0.65F, 0.14F, 0.52F);
                DragonWindTrailRenderer.spawnDownwashRing(
                        mount.getId(),
                        new Vec3(centerX, surfaceY + (isFluid ? 0.12D : 0.09D), centerZ),
                        scale,
                        ringStrength,
                        surfaceType
                );
            }
        }

        if (!downstrokePeak && (!flapping ? (tickCounter % 3L) != 0L : (downstrokePulse <= 0.15F && (tickCounter & 1L) != 0L))) {
            return;
        }

        if (surfaceType == DragonWindTrailRenderer.SURFACE_WATER) {
            spawnLightWaterDownwash(level, centerX, surfaceY, centerZ, baseRingRadius, windStrength, pulseMult, rand);
        } else if (surfaceType == DragonWindTrailRenderer.SURFACE_LAVA) {
            if ((tickCounter & 1L) == 0L && windStrength > 0.16F) {
                spawnLavaDownwash(level, centerX, surfaceY, centerZ, baseRingRadius, windStrength * 0.55F, pulseMult * 0.75F, rand);
            }
        } else if (foundSolid != null) {
            spawnLightGroundDownwash(level, centerX, surfaceY, centerZ, foundSolid, baseRingRadius, windStrength, pulseMult, rand);
        }
    }

    private static void spawnLightWaterWakeParticles(
            ClientLevel level, double centerX, double surfaceY, double centerZ,
            Vec3 fwd, float scale, float strength, RandomSource rand
    ) {
        double rightX = -fwd.z;
        double rightZ = fwd.x;

        int jetPairs = Mth.clamp((int) (2 + strength * 4.5F), 1, 6);
        for (int i = 0; i < jetPairs; i++) {
            double backDist = (0.25D + rand.nextDouble() * 2.2D) * scale;
            double vHalfWidth = scale * 0.42D + backDist * (0.36D + 0.12D * strength);
            for (int side = -1; side <= 1; side += 2) {
                double px = centerX - fwd.x * backDist + rightX * (side * vHalfWidth + (rand.nextDouble() - 0.5D) * 0.25D);
                double pz = centerZ - fwd.z * backDist + rightZ * (side * vHalfWidth + (rand.nextDouble() - 0.5D) * 0.25D);
                double latSpeed = (0.12D + rand.nextDouble() * 0.16D) * (0.60D + 0.45D * strength);
                double upSpeed = (0.16D + rand.nextDouble() * 0.24D) * (0.60D + 0.50D * strength);
                level.addParticle(ParticleTypes.SPLASH, px, surfaceY + 0.06D, pz,
                        rightX * side * latSpeed - fwd.x * 0.05D, upSpeed, rightZ * side * latSpeed - fwd.z * 0.05D);
            }
        }

        int foamCount = Mth.clamp((int) (2 + strength * 5.0F), 2, 8);
        for (int i = 0; i < foamCount; i++) {
            double backDist = (0.15D + rand.nextDouble() * 2.6D) * scale;
            double side = (i & 1) == 0 ? 1.0D : -1.0D;
            double vLat = side * (scale * 0.38D + backDist * 0.34D);
            level.addParticle(ParticleTypes.BUBBLE_POP,
                    centerX - fwd.x * backDist + rightX * vLat, surfaceY + 0.04D, centerZ - fwd.z * backDist + rightZ * vLat,
                    rightX * side * 0.07D, 0.04D + rand.nextDouble() * 0.07D, rightZ * side * 0.07D);
        }
    }

    private static void spawnLightLavaWakeParticles(
            ClientLevel level, double centerX, double surfaceY, double centerZ,
            Vec3 fwd, float scale, float strength, RandomSource rand
    ) {
        double rightX = -fwd.z;
        double rightZ = fwd.x;

        if (rand.nextFloat() < Mth.clamp(0.26F + strength * 0.32F, 0.22F, 0.58F)) {
            double backDist = (0.30D + rand.nextDouble() * 1.8D) * scale;
            double side = rand.nextBoolean() ? 1.0D : -1.0D;
            double vLat = scale * 0.36D + backDist * 0.18D;
            level.addParticle(ParticleTypes.LAVA,
                    centerX - fwd.x * backDist + rightX * (side * vLat), surfaceY + 0.05D, centerZ - fwd.z * backDist + rightZ * (side * vLat),
                    rightX * side * 0.03D, 0.04D + rand.nextDouble() * 0.05D, rightZ * side * 0.03D);
        }
        if ((tickCounter & 1L) == 0L) {
            double backDist = (0.25D + rand.nextDouble() * 2.0D) * scale;
            double lat = (rand.nextDouble() - 0.5D) * 1.6D * (scale * 0.40D + backDist * 0.16D);
            level.addParticle(ParticleTypes.SMALL_FLAME,
                    centerX - fwd.x * backDist + rightX * lat, surfaceY + 0.07D, centerZ - fwd.z * backDist + rightZ * lat,
                    rightX * Math.signum(lat) * 0.03D, 0.025D + rand.nextDouble() * 0.035D, rightZ * Math.signum(lat) * 0.03D);
        }
    }

    private static void spawnLightGroundDownwash(
            ClientLevel level, double centerX, double surfaceY, double centerZ,
            BlockState fallbackSolid, double baseRingRadius, float windStrength, float pulseMult, RandomSource rand
    ) {
        int debrisCount = Mth.clamp((int) ((2.0F + windStrength * 6.0F) * pulseMult), 1, 10);
        BlockPos.MutableBlockPos samplePos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < debrisCount; i++) {
            float angle = ((i + rand.nextFloat()) / debrisCount) * Mth.TWO_PI;
            double cosA = Mth.cos(angle);
            double sinA = Mth.sin(angle);
            double r = baseRingRadius * (0.45D + rand.nextDouble() * 0.65D);
            double px = centerX + cosA * r;
            double pz = centerZ + sinA * r;

            samplePos.set(Mth.floor(px), Mth.floor(surfaceY - 0.25D), Mth.floor(pz));
            BlockState state = level.getBlockState(samplePos);
            if (state.isAir() || !state.getFluidState().isEmpty()) {
                state = fallbackSolid;
            }
            double outSpeed = (0.10D + rand.nextDouble() * 0.16D) * Mth.clamp(windStrength * 1.2F, 0.30F, 1.10F);
            level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state),
                    px, surfaceY + 0.06D, pz, cosA * outSpeed, 0.03D + rand.nextDouble() * 0.06D, sinA * outSpeed);
        }
        if ((tickCounter & 1L) == 0L) {
            int poofCount = Mth.clamp((int) ((1.0F + windStrength * 3.5F) * pulseMult), 1, 5);
            for (int i = 0; i < poofCount; i++) {
                float angle = rand.nextFloat() * Mth.TWO_PI;
                double cosA = Mth.cos(angle);
                double sinA = Mth.sin(angle);
                double r = baseRingRadius * (0.50D + rand.nextDouble() * 0.55D);
                double outSpeed = (0.09D + rand.nextDouble() * 0.13D) * Mth.clamp(windStrength * 1.15F, 0.28F, 1.05F);
                level.addParticle(ParticleTypes.POOF,
                        centerX + cosA * r, surfaceY + 0.08D, centerZ + sinA * r,
                        cosA * outSpeed, 0.012D + rand.nextDouble() * 0.025D, sinA * outSpeed);
            }
        }
    }

    private static void spawnLightWaterDownwash(
            ClientLevel level, double centerX, double surfaceY, double centerZ,
            double baseRingRadius, float windStrength, float pulseMult, RandomSource rand
    ) {
        int splashCount = Mth.clamp((int) ((3.0F + windStrength * 8.5F) * pulseMult), 2, 14);
        for (int i = 0; i < splashCount; i++) {
            float angle = ((i + rand.nextFloat()) / splashCount) * Mth.TWO_PI;
            double cosA = Mth.cos(angle);
            double sinA = Mth.sin(angle);
            double r = baseRingRadius * (0.35D + rand.nextDouble() * 0.75D);
            double outSpeed = (0.11D + rand.nextDouble() * 0.18D) * Mth.clamp(windStrength * 1.25F, 0.35F, 1.20F);
            level.addParticle(ParticleTypes.SPLASH,
                    centerX + cosA * r, surfaceY + 0.05D, centerZ + sinA * r,
                    cosA * outSpeed, 0.05D + rand.nextDouble() * 0.12D, sinA * outSpeed);
        }
        int bubbleCount = Mth.clamp((int) ((1.5F + windStrength * 4.0F) * pulseMult), 1, 6);
        for (int i = 0; i < bubbleCount; i++) {
            float angle = rand.nextFloat() * Mth.TWO_PI;
            double cosA = Mth.cos(angle);
            double sinA = Mth.sin(angle);
            double r = baseRingRadius * (0.25D + rand.nextDouble() * 0.65D);
            level.addParticle(ParticleTypes.BUBBLE_POP,
                    centerX + cosA * r, surfaceY + 0.04D, centerZ + sinA * r,
                    cosA * 0.06D, 0.03D + rand.nextDouble() * 0.05D, sinA * 0.06D);
        }
    }

    private static void emitParticle(
            ClientLevel level,
            ParticleOptions options,
            double x, double y, double z,
            double vx, double vy, double vz
    ) {
        ParticleStatus status = Minecraft.getInstance().options.particles().get();
        if (status == ParticleStatus.MINIMAL) {
            if (level.random.nextInt(4) != 0) {
                return;
            }
        } else if (status == ParticleStatus.DECREASED && level.random.nextBoolean()) {
            return;
        }
        level.addParticle(options, true, x, y, z, vx, vy, vz);
    }

    private static Vec3 resolveHorizontalForward(LivingEntity entity, double dx, double dz) {
        double dLenSqr = dx * dx + dz * dz;
        if (dLenSqr > 1.0E-4D && dLenSqr < 100.0D) {
            double inv = 1.0D / Math.sqrt(dLenSqr);
            return new Vec3(dx * inv, 0.0D, dz * inv);
        }
        float yawRad = entity.yBodyRot * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(yawRad), 0.0D, Mth.cos(yawRad));
    }

    private static void spawnWaterWakeParticles(
            ClientLevel level,
            double centerX,
            double surfaceY,
            double centerZ,
            Vec3 fwd,
            float scale,
            float strength,
            RandomSource rand
    ) {
        double rightX = -fwd.z;
        double rightZ = fwd.x;

        int jetPairs = Mth.clamp((int) (4 + strength * 10.0F * Mth.clamp(scale * 0.75F, 0.7F, 1.6F)), 3, 18);
        for (int i = 0; i < jetPairs; i++) {
            double backDist = (0.35D + rand.nextDouble() * 3.8D) * scale;
            double vHalfWidth = scale * 0.48D + backDist * (0.44D + 0.16D * strength);

            for (int side = -1; side <= 1; side += 2) {
                double jitter = (rand.nextDouble() - 0.5D) * 0.55D * scale;
                double px = centerX - fwd.x * backDist + rightX * (side * vHalfWidth + jitter);
                double pz = centerZ - fwd.z * backDist + rightZ * (side * vHalfWidth + jitter);

                double latSpeed = (0.20D + rand.nextDouble() * 0.28D) * (0.65D + 0.55D * strength);
                double upSpeed = (0.28D + rand.nextDouble() * 0.44D) * (0.65D + 0.65D * strength) * Mth.clamp(0.75F + scale * 0.25F, 0.75F, 1.45F);
                double dragBack = 0.06D + rand.nextDouble() * 0.10D;

                emitParticle(
                        level,
                        ParticleTypes.SPLASH,
                        px,
                        surfaceY + 0.08D + rand.nextDouble() * 0.18D,
                        pz,
                        rightX * side * latSpeed - fwd.x * dragBack,
                        upSpeed,
                        rightZ * side * latSpeed - fwd.z * dragBack
                );
            }
        }

        int foamCount = Mth.clamp((int) (5 + strength * 12.0F), 4, 22);
        for (int i = 0; i < foamCount; i++) {
            double backDist = (0.20D + rand.nextDouble() * 4.5D) * scale;
            double side = (i % 3 == 0) ? (rand.nextDouble() - 0.5D) * 0.9D : ((i & 1) == 0 ? 1.0D : -1.0D);
            double vLat = (i % 3 == 0)
                    ? side * scale * 0.85D
                    : side * (scale * 0.46D + backDist * (0.42D + 0.14D * strength));

            double px = centerX - fwd.x * backDist + rightX * vLat;
            double pz = centerZ - fwd.z * backDist + rightZ * vLat;

            emitParticle(
                    level,
                    ParticleTypes.BUBBLE_POP,
                    px,
                    surfaceY + 0.05D,
                    pz,
                    rightX * Math.signum(vLat) * (0.08D + rand.nextDouble() * 0.12D),
                    0.06D + rand.nextDouble() * 0.12D,
                    rightZ * Math.signum(vLat) * (0.08D + rand.nextDouble() * 0.12D)
            );

            if ((i & 1) == 0) {
                emitParticle(
                        level,
                        ParticleTypes.CLOUD,
                        px,
                        surfaceY + 0.12D + rand.nextDouble() * 0.16D,
                        pz,
                        rightX * Math.signum(vLat) * (0.10D + rand.nextDouble() * 0.14D),
                        0.04D + rand.nextDouble() * 0.09D * strength,
                        rightZ * Math.signum(vLat) * (0.10D + rand.nextDouble() * 0.14D)
                );
            }
        }
    }

    private static void spawnLavaWakeParticles(
            ClientLevel level,
            double centerX,
            double surfaceY,
            double centerZ,
            Vec3 fwd,
            float scale,
            float strength,
            RandomSource rand
    ) {
        double rightX = -fwd.z;
        double rightZ = fwd.x;

        if (rand.nextFloat() < Mth.clamp(0.42F + strength * 0.45F, 0.35F, 0.88F)) {
            int dropCount = Mth.clamp((int) (1 + strength * 2.4F), 1, 3);
            for (int i = 0; i < dropCount; i++) {
                double backDist = (0.40D + rand.nextDouble() * 2.4D) * scale;
                double side = rand.nextBoolean() ? 1.0D : -1.0D;
                double vLat = scale * 0.44D + backDist * 0.22D;

                double px = centerX - fwd.x * backDist + rightX * (side * vLat);
                double pz = centerZ - fwd.z * backDist + rightZ * (side * vLat);

                level.addParticle(
                        ParticleTypes.LAVA,
                        px,
                        surfaceY + 0.06D,
                        pz,
                        rightX * side * 0.05D,
                        0.06D + rand.nextDouble() * 0.08D,
                        rightZ * side * 0.05D
                );
            }
        }

        if ((tickCounter & 1L) == 0L) {
            int emberCount = Mth.clamp((int) (1 + strength * 2.0F), 1, 3);
            for (int i = 0; i < emberCount; i++) {
                double backDist = (0.30D + rand.nextDouble() * 2.8D) * scale;
                double lat = (rand.nextDouble() - 0.5D) * 2.0D * (scale * 0.48D + backDist * 0.20D);
                double px = centerX - fwd.x * backDist + rightX * lat;
                double pz = centerZ - fwd.z * backDist + rightZ * lat;

                level.addParticle(
                        ParticleTypes.SMALL_FLAME,
                        px,
                        surfaceY + 0.09D + rand.nextDouble() * 0.12D,
                        pz,
                        rightX * Math.signum(lat) * 0.04D,
                        0.03D + rand.nextDouble() * 0.05D,
                        rightZ * Math.signum(lat) * 0.04D
                );
            }
        }
    }

    private static void spawnLavaDownwash(
            ClientLevel level,
            double centerX,
            double surfaceY,
            double centerZ,
            double baseRingRadius,
            float windStrength,
            float pulseMultiplier,
            RandomSource rand
    ) {
        if (rand.nextFloat() < Mth.clamp(0.25F + windStrength * 0.35F, 0.20F, 0.65F)) {
            int drops = Mth.clamp((int) ((1.0F + windStrength * 2.0F) * pulseMultiplier), 1, 3);
            for (int i = 0; i < drops; i++) {
                float angle = rand.nextFloat() * Mth.TWO_PI;
                double r = baseRingRadius * (0.35D + rand.nextDouble() * 0.55D);
                double px = centerX + Mth.cos(angle) * r;
                double pz = centerZ + Mth.sin(angle) * r;
                level.addParticle(ParticleTypes.LAVA, px, surfaceY + 0.05D, pz, 0.0D, 0.05D, 0.0D);
            }
        }
        if ((tickCounter & 1L) == 0L && windStrength > 0.25F) {
            float angle = rand.nextFloat() * Mth.TWO_PI;
            double cosA = Mth.cos(angle);
            double sinA = Mth.sin(angle);
            double r = baseRingRadius * (0.45D + rand.nextDouble() * 0.50D);
            level.addParticle(
                    ParticleTypes.SMALL_FLAME,
                    centerX + cosA * r,
                    surfaceY + 0.08D,
                    centerZ + sinA * r,
                    cosA * 0.06D,
                    0.03D + rand.nextDouble() * 0.04D,
                    sinA * 0.06D
            );
        }
    }

    private static void spawnSolidGroundDownwash(
            ClientLevel level,
            double centerX,
            double surfaceY,
            double centerZ,
            BlockState fallbackSolid,
            double baseRingRadius,
            float scale,
            float windStrength,
            float pulseMultiplier,
            RandomSource rand
    ) {
        int debrisCount = Mth.clamp((int) ((6.0F + windStrength * 14.0F) * pulseMultiplier), 4, 34);
        BlockPos.MutableBlockPos samplePos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < debrisCount; i++) {
            float angle = ((i + rand.nextFloat()) / debrisCount) * Mth.TWO_PI;
            double cosA = Mth.cos(angle);
            double sinA = Mth.sin(angle);

            double r = baseRingRadius * (0.28D + rand.nextDouble() * 0.78D);
            double px = centerX + cosA * r;
            double pz = centerZ + sinA * r;

            samplePos.set(Mth.floor(px), Mth.floor(surfaceY - 0.25D), Mth.floor(pz));
            BlockState realState = level.getBlockState(samplePos);
            if (realState.isAir() || !realState.getFluidState().isEmpty()) {
                samplePos.setY(samplePos.getY() - 1);
                realState = level.getBlockState(samplePos);
                if (realState.isAir() || !realState.getFluidState().isEmpty()) {
                    realState = fallbackSolid;
                }
            }

            double outSpeed = (0.18D + rand.nextDouble() * 0.28D) * Mth.clamp(windStrength * 1.10F, 0.38F, 1.95F);
            double swirl = (rand.nextDouble() - 0.5D) * 0.08D * outSpeed;
            double vx = cosA * outSpeed - sinA * swirl;
            double vz = sinA * outSpeed + cosA * swirl;
            double vy = 0.09D + rand.nextDouble() * (0.14D + 0.10D * Math.min(windStrength, 1.2F));

            emitParticle(
                    level,
                    new BlockParticleOption(ParticleTypes.BLOCK, realState),
                    px,
                    surfaceY + 0.14D + rand.nextDouble() * 0.16D,
                    pz,
                    vx,
                    vy,
                    vz
            );
        }

        int poofCount = Mth.clamp((int) ((4.0F + windStrength * 9.5F) * pulseMultiplier), 3, 20);
        for (int i = 0; i < poofCount; i++) {
            float angle = ((i + rand.nextFloat()) / poofCount) * Mth.TWO_PI;
            double cosA = Mth.cos(angle);
            double sinA = Mth.sin(angle);

            double r = baseRingRadius * (0.32D + rand.nextDouble() * 0.72D);
            double px = centerX + cosA * r;
            double pz = centerZ + sinA * r;

            double outSpeed = (0.16D + rand.nextDouble() * 0.24D) * Mth.clamp(windStrength * 1.05F, 0.38F, 1.85F);
            double vy = 0.035D + rand.nextDouble() * 0.065D * Math.min(windStrength, 1.35F);

            emitParticle(
                    level,
                    (i % 3 == 0) ? ParticleTypes.CLOUD : ParticleTypes.POOF,
                    px,
                    surfaceY + 0.16D + rand.nextDouble() * 0.18D,
                    pz,
                    cosA * outSpeed,
                    vy,
                    sinA * outSpeed
            );
        }

        int smokeCount = Mth.clamp((int) ((2.0F + windStrength * 5.0F) * pulseMultiplier), 1, 10);
        for (int i = 0; i < smokeCount; i++) {
            float angle = ((i + rand.nextFloat()) / smokeCount) * Mth.TWO_PI;
            double cosA = Mth.cos(angle);
            double sinA = Mth.sin(angle);

            double r = baseRingRadius * (0.48D + rand.nextDouble() * 0.65D);
            double px = centerX + cosA * r;
            double pz = centerZ + sinA * r;

            double outSpeed = (0.11D + rand.nextDouble() * 0.16D) * Mth.clamp(windStrength * 0.95F, 0.32F, 1.65F);
            double vy = 0.018D + rand.nextDouble() * (0.034D + 0.020D * Math.min(scale, 2.0F));

            emitParticle(
                    level,
                    ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    px,
                    surfaceY + 0.18D + rand.nextDouble() * 0.14D,
                    pz,
                    cosA * outSpeed,
                    vy,
                    sinA * outSpeed
            );
        }
    }

    private static void spawnWaterDownwash(
            ClientLevel level,
            double centerX,
            double surfaceY,
            double centerZ,
            double baseRingRadius,
            float scale,
            float windStrength,
            float pulseMultiplier,
            RandomSource rand
    ) {
        int splashCount = Mth.clamp((int) ((10.0F + windStrength * 20.0F) * pulseMultiplier), 6, 46);
        for (int i = 0; i < splashCount; i++) {
            float angle = ((i + rand.nextFloat()) / splashCount) * Mth.TWO_PI;
            double cosA = Mth.cos(angle);
            double sinA = Mth.sin(angle);

            double r = baseRingRadius * (0.24D + rand.nextDouble() * 0.80D);
            double px = centerX + cosA * r;
            double pz = centerZ + sinA * r;

            double outSpeed = (0.20D + rand.nextDouble() * 0.34D) * Mth.clamp(windStrength * 1.15F, 0.42F, 2.05F);
            double vy = 0.14D + rand.nextDouble() * (0.24D + 0.16D * Math.min(windStrength, 1.4F));

            emitParticle(
                    level,
                    ParticleTypes.SPLASH,
                    px,
                    surfaceY + 0.14D + rand.nextDouble() * 0.12D,
                    pz,
                    cosA * outSpeed,
                    vy,
                    sinA * outSpeed
            );
        }

        int bubbleCount = Mth.clamp((int) ((5.0F + windStrength * 10.0F) * pulseMultiplier), 3, 22);
        for (int i = 0; i < bubbleCount; i++) {
            float angle = ((i + rand.nextFloat()) / bubbleCount) * Mth.TWO_PI;
            double cosA = Mth.cos(angle);
            double sinA = Mth.sin(angle);

            double r = baseRingRadius * (0.20D + rand.nextDouble() * 0.78D);
            double px = centerX + cosA * r;
            double pz = centerZ + sinA * r;

            double outSpeed = (0.10D + rand.nextDouble() * 0.18D) * Mth.clamp(windStrength, 0.38F, 1.60F);
            emitParticle(
                    level,
                    ParticleTypes.BUBBLE_POP,
                    px,
                    surfaceY + 0.12D,
                    pz,
                    cosA * outSpeed,
                    0.06D + rand.nextDouble() * 0.09D,
                    sinA * outSpeed
            );
        }

        int mistCount = Mth.clamp((int) ((4.0F + windStrength * 7.5F) * pulseMultiplier), 3, 15);
        for (int i = 0; i < mistCount; i++) {
            float angle = ((i + rand.nextFloat()) / mistCount) * Mth.TWO_PI;
            double cosA = Mth.cos(angle);
            double sinA = Mth.sin(angle);

            double r = baseRingRadius * (0.36D + rand.nextDouble() * 0.65D);
            double px = centerX + cosA * r;
            double pz = centerZ + sinA * r;

            double outSpeed = (0.14D + rand.nextDouble() * 0.22D) * Mth.clamp(windStrength * 1.05F, 0.36F, 1.70F);
            emitParticle(
                    level,
                    ParticleTypes.CLOUD,
                    px,
                    surfaceY + 0.16D + rand.nextDouble() * 0.14D,
                    pz,
                    cosA * outSpeed,
                    0.032D + rand.nextDouble() * (0.048D + 0.018D * Math.min(scale, 2.0F)),
                    sinA * outSpeed
            );
        }
    }

    private static final class DownwashTracker {
        long lastSeenTick = 0L;
        long lastRingTick = -100L;
    }
}
