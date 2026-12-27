package com.draconicimpulse.client.animation;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.client.DragonSleep;
import com.draconicimpulse.compat.iaf.DragonPoseKind;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafDragon;
import com.draconicimpulse.compat.iaf.ModelBoxAccess;
import com.draconicimpulse.compat.iaf.TabulaModelAccess;
import com.draconicimpulse.entity.DragonBankingAccess;
import com.draconicimpulse.entity.DragonDeathCrashAccess;
import com.draconicimpulse.entity.DragonFlightAnimAccess;
import com.draconicimpulse.entity.DragonFlightOrientationAccess;
import com.draconicimpulse.entity.DragonMath;
import com.draconicimpulse.entity.DragonMomentumAccess;
import com.draconicimpulse.entity.DragonPlatformAccess;
import com.draconicimpulse.entity.DragonRescueAccess;
import com.draconicimpulse.entity.DragonRollAccess;
import com.draconicimpulse.entity.DragonSacrificeAccess;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;

import java.util.function.Function;

public final class DragonProceduralAnimator {
    private DragonProceduralAnimator() {
    }

    private static final String[] WING_BONES = {
            "armL1", "armR1",
            "armL2", "armR2",
            "fingerL1.1", "fingerL2.1", "fingerL3.1", "fingerL4.1",
            "fingerL1.2", "fingerL2.2", "fingerL3.2", "fingerL4.2",
            "fingerR1.1", "fingerR2.1", "fingerR3.1", "fingerR4.1",
            "fingerR.2", "fingerR1.2", "fingerR2.2", "fingerR3.2", "fingerR4.2",
            "membraneL1", "membraneL2", "membraneL3", "membraneL4", "membraneL5", "membraneL6",
            "membraneR1", "membraneR2", "membraneR3", "membraneR4", "membraneR5", "membraneR6"
    };
    private static final String[] LEFT_FINGERS_PROX = {
            "fingerL1.1", "fingerL2.1", "fingerL3.1", "fingerL4.1"
    };
    private static final String[] LEFT_FINGERS_DIST = {
            "fingerL1.2", "fingerL2.2", "fingerL3.2", "fingerL4.2"
    };
    private static final String[] RIGHT_FINGERS_PROX = {
            "fingerR1.1", "fingerR2.1", "fingerR3.1", "fingerR4.1"
    };

    // Note: Ice and Fire's Tabula models name right distal finger 1 "fingerR.2"
    private static final String[] RIGHT_FINGERS_DIST = {
            "fingerR.2", "fingerR2.2", "fingerR3.2", "fingerR4.2"
    };
    private static final String[] LEFT_MEMBRANES = {
            "membraneL1", "membraneL2", "membraneL3", "membraneL4", "membraneL5"
    };
    private static final String[] RIGHT_MEMBRANES = {
            "membraneR1", "membraneR2", "membraneR3", "membraneR4", "membraneR5"
    };
    private static final String[] NECK_BONES = {
            "Neck1", "Neck2", "Neck3", "Head"
    };
    private static final String[] TAIL_BONES = {
            "Tail1", "Tail2", "Tail3", "Tail4", "Tail5", "Club"
    };
    private static final String[] LEG_BONES = {
            "ThighL", "LegL", "ToeL1", "ToeL2", "ToeL3",
            "ThighR", "LegR", "ToeR1", "ToeR2", "ToeR3"
    };
    private static final String[] FORELIMB_BONES = {
            "armL1", "armL2", "ClawL", "armR1", "armR2", "ClawR"
    };
    private static final String[] LEFT_TOES = {
            "ToeL1", "ToeL2", "ToeL3"
    };
    private static final String[] RIGHT_TOES = {
            "ToeR1", "ToeR2", "ToeR3"
    };
    private static final String[] TOES = {
            "ToeL1", "ToeL2", "ToeL3", "ToeR1", "ToeR2", "ToeR3"
    };

