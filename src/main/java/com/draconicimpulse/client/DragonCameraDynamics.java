package com.draconicimpulse.client;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.DragonBankingAccess;
import com.draconicimpulse.entity.DragonFlightAnimAccess;
import com.draconicimpulse.entity.DragonFlightOrientationAccess;
import com.draconicimpulse.entity.DragonMomentumAccess;
import com.draconicimpulse.entity.DragonRescueAccess;
import com.draconicimpulse.entity.DragonRollAccess;
import com.draconicimpulse.entity.DragonSeats;
import com.draconicimpulse.entity.LightMountFlightAccess;
import com.draconicimpulse.entity.LightMounts;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class DragonCameraDynamics {
    private static double distOffset = 0.0D;
    private static double prevDistOffset = 0.0D;
    private static double distVel = 0.0D;

    private static double lateralOffset = 0.0D;
    private static double prevLateralOffset = 0.0D;
    private static double lateralVel = 0.0D;

    private static double vertOffset = 0.0D;
    private static double prevVertOffset = 0.0D;
    private static double vertVel = 0.0D;

    private static double backLift = 0.0D;
    private static double prevBackLift = 0.0D;
    private static double backLiftVel = 0.0D;

    private static float fovBonus = 0.0F;
    private static float prevFovBonus = 0.0F;
    private static float fovVel = 0.0F;

    static final float SHAKE_EPSILON = 0.005F;
    static final float DRAGON_SHAKE_SCALE = 0.5F;
    private static final int MAX_LANDING_SHAKE_TICKS = 24;
    private static final int MAX_ULTIMATE_SHAKE_TICKS = 45;
    private static final long MAX_LANDING_SHAKE_NANOS = 1_500_000_000L;
    private static final long MAX_ULTIMATE_SHAKE_NANOS = 2_600_000_000L;

    private static float landingShake = 0.0F;
    private static float prevLandingShake = 0.0F;
    private static int landingShakeTick = 0;
    private static int landingShakeTicksLeft = 0;
    private static long landingShakeExpireNanos = 0L;

    private static float ultimateShake = 0.0F;
    private static float prevUltimateShake = 0.0F;
    private static int ultimateShakeTick = 0;
    private static int ultimateShakeTicksLeft = 0;
    private static long ultimateShakeExpireNanos = 0L;

    private static boolean wasBoosting = false;
    private static boolean wasRescueCatchActive = false;
    private static boolean rescueContactShakeFired = false;
    private static int trackedDragonId = -1;
    private static boolean wasFirstPersonMounted = false;
    private static int perspectiveTrackedDragonId = -1;

    private static double lightDistOffset = 0.0D;
    private static double prevLightDistOffset = 0.0D;
    private static double lightDistVel = 0.0D;
    private static double lightLatOffset = 0.0D;
    private static double prevLightLatOffset = 0.0D;
    private static double lightLatVel = 0.0D;
    private static double lightVertOffset = 0.0D;
    private static double prevLightVertOffset = 0.0D;
    private static double lightVertVel = 0.0D;
    private static float lightFovBonus = 0.0F;
    private static float prevLightFovBonus = 0.0F;
    private static float lightFovVel = 0.0F;
    private static int trackedLightMountId = -1;

    private DragonCameraDynamics() {
    }

    public static void reset() {
        resetSpringsOnly();
        resetShakes();
    }

    public static void resetShakes() {
        resetLandingShake();
        resetUltimateShake();
    }

    private static void resetLandingShake() {
        landingShake = 0.0F;
        prevLandingShake = 0.0F;
        landingShakeTick = 0;
        landingShakeTicksLeft = 0;
        landingShakeExpireNanos = 0L;
    }

    private static void resetUltimateShake() {
        ultimateShake = 0.0F;
        prevUltimateShake = 0.0F;
        ultimateShakeTick = 0;
        ultimateShakeTicksLeft = 0;
        ultimateShakeExpireNanos = 0L;
    }

    public static void resetSpringsOnly() {
        distOffset = 0.0D;
        prevDistOffset = 0.0D;
        distVel = 0.0D;
        lateralOffset = 0.0D;
        prevLateralOffset = 0.0D;
        lateralVel = 0.0D;
        vertOffset = 0.0D;
        prevVertOffset = 0.0D;
        vertVel = 0.0D;
        backLift = 0.0D;
        prevBackLift = 0.0D;
        backLiftVel = 0.0D;
        fovBonus = 0.0F;
        prevFovBonus = 0.0F;
        fovVel = 0.0F;
        wasBoosting = false;
        wasRescueCatchActive = false;
        rescueContactShakeFired = false;
        trackedDragonId = -1;
        wasFirstPersonMounted = false;
        perspectiveTrackedDragonId = -1;
        resetLightMountSprings();
    }

    public static void resetLightMountSprings() {
        lightDistOffset = 0.0D;
        prevLightDistOffset = 0.0D;
        lightDistVel = 0.0D;
        lightLatOffset = 0.0D;
        prevLightLatOffset = 0.0D;
        lightLatVel = 0.0D;
        lightVertOffset = 0.0D;
        prevLightVertOffset = 0.0D;
        lightVertVel = 0.0D;
        lightFovBonus = 0.0F;
        prevLightFovBonus = 0.0F;
        lightFovVel = 0.0F;
        trackedLightMountId = -1;
    }

    public static void tickLightMount(LivingEntity mount) {
        if (mount == null || !mount.isAlive() || !DraconicImpulseConfig.isLightMountFlightEffectsEnabled()) {
            if (trackedLightMountId != -1) {
                resetLightMountSprings();
            }
            return;
        }
        if (mount.getId() != trackedLightMountId) {
            resetLightMountSprings();
            trackedLightMountId = mount.getId();
        }

        prevLightDistOffset = lightDistOffset;
        prevLightLatOffset = lightLatOffset;
        prevLightVertOffset = lightVertOffset;
        prevLightFovBonus = lightFovBonus;

        boolean airborne = LightMounts.isLightMountAirborne(mount);
        float speedInt = 0.0F;
        float dive = 0.0F;
        float bankNorm = 0.0F;
        float vertSpeed = 0.0F;
        if (mount instanceof LightMountFlightAccess flight) {
            speedInt = Mth.clamp(flight.draconicimpulse$getSpeedIntensity(1.0F), 0.0F, 1.0F);
            dive = Mth.clamp(flight.draconicimpulse$getDiveFactor(1.0F), 0.0F, 1.0F);
            bankNorm = Mth.clamp(flight.draconicimpulse$getBankAngle(1.0F) / 22.0F, -1.0F, 1.0F);
            vertSpeed = flight.draconicimpulse$getVertSpeed(1.0F);
        }

        double targetDist = airborne ? (speedInt * 0.52D + dive * 0.68D) : 0.0D;
        lightDistVel = (lightDistVel + (targetDist - lightDistOffset) * 0.14D) * 0.72D;
        lightDistOffset = Mth.clamp(lightDistOffset + lightDistVel, -0.25D, 1.35D);
        if (Math.abs(targetDist) < 0.001D && Math.abs(lightDistOffset) < 0.003D && Math.abs(lightDistVel) < 0.003D) {
            lightDistOffset = 0.0D;
            lightDistVel = 0.0D;
        }

        double targetLat = airborne ? bankNorm * 0.34D : 0.0D;
        lightLatVel = (lightLatVel + (targetLat - lightLatOffset) * 0.16D) * 0.70D;
        lightLatOffset = Mth.clamp(lightLatOffset + lightLatVel, -0.55D, 0.55D);
        if (Math.abs(targetLat) < 0.001D && Math.abs(lightLatOffset) < 0.003D && Math.abs(lightLatVel) < 0.003D) {
            lightLatOffset = 0.0D;
            lightLatVel = 0.0D;
        }

        double effDy = Math.abs(vertSpeed) < 0.04F ? 0.0D : vertSpeed;
        double targetVert = airborne ? Mth.clamp(-effDy * 0.28D, -0.26D, 0.28D) : 0.0D;
        lightVertVel = (lightVertVel + (targetVert - lightVertOffset) * 0.18D) * 0.68D;
        lightVertOffset = Mth.clamp(lightVertOffset + lightVertVel, -0.35D, 0.35D);
        if (Math.abs(targetVert) < 0.001D && Math.abs(lightVertOffset) < 0.003D && Math.abs(lightVertVel) < 0.003D) {
            lightVertOffset = 0.0D;
            lightVertVel = 0.0D;
        }

        float targetFov = airborne ? (speedInt * 0.055F + dive * 0.045F) : 0.0F;
        lightFovVel = (lightFovVel + (targetFov - lightFovBonus) * 0.15F) * 0.72F;
        lightFovBonus = Mth.clamp(lightFovBonus + lightFovVel, 0.0F, 0.11F);
        if (targetFov < 0.001F && lightFovBonus < 0.002F && Math.abs(lightFovVel) < 0.002F) {
            lightFovBonus = 0.0F;
            lightFovVel = 0.0F;
        }
    }

    public static double getInterpolatedLightDistanceOffset(float partialTick) {
        return Mth.lerp(partialTick, prevLightDistOffset, lightDistOffset);
    }

    public static double getInterpolatedLightLateralOffset(float partialTick) {
        return Mth.lerp(partialTick, prevLightLatOffset, lightLatOffset);
    }

    public static double getInterpolatedLightVerticalOffset(float partialTick) {
        return Mth.lerp(partialTick, prevLightVertOffset, lightVertOffset);
    }

    public static float getInterpolatedLightFovBonus(float partialTick) {
        return Mth.lerp(partialTick, prevLightFovBonus, lightFovBonus);
    }

    public static void alignOnPerspectiveSwitch(TamableAnimal dragon, Entity cameraEntity, boolean firstPerson) {
        if (dragon == null || cameraEntity == null || IafCompat.dragon(dragon).iaf$isModelDead()) {
            wasFirstPersonMounted = false;
            perspectiveTrackedDragonId = -1;
            return;
        }
        int dragonId = dragon.getId();
        if (perspectiveTrackedDragonId != dragonId) {
            perspectiveTrackedDragonId = dragonId;
            wasFirstPersonMounted = firstPerson;
            return;
        }
        if (wasFirstPersonMounted && !firstPerson) {
            boolean isPilot = DragonSeats.isControllingPilot(dragon, cameraEntity);
            boolean airborne = (IafCompat.dragon(dragon).iaf$isFlying() || IafCompat.dragon(dragon).iaf$isHovering())
                    && !dragon.onGround()
                    && !dragon.isInWater()
                    && !dragon.isInLava();

            float alignedYaw = dragon.yBodyRot;
            float alignedPitch;

            if (airborne
                    && dragon instanceof DragonFlightOrientationAccess orientation
                    && orientation.draconicimpulse$isFreeFlightOrientationActive()) {
                Quaternionf bodyQ = new Quaternionf();
                orientation.draconicimpulse$getInterpolatedBodyOrientation(1.0F, bodyQ);
                Vector3f bodyFwd = new Vector3f(0.0F, 0.0F, 1.0F).rotate(bodyQ);
                double horiz = Math.sqrt(bodyFwd.x() * bodyFwd.x() + bodyFwd.z() * bodyFwd.z());
                if (horiz > 0.08D) {
                    alignedYaw = (float) (Mth.atan2(-bodyFwd.x(), bodyFwd.z()) * Mth.RAD_TO_DEG);
                }
                boolean moving = (dragon instanceof DragonMomentumAccess momentum)
                        && (momentum.draconicimpulse$getRealHorizSpeed() > 0.14D
                        || Math.abs(momentum.draconicimpulse$getRealVerticalSpeed()) > 0.12D);
                if (moving) {
                    alignedPitch = Mth.clamp(IafCompat.dragon(dragon).iaf$getDragonPitch(), -45.0F, 40.0F);
                } else {
                    alignedPitch = Mth.clamp(IafCompat.dragon(dragon).iaf$getDragonPitch() * 0.25F, -15.0F, 15.0F);
                }
                if (isPilot) {
                    orientation.draconicimpulse$resetFlightOrientation(alignedYaw, alignedPitch);
                }
            } else if (airborne) {
                alignedPitch = Mth.clamp(IafCompat.dragon(dragon).iaf$getDragonPitch(), -45.0F, 40.0F);
            } else {
                alignedPitch = Mth.clamp(IafCompat.dragon(dragon).iaf$getDragonPitch(), -18.0F, 18.0F);
            }

            cameraEntity.setYRot(alignedYaw);
            cameraEntity.yRotO = alignedYaw;
            cameraEntity.setXRot(alignedPitch);
            cameraEntity.xRotO = alignedPitch;
            if (cameraEntity instanceof LivingEntity living) {
                living.setYHeadRot(alignedYaw);
                living.yHeadRotO = alignedYaw;
            }
        }
        wasFirstPersonMounted = firstPerson;
    }

    public static void triggerLandingShake(float heavyFactor, float scale, float distanceFalloff) {
        if (!DraconicImpulseConfig.isScreenshakeEnabled()
                || !Float.isFinite(heavyFactor) || !Float.isFinite(scale) || !Float.isFinite(distanceFalloff)) {
            return;
        }
        float clamped = Mth.clamp(heavyFactor, 0.0F, 1.0F) * Mth.clamp(distanceFalloff, 0.0F, 1.0F);
        if (clamped < 0.04F) {
            return;
        }
        float sizeBoost = Mth.clamp(0.75F + scale * 0.22F, 0.75F, 1.40F);
        float impulse = Mth.clamp(clamped * sizeBoost, 0.0F, 1.25F);
        if (!Float.isFinite(landingShake)) {
            resetLandingShake();
        }
        if (impulse > landingShake) {
            landingShake = impulse;
            prevLandingShake = Float.isFinite(prevLandingShake)
                    ? Math.max(prevLandingShake, impulse * 0.85F)
                    : impulse * 0.85F;
            landingShakeTick = 0;
            landingShakeTicksLeft = MAX_LANDING_SHAKE_TICKS;
            landingShakeExpireNanos = System.nanoTime() + MAX_LANDING_SHAKE_NANOS;
        }
    }

    public static float getInterpolatedLandingShake(float partialTick) {
        if (!DraconicImpulseConfig.isScreenshakeEnabled()) {
            resetLandingShake();
            return 0.0F;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) {
            return 0.0F;
        }
        if (mc.player == null || !mc.player.isAlive() || mc.player.isDeadOrDying()) {
            resetLandingShake();
            return 0.0F;
        }
        if (!Float.isFinite(prevLandingShake) || !Float.isFinite(landingShake)) {
            resetLandingShake();
            return 0.0F;
        }
        if (landingShakeExpireNanos != 0L && System.nanoTime() >= landingShakeExpireNanos) {
            resetLandingShake();
            return 0.0F;
        }
        if (prevLandingShake <= SHAKE_EPSILON && landingShake <= SHAKE_EPSILON) {
            resetLandingShake();
            return 0.0F;
        }
        float pt = Float.isFinite(partialTick) ? Mth.clamp(partialTick, 0.0F, 1.0F) : 1.0F;
        float value = Mth.lerp(pt, prevLandingShake, landingShake);
        return Float.isFinite(value) && value > SHAKE_EPSILON ? value : 0.0F;
    }

    public static int getLandingShakeTick() {
        return landingShakeTick;
    }

    public static void triggerUltimateShake(float intensity) {
        if (!DraconicImpulseConfig.isScreenshakeEnabled() || !Float.isFinite(intensity)) {
            return;
        }
        float clamped = Mth.clamp(intensity, 0.0F, 2.8F);
        if (clamped < 0.02F) {
            return;
        }
        if (!Float.isFinite(ultimateShake)) {
            resetUltimateShake();
        }
        if (clamped >= ultimateShake) {
            if (ultimateShake <= SHAKE_EPSILON) {
                ultimateShakeTick = 0;
            }
            ultimateShake = clamped;
            prevUltimateShake = Float.isFinite(prevUltimateShake)
                    ? Math.max(prevUltimateShake, clamped * 0.85F)
                    : clamped * 0.85F;
            ultimateShakeTicksLeft = MAX_ULTIMATE_SHAKE_TICKS;
            ultimateShakeExpireNanos = System.nanoTime() + MAX_ULTIMATE_SHAKE_NANOS;
        }
    }

    public static float getInterpolatedUltimateShake(float partialTick) {
        if (!DraconicImpulseConfig.isScreenshakeEnabled()) {
            resetUltimateShake();
            return 0.0F;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) {
            return 0.0F;
        }
        if (mc.player == null || !mc.player.isAlive() || mc.player.isDeadOrDying()) {
            resetUltimateShake();
            return 0.0F;
        }
        if (!Float.isFinite(prevUltimateShake) || !Float.isFinite(ultimateShake)) {
            resetUltimateShake();
            return 0.0F;
        }
        if (ultimateShakeExpireNanos != 0L && System.nanoTime() >= ultimateShakeExpireNanos) {
            resetUltimateShake();
            return 0.0F;
        }
        if (prevUltimateShake <= SHAKE_EPSILON && ultimateShake <= SHAKE_EPSILON) {
            resetUltimateShake();
            return 0.0F;
        }
        float pt = Float.isFinite(partialTick) ? Mth.clamp(partialTick, 0.0F, 1.0F) : 1.0F;
        float value = Mth.lerp(pt, prevUltimateShake, ultimateShake);
        return Float.isFinite(value) && value > SHAKE_EPSILON ? value : 0.0F;
    }

    public static int getUltimateShakeTick() {
        return ultimateShakeTick;
    }

    public static void tickShakes() {
        if (!DraconicImpulseConfig.isScreenshakeEnabled()) {
            resetShakes();
            return;
        }
        long now = System.nanoTime();
        if (!Float.isFinite(landingShake) || !Float.isFinite(prevLandingShake)
                || (landingShakeExpireNanos != 0L && now >= landingShakeExpireNanos)) {
            resetLandingShake();
        } else if (landingShake <= SHAKE_EPSILON || landingShakeTicksLeft <= 0) {
            resetLandingShake();
        } else {
            prevLandingShake = landingShake;
            landingShakeTick++;
            landingShakeTicksLeft--;
            landingShake *= 0.76F;
            if (!Float.isFinite(landingShake) || landingShake <= SHAKE_EPSILON || landingShakeTicksLeft <= 0) {
                resetLandingShake();
            }
        }

        if (!Float.isFinite(ultimateShake) || !Float.isFinite(prevUltimateShake)
                || (ultimateShakeExpireNanos != 0L && now >= ultimateShakeExpireNanos)) {
            resetUltimateShake();
        } else if (ultimateShake <= SHAKE_EPSILON || ultimateShakeTicksLeft <= 0) {
            resetUltimateShake();
        } else {
            prevUltimateShake = ultimateShake;
            ultimateShakeTick++;
            ultimateShakeTicksLeft--;
            ultimateShake *= 0.86F;
            if (!Float.isFinite(ultimateShake) || ultimateShake <= SHAKE_EPSILON || ultimateShakeTicksLeft <= 0) {
                resetUltimateShake();
            }
        }
    }

    public static void tick(TamableAnimal dragon) {
        if (dragon == null || IafCompat.dragon(dragon).iaf$isModelDead()) {
            if (trackedDragonId != -1) {
                resetSpringsOnly();
            }
            return;
        }

        if (dragon.getId() != trackedDragonId) {
            resetSpringsOnly();
            trackedDragonId = dragon.getId();
        }

        prevDistOffset = distOffset;
        prevLateralOffset = lateralOffset;
        prevVertOffset = vertOffset;
        prevBackLift = backLift;
        prevFovBonus = fovBonus;

        float scale = Mth.clamp(IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0F, 0.55F, 2.8F);
        boolean airborne = (IafCompat.dragon(dragon).iaf$isFlying() || IafCompat.dragon(dragon).iaf$isHovering())
                && !dragon.onGround()
                && !dragon.isInWater()
                && !dragon.isInLava();

        float boost = 0.0F;
        float speedIntensity = 0.0F;
        float diveMomentum = 0.0F;
        float wingFold = 0.0F;
        boolean diving = false;
        boolean sprinting = false;
        double realDy = 0.0D;
        if (dragon instanceof DragonMomentumAccess momentum) {
            boost = Mth.clamp(momentum.draconicimpulse$getBoostFactor(), 0.0F, 1.0F);
            speedIntensity = Mth.clamp(momentum.draconicimpulse$getSpeedIntensity(), 0.0F, 1.0F);
            diveMomentum = Mth.clamp(momentum.draconicimpulse$getDiveMomentum(), 0.0F, 1.0F);
            wingFold = Mth.clamp(momentum.draconicimpulse$getWingFold(), 0.0F, 1.0F);
            diving = momentum.draconicimpulse$isDiving();
            sprinting = momentum.draconicimpulse$isAerialSprinting();
            realDy = momentum.draconicimpulse$getRealVerticalSpeed();
        }

        float hover = 0.0F;
        float flare = 0.0F;
        float touchdownDip = 0.0F;
        if (dragon instanceof DragonFlightAnimAccess anim) {
            hover = Mth.clamp(anim.draconicimpulse$getInterpolatedHoverFactor(1.0F), 0.0F, 1.0F);
            flare = Mth.clamp(anim.draconicimpulse$getInterpolatedFlareFactor(1.0F), 0.0F, 1.0F);
            if (anim.draconicimpulse$isTouchingDown()) {
                float tp = anim.draconicimpulse$getInterpolatedTouchdownProgress(1.0F);
                float strength = anim.draconicimpulse$getTouchdownStrength();
                float impactCurve = Mth.sin(Mth.clamp(tp / 0.65F, 0.0F, 1.0F) * Mth.PI) * (1.0F - tp * 0.55F);
                touchdownDip = impactCurve * strength;
            }
        }

        float bankNorm = 0.0F;
        if (dragon instanceof DragonBankingAccess banking) {
            bankNorm = Mth.clamp(banking.draconicimpulse$getBankAngle() / 38.0F, -1.0F, 1.0F);
        }

        boolean barrelRolling = false;
        float barrelProgress = 0.0F;
        float barrelDir = 0.0F;
        if (dragon instanceof DragonRollAccess roll) {
            barrelRolling = roll.draconicimpulse$isBarrelRolling();
            if (barrelRolling) {
                float signed = roll.draconicimpulse$getInterpolatedRollAngle(1.0F);
                barrelProgress = Mth.clamp(Math.abs(signed) / 360.0F, 0.0F, 1.0F);
                barrelDir = Math.signum(signed);
            }
        }

        float inversion = 0.0F;
        if (dragon instanceof DragonFlightOrientationAccess orientation) {
            inversion = orientation.draconicimpulse$getInversionFactor(1.0F);
        }

        float rescueWindBurst = 0.0F;
        float rescueCatchDip = 0.0F;
        boolean rescueCatchActive = false;
        if (dragon instanceof DragonRescueAccess rescue && rescue.draconicimpulse$isRescueCatchActive()) {
            rescueCatchActive = true;
            rescueWindBurst = rescue.draconicimpulse$getInterpolatedRescueWindBurst(1.0F);
            rescueCatchDip = rescue.draconicimpulse$getInterpolatedRescueCatchDip(1.0F);
            if (!wasRescueCatchActive) {
                rescueContactShakeFired = false;
            }
            if (!rescueContactShakeFired && rescueCatchDip > 0.35F) {
                rescueContactShakeFired = true;
                triggerLandingShake(0.32F, scale, 1.0F);
            }
        } else {
            rescueContactShakeFired = false;
        }
        wasRescueCatchActive = rescueCatchActive;

        if (sprinting && !wasBoosting) {
            distVel += 0.24D + scale * 0.05D;
            fovVel += 0.022F;
        }
        wasBoosting = sprinting;

        double targetDist = 0.0D;
        if (airborne) {
            targetDist += boost * (1.10D + scale * 0.30D);
            targetDist += speedIntensity * (0.65D + scale * 0.18D);

            float diveWeight = diving
                    ? Math.max(Math.max(wingFold, diveMomentum), 0.38F)
                    : Math.max(wingFold * 0.65F, diveMomentum * 0.55F);
            targetDist += diveWeight * (0.78D + scale * 0.22D);

            float closeWeight = Mth.clamp(hover * 0.70F + flare * 0.85F, 0.0F, 1.0F) * (1.0F - boost * 0.75F);
            targetDist -= closeWeight * (0.55D + scale * 0.12D);

            if (barrelRolling) {
                targetDist += Mth.sin(barrelProgress * Mth.PI) * (1.15D + scale * 0.28D);
            }
            if (inversion > 0.10F) {
                targetDist += inversion * (1.25D + scale * 0.32D);
            }
            if (rescueWindBurst > 0.02F) {
                targetDist += rescueWindBurst * (0.85D + scale * 0.22D);
            }
        } else if (dragon.isInWater()) {
            double swimSpeed = dragon.getDeltaMovement().length();
            targetDist -= (0.28D + scale * 0.06D) - Mth.clamp(swimSpeed * 0.65D, 0.0D, 0.55D);
        } else {
            targetDist += touchdownDip * (0.24D + scale * 0.08D);
        }

        double distForce = (targetDist - distOffset) * 0.15D;
        distVel = (distVel + distForce) * 0.72D;
        distOffset = Mth.clamp(distOffset + distVel, -1.10D - scale * 0.20D, 4.80D + scale * 1.15D);
        if (Math.abs(targetDist) < 0.001D && Math.abs(distOffset) < 0.004D && Math.abs(distVel) < 0.004D) {
            distOffset = 0.0D;
            distVel = 0.0D;
        }

        double targetLat = 0.0D;
        if (airborne) {
            targetLat += bankNorm * (0.82D + scale * 0.25D) * (1.0D + 0.25D * boost);
            if (barrelRolling) {
                targetLat -= barrelDir * Mth.sin(barrelProgress * Mth.PI) * (0.52D + scale * 0.15D);
            }
        }

        double latForce = (targetLat - lateralOffset) * 0.17D;
        lateralVel = (lateralVel + latForce) * 0.70D;
        lateralOffset = Mth.clamp(lateralOffset + lateralVel, -1.90D - scale * 0.45D, 1.90D + scale * 0.45D);
        if (Math.abs(targetLat) < 0.001D && Math.abs(lateralOffset) < 0.004D && Math.abs(lateralVel) < 0.004D) {
            lateralOffset = 0.0D;
            lateralVel = 0.0D;
        }

        double targetVert = 0.0D;
        if (airborne) {
            double effectiveDy = Math.abs(realDy) < 0.035D ? 0.0D : realDy;
            double verticalLag = Mth.clamp(-effectiveDy * 0.68D, -0.55D, 0.65D) * (1.0D - inversion * 0.75D);
            targetVert += verticalLag * (0.62D + scale * 0.14D);
            if (rescueCatchDip > 0.005F) {
                targetVert -= rescueCatchDip * (0.34D + scale * 0.08D);
            }
        } else {
            targetVert -= touchdownDip * (0.42D + scale * 0.14D);
        }

        double vertForce = (targetVert - vertOffset) * 0.20D;
        vertVel = (vertVel + vertForce) * 0.68D;
        vertOffset = Mth.clamp(vertOffset + vertVel, -1.35D - scale * 0.28D, 1.45D + scale * 0.30D);
        if (Math.abs(targetVert) < 0.001D && Math.abs(vertOffset) < 0.004D && Math.abs(vertVel) < 0.004D) {
            vertOffset = 0.0D;
            vertVel = 0.0D;
        }

        Minecraft mc = Minecraft.getInstance();
        double targetLift = (mc.player != null && DragonSeats.isPlayerSeatPassenger(dragon, mc.player))
                ? computeTargetBackLift(IafCompat.dragon(dragon).iaf$getRenderSize())
                : 0.0D;
        backLiftVel = (backLiftVel + (targetLift - backLift) * 0.20D) * 0.68D;
        backLift = Mth.clamp(backLift + backLiftVel, 0.0D, 3.0D);
        if (targetLift < 0.001D && backLift < 0.004D && Math.abs(backLiftVel) < 0.004D) {
            backLift = 0.0D;
            backLiftVel = 0.0D;
        }

        float targetFov = 0.0F;
        if (airborne) {
            if (boost > 0.01F || speedIntensity > 0.04F || diveMomentum > 0.04F) {
                float easedSpeed = speedIntensity * speedIntensity * (3.0F - 2.0F * speedIntensity);
                targetFov = 0.075F * boost + 0.155F * easedSpeed + 0.065F * diveMomentum;
            } else if (diving) {
                targetFov = 0.06F * Mth.clamp(wingFold, 0.0F, 1.0F);
            }
            if (inversion > 0.15F) {
                targetFov = Math.max(targetFov, 0.045F * inversion);
            }
            if (rescueWindBurst > 0.05F) {
                targetFov = Math.max(targetFov, 0.085F * rescueWindBurst);
            }
        } else if (dragon.isInWater()) {
            double swimSpeed = dragon.getDeltaMovement().length();
            targetFov = Mth.clamp((float) ((swimSpeed - 0.35D) * 0.08D), 0.0F, 0.055F);
        }

        float fovForce = (targetFov - fovBonus) * 0.16F;
        fovVel = (fovVel + fovForce) * 0.72F;
        fovBonus = Mth.clamp(fovBonus + fovVel, 0.0F, 0.30F);
        if (targetFov < 0.001F && fovBonus < 0.002F && Math.abs(fovVel) < 0.002F) {
            fovBonus = 0.0F;
            fovVel = 0.0F;
        }
    }

    public static void computeDragonCameraOrientation(
            TamableAnimal dragon,
            Entity cameraEntity,
            boolean firstPerson,
            boolean thirdPersonReverse,
            float partialTick,
            Quaternionf outQuat
    ) {
        float viewYaw = cameraEntity.getViewYRot(partialTick);
        float viewPitch = cameraEntity.getViewXRot(partialTick);
        boolean isPilot = DragonSeats.isControllingPilot(dragon, cameraEntity);

        outQuat.rotationYXZ(-viewYaw * Mth.DEG_TO_RAD, viewPitch * Mth.DEG_TO_RAD, 0.0F);

        if (isPilot
                && !dragon.isInWater()
                && !dragon.isInLava()
                && dragon instanceof DragonFlightOrientationAccess orientation
                && orientation.draconicimpulse$isFreeFlightOrientationActive()) {
            float blend = Mth.clamp(orientation.draconicimpulse$getInterpolatedFreeFlightBlend(partialTick), 0.0F, 1.0F);
            if (blend > 0.001F) {
                Quaternionf flightQ = new Quaternionf();
                orientation.draconicimpulse$getInterpolatedFlightOrientation(partialTick, flightQ);
                if (blend >= 0.999F) {
                    outQuat.set(flightQ);
                } else {
                    outQuat.slerp(flightQ, blend);
                }
            }
        }

        if (!firstPerson && thirdPersonReverse) {
            outQuat.rotateY(Mth.PI);
        }

        float rollDeg = 0.0F;
        float swayPitchDeg = 0.0F;
        float swayYawDeg = 0.0F;
        float reverseSign = (!firstPerson && thirdPersonReverse) ? -1.0F : 1.0F;
        float rollIntensity = DraconicImpulseConfig.getCameraRollIntensity();
        boolean screenshake = DraconicImpulseConfig.isScreenshakeEnabled();

        float bankDeg = 0.0F;
        if (dragon instanceof DragonBankingAccess banking) {
            bankDeg = banking.draconicimpulse$getInterpolatedBankAngle(partialTick);
        }

        boolean airborne = (IafCompat.dragon(dragon).iaf$isFlying() || IafCompat.dragon(dragon).iaf$isHovering())
                && !dragon.onGround()
                && !dragon.isInWater()
                && !dragon.isInLava()
                && !IafCompat.dragon(dragon).iaf$isModelDead();

        if (firstPerson) {
            rollDeg += bankDeg * 0.92F * rollIntensity;

            if (dragon instanceof DragonRollAccess roll && roll.draconicimpulse$isBarrelRolling()) {
                rollDeg += roll.draconicimpulse$getInterpolatedRollAngle(partialTick) * Mth.clamp(rollIntensity, 0.0F, 1.0F);
            }

            if (dragon instanceof DragonFlightAnimAccess anim) {
                if (isPilot && DraconicImpulseConfig.isFirstPersonHeadFollowEnabled()) {
                    float breathWeight = Mth.clamp(anim.draconicimpulse$getInterpolatedBreathFactor(partialTick), 0.0F, 1.0F);
                    float breathDamp = Mth.lerp(breathWeight, 1.0F, 0.72F);
                    float headYaw = anim.draconicimpulse$getInterpolatedHeadYawOffset(partialTick);
                    float headPitch = anim.draconicimpulse$getInterpolatedHeadPitchOffset(partialTick);
                    float headRoll = anim.draconicimpulse$getInterpolatedHeadRollOffset(partialTick);

                    float yawGain = (airborne ? 0.56F : 0.48F) * breathDamp;
                    float pitchGain = (airborne ? 0.44F : 0.38F) * breathDamp;
                    float rollGain = (airborne ? 0.42F : 0.35F) * breathDamp;

                    swayYawDeg += Mth.clamp(headYaw * yawGain, -26.0F, 26.0F);
                    swayPitchDeg += Mth.clamp(headPitch * pitchGain, -18.0F, 18.0F);
                    rollDeg += Mth.clamp(headRoll * rollGain, -14.0F, 14.0F) * rollIntensity;
                }

                if (airborne) {
                    if (screenshake) {
                        float climb = anim.draconicimpulse$getInterpolatedClimbFactor(partialTick);
                        if (climb > 0.20F) {
                            float wingPhase = anim.draconicimpulse$getInterpolatedWingPhase(partialTick);
                            float flapAmp = anim.draconicimpulse$getInterpolatedFlapAmplitude(partialTick);
                            float climbWeight = (climb - 0.20F) / 0.80F;
                            swayPitchDeg += -Mth.sin(wingPhase - 0.55F) * 0.32F * climbWeight * flapAmp;
                        }
                    }
                } else {
                    float walkWeight = anim.draconicimpulse$getInterpolatedWalkWeight(partialTick);
                    if (walkWeight > 0.01F) {
                        float walkPhase = anim.draconicimpulse$getInterpolatedWalkPhase(partialTick);
                        float stride = Mth.sin(walkPhase);
                        rollDeg += stride * 1.85F * walkWeight * rollIntensity;
                        if (screenshake) {
                            float doubleStep = Mth.cos(2.0F * walkPhase - 0.45F);
                            swayPitchDeg += doubleStep * 0.65F * walkWeight;
                            swayYawDeg += stride * 0.55F * walkWeight;
                        }
                    }
                    if (screenshake && anim.draconicimpulse$isTouchingDown()) {
                        float tp = anim.draconicimpulse$getInterpolatedTouchdownProgress(partialTick);
                        float impact = Mth.sin(Mth.clamp(tp / 0.55F, 0.0F, 1.0F) * Mth.PI) * (1.0F - tp * 0.55F);
                        swayPitchDeg += impact * anim.draconicimpulse$getTouchdownStrength() * 4.4F;
                    }
                }
            }
        } else {
            rollDeg += bankDeg * 0.38F * reverseSign * rollIntensity;
            if (dragon instanceof DragonRollAccess roll && roll.draconicimpulse$isBarrelRolling()) {
                rollDeg += roll.draconicimpulse$getCameraRollImpact(partialTick) * reverseSign * rollIntensity;
            }
        }

        if (screenshake) {
            float time = cameraEntity.tickCount + partialTick;
            if (airborne && dragon instanceof DragonMomentumAccess momentum) {
                float boost = Mth.clamp(momentum.draconicimpulse$getInterpolatedBoostFactor(partialTick), 0.0F, 1.0F);
                float intensity = Mth.clamp(momentum.draconicimpulse$getInterpolatedSpeedIntensity(partialTick), 0.0F, 1.0F);
                if (boost > 0.20F && intensity > 0.55F) {
                    float boostGate = Mth.clamp((boost - 0.20F) / 0.80F, 0.0F, 1.0F);
                    float speedGate = (intensity - 0.55F) / 0.45F;
                    float amp = (firstPerson ? 0.42F : 0.34F) * boostGate * speedGate * DRAGON_SHAKE_SCALE;
                    swayPitchDeg += Mth.sin(time * 2.3F) * amp * 0.8F;
                    swayYawDeg += Mth.sin(time * 1.9F + 1.3F) * amp * 0.6F;
                    rollDeg += Mth.sin(time * 2.9F + 0.7F) * amp * rollIntensity;
                }
            }

            if (dragon instanceof DragonRescueAccess rescue && rescue.draconicimpulse$isRescueCatchActive()) {
                float catchDip = rescue.draconicimpulse$getInterpolatedRescueCatchDip(partialTick);
                if (catchDip > 0.004F) {
                    swayPitchDeg += catchDip * (firstPerson ? 4.4F : 2.2F);
                }
            }

            float shake = DraconicImpulseConfig.isHeavyLandingShockwaveEnabled()
                    ? getInterpolatedLandingShake(partialTick)
                    : 0.0F;
            if (shake > SHAKE_EPSILON) {
                float shakeTime = (landingShakeTick + partialTick);
                float amp = shake * (firstPerson ? 4.2F : 3.1F) * DRAGON_SHAKE_SCALE;
                swayPitchDeg += Mth.sin(shakeTime * 3.9F) * amp * 0.95F;
                swayYawDeg += Mth.cos(shakeTime * 3.1F + 0.8F) * amp * 0.55F;
                rollDeg += Mth.sin(shakeTime * 4.7F + 1.4F) * amp * 1.10F * rollIntensity;
            }

            float ultShake = getInterpolatedUltimateShake(partialTick);
            if (ultShake > SHAKE_EPSILON) {
                float shakeTime = ultimateShakeTick + partialTick;
                float amp = ultShake * (firstPerson ? 3.2F : 2.5F) * DRAGON_SHAKE_SCALE;
                swayPitchDeg += Mth.sin(shakeTime * 3.4F) * amp * 0.90F;
                swayYawDeg += Mth.cos(shakeTime * 2.8F + 1.1F) * amp * 0.65F;
                rollDeg += Mth.sin(shakeTime * 4.1F + 0.5F) * amp * 0.95F * rollIntensity;
            }
        }

        if (Float.isFinite(swayYawDeg) && Math.abs(swayYawDeg) > 0.001F) {
            outQuat.rotateY(-swayYawDeg * Mth.DEG_TO_RAD);
        }
        if (Float.isFinite(swayPitchDeg) && Math.abs(swayPitchDeg) > 0.001F) {
            outQuat.rotateX(swayPitchDeg * Mth.DEG_TO_RAD);
        }
        if (Float.isFinite(rollDeg) && Math.abs(rollDeg) > 0.001F) {
            outQuat.rotateZ(rollDeg * Mth.DEG_TO_RAD);
        }

        if (Float.isFinite(outQuat.x) && Float.isFinite(outQuat.y)
                && Float.isFinite(outQuat.z) && Float.isFinite(outQuat.w)
                && outQuat.lengthSquared() > 1.0E-8F) {
            outQuat.normalize();
        } else {
            outQuat.identity();
        }
    }

    public static Vec3 computeFirstPersonLocalSway(TamableAnimal dragon, float partialTick) {
        return computeFirstPersonLocalSway(dragon, 0, partialTick);
    }

    public static Vec3 computeFirstPersonLocalSway(TamableAnimal dragon, int seatIndex, float partialTick) {
        float scale = Mth.clamp(IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0F, 0.55F, 2.6F);
        boolean airborne = (IafCompat.dragon(dragon).iaf$isFlying() || IafCompat.dragon(dragon).iaf$isHovering())
                && !dragon.onGround()
                && !dragon.isInWater()
                && !dragon.isInLava()
                && !IafCompat.dragon(dragon).iaf$isModelDead();

        double rightOff = 0.0D;
        double upOff = 0.0D;
        double fwdOff = 0.0D;

        if (dragon instanceof DragonBankingAccess banking && airborne) {
            float bankNorm = Mth.clamp(banking.draconicimpulse$getInterpolatedBankAngle(partialTick) / 38.0F, -1.0F, 1.0F);
            rightOff += bankNorm * 0.085D * scale;
        }

        if (dragon instanceof DragonFlightAnimAccess anim) {
            if (DraconicImpulseConfig.isScreenshakeEnabled()) {
                if (airborne) {
                    float climb = anim.draconicimpulse$getInterpolatedClimbFactor(partialTick);
                    if (climb > 0.25F) {
                        float wingPhase = anim.draconicimpulse$getInterpolatedWingPhase(partialTick);
                        float flapAmp = anim.draconicimpulse$getInterpolatedFlapAmplitude(partialTick);
                        float climbWeight = (climb - 0.25F) / 0.75F;
                        upOff += Mth.sin(wingPhase - 0.55F) * 0.018D * climbWeight * flapAmp * scale;
                    }
                } else {
                    float walkWeight = anim.draconicimpulse$getInterpolatedWalkWeight(partialTick);
                    if (walkWeight > 0.01F) {
                        float walkPhase = anim.draconicimpulse$getInterpolatedWalkPhase(partialTick);
                        double stride = Mth.sin(walkPhase);
                        double doubleStep = Mth.cos(2.0F * walkPhase);
                        rightOff += stride * 0.055D * walkWeight * scale;
                        upOff -= (0.5D - 0.5D * doubleStep) * 0.045D * walkWeight * scale;
                    }
                    if (anim.draconicimpulse$isTouchingDown()) {
                        float tp = anim.draconicimpulse$getInterpolatedTouchdownProgress(partialTick);
                        float dip = Mth.sin(Mth.clamp(tp / 0.65F, 0.0F, 1.0F) * Mth.PI) * (1.0F - tp * 0.55F);
                        upOff -= dip * anim.draconicimpulse$getTouchdownStrength() * (0.18D + scale * 0.07D);
                    }
                }
            }

            if (seatIndex == 0 && DraconicImpulseConfig.isFirstPersonHeadFollowEnabled()) {
                float headYawNorm = Mth.clamp(anim.draconicimpulse$getInterpolatedHeadYawOffset(partialTick) / 36.0F, -1.0F, 1.0F);
                float headPitchNorm = Mth.clamp(anim.draconicimpulse$getInterpolatedHeadPitchOffset(partialTick) / 28.0F, -1.0F, 1.0F);
                rightOff += headYawNorm * 0.14D * scale;
                upOff -= headPitchNorm * 0.075D * scale;
                fwdOff += Math.abs(headYawNorm) * 0.035D * scale;
            }
        }

        if (seatIndex == 0 && dragon instanceof DragonRescueAccess rescue && rescue.draconicimpulse$isRescueSeatingActive()) {
            upOff += rescue.draconicimpulse$getInterpolatedRescueSeatOffsetY(partialTick);
        }

        return new Vec3(rightOff, upOff, fwdOff);
    }

    public static double getInterpolatedDistanceOffset(float partialTick) {
        return Mth.lerp(partialTick, prevDistOffset, distOffset);
    }

    public static double getInterpolatedLateralOffset(float partialTick) {
        return Mth.lerp(partialTick, prevLateralOffset, lateralOffset);
    }

    public static double getInterpolatedVerticalOffset(float partialTick) {
        return Mth.lerp(partialTick, prevVertOffset, vertOffset);
    }

    public static double computeTargetBackLift(float renderSize) {
        return Mth.clamp(0.20D + renderSize * 0.42D, 0.50D, 2.80D);
    }

    public static double getInterpolatedBackLift(float partialTick) {
        return Mth.lerp(partialTick, prevBackLift, backLift);
    }

    public static float getInterpolatedFovBonus(float partialTick) {
        return Mth.lerp(partialTick, prevFovBonus, fovBonus);
    }

    public static Vec3 clipCameraPosition(BlockGetter level, Entity entity, Vec3 anchorPos, Vec3 desiredPos) {
        if (level == null || entity == null) {
            return desiredPos;
        }
        Vec3 delta = desiredPos.subtract(anchorPos);
        double fullDist = delta.length();
        if (fullDist < 1.0E-4D) {
            return desiredPos;
        }

        double bestDist = fullDist;
        for (int i = 0; i < 8; i++) {
            double ox = ((i & 1) * 2 - 1) * 0.1D;
            double oy = (((i >> 1) & 1) * 2 - 1) * 0.1D;
            double oz = (((i >> 2) & 1) * 2 - 1) * 0.1D;

            Vec3 start = anchorPos.add(ox, oy, oz);
            Vec3 end = desiredPos.add(ox, oy, oz);
            HitResult hit = level.clip(new ClipContext(
                    start,
                    end,
                    ClipContext.Block.VISUAL,
                    ClipContext.Fluid.NONE,
                    entity
            ));
            if (hit.getType() != HitResult.Type.MISS) {
                double hitDist = hit.getLocation().distanceTo(start);
                if (hitDist < bestDist) {
                    bestDist = hitDist;
                }
            }
        }

        double clampedDist = Math.max(0.0D, bestDist - 0.04D);
        double frac = Mth.clamp(clampedDist / fullDist, 0.0D, 1.0D);
        return anchorPos.add(delta.scale(frac));
    }
}