    public static void apply(
            TabulaModelAccess model,
            TamableAnimal entity,
            Function<DragonPoseKind, TabulaModelAccess> poseLookup,
            float ageInTicks
    ) {
        if (entity == null || !IafCompat.isDragon(entity)) {
            return;
        }
        IafDragon dragon = IafCompat.dragon(entity);
        // Uranus's AdvancedModelBox.resetToDefaultPose() leaves scale unchanged.
        ModelBoxAccess resetBodyUpper = model.di$getCube("BodyUpper");
        if (resetBodyUpper != null) {
            resetBodyUpper.di$setScale(1.0F, 1.0F, 1.0F);
        }
        ModelBoxAccess resetBodyLower = model.di$getCube("BodyLower");
        if (resetBodyLower != null) {
            resetBodyLower.di$setScale(1.0F, 1.0F, 1.0F);
        }

        if (dragon.iaf$isModelDead()) {
            if (entity instanceof DragonDeathCrashAccess crash && crash.draconicimpulse$isFallingCrash()) {
                float partialTicks = Minecraft.getInstance().getPartialTick();
                applyAerialDeathCrashPose(model, ageInTicks, crash.draconicimpulse$getCrashProgress(partialTicks));
            }
            return;
        }

        if (entity instanceof DragonSacrificeAccess sac && sac.draconicimpulse$isSacrificing()) {
            float partialTicks = Minecraft.getInstance().getPartialTick();
            float sacProgress = sac.draconicimpulse$getInterpolatedSacrificeProgress(partialTicks);
            float sacAge = sacProgress * DragonSacrificeAccess.SACRIFICE_DURATION_TICKS;
            boolean airborne = !entity.onGround() && (dragon.iaf$isFlying() || dragon.iaf$isHovering());
            TabulaModelAccess basePose = poseLookup.apply(airborne ? DragonPoseKind.FLYING : DragonPoseKind.GROUND);
            if (basePose != null) {
                blendBoneList(model, basePose, WING_BONES, 0.90F);
                blendBoneList(model, basePose, LEG_BONES, 0.90F);
                blendBoneList(model, basePose, TAIL_BONES, 0.85F);
                blendBoneList(model, basePose, NECK_BONES, 0.80F);
            }
            float channelWeight = 1.0F - DragonMath.smoothstep(Mth.clamp((sacAge - 60.0F) / 30.0F, 0.0F, 1.0F));
            ModelBoxAccess bodyUpper = model.di$getCube("BodyUpper");
            if (bodyUpper != null) {
                bodyUpper.di$addPosY(-(Mth.sin(ageInTicks * 0.09F) * (airborne ? 0.35F : 0.12F)));
                bodyUpper.di$addRotX(-(0.14F * channelWeight));
            }
            ModelBoxAccess neck1 = model.di$getCube("Neck1");
            if (neck1 != null) {
                neck1.di$addRotX(-(0.22F * channelWeight + 0.05F * Mth.sin(ageInTicks * 0.08F)));
            }
            ModelBoxAccess head = model.di$getCube("Head");
            if (head != null) {
                head.di$addRotX(-(0.18F * channelWeight));
            }
            ModelBoxAccess jaw = model.di$getCube("Jaw");
            if (jaw != null) {
                jaw.di$addRotX(0.55F * channelWeight);
            }
            if (airborne) {
                float slowWing = Mth.sin(ageInTicks * 0.10F) * 0.22F;
                ModelBoxAccess armL1 = model.di$getCube("armL1");
                ModelBoxAccess armR1 = model.di$getCube("armR1");
                if (armL1 != null) armL1.di$addRotZ(slowWing - 0.18F * channelWeight);
                if (armR1 != null) armR1.di$addRotZ(-(slowWing - 0.18F * channelWeight));
            }
            return;
        }

        float partialTicks = Minecraft.getInstance().getPartialTick();
        boolean isPlayerMounted = entity.getControllingPassenger() instanceof Player;

        float breath = 0.0F;
        float lookYawDeg = 0.0F;
        float lookPitchDeg = 0.0F;
        boolean touchingDown = false;
        float touchdownProgress = 0.0F;
        float touchdownStrength = 0.0F;
        float walkWeight = 0.0F;
        float walkPhase = 0.0F;
        float groundBodyBlend = entity.onGround() ? 1.0F : 0.0F;
        float animAirBlend = 0.0F;
        boolean groundedWithGrace = entity.onGround();
        if (entity instanceof DragonFlightAnimAccess anim) {
            breath = Mth.clamp(anim.draconicimpulse$getInterpolatedBreathFactor(partialTicks), 0.0F, 1.0F);
            lookYawDeg = anim.draconicimpulse$getInterpolatedLookYaw(partialTicks);
            lookPitchDeg = anim.draconicimpulse$getInterpolatedLookPitch(partialTicks);
            touchingDown = anim.draconicimpulse$isTouchingDown();
            touchdownProgress = anim.draconicimpulse$getInterpolatedTouchdownProgress(partialTicks);
            touchdownStrength = anim.draconicimpulse$getTouchdownStrength();
            walkWeight = Mth.clamp(anim.draconicimpulse$getInterpolatedWalkWeight(partialTicks), 0.0F, 1.0F);
            walkPhase = anim.draconicimpulse$getInterpolatedWalkPhase(partialTicks);
            groundBodyBlend = Mth.clamp(anim.draconicimpulse$getInterpolatedGroundBodyBlend(partialTicks), 0.0F, 1.0F);
            animAirBlend = Mth.clamp(anim.draconicimpulse$getInterpolatedAirBlend(partialTicks), 0.0F, 1.0F);
            groundedWithGrace = anim.draconicimpulse$isGroundedWithGrace();
        } else if (dragon.iaf$isBreathingFire() || dragon.iaf$getFireBreathProgress() > 0.1F || dragon.iaf$getBurnProgress() > 0) {
            breath = 1.0F;
        }

        float prevHoverProg = IafCompat.dragon(entity).iaf$getPrevAnimProgress(2, IafCompat.dragon(entity).iaf$getHoverProgress());
        float prevFlyProg = IafCompat.dragon(entity).iaf$getPrevAnimProgress(3, IafCompat.dragon(entity).iaf$getFlyProgress());
        float interpHoverProg = Mth.lerp(partialTicks, prevHoverProg, IafCompat.dragon(entity).iaf$getHoverProgress());
        float interpFlyProg = Mth.lerp(partialTicks, prevFlyProg, IafCompat.dragon(entity).iaf$getFlyProgress());
        float maxAirProg = Math.max(interpFlyProg, interpHoverProg);

        boolean syncedAirborne = entity instanceof DragonPlatformAccess p
                && (p.draconicimpulse$isAirborneHovering()
                || p.draconicimpulse$isHoverPlatformMode()
                || p.draconicimpulse$isOrbitMode());
        boolean airborneFlag = !entity.isInWater()
                && !entity.isInLava()
                && (syncedAirborne
                || (!entity.onGround()
                && (dragon.iaf$isFlying()
                || dragon.iaf$isHovering()
                || (!groundedWithGrace && maxAirProg > 1.0F))));

        if (!airborneFlag) {
            applyGroundedAnimations(
                    model,
                    entity,
                    poseLookup,
                    ageInTicks,
                    partialTicks,
                    isPlayerMounted,
                    breath,
                    lookYawDeg,
                    lookPitchDeg,
                    touchingDown,
                    touchdownProgress,
                    touchdownStrength,
                    walkWeight,
                    walkPhase,
                    groundBodyBlend,
                    maxAirProg
            );
            TabulaModelAccess neutralGroundPose = (entity.isOrderedToSit() && IafCompat.dragon(entity).iaf$getSitProgress() > 10.0F)
                    ? poseLookup.apply(DragonPoseKind.SITTING)
                    : poseLookup.apply(DragonPoseKind.GROUND);
            if (neutralGroundPose == null) {
                neutralGroundPose = poseLookup.apply(DragonPoseKind.GROUND);
            }
            recordRealModelHeadOffset(model, neutralGroundPose, entity);
            return;
        }

        float rawAirBlend = Math.max(
                maxAirProg / 20.0F,
                Math.max(animAirBlend, syncedAirborne ? 0.45F : ((dragon.iaf$isFlying() || dragon.iaf$isHovering()) ? 0.25F : 0.0F))
        );
        float airBlend = DragonMath.smoothstep(Mth.clamp(rawAirBlend, 0.0F, 1.0F));
        if (airBlend < 0.005F) {
            return;
        }

        TabulaModelAccess flyingPose = poseLookup.apply(DragonPoseKind.FLYING);
        TabulaModelAccess divingPose = poseLookup.apply(DragonPoseKind.DIVING);
        if (flyingPose == null) {
            return;
        }

        float glide = 0.0F;
        float fold = 0.0F;
        float speedIntensity = 0.0F;
        double realSpeed = 0.0D;
        double realDy = 0.0D;
        if (entity instanceof DragonMomentumAccess momentum) {
            glide = Mth.clamp(momentum.draconicimpulse$getInterpolatedGlideFactor(partialTicks), 0.0F, 1.0F);
            fold = Mth.clamp(momentum.draconicimpulse$getInterpolatedWingFold(partialTicks), 0.0F, 1.0F);
            speedIntensity = Mth.clamp(momentum.draconicimpulse$getInterpolatedSpeedIntensity(partialTicks), 0.0F, 1.0F);
            realSpeed = momentum.draconicimpulse$getRealSpeed();
            realDy = momentum.draconicimpulse$getRealVerticalSpeed();
        }

        float hover = 0.0F;
        float flare = 0.0F;
        float climb = 0.0F;
        float landing = 0.0F;
        float neckTurn = 0.0F;
        float wingPhase = ageInTicks * 0.28F * DraconicImpulseConfig.getWingFlapSpeedMultiplier();
        float flapAmp = 1.0F;
        if (entity instanceof DragonFlightAnimAccess anim) {
            hover = Mth.clamp(anim.draconicimpulse$getInterpolatedHoverFactor(partialTicks), 0.0F, 1.0F);
            flare = Mth.clamp(anim.draconicimpulse$getInterpolatedFlareFactor(partialTicks), 0.0F, 1.0F);
            climb = Mth.clamp(anim.draconicimpulse$getInterpolatedClimbFactor(partialTicks), 0.0F, 1.0F);
            landing = Mth.clamp(anim.draconicimpulse$getInterpolatedLandingFactor(partialTicks), 0.0F, 1.0F);
            neckTurn = Mth.clamp(anim.draconicimpulse$getInterpolatedNeckTurn(partialTicks), -1.0F, 1.0F);
            wingPhase = anim.draconicimpulse$getInterpolatedWingPhase(partialTicks);
            flapAmp = Mth.clamp(anim.draconicimpulse$getInterpolatedFlapAmplitude(partialTicks), 0.0F, 1.0F);
        }

        float bankNorm = 0.0F;
        if (entity instanceof DragonBankingAccess banking) {
            bankNorm = Mth.clamp(banking.draconicimpulse$getInterpolatedBankAngle(partialTicks) / 38.0F, -1.0F, 1.0F);
        }

        float inversion = 0.0F;
        boolean freeFlightActive = false;
        if (entity instanceof DragonFlightOrientationAccess orientation) {
            inversion = orientation.draconicimpulse$getInversionFactor(partialTicks);
            freeFlightActive = orientation.draconicimpulse$isFreeFlightOrientationActive();
        }

        float rollTuck = 0.0F;
        float rollTwistDir = 0.0F;
        if (entity instanceof DragonRollAccess roll && roll.draconicimpulse$isBarrelRolling()) {
            float signedRollDeg = roll.draconicimpulse$getInterpolatedRollAngle(partialTicks);
            float rollProgress = Mth.clamp(Math.abs(signedRollDeg) / 360.0F, 0.0F, 1.0F);
            rollTuck = Mth.sin(rollProgress * Mth.PI);
            rollTwistDir = Math.signum(signedRollDeg);
            fold = Math.max(fold, rollTuck * 0.65F);
            glide = Math.max(glide, rollTuck * 0.92F);
            flare *= (1.0F - rollTuck * 0.85F);
        }

        if (!isPlayerMounted) {
            if (entity instanceof DragonRescueAccess rescue && rescue.draconicimpulse$isAerialRescueDiving()) {
                blendBoneList(model, flyingPose, WING_BONES, airBlend);
                blendBoneList(model, flyingPose, LEG_BONES, airBlend * 0.90F);
                blendBoneList(model, flyingPose, TAIL_BONES, airBlend);
                stabilizeAirborneTorso(model, flyingPose, airBlend);
                float rescueDiveWeight = Math.max(DragonMath.smoothstep(fold), 0.92F) * airBlend;
                if (divingPose != null) {
                    blendBoneList(model, divingPose, WING_BONES, rescueDiveWeight);
                }
                applyFalconDivePose(model, ageInTicks, rescueDiveWeight, 0.95F, 1.0F);
                applyLegsAndLandingPose(model, wingPhase, 0.08F, 0.0F, 1.0F, rescueDiveWeight, 0.0F, 0.0F);
                applyAirborneTailChain(model, entity, partialTicks, ageInTicks, wingPhase, 0.08F,
                        0.0F, rescueDiveWeight, 0.0F, 0.0F, 0.0F, 0.95F, realSpeed, 0.0F, airBlend);
                recordRealModelHeadOffset(model, flyingPose, entity);
                return;
            }

            boolean hoverPlatform = entity instanceof DragonPlatformAccess p && p.draconicimpulse$isHoverPlatformMode();
            float uHover = Math.max(DragonMath.smoothstep(hover), hoverPlatform ? 0.95F : 0.0F) * airBlend;
            float uGlide = DragonMath.smoothstep(glide) * airBlend;
            float uClimb = DragonMath.smoothstep(climb) * airBlend;
            float uFlap = Math.max(flapAmp, hoverPlatform ? 0.72F : 0.45F) * airBlend * (1.0F - uGlide * 0.65F);

            blendBoneList(model, flyingPose, WING_BONES, airBlend);
            blendBoneList(model, flyingPose, LEG_BONES, airBlend * 0.95F);
            blendBoneList(model, flyingPose, TAIL_BONES, airBlend);
            stabilizeAirborneTorso(model, flyingPose, airBlend);

            boolean hasActiveAnim = dragon.iaf$hasActiveAnimation();
            if (!hasActiveAnim) {
                for (String neckName : NECK_BONES) {
                    ModelBoxAccess cube = model.di$getCube(neckName);
                    ModelBoxAccess targetCube = flyingPose.di$getCube(neckName);
                    if (cube != null && targetCube != null) {
                        cube.di$setRotX(DragonMath.lerpAngleRad(cube.di$getRotX(), targetCube.di$getRotX(), airBlend * 0.78F));
                        cube.di$setRotZ(DragonMath.lerpAngleRad(cube.di$getRotZ(), targetCube.di$getRotZ(), airBlend * 0.85F));
                    }
                }
            }

            if (uFlap > 0.005F) {
                applyWaveArticulatedWingbeat(model, wingPhase, uFlap, uHover, uClimb, 0.0F);
            }
            if (uGlide > 0.01F && realDy <= 0.05D) {
                applyAeroCruiseFlutter(model, ageInTicks, uGlide * 0.85F, Math.max(speedIntensity, 0.35F), 0.0F);
            }

            ModelBoxAccess unmountedBodyUpper = model.di$getCube("BodyUpper");
            if (unmountedBodyUpper != null) {
                float downstrokeLift = Mth.sin(wingPhase - 0.55F);
                float bobScale = hoverPlatform ? 0.16F : 0.28F;
                float gentleBreath = Mth.sin(ageInTicks * 0.085F) * (hoverPlatform ? 0.10F : 0.16F) * airBlend;
                unmountedBodyUpper.di$addPosY(-(downstrokeLift * bobScale * uFlap + gentleBreath));
                unmountedBodyUpper.di$addRotX(-(0.055F * uHover + downstrokeLift * 0.014F * uFlap));
            }
            ModelBoxAccess unmountedBodyLower = model.di$getCube("BodyLower");
            if (unmountedBodyLower != null) {
                unmountedBodyLower.di$addRotX(-(0.028F * uHover));
            }

            applyLegsAndLandingPose(model, wingPhase, uFlap, uHover, uGlide, 0.0F, 0.0F, 0.0F);
            applyAirborneTailChain(model, entity, partialTicks, ageInTicks, wingPhase, uFlap,
                    uHover, 0.0F, 0.0F, uClimb, 0.0F, speedIntensity, realSpeed, 0.0F, airBlend);
            applyAirborneLookTracking(model, wingPhase, uFlap, uHover, 0.0F, uClimb, 0.0F,
                    lookYawDeg, lookPitchDeg, 0.0F, airBlend);

            recordRealModelHeadOffset(model, flyingPose, entity);
            return;
        }

        float easedHover = DragonMath.smoothstep(hover) * airBlend;
        float easedGlide = DragonMath.smoothstep(glide) * airBlend;
        float easedDive = DragonMath.smoothstep(fold) * airBlend;
        float easedFlare = DragonMath.smoothstep(flare) * airBlend;
        float easedClimb = DragonMath.smoothstep(climb) * airBlend;
        float easedLanding = DragonMath.smoothstep(landing) * airBlend;
        float easedBreath = DragonMath.smoothstep(breath);

        float rescueCatchDip = 0.0F;
        float rescuePullFlapBoost = 0.0F;
        if (entity instanceof DragonRescueAccess rescue && rescue.draconicimpulse$isRescueCatchActive()) {
            float rFlare = rescue.draconicimpulse$getInterpolatedRescueFlare(partialTicks) * airBlend;
            float rProg = rescue.draconicimpulse$getInterpolatedRescueCatchProgress(partialTicks);
            rescueCatchDip = rescue.draconicimpulse$getInterpolatedRescueCatchDip(partialTicks) * airBlend;

            easedFlare = Math.max(easedFlare, rFlare);
            easedDive *= (1.0F - Mth.clamp(rFlare * 1.15F, 0.0F, 1.0F));
            if (rProg > 0.24F) {
                float beatEnv = Mth.sin(Mth.clamp((rProg - 0.24F) / 0.76F, 0.0F, 1.0F) * Mth.PI);
                rescuePullFlapBoost = beatEnv * airBlend;
                easedClimb = Math.max(easedClimb, beatEnv * 0.92F * airBlend);
            }
        }

        float upright = 1.0F - DragonMath.smoothstep(0.20F, 0.50F, inversion);
        float dyClimbBoost = Mth.clamp((float) ((realDy - 0.045D) / 0.28D), 0.0F, 1.0F) * airBlend * upright;
        float climbEffort = Math.max(
                easedClimb,
                Math.max(dragon.iaf$isGoingUp() ? 0.96F * airBlend : 0.0F, dyClimbBoost)
        );
        if (climbEffort > 0.05F && rollTuck < 0.15F) {
            float suppress = Mth.clamp(climbEffort * 1.10F, 0.0F, 1.0F);
            easedGlide *= (1.0F - suppress * 0.94F);
            easedDive *= (1.0F - suppress * 0.96F);
            if (rescuePullFlapBoost < 0.05F) {
                easedFlare *= (1.0F - suppress * 0.85F);
            }
        }

        blendBoneList(model, flyingPose, WING_BONES, airBlend);
        blendBoneList(model, flyingPose, LEG_BONES, airBlend * 0.92F);
        blendBoneList(model, flyingPose, TAIL_BONES, airBlend);
        stabilizeAirborneTorso(model, flyingPose, airBlend);

        ModelBoxAccess bodyUpper = model.di$getCube("BodyUpper");
        ModelBoxAccess bodyLower = model.di$getCube("BodyLower");

        boolean hasActiveAirAnim = dragon.iaf$hasActiveAnimation();
        if (hasActiveAirAnim) {
            blendBoneList(model, flyingPose, NECK_BONES, airBlend * 0.18F);
        } else {
            float neckYawBlend = freeFlightActive ? 0.96F : 0.45F;
            for (String neckName : NECK_BONES) {
                ModelBoxAccess cube = model.di$getCube(neckName);
                ModelBoxAccess targetCube = flyingPose.di$getCube(neckName);
                if (cube == null || targetCube == null) {
                    continue;
                }
                cube.di$setRotX(DragonMath.lerpAngleRad(cube.di$getRotX(), targetCube.di$getRotX(), airBlend * 0.82F));
                cube.di$setRotY(DragonMath.lerpAngleRad(cube.di$getRotY(), targetCube.di$getRotY(), airBlend * neckYawBlend));
                cube.di$setRotZ(DragonMath.lerpAngleRad(cube.di$getRotZ(), targetCube.di$getRotZ(), airBlend * 0.85F));
            }
        }

        float effectiveFlap = flapAmp * airBlend * (1.0F - easedDive * 0.92F) * (1.0F - easedFlare * 0.85F);
        effectiveFlap = Math.max(effectiveFlap, easedLanding * 0.85F);
        if (climbEffort > 0.05F && rollTuck < 0.20F) {
            effectiveFlap = Math.max(effectiveFlap, Mth.clamp(0.84F + 0.16F * climbEffort, 0.0F, 1.0F) * airBlend);
        }
        if (rescuePullFlapBoost > 0.05F) {
            effectiveFlap = Math.max(effectiveFlap, rescuePullFlapBoost * 0.95F);
        }
        if (effectiveFlap > 0.005F) {
            applyWaveArticulatedWingbeat(model, wingPhase, effectiveFlap, easedHover, climbEffort, easedLanding);
        }

        if (bodyUpper != null) {
            float downstrokeLift = Mth.sin(wingPhase - 0.55F);
            float buoyWeight = (easedHover * 0.26F + climbEffort * 0.52F + easedLanding * 0.40F + (1.0F - easedGlide) * 0.16F) * effectiveFlap;
            float subtleBreath = Mth.sin(ageInTicks * 0.085F) * 0.12F * airBlend;
            bodyUpper.di$addPosY(-(downstrokeLift * buoyWeight + subtleBreath));
            if (rescueCatchDip > 0.005F) {
                // Tabula +Y is downward.
                bodyUpper.di$addPosY(rescueCatchDip * 2.25F);
                bodyUpper.di$addRotX(rescueCatchDip * 0.065F);
            }

            bodyUpper.di$addRotX(-(0.065F * easedHover
                    + downstrokeLift * 0.018F * (easedHover * 0.55F + climbEffort * 0.90F + 0.30F) * effectiveFlap));
            bodyUpper.di$addRotX(-(0.075F * climbEffort));
            bodyUpper.di$addRotX(-(0.115F * easedLanding));
        }
        if (bodyLower != null) {
            bodyLower.di$addRotX(-(0.032F * easedHover + 0.028F * climbEffort + 0.055F * easedLanding));
        }

        if (easedGlide > 0.005F) {
            float pureCruise = easedGlide * (1.0F - easedDive * 0.75F) * (1.0F - easedFlare * 0.85F)
                    * (1.0F - easedLanding * 0.85F) * (1.0F - climbEffort * 0.92F);
            if (pureCruise > 0.005F) {
                applyAeroCruiseFlutter(model, ageInTicks, pureCruise, speedIntensity, easedDive);
            }
        }

        if (easedDive > 0.005F && divingPose != null) {
            blendBoneList(model, divingPose, WING_BONES, easedDive);
            applyFalconDivePose(model, ageInTicks, easedDive, speedIntensity, 1.0F - easedBreath);
        }

        if (easedFlare > 0.005F) {
            applyAirBrakeFlare(model, ageInTicks, easedFlare, 1.0F - easedBreath);
        }

        applyTurnAndBankingDynamics(model, neckTurn, bankNorm,
                airBlend, 1.0F - easedBreath * 0.75F, easedDive, easedFlare);

        applyLegsAndLandingPose(model, wingPhase, effectiveFlap,
                easedHover, easedGlide, easedDive, easedFlare, easedLanding);

        applyAirborneTailChain(model, entity, partialTicks, ageInTicks, wingPhase, effectiveFlap,
                easedHover, easedDive, easedFlare, climbEffort, easedLanding,
                speedIntensity, realSpeed, rollTwistDir * rollTuck, airBlend);

        applyAirborneLookTracking(model, wingPhase, effectiveFlap, easedHover, easedDive, climbEffort, easedLanding,
                lookYawDeg, lookPitchDeg, easedBreath, airBlend);

        if (easedBreath > 0.005F) {
            applyBreathAttackPose(model, ageInTicks, easedBreath, lookYawDeg, lookPitchDeg, true);
        }

        recordRealModelHeadOffset(model, flyingPose, entity);
    }
    private static void applyGroundedAnimations(
            TabulaModelAccess model,
            TamableAnimal entity,
            Function<DragonPoseKind, TabulaModelAccess> poseLookup,
            float ageInTicks,
            float partialTicks,
            boolean isPlayerMounted,
            float breath,
            float lookYawDeg,
            float lookPitchDeg,
            boolean touchingDown,
            float touchdownProgress,
            float touchdownStrength,
            float walkWeight,
            float walkPhase,
            float groundBodyBlend,
            float maxAirProg
    ) {
        // Interpolate Ice and Fire's real sleepProgress (0..20) using prevAnimationProgresses[1]
        float prevSleep = IafCompat.dragon(entity).iaf$getPrevAnimProgress(1, IafCompat.dragon(entity).iaf$getSleepProgress());
        float rawSleep = Mth.clamp(Mth.lerp(partialTicks, prevSleep, IafCompat.dragon(entity).iaf$getSleepProgress()) / 20.0F, 0.0F, 1.0F);
        if (rawSleep > 0.001F
                && !entity.isInWater()
                && !entity.isInLava()
                && maxAirProg < 1.0F) {
            applyProceduralSleepingPose(model, entity, poseLookup, ageInTicks, partialTicks, rawSleep);
            return;
        }

        float prevSit = IafCompat.dragon(entity).iaf$getPrevAnimProgress(0, IafCompat.dragon(entity).iaf$getSitProgress());
        float interpSitProg = Mth.lerp(partialTicks, prevSit, IafCompat.dragon(entity).iaf$getSitProgress());
        float sitFade = 1.0F - DragonMath.smoothstep(Mth.clamp(interpSitProg / 6.0F, 0.0F, 1.0F));
        float airFade = 1.0F - DragonMath.smoothstep(Mth.clamp(maxAirProg / 5.0F, 0.0F, 1.0F));
        float sleepFade = 1.0F - DragonMath.smoothstep(Mth.clamp(rawSleep * 5.0F, 0.0F, 1.0F));
        float easedGroundBody = DragonMath.smoothstep(groundBodyBlend) * sitFade * airFade * sleepFade;

        TabulaModelAccess groundPose = poseLookup.apply(DragonPoseKind.GROUND);
        TabulaModelAccess flyingPose = poseLookup.apply(DragonPoseKind.FLYING);
        float easedBreath = DragonMath.smoothstep(breath);

        if (easedGroundBody > 0.004F && groundPose != null) {
            float crouchEnvelope = 0.0F;
            if (touchingDown) {
                float p = Mth.clamp(touchdownProgress, 0.0F, 1.0F);
                if (p < 0.24F) {
                    crouchEnvelope = DragonMath.smoothstep(p / 0.24F);
                } else {
                    float rec = (p - 0.24F) / 0.76F;
                    float easeOut = 1.0F - DragonMath.smoothstep(rec);
                    float settleBounce = -Mth.sin(rec * Mth.PI) * 0.09F * (1.0F - rec);
                    crouchEnvelope = Math.max(-0.09F, easeOut + settleBounce);
                }
            }

            boolean customWalkEnabled = DraconicImpulseConfig.isDragonWalkAnimationOverhaulEnabled();
            float walkBlend = customWalkEnabled ? DragonMath.smoothstep(walkWeight) * easedGroundBody : 0.0F;
            float walkEff = walkBlend * Mth.clamp(1.0F - Math.max(0.0F, crouchEnvelope) * 0.65F, 0.25F, 1.0F);

            if (customWalkEnabled) {
                blendBoneList(model, groundPose, LEG_BONES, easedGroundBody);
                blendBoneList(model, groundPose, FORELIMB_BONES, easedGroundBody);

                if (walkEff > 0.004F) {
                    applyHeavyGroundWalk(
                            model,
                            groundPose,
                            IafCompat.dragon(entity).iaf$getRenderSize(),
                            walkPhase,
                            walkEff,
                            isPlayerMounted,
                            lookYawDeg,
                            lookPitchDeg,
                            easedBreath
                    );
                }
            }

            float idleNeckWeight = easedGroundBody * (1.0F - walkEff) * (1.0F - easedBreath) * 0.65F;
            if (isPlayerMounted && idleNeckWeight > 0.008F
                    && (Math.abs(lookYawDeg) > 0.5F || Math.abs(lookPitchDeg) > 0.5F)) {
                applyGroundNeckLook(model, lookYawDeg, lookPitchDeg, idleNeckWeight);
            }

            float effectiveTouchdownStrength = touchdownStrength * easedGroundBody;
            if (touchingDown && effectiveTouchdownStrength > 0.01F) {
                applyTouchdownImpactPose(
                        model,
                        groundPose,
                        flyingPose,
                        touchdownProgress,
                        crouchEnvelope,
                        effectiveTouchdownStrength,
                        walkEff,
                        1.0F - easedBreath
                );
            }
        }

        if (isPlayerMounted && easedBreath > 0.005F) {
            applyBreathAttackPose(model, ageInTicks, easedBreath, lookYawDeg, lookPitchDeg, false);
        }
    }
    private static void applyProceduralSleepingPose(
            TabulaModelAccess model,
            TamableAnimal entity,
            Function<DragonPoseKind, TabulaModelAccess> poseLookup,
            float ageInTicks,
            float partialTicks,
            float rawSleep
    ) {
        TabulaModelAccess groundPose = poseLookup.apply(DragonPoseKind.GROUND);
        if (groundPose == null) {
            return;
        }
        TabulaModelAccess sittingPose = poseLookup.apply(DragonPoseKind.SITTING);

        float prevSit = IafCompat.dragon(entity).iaf$getPrevAnimProgress(0, IafCompat.dragon(entity).iaf$getSitProgress());
        float sitBlend = (sittingPose != null)
                ? DragonMath.smoothstep(Mth.clamp(Mth.lerp(partialTicks, prevSit, IafCompat.dragon(entity).iaf$getSitProgress()) / 20.0F, 0.0F, 1.0F))
                : 0.0F;

        float sleepBlend = DragonMath.smoothstep(rawSleep);
        float takeover = DragonMath.smoothstep(Mth.clamp(rawSleep * 3.2F, 0.0F, 1.0F));

        DragonSleep.SleepRhythm rhythm = DragonSleep.evaluateRhythm(entity, ageInTicks);
        float chestBreath = rhythm.chestBreath;
        float wingBreathLag = rhythm.wingBreathLag;
        float breathSym = rhythm.breathSym;
        float sighJaw = rhythm.sighJawOpen;
        float tailDream = rhythm.tailDreamTwitch;
        float leftWingDream = rhythm.leftWingDreamTwitch;
        float rightWingDream = rhythm.rightWingDreamTwitch;
        float tailBreathLag = rhythm.tailBreathLag;

        ModelBoxAccess bodyUpper = model.di$getCube("BodyUpper");
        ModelBoxAccess gBodyUpper = groundPose.di$getCube("BodyUpper");
        if (bodyUpper != null && gBodyUpper != null) {
            ModelBoxAccess sBodyUpper = (sittingPose != null) ? sittingPose.di$getCube("BodyUpper") : null;
            float basePosY = (sBodyUpper != null)
                    ? Mth.lerp(sitBlend, gBodyUpper.di$getPosY(), sBodyUpper.di$getPosY())
                    : gBodyUpper.di$getPosY();
            float targetPosY = gBodyUpper.di$getPosY() + 5.75F - chestBreath * 0.48F;
            float desiredPosY = Mth.lerp(sleepBlend, basePosY, targetPosY);
            bodyUpper.di$setPosX(Mth.lerp(takeover, bodyUpper.di$getPosX(), gBodyUpper.di$getPosX()));
            bodyUpper.di$setPosY(Mth.lerp(takeover, bodyUpper.di$getPosY(), desiredPosY));
            bodyUpper.di$setPosZ(Mth.lerp(takeover, bodyUpper.di$getPosZ(), gBodyUpper.di$getPosZ()));

            // scaleChildren is false on BodyUpper, so scaling it does not distort neck or wings.
            float ribExpand = chestBreath * sleepBlend;
            bodyUpper.di$setScale(
                    1.0F + 0.068F * ribExpand,
                    1.0F + 0.052F * ribExpand,
                    1.0F + 0.024F * ribExpand
            );

            blendSleepBone(
                    bodyUpper, gBodyUpper, sBodyUpper, sitBlend, sleepBlend, takeover,
                    0.20F - chestBreath * 0.036F,
                    DragonSleep.SLEEP_BODY_UPPER_YAW,
                    0.03F + chestBreath * 0.010F
            );
        }

        ModelBoxAccess bodyLower = model.di$getCube("BodyLower");
        if (bodyLower != null) {
            float bellyExpand = wingBreathLag * sleepBlend;
            bodyLower.di$setScale(
                    1.0F + 0.032F * bellyExpand,
                    1.0F + 0.025F * bellyExpand,
                    1.0F + 0.012F * bellyExpand
            );
            blendSleepBone(
                    bodyLower,
                    groundPose.di$getCube("BodyLower"),
                    sittingPose != null ? sittingPose.di$getCube("BodyLower") : null,
                    sitBlend, sleepBlend, takeover,
                    -0.24F + wingBreathLag * 0.022F,
                    -0.34F,
                    -0.03F
            );
        }

        float[] tailTargetX = {-0.08F, -0.02F, -0.02F, 0.00F, 0.02F, 0.00F};
        float[] tailTargetY = {-0.44F, -0.54F, -0.62F, -0.60F, -0.56F, -0.42F};
        float[] tailTargetZ = {-0.06F, -0.03F, -0.01F, 0.00F, 0.00F, -0.02F};
        for (int i = 0; i < TAIL_BONES.length; i++) {
            String boneName = TAIL_BONES[i];
            ModelBoxAccess tail = model.di$getCube(boneName);
            if (tail == null) {
                continue;
            }
            float tipBreath = (i >= 2) ? tailBreathLag * (0.008F + (i - 2) * 0.004F) : 0.0F;
            float dreamScale = i == 3 ? 0.040F : (i == 4 ? 0.082F : (i == 5 ? 0.125F : 0.0F));
            float dreamX = tailDream * dreamScale * 0.55F;
            float dreamY = tailDream * dreamScale;
            blendSleepBone(
                    tail,
                    groundPose.di$getCube(boneName),
                    sittingPose != null ? sittingPose.di$getCube(boneName) : null,
                    sitBlend, sleepBlend, takeover,
                    tailTargetX[i] + tipBreath + dreamX,
                    tailTargetY[i] + tipBreath * 0.65F + dreamY,
                    tailTargetZ[i] + dreamX * 0.35F
            );
        }

        // Tabula: +rotX pitches forward (-Z) toward the ground.
        float[] neckTargetX = {
                0.14F - chestBreath * 0.030F,
                0.07F - chestBreath * 0.018F,
                -0.10F + chestBreath * 0.022F,
                0.14F + chestBreath * 0.020F - sighJaw * 0.030F
        };
        float[] neckTargetY = {
                DragonSleep.SLEEP_NECK1_YAW,
                DragonSleep.SLEEP_NECK2_YAW,
                DragonSleep.SLEEP_NECK3_YAW,
                DragonSleep.SLEEP_HEAD_YAW
        };
        float[] neckTargetZ = {
                0.03F,
                0.04F,
                0.03F,
                -0.24F + breathSym * 0.020F
        };
        for (int i = 0; i < NECK_BONES.length; i++) {
            String boneName = NECK_BONES[i];
            ModelBoxAccess seg = model.di$getCube(boneName);
            if (seg == null) {
                continue;
            }
            blendSleepBone(
                    seg,
                    groundPose.di$getCube(boneName),
                    sittingPose != null ? sittingPose.di$getCube(boneName) : null,
                    sitBlend, sleepBlend, takeover,
                    neckTargetX[i],
                    neckTargetY[i],
                    neckTargetZ[i]
            );
        }

        ModelBoxAccess jaw = model.di$getCube("Jaw");
        if (jaw != null) {
            float targetJawX = -0.02F + chestBreath * 0.022F + sighJaw * 0.165F;
            blendSleepBone(
                    jaw,
                    groundPose.di$getCube("Jaw"),
                    sittingPose != null ? sittingPose.di$getCube("Jaw") : null,
                    sitBlend, sleepBlend, takeover,
                    targetJawX,
                    0.0F,
                    0.0F
            );
        }

        blendSleepWingSide(
                model, groundPose, sittingPose, sitBlend, sleepBlend, takeover,
                "armL1", "armL2", "ClawL",
                LEFT_FINGERS_PROX, LEFT_FINGERS_DIST, LEFT_MEMBRANES,
                1.0F, false,
                0.56F - chestBreath * 0.025F, 0.48F, -1.68F - chestBreath * 0.055F,
                -1.14F, -0.14F, 0.78F - wingBreathLag * 0.038F,
                0.08F, 0.75F, 0.90F,
                wingBreathLag, leftWingDream
        );
        blendSleepWingSide(
                model, groundPose, sittingPose, sitBlend, sleepBlend, takeover,
                "armR1", "armR2", "ClawR",
                RIGHT_FINGERS_PROX, RIGHT_FINGERS_DIST, RIGHT_MEMBRANES,
                -1.0F, true,
                0.58F - chestBreath * 0.025F, -0.46F, 1.64F + chestBreath * 0.055F,
                -1.14F, 0.14F, -0.74F + wingBreathLag * 0.038F,
                3.06F, 0.72F, 2.24F,
                wingBreathLag, rightWingDream
        );

        blendSleepHindLeg(
                model, groundPose, sittingPose, sitBlend, sleepBlend, takeover,
                "ThighL", "LegL", LEFT_TOES,
                -1.08F, -0.24F, 0.12F,
                -0.62F, 1.56F
        );
        blendSleepHindLeg(
                model, groundPose, sittingPose, sitBlend, sleepBlend, takeover,
                "ThighR", "LegR", RIGHT_TOES,
                -1.10F, 0.26F, -0.10F,
                -0.64F, 1.56F
        );
    }
    private static void blendSleepBone(
            ModelBoxAccess cube,
            ModelBoxAccess groundCube,
            ModelBoxAccess sitCube,
            float sitBlend,
            float sleepBlend,
            float takeover,
            float sleepX,
            float sleepY,
            float sleepZ
    ) {
        if (cube == null || groundCube == null) {
            return;
        }
        float baseX = sitCube != null ? DragonMath.lerpAngleRad(groundCube.di$getRotX(), sitCube.di$getRotX(), sitBlend) : groundCube.di$getRotX();
        float baseY = sitCube != null ? DragonMath.lerpAngleRad(groundCube.di$getRotY(), sitCube.di$getRotY(), sitBlend) : groundCube.di$getRotY();
        float baseZ = sitCube != null ? DragonMath.lerpAngleRad(groundCube.di$getRotZ(), sitCube.di$getRotZ(), sitBlend) : groundCube.di$getRotZ();

        float desiredX = DragonMath.lerpAngleRad(baseX, sleepX, sleepBlend);
        float desiredY = DragonMath.lerpAngleRad(baseY, sleepY, sleepBlend);
        float desiredZ = DragonMath.lerpAngleRad(baseZ, sleepZ, sleepBlend);

        cube.di$setRotX(DragonMath.lerpAngleRad(cube.di$getRotX(), desiredX, takeover));
        cube.di$setRotY(DragonMath.lerpAngleRad(cube.di$getRotY(), desiredY, takeover));
        cube.di$setRotZ(DragonMath.lerpAngleRad(cube.di$getRotZ(), desiredZ, takeover));
    }
    private static void blendSleepWingSide(
            TabulaModelAccess model,
            TabulaModelAccess groundPose,
            TabulaModelAccess sittingPose,
            float sitBlend,
            float sleepBlend,
            float takeover,
            String arm1Name,
            String arm2Name,
            String clawName,
            String[] proxFingers,
            String[] distFingers,
            String[] membranes,
            float sideSign,
            boolean isRightSide,
            float arm1X,
            float arm1Y,
            float arm1Z,
            float arm2X,
            float arm2Y,
            float arm2Z,
            float clawX,
            float clawY,
            float clawZ,
            float wingBreathLag,
            float wingDreamTwitch
    ) {
        ModelBoxAccess arm1 = model.di$getCube(arm1Name);
        ModelBoxAccess gArm1 = groundPose.di$getCube(arm1Name);
        if (arm1 != null && gArm1 != null) {
            arm1.di$setPosY(Mth.lerp(takeover, arm1.di$getPosY(), gArm1.di$getPosY()));
            blendSleepBone(
                    arm1, gArm1, sittingPose != null ? sittingPose.di$getCube(arm1Name) : null,
                    sitBlend, sleepBlend, takeover,
                    arm1X, arm1Y, arm1Z
            );
        }

        ModelBoxAccess arm2 = model.di$getCube(arm2Name);
        if (arm2 != null) {
            blendSleepBone(
                    arm2, groundPose.di$getCube(arm2Name), sittingPose != null ? sittingPose.di$getCube(arm2Name) : null,
                    sitBlend, sleepBlend, takeover,
                    arm2X + wingDreamTwitch * 0.025F,
                    arm2Y,
                    arm2Z + sideSign * (-wingDreamTwitch * 0.032F)
            );
        }

        ModelBoxAccess claw = model.di$getCube(clawName);
        if (claw != null) {
            blendSleepBone(
                    claw, groundPose.di$getCube(clawName), sittingPose != null ? sittingPose.di$getCube(clawName) : null,
                    sitBlend, sleepBlend, takeover,
                    clawX, clawY, clawZ
            );
        }

        float[] proxTargetX = {2.24F, 2.40F, 2.60F, 2.82F};
        for (int i = 0; i < proxFingers.length; i++) {
            String pName = proxFingers[i];
            ModelBoxAccess pf = model.di$getCube(pName);
            float fingerDream = (i >= 1) ? wingDreamTwitch * (0.016F + i * 0.014F) : 0.0F;
            if (pf != null) {
                float drapeWave = wingBreathLag * (0.026F + i * 0.006F);
                blendSleepBone(
                        pf, groundPose.di$getCube(pName), sittingPose != null ? sittingPose.di$getCube(pName) : null,
                        sitBlend, sleepBlend, takeover,
                        proxTargetX[i] + drapeWave * 0.35F + fingerDream * 0.40F,
                        sideSign * (0.08F - i * 0.020F),
                        sideSign * (-0.06F - i * 0.020F - drapeWave - fingerDream)
                );
            }

            ModelBoxAccess df = isRightSide
                    ? getRightDistalFinger(model, i)
                    : model.di$getCube(distFingers[i]);
            ModelBoxAccess gDf = isRightSide
                    ? getRightDistalFinger(groundPose, i)
                    : groundPose.di$getCube(distFingers[i]);
            ModelBoxAccess sDf = sittingPose != null
                    ? (isRightSide ? getRightDistalFinger(sittingPose, i) : sittingPose.di$getCube(distFingers[i]))
                    : null;
            if (df != null && gDf != null) {
                blendSleepBone(
                        df, gDf, sDf, sitBlend, sleepBlend, takeover,
                        0.14F + wingBreathLag * 0.020F + fingerDream * 0.40F,
                        0.0F,
                        sideSign * (-0.04F - wingBreathLag * 0.015F - fingerDream * 0.65F)
                );
            }
        }

        for (String memName : membranes) {
            ModelBoxAccess mem = model.di$getCube(memName);
            ModelBoxAccess gMem = groundPose.di$getCube(memName);
            if (mem != null && gMem != null) {
                blendSleepBone(
                        mem, gMem, sittingPose != null ? sittingPose.di$getCube(memName) : null,
                        sitBlend, sleepBlend, takeover,
                        gMem.di$getRotX(),
                        gMem.di$getRotY() + sideSign * (-0.05F - wingBreathLag * 0.028F - wingDreamTwitch * 0.024F),
                        gMem.di$getRotZ()
                );
            }
        }
    }
    private static void blendSleepHindLeg(
            TabulaModelAccess model,
            TabulaModelAccess groundPose,
            TabulaModelAccess sittingPose,
            float sitBlend,
            float sleepBlend,
            float takeover,
            String thighName,
            String legName,
            String[] toeNames,
            float thighX,
            float thighY,
            float thighZ,
            float legX,
            float toeX
    ) {
        ModelBoxAccess thigh = model.di$getCube(thighName);
        ModelBoxAccess gThigh = groundPose.di$getCube(thighName);
        if (thigh != null && gThigh != null) {
            thigh.di$setPosY(Mth.lerp(takeover, thigh.di$getPosY(), gThigh.di$getPosY()));
            blendSleepBone(
                    thigh, gThigh, sittingPose != null ? sittingPose.di$getCube(thighName) : null,
                    sitBlend, sleepBlend, takeover,
                    thighX, thighY, thighZ
            );
        }

        ModelBoxAccess leg = model.di$getCube(legName);
        if (leg != null) {
            blendSleepBone(
                    leg, groundPose.di$getCube(legName), sittingPose != null ? sittingPose.di$getCube(legName) : null,
                    sitBlend, sleepBlend, takeover,
                    legX, 0.0F, 0.0F
            );
        }

        for (String toeName : toeNames) {
            ModelBoxAccess toe = model.di$getCube(toeName);
            ModelBoxAccess gToe = groundPose.di$getCube(toeName);
            if (toe != null && gToe != null) {
                blendSleepBone(
                        toe, gToe, sittingPose != null ? sittingPose.di$getCube(toeName) : null,
                        sitBlend, sleepBlend, takeover,
                        toeX, gToe.di$getRotY(), gToe.di$getRotZ()
                );
            }
        }
    }
    private static void applyTouchdownImpactPose(
            TabulaModelAccess model,
            TabulaModelAccess groundPose,
            TabulaModelAccess flyingPose,
            float progress,
            float crouchEnvelope,
            float strength,
            float activeWalkWeight,
            float neckWeight
    ) {
        float p = Mth.clamp(progress, 0.0F, 1.0F);
        float impact = crouchEnvelope * strength;

        float anchorBlend = Mth.clamp((1.0F - p * 0.85F) * (1.0F - activeWalkWeight * 0.70F), 0.0F, 1.0F);
        if (anchorBlend > 0.01F) {
            blendBoneList(model, groundPose, LEG_BONES, anchorBlend * 0.85F);
            blendBoneList(model, groundPose, WING_BONES, anchorBlend * 0.85F);
        }

        ModelBoxAccess bodyUpper = model.di$getCube("BodyUpper");
        ModelBoxAccess bodyLower = model.di$getCube("BodyLower");
        if (bodyUpper != null) {
            bodyUpper.di$addPosY(impact * 3.35F);
            bodyUpper.di$addRotX(impact * 0.165F);
        }
        if (bodyLower != null) {
            bodyLower.di$addRotX(-(impact * 0.125F));
        }

        float crouchPos = Math.max(0.0F, impact);
        ModelBoxAccess thighL = model.di$getCube("ThighL");
        ModelBoxAccess thighR = model.di$getCube("ThighR");
        ModelBoxAccess legL = model.di$getCube("LegL");
        ModelBoxAccess legR = model.di$getCube("LegR");
        if (thighL != null) {
            thighL.di$addRotX(-(crouchPos * 0.34F));
            thighL.di$addRotZ(crouchPos * 0.06F);
        }
        if (thighR != null) {
            thighR.di$addRotX(-(crouchPos * 0.34F));
            thighR.di$addRotZ(-(crouchPos * 0.06F));
        }
        if (legL != null) {
            legL.di$addRotX(-(crouchPos * 0.50F));
        }
        if (legR != null) {
            legR.di$addRotX(-(crouchPos * 0.50F));
        }
        for (String toeName : TOES) {
            ModelBoxAccess toe = model.di$getCube(toeName);
            if (toe != null) {
                toe.di$addRotX(crouchPos * 0.62F);
            }
        }

        if (flyingPose != null) {
            float wingBalance;
            if (p < 0.22F) {
                wingBalance = Mth.lerp(DragonMath.smoothstep(p / 0.22F), 0.36F, 0.62F);
            } else {
                float foldT = (p - 0.22F) / 0.78F;
                wingBalance = 0.62F * (1.0F - DragonMath.smoothstep(foldT));
            }
            wingBalance *= strength;

            if (wingBalance > 0.005F) {
                blendBoneList(model, flyingPose, WING_BONES, wingBalance);

                float liftFlare = Mth.sin(Mth.clamp(p / 0.65F, 0.0F, 1.0F) * Mth.PI) * strength;
                ModelBoxAccess armL1 = model.di$getCube("armL1");
                ModelBoxAccess armR1 = model.di$getCube("armR1");
                ModelBoxAccess armL2 = model.di$getCube("armL2");
                ModelBoxAccess armR2 = model.di$getCube("armR2");
                if (armL1 != null) {
                    armL1.di$addRotZ(-(liftFlare * 0.24F));
                    armL1.di$addRotX(-(liftFlare * 0.16F));
                }
                if (armR1 != null) {
                    armR1.di$addRotZ(liftFlare * 0.24F);
                    armR1.di$addRotX(-(liftFlare * 0.16F));
                }
                if (armL2 != null) {
                    armL2.di$addRotZ(-(liftFlare * 0.15F));
                }
                if (armR2 != null) {
                    armR2.di$addRotZ(liftFlare * 0.15F);
                }
            }
        }

        if (neckWeight > 0.01F) {
            float nw = impact * neckWeight;
            ModelBoxAccess n1 = model.di$getCube("Neck1");
            ModelBoxAccess n2 = model.di$getCube("Neck2");
            ModelBoxAccess head = model.di$getCube("Head");
            if (n1 != null) {
                n1.di$addRotX(nw * 0.17F);
            }
            if (n2 != null) {
                n2.di$addRotX(nw * 0.11F);
            }
            if (head != null) {
                head.di$addRotX(-(nw * 0.22F));
            }
        }

        float tailImpulse = Mth.sin(p * Mth.TWO_PI) * (1.0F - p) * strength;
        for (int i = 0; i < TAIL_BONES.length; i++) {
            ModelBoxAccess tail = model.di$getCube(TAIL_BONES[i]);
            if (tail != null) {
                tail.di$addRotX(tailImpulse * (0.055F + i * 0.018F));
            }
        }
    }
    private static float weightedReptileWave(float phase) {
        return Mth.sin(phase) + 0.18F * Mth.sin(3.0F * phase);
    }
    private static float footfallImpactPulse(float walkPhase) {
        float c = Mth.clamp(-Mth.cos(2.0F * walkPhase + 0.35F), 0.0F, 1.0F);
        return c * c;
    }
    private static void applyHeavyGroundWalk(
            TabulaModelAccess model,
            TabulaModelAccess groundPose,
            float renderSize,
            float walkPhase,
            float walkWeight,
            boolean isPlayerMounted,
            float lookYawDeg,
            float lookPitchDeg,
            float easedBreath
    ) {
        float largeScaleComp = Mth.clamp((renderSize - 7.0F) / 14.0F, 0.0F, 1.0F);
        blendBoneList(model, groundPose, LEG_BONES, walkWeight);
        blendBoneList(model, groundPose, WING_BONES, walkWeight);
        blendBoneList(model, groundPose, TAIL_BONES, walkWeight * 0.94F);
        blendBoneList(model, groundPose, NECK_BONES, walkWeight * 0.88F);

        ModelBoxAccess clawL = model.di$getCube("ClawL");
        ModelBoxAccess clawR = model.di$getCube("ClawR");
        ModelBoxAccess gClawL = groundPose.di$getCube("ClawL");
        ModelBoxAccess gClawR = groundPose.di$getCube("ClawR");
        if (clawL != null && gClawL != null) {
            clawL.di$setRotX(DragonMath.lerpAngleRad(clawL.di$getRotX(), gClawL.di$getRotX(), walkWeight));
            clawL.di$setRotY(DragonMath.lerpAngleRad(clawL.di$getRotY(), gClawL.di$getRotY(), walkWeight));
            clawL.di$setRotZ(DragonMath.lerpAngleRad(clawL.di$getRotZ(), gClawL.di$getRotZ(), walkWeight));
        }
        if (clawR != null && gClawR != null) {
            clawR.di$setRotX(DragonMath.lerpAngleRad(clawR.di$getRotX(), gClawR.di$getRotX(), walkWeight));
            clawR.di$setRotY(DragonMath.lerpAngleRad(clawR.di$getRotY(), gClawR.di$getRotY(), walkWeight));
            clawR.di$setRotZ(DragonMath.lerpAngleRad(clawR.di$getRotZ(), gClawR.di$getRotZ(), walkWeight));
        }

        ModelBoxAccess bodyUpper = model.di$getCube("BodyUpper");
        ModelBoxAccess bodyLower = model.di$getCube("BodyLower");
        ModelBoxAccess gBodyUpper = groundPose.di$getCube("BodyUpper");
        ModelBoxAccess gBodyLower = groundPose.di$getCube("BodyLower");

        if (bodyUpper != null && gBodyUpper != null) {
            bodyUpper.di$setPosY(Mth.lerp(walkWeight, bodyUpper.di$getPosY(), gBodyUpper.di$getPosY()));
            bodyUpper.di$setRotX(DragonMath.lerpAngleRad(bodyUpper.di$getRotX(), gBodyUpper.di$getRotX(), walkWeight * 0.94F));
            bodyUpper.di$setRotY(DragonMath.lerpAngleRad(bodyUpper.di$getRotY(), gBodyUpper.di$getRotY(), walkWeight * 0.94F));
            bodyUpper.di$setRotZ(DragonMath.lerpAngleRad(bodyUpper.di$getRotZ(), gBodyUpper.di$getRotZ(), walkWeight * 0.94F));
        }
        if (bodyLower != null && gBodyLower != null) {
            bodyLower.di$setRotX(DragonMath.lerpAngleRad(bodyLower.di$getRotX(), gBodyLower.di$getRotX(), walkWeight * 0.94F));
            bodyLower.di$setRotY(DragonMath.lerpAngleRad(bodyLower.di$getRotY(), gBodyLower.di$getRotY(), walkWeight * 0.94F));
            bodyLower.di$setRotZ(DragonMath.lerpAngleRad(bodyLower.di$getRotZ(), gBodyLower.di$getRotZ(), walkWeight * 0.94F));
        }

        float reptileStride = weightedReptileWave(walkPhase);
        float doubleStep = Mth.cos(2.0F * walkPhase);
        float footfallImpact = footfallImpactPulse(walkPhase);

        if (bodyUpper != null) {
            float crouchDrop = Mth.lerp(largeScaleComp, 0.95F, 0.45F);
            float stepDrop = Mth.lerp(largeScaleComp, 0.72F, 0.42F);
            float impactDrop = Mth.lerp(largeScaleComp, 0.65F, 0.38F);
            bodyUpper.di$addPosY((crouchDrop + (0.5F - 0.5F * doubleStep) * stepDrop + footfallImpact * impactDrop) * walkWeight);
            bodyUpper.di$addRotX((Mth.lerp(largeScaleComp, 0.025F, -0.030F) + doubleStep * 0.026F + footfallImpact * 0.020F) * walkWeight);
            bodyUpper.di$addRotY(reptileStride * 0.145F * walkWeight);
            bodyUpper.di$addRotZ(reptileStride * 0.135F * walkWeight);
        }
        if (bodyLower != null) {
            bodyLower.di$addRotX(-((Mth.lerp(largeScaleComp, 0.018F, 0.005F) + doubleStep * 0.022F) * walkWeight));
            bodyLower.di$addRotY(-(reptileStride * 0.225F * walkWeight));
            bodyLower.di$addRotZ(-(reptileStride * 0.115F * walkWeight));
        }

        applyGroundHindLeg(model, "ThighL", "LegL", LEFT_TOES, walkPhase, 1.0F, walkWeight);
        applyGroundHindLeg(model, "ThighR", "LegR", RIGHT_TOES, walkPhase + Mth.PI, -1.0F, walkWeight);

        applyGroundForelimbAndFoldedWing(
                model,
                "armL1", "armL2", "ClawL",
                LEFT_FINGERS_PROX, LEFT_FINGERS_DIST, LEFT_MEMBRANES,
                walkPhase + Mth.PI, walkPhase, footfallImpact, 1.0F, walkWeight, false
        );
        applyGroundForelimbAndFoldedWing(
                model,
                "armR1", "armR2", "ClawR",
                RIGHT_FINGERS_PROX, RIGHT_FINGERS_DIST, RIGHT_MEMBRANES,
                walkPhase, walkPhase, footfallImpact, -1.0F, walkWeight, true
        );

        float neckScale = 1.0F - easedBreath * 0.85F;
        if (neckScale > 0.01F) {
            float nw = walkWeight * neckScale;
            float impactNod = Mth.sin(2.0F * walkPhase - 0.60F) + footfallImpact * 0.45F;
            float nodDamp = 1.0F - 0.45F * largeScaleComp;

            ModelBoxAccess n1 = model.di$getCube("Neck1");
            ModelBoxAccess n2 = model.di$getCube("Neck2");
            ModelBoxAccess n3 = model.di$getCube("Neck3");
            ModelBoxAccess head = model.di$getCube("Head");

            if (n1 != null) {
                n1.di$addRotX((Mth.lerp(largeScaleComp, 0.025F, -0.035F) + impactNod * 0.042F * nodDamp) * nw);
                n1.di$addRotY(-(reptileStride * 0.170F * nw));
                n1.di$addRotZ(-(reptileStride * 0.075F * nw));
            }
            if (n2 != null) {
                n2.di$addRotX((Mth.lerp(largeScaleComp, 0.000F, -0.035F) + impactNod * 0.028F * nodDamp) * nw);
                n2.di$addRotY(-(weightedReptileWave(walkPhase - 0.35F) * 0.090F * nw));
                n2.di$addRotZ(-(reptileStride * 0.038F * nw));
            }
            if (n3 != null) {
                n3.di$addRotX((Mth.lerp(largeScaleComp, 0.030F, 0.090F) - impactNod * 0.020F * nodDamp) * nw);
                n3.di$addRotY(reptileStride * 0.075F * nw);
            }
            if (head != null) {
                head.di$addRotX((Mth.lerp(largeScaleComp, -0.280F, -0.340F) - impactNod * 0.060F * nodDamp) * nw);
                head.di$addRotY(reptileStride * 0.195F * nw);
                head.di$addRotZ(-(reptileStride * 0.055F * nw));
            }

            if (isPlayerMounted) {
                applyGroundNeckLook(model, lookYawDeg, lookPitchDeg, nw * 0.88F);
            }
        }

        float[] lowTailBasePitch = {0.115F, 0.068F, -0.020F, -0.045F, -0.055F, -0.045F};
        for (int i = 0; i < TAIL_BONES.length; i++) {
            ModelBoxAccess tail = model.di$getCube(TAIL_BONES[i]);
            if (tail == null) {
                continue;
            }
            float phaseLag = walkPhase - 0.42F - i * 0.72F;
            float swayY = weightedReptileWave(phaseLag) * (0.155F + i * 0.044F) * walkWeight;
            float heavyBounceX = (Mth.sin(2.0F * walkPhase - 0.85F - i * 0.48F) * (0.036F + i * 0.011F)
                    + footfallImpact * 0.022F) * walkWeight;
            float rollZ = Mth.cos(phaseLag) * (0.048F + i * 0.011F) * walkWeight;

            tail.di$addRotX(lowTailBasePitch[i] * walkWeight + heavyBounceX);
            tail.di$addRotY(swayY);
            tail.di$addRotZ(rollZ);
        }
    }
    private static void applyGroundHindLeg(
            TabulaModelAccess model,
            String thighName,
            String legName,
            String[] toeNames,
            float legPhase,
            float sideSign,
            float walkWeight
    ) {
        float swing = weightedReptileWave(legPhase);
        float lift = DragonMath.smoothstep(Mth.cos(legPhase));
        float plant = Mth.clamp(-Mth.cos(legPhase), 0.0F, 1.0F);
        float stanceHold = Mth.clamp(plant * 1.35F, 0.0F, 1.0F);

        ModelBoxAccess thigh = model.di$getCube(thighName);
        ModelBoxAccess leg = model.di$getCube(legName);
        if (thigh != null) {
            thigh.di$addRotX((-0.09F - swing * 0.46F - lift * 0.22F) * walkWeight);
            thigh.di$addRotZ((sideSign * 0.115F - sideSign * lift * 0.070F) * walkWeight);
        }
        if (leg != null) {
            leg.di$addRotX((-0.12F - lift * 0.54F + stanceHold * 0.18F) * walkWeight);
        }
        for (String toeName : toeNames) {
            ModelBoxAccess toe = model.di$getCube(toeName);
            if (toe != null) {
                toe.di$addRotX((0.14F + lift * 0.62F + swing * 0.20F) * walkWeight);
            }
        }
    }
    private static void applyGroundForelimbAndFoldedWing(
            TabulaModelAccess model,
            String arm1Name,
            String arm2Name,
            String clawName,
            String[] proxFingers,
            String[] distFingers,
            String[] membranes,
            float limbPhase,
            float bodyWalkPhase,
            float footfallImpact,
            float sideSign,
            float walkWeight,
            boolean isRightSide
    ) {
        float swing = weightedReptileWave(limbPhase);
        float lift = DragonMath.smoothstep(Mth.cos(limbPhase));
        float stanceHold = Mth.clamp(-Mth.cos(limbPhase) * 1.30F, 0.0F, 1.0F);

        ModelBoxAccess arm1 = model.di$getCube(arm1Name);
        ModelBoxAccess arm2 = model.di$getCube(arm2Name);
        ModelBoxAccess claw = model.di$getCube(clawName);

        float arm1DeltaX = (0.06F - swing * 0.48F - lift * 0.22F) * walkWeight;
        float arm2DeltaX = (-0.05F + swing * 0.26F + lift * 0.30F - stanceHold * 0.08F) * walkWeight;

        if (arm1 != null) {
            arm1.di$addRotX(arm1DeltaX);
            arm1.di$addRotY((-sideSign * (0.06F + swing * 0.18F)) * walkWeight);
            arm1.di$addRotZ((-sideSign * (0.05F + lift * 0.15F)) * walkWeight);
        }
        if (arm2 != null) {
            arm2.di$addRotX(arm2DeltaX);
        }
        if (claw != null) {
            claw.di$addRotX((-swing * 0.20F + lift * 0.32F - stanceHold * 0.06F) * walkWeight);
        }

        float delayedJolt = footfallImpactPulse(bodyWalkPhase - 0.24F) * walkWeight;
        float stepBounce = Mth.sin(2.0F * bodyWalkPhase - 0.80F) * walkWeight;
        float sideSway = weightedReptileWave(bodyWalkPhase - 0.65F) * walkWeight;
        float counterArmSwing = -(arm1DeltaX + arm2DeltaX) * 0.72F;

        for (int i = 0; i < proxFingers.length; i++) {
            float lag = Mth.sin(2.0F * bodyWalkPhase - 0.90F - i * 0.22F) * walkWeight;
            ModelBoxAccess pf = model.di$getCube(proxFingers[i]);
            if (pf != null) {
                pf.di$addRotX(counterArmSwing + (0.055F * walkWeight)
                        + delayedJolt * (0.075F + i * 0.014F)
                        + lag * (0.036F + i * 0.008F));
                pf.di$addRotY(sideSign * (-0.045F * walkWeight + sideSway * 0.038F + delayedJolt * 0.042F));
                pf.di$addRotZ(sideSign * (-0.050F * walkWeight + stepBounce * 0.030F + delayedJolt * 0.055F));
            }
            ModelBoxAccess df = isRightSide
                    ? getRightDistalFinger(model, i)
                    : model.di$getCube(distFingers[i]);
            if (df != null) {
                float tipLag = Mth.sin(2.0F * bodyWalkPhase - 1.30F - i * 0.26F) * walkWeight;
                df.di$addRotX(tipLag * 0.055F + delayedJolt * 0.068F);
                df.di$addRotZ(sideSign * (tipLag * 0.040F + delayedJolt * 0.048F));
            }
        }

        for (int i = 0; i < membranes.length; i++) {
            ModelBoxAccess mem = model.di$getCube(membranes[i]);
            if (mem != null) {
                float memJiggle = (Mth.sin(2.0F * bodyWalkPhase - 1.10F - i * 0.20F) * 0.040F
                        + footfallImpact * 0.045F) * walkWeight;
                mem.di$addRotY(sideSign * memJiggle);
            }
        }
    }
    private static void applyGroundNeckLook(
            TabulaModelAccess model,
            float lookYawDeg,
            float lookPitchDeg,
            float weight
    ) {
        if (weight <= 0.01F) {
            return;
        }
        float yawRad = Mth.clamp(lookYawDeg, -52.0F, 52.0F) * Mth.DEG_TO_RAD * 0.65F * weight;
        float pitchRad = Mth.clamp(lookPitchDeg, -38.0F, 40.0F) * Mth.DEG_TO_RAD * 0.55F * weight;
        float[] yawDist = {0.18F, 0.25F, 0.28F, 0.29F};
        float[] pitchDist = {0.16F, 0.24F, 0.28F, 0.32F};

        for (int i = 0; i < NECK_BONES.length; i++) {
            ModelBoxAccess seg = model.di$getCube(NECK_BONES[i]);
            if (seg != null) {
                seg.di$addRotY(yawRad * yawDist[i]);
                seg.di$addRotX(pitchRad * pitchDist[i]);
            }
        }
    }
    private static void applyWaveArticulatedWingbeat(
            TabulaModelAccess model,
            float phase,
            float amp,
            float hoverWeight,
            float climbEffort,
            float landingWeight
    ) {
        float powerWave = Mth.sin(phase) - 0.24F * Mth.sin(2.0F * phase);
        float recovery = Mth.clamp(-Mth.cos(phase - 0.22F), 0.0F, 1.0F);

        float depthBoost = 1.0F + 0.22F * hoverWeight + 0.52F * climbEffort + 0.26F * landingWeight;
        float strokeZ = (-powerWave * 0.68F + 0.16F + 0.14F * climbEffort) * amp * depthBoost;
        float sweepX = (-Mth.cos(phase) * (0.19F + 0.12F * climbEffort) - 0.08F * hoverWeight - 0.14F * climbEffort - 0.22F * landingWeight) * amp;
        float pitchY = (Mth.cos(phase - 0.35F) * (0.17F + 0.10F * climbEffort) - 0.14F * landingWeight) * amp;

        ModelBoxAccess armL1 = model.di$getCube("armL1");
        ModelBoxAccess armR1 = model.di$getCube("armR1");
        if (armL1 != null) {
            armL1.di$addRotZ(strokeZ);
            armL1.di$addRotX(sweepX);
            armL1.di$addRotY(pitchY);
        }
        if (armR1 != null) {
            armR1.di$addRotZ(-(strokeZ));
            armR1.di$addRotX(sweepX);
            armR1.di$addRotY(-(pitchY));
        }

        float elbowPhase = phase - 0.70F;
        float elbowWave = Mth.sin(elbowPhase);
        float elbowZ = (-elbowWave * (0.56F + 0.14F * climbEffort) + recovery * (0.28F + 0.12F * climbEffort)) * amp * depthBoost;
        float elbowX = (elbowWave * (0.20F + 0.08F * climbEffort) - recovery * (0.26F + 0.10F * climbEffort) + 0.14F * landingWeight) * amp;
        float elbowY = (Mth.cos(elbowPhase) * (0.15F + 0.06F * climbEffort)) * amp;

        ModelBoxAccess armL2 = model.di$getCube("armL2");
        ModelBoxAccess armR2 = model.di$getCube("armR2");
        if (armL2 != null) {
            armL2.di$addRotZ(elbowZ);
            armL2.di$addRotX(elbowX);
            armL2.di$addRotY(elbowY);
        }
        if (armR2 != null) {
            armR2.di$addRotZ(-(elbowZ));
            armR2.di$addRotX(elbowX);
            armR2.di$addRotY(-(elbowY));
        }

        for (int i = 0; i < LEFT_FINGERS_PROX.length; i++) {
            float fingerPhase = phase - (1.22F + i * 0.15F);
            float fingerWave = Mth.sin(fingerPhase);
            float distPhase = phase - (1.74F + i * 0.18F);
            float distWave = Mth.sin(distPhase);

            float spreadFactor = 1.0F - i * 0.11F;
            float featherX = recovery * (0.22F + 0.09F * climbEffort - i * 0.024F) * amp - 0.08F * landingWeight;
            float whipY = -fingerWave * (0.28F + 0.08F * climbEffort) * spreadFactor * amp * depthBoost;
            float whipZ = -fingerWave * (0.20F + 0.08F * climbEffort) * spreadFactor * amp * depthBoost;

            ModelBoxAccess fL = model.di$getCube(LEFT_FINGERS_PROX[i]);
            ModelBoxAccess fR = model.di$getCube(RIGHT_FINGERS_PROX[i]);
            if (fL != null) {
                fL.di$addRotX(featherX);
                fL.di$addRotY(whipY);
                fL.di$addRotZ(whipZ);
            }
            if (fR != null) {
                fR.di$addRotX(featherX);
                fR.di$addRotY(-(whipY));
                fR.di$addRotZ(-(whipZ));
            }

            ModelBoxAccess fLD = model.di$getCube(LEFT_FINGERS_DIST[i]);
            ModelBoxAccess fRD = getRightDistalFinger(model, i);
            float distFlexZ = -distWave * (0.26F + 0.10F * climbEffort) * amp * depthBoost;
            float distFlexY = -distWave * (0.16F + 0.06F * climbEffort) * amp;
            if (fLD != null) {
                fLD.di$addRotZ(distFlexZ);
                fLD.di$addRotY(distFlexY);
            }
            if (fRD != null) {
                fRD.di$addRotZ(-(distFlexZ));
                fRD.di$addRotY(-(distFlexY));
            }
        }

        for (int i = 0; i < LEFT_MEMBRANES.length; i++) {
            float memPhase = phase - (1.52F + i * 0.16F);
            float billow = -Mth.sin(memPhase) * (0.14F + 0.06F * climbEffort) * amp * depthBoost;
            ModelBoxAccess mL = model.di$getCube(LEFT_MEMBRANES[i]);
            ModelBoxAccess mR = model.di$getCube(RIGHT_MEMBRANES[i]);
            if (mL != null) {
                mL.di$addRotY(billow);
            }
            if (mR != null) {
                mR.di$addRotY(-(billow));
            }
        }
    }
    private static void applyAeroCruiseFlutter(
            TabulaModelAccess model,
            float ageInTicks,
            float cruiseWeight,
            float speedIntensity,
            float diveWeight
    ) {
        float airLoad = 0.45F + 0.55F * speedIntensity;
        float slowBreath = Mth.sin(ageInTicks * 0.22F) * 0.045F * cruiseWeight;
        float outerFlex = Mth.sin(ageInTicks * 0.85F) * 0.036F * cruiseWeight * airLoad;
        float tipFlutter = Mth.sin(ageInTicks * 1.65F + 0.7F) * 0.052F * cruiseWeight * airLoad;

        ModelBoxAccess armL1 = model.di$getCube("armL1");
        ModelBoxAccess armR1 = model.di$getCube("armR1");
        ModelBoxAccess armL2 = model.di$getCube("armL2");
        ModelBoxAccess armR2 = model.di$getCube("armR2");

        float dihedral = (0.11F + 0.05F * speedIntensity) * cruiseWeight + slowBreath;
        if (armL1 != null) {
            armL1.di$addRotZ(-(dihedral));
            armL1.di$addRotX(0.06F * cruiseWeight * speedIntensity);
        }
        if (armR1 != null) {
            armR1.di$addRotZ(dihedral);
            armR1.di$addRotX(0.06F * cruiseWeight * speedIntensity);
        }

        if (armL2 != null) {
            armL2.di$addRotX(0.07F * cruiseWeight * (1.0F - diveWeight));
            armL2.di$addRotZ(-(outerFlex));
        }
        if (armR2 != null) {
            armR2.di$addRotX(0.07F * cruiseWeight * (1.0F - diveWeight));
            armR2.di$addRotZ(outerFlex);
        }

        for (int i = 0; i < LEFT_FINGERS_PROX.length; i++) {
            float fingerWave = Mth.sin(ageInTicks * 1.45F - i * 0.55F) * (0.034F + i * 0.009F) * cruiseWeight * airLoad;
            ModelBoxAccess fL = model.di$getCube(LEFT_FINGERS_PROX[i]);
            ModelBoxAccess fR = model.di$getCube(RIGHT_FINGERS_PROX[i]);
            if (fL != null) {
                fL.di$addRotY(-(fingerWave));
                fL.di$addRotZ(-(tipFlutter * 0.55F));
            }
            if (fR != null) {
                fR.di$addRotY(fingerWave);
                fR.di$addRotZ(tipFlutter * 0.55F);
            }

            ModelBoxAccess fLD = model.di$getCube(LEFT_FINGERS_DIST[i]);
            ModelBoxAccess fRD = getRightDistalFinger(model, i);
            if (fLD != null) {
                fLD.di$addRotZ(-(tipFlutter));
            }
            if (fRD != null) {
                fRD.di$addRotZ(tipFlutter);
            }
        }

        for (int i = 0; i < LEFT_MEMBRANES.length; i++) {
            float ripple = Mth.sin(ageInTicks * 1.85F - i * 0.65F) * 0.028F * cruiseWeight * airLoad;
            ModelBoxAccess mL = model.di$getCube(LEFT_MEMBRANES[i]);
            ModelBoxAccess mR = model.di$getCube(RIGHT_MEMBRANES[i]);
            if (mL != null) {
                mL.di$addRotY(-(ripple));
            }
            if (mR != null) {
                mR.di$addRotY(ripple);
            }
        }
    }
    private static void applyFalconDivePose(
            TabulaModelAccess model,
            float ageInTicks,
            float easedDive,
            float speedIntensity,
            float neckArrowFactor
    ) {
        float buffet = Mth.sin(ageInTicks * 2.35F) * (0.035F + 0.025F * speedIntensity) * easedDive;

        ModelBoxAccess armL1 = model.di$getCube("armL1");
        ModelBoxAccess armR1 = model.di$getCube("armR1");
        ModelBoxAccess armL2 = model.di$getCube("armL2");
        ModelBoxAccess armR2 = model.di$getCube("armR2");

        if (armL1 != null) {
            armL1.di$addRotX(0.30F * easedDive);
            armL1.di$addRotY(0.20F * easedDive);
            armL1.di$addRotZ(0.28F * easedDive);
        }
        if (armR1 != null) {
            armR1.di$addRotX(0.30F * easedDive);
            armR1.di$addRotY(-(0.20F * easedDive));
            armR1.di$addRotZ(-(0.28F * easedDive));
        }
        if (armL2 != null) {
            armL2.di$addRotX(-(0.32F * easedDive));
            armL2.di$addRotZ(buffet);
        }
        if (armR2 != null) {
            armR2.di$addRotX(-(0.32F * easedDive));
            armR2.di$addRotZ(-(buffet));
        }

        for (int i = 0; i < LEFT_FINGERS_PROX.length; i++) {
            float tipVib = Mth.sin(ageInTicks * 2.85F + i * 0.7F) * 0.045F * easedDive;
            ModelBoxAccess fL = model.di$getCube(LEFT_FINGERS_PROX[i]);
            ModelBoxAccess fR = model.di$getCube(RIGHT_FINGERS_PROX[i]);
            if (fL != null) {
                fL.di$addRotX(0.14F * easedDive);
                fL.di$addRotZ(tipVib);
            }
            if (fR != null) {
                fR.di$addRotX(0.14F * easedDive);
                fR.di$addRotZ(-(tipVib));
            }
        }

        float arrowWeight = easedDive * Mth.clamp(neckArrowFactor, 0.0F, 1.0F);
        if (arrowWeight > 0.01F) {
            ModelBoxAccess n1 = model.di$getCube("Neck1");
            ModelBoxAccess n2 = model.di$getCube("Neck2");
            ModelBoxAccess n3 = model.di$getCube("Neck3");
            ModelBoxAccess head = model.di$getCube("Head");
            if (n1 != null) {
                n1.di$setRotX(DragonMath.lerpAngleRad(n1.di$getRotX(), 0.02F, arrowWeight * 0.85F));
            }
            if (n2 != null) {
                n2.di$setRotX(DragonMath.lerpAngleRad(n2.di$getRotX(), -0.02F, arrowWeight * 0.85F));
            }
            if (n3 != null) {
                n3.di$setRotX(DragonMath.lerpAngleRad(n3.di$getRotX(), 0.00F, arrowWeight * 0.85F));
            }
            if (head != null) {
                head.di$setRotX(DragonMath.lerpAngleRad(head.di$getRotX(), 0.16F, arrowWeight * 0.85F));
            }
        }
    }
    private static void applyAirBrakeFlare(
            TabulaModelAccess model,
            float ageInTicks,
            float easedFlare,
            float neckFlareFactor
    ) {
        float brakeBuffet = Mth.sin(ageInTicks * 2.15F) * 0.048F * easedFlare;

        ModelBoxAccess bodyUpper = model.di$getCube("BodyUpper");
        ModelBoxAccess bodyLower = model.di$getCube("BodyLower");
        if (bodyUpper != null) {
            bodyUpper.di$addRotX(-(0.34F * easedFlare));
        }
        if (bodyLower != null) {
            bodyLower.di$addRotX(-(0.16F * easedFlare));
        }

        ModelBoxAccess armL1 = model.di$getCube("armL1");
        ModelBoxAccess armR1 = model.di$getCube("armR1");
        ModelBoxAccess armL2 = model.di$getCube("armL2");
        ModelBoxAccess armR2 = model.di$getCube("armR2");

        if (armL1 != null) {
            armL1.di$addRotX(-(0.44F * easedFlare));
            armL1.di$addRotY(-(0.34F * easedFlare));
            armL1.di$addRotZ(-(0.15F * easedFlare));
        }
        if (armR1 != null) {
            armR1.di$addRotX(-(0.44F * easedFlare));
            armR1.di$addRotY(0.34F * easedFlare);
            armR1.di$addRotZ(0.15F * easedFlare);
        }
        if (armL2 != null) {
            armL2.di$addRotX(0.38F * easedFlare);
            armL2.di$addRotZ(-(0.22F * easedFlare - brakeBuffet));
        }
        if (armR2 != null) {
            armR2.di$addRotX(0.38F * easedFlare);
            armR2.di$addRotZ(0.22F * easedFlare - brakeBuffet);
        }

        for (int i = 0; i < LEFT_FINGERS_PROX.length; i++) {
            float fanSpread = (0.16F + i * 0.035F) * easedFlare;
            float fingerBuffet = Mth.sin(ageInTicks * 2.4F + i * 0.85F) * 0.052F * easedFlare;
            ModelBoxAccess fL = model.di$getCube(LEFT_FINGERS_PROX[i]);
            ModelBoxAccess fR = model.di$getCube(RIGHT_FINGERS_PROX[i]);
            if (fL != null) {
                fL.di$addRotX(-(fanSpread));
                fL.di$addRotY(-(0.14F * easedFlare + fingerBuffet));
            }
            if (fR != null) {
                fR.di$addRotX(-(fanSpread));
                fR.di$addRotY(0.14F * easedFlare + fingerBuffet);
            }
        }
        for (int i = 0; i < LEFT_MEMBRANES.length; i++) {
            float billow = Mth.sin(ageInTicks * 2.6F + i * 0.6F) * 0.04F * easedFlare;
            ModelBoxAccess mL = model.di$getCube(LEFT_MEMBRANES[i]);
            ModelBoxAccess mR = model.di$getCube(RIGHT_MEMBRANES[i]);
            if (mL != null) {
                mL.di$addRotY(-(0.08F * easedFlare + billow));
            }
            if (mR != null) {
                mR.di$addRotY(0.08F * easedFlare + billow);
            }
        }

        float nf = easedFlare * Mth.clamp(neckFlareFactor, 0.0F, 1.0F);
        if (nf > 0.01F) {
            ModelBoxAccess n1 = model.di$getCube("Neck1");
            ModelBoxAccess n2 = model.di$getCube("Neck2");
            ModelBoxAccess head = model.di$getCube("Head");
            if (n1 != null) {
                n1.di$addRotX(-(0.16F * nf));
            }
            if (n2 != null) {
                n2.di$addRotX(-(0.14F * nf));
            }
            if (head != null) {
                head.di$addRotX(0.34F * nf);
            }
        }
    }
    private static void applyTurnAndBankingDynamics(
            TabulaModelAccess model,
            float neckTurn,
            float bankNorm,
            float airBlend,
            float neckTurnScale,
            float easedDive,
            float easedFlare
    ) {
        if (Math.abs(neckTurn) > 0.005F && neckTurnScale > 0.01F) {
            float[] neckWeights = {0.11F, 0.14F, 0.15F, 0.11F};
            float turnScale = airBlend * neckTurnScale;
            for (int i = 0; i < NECK_BONES.length; i++) {
                ModelBoxAccess neck = model.di$getCube(NECK_BONES[i]);
                if (neck != null) {
                    neck.di$addRotY(neckTurn * neckWeights[i] * turnScale);
                    neck.di$addRotZ(-(neckTurn * (0.050F + i * 0.010F) * turnScale));
                }
            }
        }

        float asymStrength = bankNorm * airBlend * (1.0F - easedDive * 0.55F) * (1.0F - easedFlare * 0.45F);
        if (Math.abs(asymStrength) > 0.01F) {
            ModelBoxAccess armL1 = model.di$getCube("armL1");
            ModelBoxAccess armR1 = model.di$getCube("armR1");
            ModelBoxAccess armL2 = model.di$getCube("armL2");
            ModelBoxAccess armR2 = model.di$getCube("armR2");

            float rightInner = Math.max(0.0F, asymStrength);
            float leftInner = Math.max(0.0F, -asymStrength);

            if (armR1 != null) {
                armR1.di$addRotX((0.14F * rightInner - 0.08F * leftInner));
                armR1.di$addRotY(-((0.10F * rightInner - 0.05F * leftInner)));
                armR1.di$addRotZ(-((0.13F * rightInner - 0.10F * leftInner)));
            }
            if (armR2 != null) {
                armR2.di$addRotX(-((0.15F * rightInner - 0.10F * leftInner)));
            }

            if (armL1 != null) {
                armL1.di$addRotX((0.14F * leftInner - 0.08F * rightInner));
                armL1.di$addRotY((0.10F * leftInner - 0.05F * rightInner));
                armL1.di$addRotZ((0.13F * leftInner - 0.10F * rightInner));
            }
            if (armL2 != null) {
                armL2.di$addRotX(-((0.15F * leftInner - 0.10F * rightInner)));
            }
        }
    }
    private static void applyLegsAndLandingPose(
            TabulaModelAccess model,
            float wingPhase,
            float effectiveFlap,
            float easedHover,
            float easedGlide,
            float easedDive,
            float easedFlare,
            float easedLanding
    ) {
        float hoverSway = Mth.sin(wingPhase - 1.15F) * 0.13F * easedHover * effectiveFlap * (1.0F - easedLanding * 0.65F);

        float thighOffset = -0.38F * easedHover * (1.0F - easedLanding)
                + 0.18F * easedGlide
                + 0.24F * easedDive
                - 0.36F * easedFlare
                - 1.24F * easedLanding
                + hoverSway;
        float shinOffset = -0.10F * easedHover
                - 0.22F * easedGlide
                - 0.30F * easedDive
                + 0.16F * easedFlare
                + 0.24F * easedLanding;

        ModelBoxAccess thighL = model.di$getCube("ThighL");
        ModelBoxAccess thighR = model.di$getCube("ThighR");
        ModelBoxAccess legL = model.di$getCube("LegL");
        ModelBoxAccess legR = model.di$getCube("LegR");

        if (thighL != null) {
            thighL.di$addRotX(thighOffset);
        }
        if (thighR != null) {
            thighR.di$addRotX(thighOffset - hoverSway * 0.25F);
        }
        if (legL != null) {
            legL.di$addRotX(shinOffset);
        }
        if (legR != null) {
            legR.di$addRotX(shinOffset);
        }

        if (easedLanding > 0.01F) {
            for (String toeName : TOES) {
                ModelBoxAccess toe = model.di$getCube(toeName);
                if (toe != null) {
                    toe.di$addRotX(-(1.05F * easedLanding));
                }
            }
            ModelBoxAccess clawL = model.di$getCube("ClawL");
            ModelBoxAccess clawR = model.di$getCube("ClawR");
            if (clawL != null) {
                clawL.di$addRotZ(-(0.35F * easedLanding));
            }
            if (clawR != null) {
                clawR.di$addRotZ(0.35F * easedLanding);
            }
        }
    }
    private static void applyAirborneTailChain(
            TabulaModelAccess model,
            TamableAnimal entity,
            float partialTicks,
            float ageInTicks,
            float wingPhase,
            float effectiveFlap,
            float easedHover,
            float easedDive,
            float easedFlare,
            float climbEffort,
            float easedLanding,
            float speedIntensity,
            double realSpeed,
            float rollTwist,
            float airBlend
    ) {
        DragonFlightAnimAccess anim = (entity instanceof DragonFlightAnimAccess a) ? a : null;
        float windPhase = anim != null ? anim.draconicimpulse$getInterpolatedTailWindPhase(partialTicks) : (ageInTicks * 0.28F);
        float windAmp = (0.022F + 0.024F * speedIntensity) * airBlend * (1.0F - easedDive * 0.45F);

        if (anim != null) {
            ModelBoxAccess bodyLower = model.di$getCube("BodyLower");
            if (bodyLower != null) {
                float leadYaw = anim.draconicimpulse$getInterpolatedTailSegYaw(0, partialTicks);
                float leadPitch = anim.draconicimpulse$getInterpolatedTailSegPitch(0, partialTicks);
                float leadRoll = anim.draconicimpulse$getInterpolatedTailSegRoll(0, partialTicks);
                bodyLower.di$addRotY(-leadYaw * 0.075F * airBlend);
                bodyLower.di$addRotX(leadPitch * 0.055F * airBlend);
                bodyLower.di$addRotZ(-leadRoll * 0.045F * airBlend);
            }
        }

        for (int i = 0; i < TAIL_BONES.length; i++) {
            ModelBoxAccess tail = model.di$getCube(TAIL_BONES[i]);
            if (tail == null) {
                continue;
            }
            float segFactor = 1.0F + i * 0.22F;
            float segYaw = anim != null ? anim.draconicimpulse$getInterpolatedTailSegYaw(i, partialTicks) : 0.0F;
            float segPitch = anim != null ? anim.draconicimpulse$getInterpolatedTailSegPitch(i, partialTicks) : 0.0F;
            float segRoll = anim != null ? anim.draconicimpulse$getInterpolatedTailSegRoll(i, partialTicks) : 0.0F;

            float yawW = (0.105F + i * 0.022F) * airBlend;
            float pitchW = (0.082F + i * 0.018F) * airBlend;
            float rollW = (0.048F + i * 0.010F) * airBlend;

            float hoverWaveX = Mth.sin(wingPhase - 0.90F - i * 0.58F) * 0.058F * segFactor
                    * (easedHover + climbEffort * 0.60F + easedLanding * 0.55F) * effectiveFlap;
            float hoverDroopX = -(i >= 2 ? 0.095F : 0.035F) * (easedHover + easedLanding * 0.80F);
            float hoverSwayY = Mth.sin(ageInTicks * 0.085F - i * 0.60F) * 0.036F * segFactor * easedHover;

            float windWaveX = Mth.sin(windPhase - i * 0.66F) * windAmp * segFactor;
            float windWaveY = Mth.cos(windPhase * 0.78F - i * 0.64F) * (windAmp * 0.75F) * segFactor;

            float diveFlutterX = Mth.sin(ageInTicks * 2.40F - i * 0.72F) * (0.010F + i * 0.008F) * easedDive * (0.5F + 0.5F * speedIntensity);
            float diveFlutterY = Mth.cos(ageInTicks * 2.05F - i * 0.78F) * (0.009F + i * 0.007F) * easedDive * (0.5F + 0.5F * speedIntensity);

            float flareDropX = -(0.070F + i * 0.016F) * easedFlare;
            float climbDropX = -0.038F * segFactor * climbEffort;

            if (easedDive > 0.01F) {
                tail.di$setRotX(DragonMath.lerpAngleRad(tail.di$getRotX(), 0.0F, easedDive * 0.55F));
            }

            tail.di$addRotX(segPitch * pitchW + hoverWaveX + hoverDroopX + windWaveX + diveFlutterX + flareDropX + climbDropX);
            tail.di$addRotY(-(segYaw * yawW) + hoverSwayY + windWaveY + diveFlutterY);
            tail.di$addRotZ(-(segRoll * rollW + rollTwist * (0.065F + i * 0.010F) * airBlend));
        }
    }

    private static void applyAirborneLookTracking(
            TabulaModelAccess model,
            float wingPhase,
            float effectiveFlap,
            float easedHover,
            float easedDive,
            float climbEffort,
            float easedLanding,
            float lookYawDeg,
            float lookPitchDeg,
            float easedBreath,
            float airBlend
    ) {
        float idleLookWeight = airBlend * (1.0F - easedBreath) * (1.0F - easedDive * 0.65F);
        if (idleLookWeight > 0.01F) {
            float yawRad = (lookYawDeg * 0.68F) * Mth.DEG_TO_RAD * idleLookWeight;
            float pitchRad = (lookPitchDeg * 0.62F) * Mth.DEG_TO_RAD * idleLookWeight;

            float[] yawDist = {0.18F, 0.25F, 0.28F, 0.29F};
            float[] pitchDist = {0.18F, 0.26F, 0.28F, 0.28F};
            for (int i = 0; i < NECK_BONES.length; i++) {
                ModelBoxAccess seg = model.di$getCube(NECK_BONES[i]);
                if (seg != null) {
                    seg.di$addRotY(yawRad * yawDist[i]);
                    seg.di$addRotX(pitchRad * pitchDist[i]);
                }
            }

            float hoverCounterPitch = Mth.sin(wingPhase - 0.55F) * 0.018F
                    * (easedHover * 0.55F + climbEffort * 0.80F + easedLanding * 0.55F) * effectiveFlap * (1.0F - easedBreath);
            ModelBoxAccess n1 = model.di$getCube("Neck1");
            ModelBoxAccess n2 = model.di$getCube("Neck2");
            ModelBoxAccess head = model.di$getCube("Head");
            if (n1 != null) {
                n1.di$addRotX(hoverCounterPitch);
            }
            if (n2 != null) {
                n2.di$addRotX((-0.038F * easedHover - 0.040F * climbEffort - 0.065F * easedLanding) * (1.0F - easedBreath));
            }
            if (head != null) {
                head.di$addRotX((0.095F * easedHover + 0.105F * climbEffort + 0.165F * easedLanding) * (1.0F - easedBreath)
                        - hoverCounterPitch * 1.25F);
            }
        }
    }
    private static void applyBreathAttackPose(
            TabulaModelAccess model,
            float ageInTicks,
            float easedBreath,
            float lookYawDeg,
            float lookPitchDeg,
            boolean airborne
    ) {
        float yawRad = Mth.clamp(lookYawDeg, -65.0F, 65.0F) * Mth.DEG_TO_RAD;
        float pitchRad = Mth.clamp(lookPitchDeg, -58.0F, 60.0F) * Mth.DEG_TO_RAD;

        float[] baseNeckPitch = {-0.02F, -0.07F, -0.08F, 0.16F};
        float[] yawDist = {0.22F, 0.28F, 0.28F, 0.22F};
        float[] pitchDist = {0.20F, 0.27F, 0.28F, 0.25F};
        float tremor = Mth.sin(ageInTicks * 2.5F) * 0.022F * easedBreath;

        for (int i = 0; i < NECK_BONES.length; i++) {
            ModelBoxAccess seg = model.di$getCube(NECK_BONES[i]);
            if (seg == null) {
                continue;
            }
            float targetX = baseNeckPitch[i] + pitchRad * pitchDist[i] + (i == 3 ? tremor : -tremor * 0.35F);
            float targetY = yawRad * yawDist[i] + Mth.cos(ageInTicks * 2.1F + i) * 0.015F * easedBreath;
            seg.di$setRotX(DragonMath.lerpAngleRad(seg.di$getRotX(), targetX, easedBreath * 0.90F));
            seg.di$setRotY(DragonMath.lerpAngleRad(seg.di$getRotY(), targetY, easedBreath * 0.90F));
            seg.di$setRotZ(DragonMath.lerpAngleRad(seg.di$getRotZ(), -yawRad * 0.06F, easedBreath * 0.70F));
        }

        ModelBoxAccess jaw = model.di$getCube("Jaw");
        if (jaw != null) {
            float jawVib = Mth.sin(ageInTicks * 2.95F) * 0.068F * easedBreath;
            float targetJawX = 0.80F + jawVib;
            jaw.di$setRotX(DragonMath.lerpAngleRad(jaw.di$getRotX(), targetJawX, easedBreath * 0.95F));
        }

        ModelBoxAccess headFront = model.di$getCube("HeadFront");
        if (headFront != null) {
            headFront.di$setRotX(DragonMath.lerpAngleRad(headFront.di$getRotX(), -0.175F - tremor * 0.5F, easedBreath * 0.85F));
        }

        if (airborne) {
            ModelBoxAccess armL1 = model.di$getCube("armL1");
            ModelBoxAccess armR1 = model.di$getCube("armR1");
            if (armL1 != null) {
                armL1.di$addRotX(0.16F * easedBreath);
                armL1.di$addRotY(0.08F * easedBreath);
            }
            if (armR1 != null) {
                armR1.di$addRotX(0.16F * easedBreath);
                armR1.di$addRotY(-(0.08F * easedBreath));
            }
            ModelBoxAccess bodyUpper = model.di$getCube("BodyUpper");
            if (bodyUpper != null) {
                bodyUpper.di$addRotX(-(0.07F * easedBreath + tremor * 0.6F));
            }
        }
    }
    private static ModelBoxAccess getRightDistalFinger(TabulaModelAccess model, int index) {
        ModelBoxAccess cube = model.di$getCube(RIGHT_FINGERS_DIST[index]);
        if (cube == null && index == 0) {
            cube = model.di$getCube("fingerR1.2");
        }
        return cube;
    }
    private static void blendBoneList(
            TabulaModelAccess model,
            TabulaModelAccess targetPose,
            String[] boneNames,
            float weight
    ) {
        if (weight <= 0.001F) {
            return;
        }
        for (String boneName : boneNames) {
            ModelBoxAccess cube = model.di$getCube(boneName);
            ModelBoxAccess targetCube = targetPose.di$getCube(boneName);
            if (cube == null || targetCube == null) {
                continue;
            }
            cube.di$setRotX(DragonMath.lerpAngleRad(cube.di$getRotX(), targetCube.di$getRotX(), weight));
            cube.di$setRotY(DragonMath.lerpAngleRad(cube.di$getRotY(), targetCube.di$getRotY(), weight));
            cube.di$setRotZ(DragonMath.lerpAngleRad(cube.di$getRotZ(), targetCube.di$getRotZ(), weight));
        }
    }

    private static void stabilizeAirborneTorso(
            TabulaModelAccess model,
            TabulaModelAccess flyingPose,
            float airBlend
    ) {
        if (airBlend <= 0.001F || flyingPose == null) {
            return;
        }
        ModelBoxAccess bodyUpper = model.di$getCube("BodyUpper");
        ModelBoxAccess bodyLower = model.di$getCube("BodyLower");
        ModelBoxAccess flyBodyUpper = flyingPose.di$getCube("BodyUpper");
        ModelBoxAccess flyBodyLower = flyingPose.di$getCube("BodyLower");

        if (bodyUpper != null && flyBodyUpper != null) {
            bodyUpper.di$setPosY(Mth.lerp(airBlend, bodyUpper.di$getPosY(), flyBodyUpper.di$getPosY()));
            bodyUpper.di$setRotX(DragonMath.lerpAngleRad(bodyUpper.di$getRotX(), flyBodyUpper.di$getRotX(), airBlend * 0.90F));
            bodyUpper.di$setRotY(DragonMath.lerpAngleRad(bodyUpper.di$getRotY(), flyBodyUpper.di$getRotY(), airBlend * 0.90F));
            bodyUpper.di$setRotZ(DragonMath.lerpAngleRad(bodyUpper.di$getRotZ(), flyBodyUpper.di$getRotZ(), airBlend * 0.85F));
        }
        if (bodyLower != null && flyBodyLower != null) {
            bodyLower.di$setRotX(DragonMath.lerpAngleRad(bodyLower.di$getRotX(), flyBodyLower.di$getRotX(), airBlend * 0.90F));
            // Counter tail_buffer yaw and roll to keep BodyLower aligned with Tail1.
            bodyLower.di$setRotY(DragonMath.lerpAngleRad(bodyLower.di$getRotY(), flyBodyLower.di$getRotY(), airBlend * 0.92F));
            bodyLower.di$setRotZ(DragonMath.lerpAngleRad(bodyLower.di$getRotZ(), flyBodyLower.di$getRotZ(), airBlend * 0.92F));
        }

        String[] pivotLimbs = {"armL1", "armR1", "ThighL", "ThighR"};
        for (String limbName : pivotLimbs) {
            ModelBoxAccess cube = model.di$getCube(limbName);
            ModelBoxAccess targetCube = flyingPose.di$getCube(limbName);
            if (cube != null && targetCube != null) {
                cube.di$setPosY(Mth.lerp(airBlend, cube.di$getPosY(), targetCube.di$getPosY()));
            }
        }
    }
    private static void recordRealModelHeadOffset(
            TabulaModelAccess model,
            TabulaModelAccess neutralPose,
            TamableAnimal entity
    ) {
        if (model == null || neutralPose == null || !(entity instanceof DragonFlightAnimAccess anim)) {
            return;
        }
        float sumYawRad = 0.0F;
        float sumPitchRad = 0.0F;
        float sumRollRad = 0.0F;

        ModelBoxAccess bodyUpper = model.di$getCube("BodyUpper");
        ModelBoxAccess baseBodyUpper = neutralPose.di$getCube("BodyUpper");
        if (bodyUpper != null && baseBodyUpper != null) {
            sumYawRad += DragonMath.wrapRadians(bodyUpper.di$getRotY() - baseBodyUpper.di$getRotY());
            sumPitchRad += DragonMath.wrapRadians(bodyUpper.di$getRotX() - baseBodyUpper.di$getRotX());
            sumRollRad += DragonMath.wrapRadians(bodyUpper.di$getRotZ() - baseBodyUpper.di$getRotZ());
        }

        for (String boneName : NECK_BONES) {
            ModelBoxAccess cube = model.di$getCube(boneName);
            ModelBoxAccess base = neutralPose.di$getCube(boneName);
            if (cube == null || base == null) {
                continue;
            }
            sumYawRad += DragonMath.wrapRadians(cube.di$getRotY() - base.di$getRotY());
            sumPitchRad += DragonMath.wrapRadians(cube.di$getRotX() - base.di$getRotX());
            sumRollRad += DragonMath.wrapRadians(cube.di$getRotZ() - base.di$getRotZ());
        }

        float yawDeg = Mth.clamp(sumYawRad * Mth.RAD_TO_DEG, -75.0F, 75.0F);
        float pitchDeg = Mth.clamp(sumPitchRad * Mth.RAD_TO_DEG, -55.0F, 55.0F);
        float rollDeg = Mth.clamp(-sumRollRad * Mth.RAD_TO_DEG, -40.0F, 40.0F);
        long gameTime = entity.level() != null ? entity.level().getGameTime() : 0L;

        anim.draconicimpulse$recordModelHeadOffset(yawDeg, pitchDeg, rollDeg, gameTime);
    }

    private static void applyAerialDeathCrashPose(TabulaModelAccess model, float ageInTicks, float progress) {
        if (progress <= 0.01F) {
            return;
        }
        float flutter = Mth.sin(ageInTicks * 0.72F) * 0.34F * progress;
        float flutterAlt = Mth.cos(ageInTicks * 0.64F) * 0.28F * progress;

        ModelBoxAccess armL1 = model.di$getCube("armL1");
        ModelBoxAccess armR1 = model.di$getCube("armR1");
        ModelBoxAccess armL2 = model.di$getCube("armL2");
        ModelBoxAccess armR2 = model.di$getCube("armR2");
        if (armL1 != null) {
            armL1.di$addRotY(0.55F * progress);
            armL1.di$addRotZ(-0.48F * progress + flutter);
        }
        if (armR1 != null) {
            armR1.di$addRotY(-0.55F * progress);
            armR1.di$addRotZ(0.48F * progress - flutterAlt);
        }
        if (armL2 != null) {
            armL2.di$addRotZ(-0.35F * progress + flutterAlt * 0.85F);
        }
        if (armR2 != null) {
            armR2.di$addRotZ(0.35F * progress - flutter * 0.85F);
        }

        for (int i = 0; i < NECK_BONES.length; i++) {
            ModelBoxAccess neck = model.di$getCube(NECK_BONES[i]);
            if (neck != null) {
                neck.di$addRotX(0.14F * progress);
                neck.di$addRotY(Mth.sin(ageInTicks * 0.45F + i * 0.6F) * 0.12F * progress);
            }
        }
        ModelBoxAccess jaw = model.di$getCube("Jaw");
        if (jaw != null) {
            jaw.di$addRotX(0.42F * progress);
        }

        for (int i = 0; i < TAIL_BONES.length; i++) {
            ModelBoxAccess tail = model.di$getCube(TAIL_BONES[i]);
            if (tail != null) {
                float phase = ageInTicks * 0.68F - i * 0.75F;
                tail.di$addRotX(-0.16F * progress + Mth.sin(phase) * 0.18F * progress);
                tail.di$addRotY(Mth.cos(phase * 0.9F) * 0.24F * progress);
            }
        }

        for (String legName : LEG_BONES) {
            ModelBoxAccess leg = model.di$getCube(legName);
            if (leg != null) {
                leg.di$addRotX(-0.28F * progress + flutter * 0.35F);
            }
        }
    }
}
