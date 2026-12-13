package com.draconicimpulse.client.animation;

import com.draconicimpulse.entity.LightMountFlightAccess;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafHippogryph;
import com.draconicimpulse.compat.iaf.ModelBoxAccess;
import net.minecraft.world.entity.TamableAnimal;

import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

public final class HippogryphAnimator {
    @FunctionalInterface
    public interface VanillaAnimate {
        void animate(TamableAnimal entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, float scale);
    }

    public static final class Rig {
        public final ModelBoxAccess Body, Neck, Neck2, Head, HeadPivot, Beak, Quill_L, Quill_R;
        public final ModelBoxAccess Tail1, Tail2, Tail3;
        public final ModelBoxAccess WingL, WingL2, WingL3, WingR, WingR2, WingR3;
        public final ModelBoxAccess FingerL1, FingerL2, FingerL3, FingerL4, FingerR1, FingerR2, FingerR3, FingerR4;
        public final ModelBoxAccess BackLegR1, BackLegR1_1, BackLegR2, BackLegR2_1;
        public final ModelBoxAccess ToeR1, ToeR1_1, ToeR2, ToeR2_1, ToeR3, ToeR3_1, ToeL4, ToeL4_1;
        public final ModelBoxAccess HindThighL, HindThighR, HindLegL, HindLegR, HindFootL, HindFootR;
        public final BooleanSupplier isYoung;
        public final VanillaAnimate animate;

        public Rig(
                ModelBoxAccess Body, ModelBoxAccess Neck, ModelBoxAccess Neck2, ModelBoxAccess Head, ModelBoxAccess HeadPivot,
                ModelBoxAccess Beak, ModelBoxAccess Quill_L, ModelBoxAccess Quill_R,
                ModelBoxAccess Tail1, ModelBoxAccess Tail2, ModelBoxAccess Tail3,
                ModelBoxAccess WingL, ModelBoxAccess WingL2, ModelBoxAccess WingL3, ModelBoxAccess WingR, ModelBoxAccess WingR2, ModelBoxAccess WingR3,
                ModelBoxAccess FingerL1, ModelBoxAccess FingerL2, ModelBoxAccess FingerL3, ModelBoxAccess FingerL4,
                ModelBoxAccess FingerR1, ModelBoxAccess FingerR2, ModelBoxAccess FingerR3, ModelBoxAccess FingerR4,
                ModelBoxAccess BackLegR1, ModelBoxAccess BackLegR1_1, ModelBoxAccess BackLegR2, ModelBoxAccess BackLegR2_1,
                ModelBoxAccess ToeR1, ModelBoxAccess ToeR1_1, ModelBoxAccess ToeR2, ModelBoxAccess ToeR2_1,
                ModelBoxAccess ToeR3, ModelBoxAccess ToeR3_1, ModelBoxAccess ToeL4, ModelBoxAccess ToeL4_1,
                ModelBoxAccess HindThighL, ModelBoxAccess HindThighR, ModelBoxAccess HindLegL, ModelBoxAccess HindLegR,
                ModelBoxAccess HindFootL, ModelBoxAccess HindFootR,
                BooleanSupplier isYoung, VanillaAnimate animate
        ) {
            this.Body = Body; this.Neck = Neck; this.Neck2 = Neck2; this.Head = Head; this.HeadPivot = HeadPivot;
            this.Beak = Beak; this.Quill_L = Quill_L; this.Quill_R = Quill_R;
            this.Tail1 = Tail1; this.Tail2 = Tail2; this.Tail3 = Tail3;
            this.WingL = WingL; this.WingL2 = WingL2; this.WingL3 = WingL3; this.WingR = WingR; this.WingR2 = WingR2; this.WingR3 = WingR3;
            this.FingerL1 = FingerL1; this.FingerL2 = FingerL2; this.FingerL3 = FingerL3; this.FingerL4 = FingerL4;
            this.FingerR1 = FingerR1; this.FingerR2 = FingerR2; this.FingerR3 = FingerR3; this.FingerR4 = FingerR4;
            this.BackLegR1 = BackLegR1; this.BackLegR1_1 = BackLegR1_1; this.BackLegR2 = BackLegR2; this.BackLegR2_1 = BackLegR2_1;
            this.ToeR1 = ToeR1; this.ToeR1_1 = ToeR1_1; this.ToeR2 = ToeR2; this.ToeR2_1 = ToeR2_1;
            this.ToeR3 = ToeR3; this.ToeR3_1 = ToeR3_1; this.ToeL4 = ToeL4; this.ToeL4_1 = ToeL4_1;
            this.HindThighL = HindThighL; this.HindThighR = HindThighR; this.HindLegL = HindLegL; this.HindLegR = HindLegR;
            this.HindFootL = HindFootL; this.HindFootR = HindFootR;
            this.isYoung = isYoung; this.animate = animate;
        }
    }

    private HippogryphAnimator() {
    }

    public static void setupAnim(
            Rig model,
            TamableAnimal entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
        model.animate.animate(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, 1.0F);

        if (model.isYoung.getAsBoolean()) {
            model.Body.di$setShouldScaleChildren(true);
            model.Head.di$setShouldScaleChildren(false);
            model.Body.di$setScale(0.5F, 0.5F, 0.5F);
            model.Head.di$setScale(1.5F, 1.5F, 1.5F);
            model.Beak.di$setScale(0.75F, 0.75F, 0.75F);
            model.Quill_L.di$setScale(2.0F, 2.0F, 2.0F);
            model.Quill_R.di$setScale(2.0F, 2.0F, 2.0F);
            model.Body.di$setPos(0.0F, 18.0F, 4.0F);
        } else {
            model.Body.di$setScale(1.0F, 1.0F, 1.0F);
            model.Head.di$setScale(1.0F, 1.0F, 1.0F);
            model.Quill_L.di$setScale(1.0F, 1.0F, 1.0F);
            model.Quill_R.di$setScale(1.0F, 1.0F, 1.0F);
        }

        float pt = Minecraft.getInstance().getPartialTick();
        IafHippogryph hippo = IafCompat.hippogryph(entity);
        boolean dodo = hippo.iaf$isDodo();
        float airBlend = (hippo.iaf$isFlying() || hippo.iaf$isHovering() || hippo.iaf$getAirBorneCounter() > 20) ? 1.0F : 0.0F;
        float sitBlend = smoothstep(hippo.iaf$getSitProgress() / 20.0F);
        float wingPhase = ageInTicks * (dodo ? 0.55F : 0.34F);
        float flapAmp = dodo ? 1.15F : 0.85F;
        float glideFactor = 0.0F;
        float diveFactor = 0.0F;
        float takeoffFactor = 0.0F;
        float bankDeg = 0.0F;
        float pitchDeg = 0.0F;
        float turn0 = 0.0F;
        float turn1 = 0.0F;
        float turn2 = 0.0F;
        float turn3 = 0.0F;
        float gaitPhase = limbSwing * 0.55F;
        float walkWeight = Mth.clamp(limbSwingAmount, 0.0F, 1.0F);
        float speedIntensity = 0.0F;
        float landingFlare = 0.0F;
        float touchdownSettle = 0.0F;

        if (entity instanceof LightMountFlightAccess flight) {
            airBlend = Mth.clamp(flight.draconicimpulse$getAirBlend(pt), 0.0F, 1.0F);
            sitBlend = smoothstep(flight.draconicimpulse$getSitBlend(pt));
            wingPhase = flight.draconicimpulse$getWingPhase(pt);
            flapAmp = Mth.clamp(flight.draconicimpulse$getFlapAmp(pt), 0.0F, 1.30F);
            glideFactor = Mth.clamp(flight.draconicimpulse$getGlideFactor(pt), 0.0F, 1.0F);
            diveFactor = Mth.clamp(flight.draconicimpulse$getDiveFactor(pt), 0.0F, 1.0F);
            takeoffFactor = Mth.clamp(flight.draconicimpulse$getTakeoffFactor(pt), 0.0F, 1.0F);
            bankDeg = flight.draconicimpulse$getBankAngle(pt);
            pitchDeg = flight.draconicimpulse$getPitchAngle(pt);
            turn0 = flight.draconicimpulse$getTurnLag(0, pt);
            turn1 = flight.draconicimpulse$getTurnLag(1, pt);
            turn2 = flight.draconicimpulse$getTurnLag(2, pt);
            turn3 = flight.draconicimpulse$getTurnLag(3, pt);
            gaitPhase = flight.draconicimpulse$getGaitPhase(pt);
            walkWeight = Mth.clamp(Math.max(flight.draconicimpulse$getWalkWeight(pt), limbSwingAmount), 0.0F, 1.0F);
            speedIntensity = Mth.clamp(flight.draconicimpulse$getSpeedIntensity(pt), 0.0F, 1.0F);
            landingFlare = Mth.clamp(flight.draconicimpulse$getLandingFlare(pt), 0.0F, 1.0F);
            touchdownSettle = Mth.clamp(flight.draconicimpulse$getTouchdownSettle(pt), 0.0F, 1.0F);
        }

        float airWeight = smoothstep(airBlend) * (1.0F - sitBlend);
        float landWeight = (1.0F - airWeight) * (1.0F - sitBlend);

        boolean attacking = hippo.iaf$isAttackAnim();

        if (sitBlend > 0.004F) {
            lerpPos(model.Body, sitBlend, 0.0F, model.isYoung.getAsBoolean() ? 16.0F : 18.0F, 0.0F);
            applySitPose(model, sitBlend);
        }
        if (airWeight > 0.004F) {
            applyFlightPose(model, airWeight);
        }

        float breath = Mth.sin(ageInTicks * 0.06F);
        float idleBob = breath * 0.30F * (1.0F - airWeight * 0.75F);
        model.Body.di$addPosY(idleBob);
        model.BackLegR1.di$addPosY(-(idleBob));
        model.BackLegR1_1.di$addPosY(-(idleBob));
        model.HindThighR.di$addPosY(-(idleBob));
        model.HindThighL.di$addPosY(-(idleBob));
        if (!attacking) {
            float idleNeckScale = 1.0F - airWeight * 0.45F;
            model.Neck.di$addRotX(breath * 0.042F * idleNeckScale);
            model.Neck2.di$addRotX(Mth.sin(ageInTicks * 0.06F - 0.75F) * 0.036F * idleNeckScale);
            model.Head.di$addRotX(-(Mth.sin(ageInTicks * 0.06F - 0.35F) * 0.030F * idleNeckScale));
        }

        if (airWeight > 0.004F) {
            applyFlightMotion(model, ageInTicks, wingPhase, flapAmp, glideFactor, diveFactor, takeoffFactor,
                    landingFlare, speedIntensity, bankDeg, pitchDeg, turn0, turn1, turn2, turn3, airWeight, dodo, attacking);
        }

        if (landWeight > 0.004F) {
            applyGroundMotion(model, ageInTicks, gaitPhase, walkWeight, touchdownSettle,
                    netHeadYaw, headPitch, landWeight, attacking);
        }
    }

    private static void applyFlightMotion(
            Rig model,
            float ageInTicks,
            float wingPhase,
            float flapAmp,
            float glideFactor,
            float diveFactor,
            float takeoffFactor,
            float landingFlare,
            float speedIntensity,
            float bankDeg,
            float pitchDeg,
            float turn0,
            float turn1,
            float turn2,
            float turn3,
            float weight,
            boolean dodo,
            boolean attacking
    ) {
        float flare = smoothstep(landingFlare) * weight;
        float takeoff = smoothstep(takeoffFactor) * weight * (1.0F - flare);
        float dive = smoothstep(diveFactor) * (1.0F - flare * 0.90F) * (1.0F - takeoff * 0.85F);
        float glide = smoothstep(glideFactor) * (1.0F - dive * 0.88F) * (1.0F - flare * 0.88F) * (1.0F - takeoff * 0.90F);
        float bankRad = bankDeg * Mth.DEG_TO_RAD;
        float pitchRad = pitchDeg * Mth.DEG_TO_RAD;

        // Smooth C-infinity phase warp: fast power downstroke (dw/dp=1.32), lighter recovery upstroke (0.68)
        float warped = wingPhase + 0.32F * Mth.sin(wingPhase);
        float powerBeat = Mth.sin(warped);
        float wristBeat = Mth.sin(warped - 0.58F);
        float tipBeat = Mth.sin(warped - 1.18F);
        float upstrokeMask = Math.max(0.0F, -Mth.cos(warped - 0.12F));
        float downstrokeLoad = Math.max(0.0F, Mth.cos(warped - 0.25F));

        float airSpeed = speedIntensity * weight;
        float gustGain = 0.65F + 0.60F * speedIntensity;
        float windMicro = (Mth.sin(ageInTicks * 0.11F) * 0.032F + Mth.sin(ageInTicks * 0.27F + 1.4F) * 0.014F) * glide * gustGain * weight;
        float windTip = (Mth.cos(ageInTicks * 0.19F) * 0.048F + Mth.sin(ageInTicks * 0.37F) * 0.024F) * (glide + airSpeed * 0.35F) * weight;

        float amp = flapAmp * weight * (1.0F - dive * 0.86F);
        float dodoBoost = dodo ? 1.32F : 1.0F;
        float strokeScale = (1.0F + 0.18F * takeoff) * dodoBoost * amp;

        float baseFlapZ = powerBeat * 0.78F * strokeScale + windMicro;
        float midFlapZ = wristBeat * 0.62F * strokeScale + upstrokeMask * 0.14F * amp + windMicro * 0.80F;
        float tipFlapZ = tipBeat * 0.44F * strokeScale + windTip;

        float diveTuck = dive * weight;
        float glideOpen = glide * weight;
        float sweepFwd = Mth.cos(warped - 0.18F) * 0.22F * amp;
        float pronation = (downstrokeLoad * 0.11F - upstrokeMask * 0.09F) * amp;
        float bankWingDiff = Mth.clamp(bankRad * 0.26F, -0.22F, 0.22F) * weight;
        float speedSweep = airSpeed * 0.12F * (1.0F - flare);

        float baseZ = baseFlapZ - 0.20F * glideOpen + 0.40F * diveTuck - 0.10F * takeoff;
        model.WingL.di$addRotZ(baseZ + bankWingDiff);
        model.WingR.di$addRotZ(-(baseZ - bankWingDiff));
        model.WingL.di$addRotX(sweepFwd + speedSweep + 0.40F * diveTuck - 0.08F * glideOpen - 0.16F * takeoff);
        model.WingR.di$addRotX(sweepFwd + speedSweep + 0.40F * diveTuck - 0.08F * glideOpen - 0.16F * takeoff);
        model.WingL.di$addRotY(pronation - 0.30F * diveTuck - bankWingDiff * 0.45F);
        model.WingR.di$addRotY(-(pronation - 0.30F * diveTuck + bankWingDiff * 0.45F));

        float wristFold = upstrokeMask * 0.36F * amp - downstrokeLoad * 0.10F * amp;
        model.WingL2.di$addRotZ(midFlapZ + 0.14F * glideOpen + 0.24F * diveTuck - bankWingDiff * 0.35F);
        model.WingR2.di$addRotZ(-(midFlapZ + 0.14F * glideOpen + 0.24F * diveTuck + bankWingDiff * 0.35F));
        model.WingL2.di$addRotX(wristFold + speedSweep * 0.65F + 0.48F * diveTuck - 0.09F * glideOpen);
        model.WingR2.di$addRotX(wristFold + speedSweep * 0.65F + 0.48F * diveTuck - 0.09F * glideOpen);

        model.WingL3.di$addRotZ(tipFlapZ + 0.09F * glideOpen);
        model.WingR3.di$addRotZ(-(tipFlapZ + 0.09F * glideOpen));
        model.WingL3.di$addRotX(upstrokeMask * 0.28F * amp + 0.54F * diveTuck - 0.10F * glideOpen + windTip * 0.70F);
        model.WingR3.di$addRotX(upstrokeMask * 0.28F * amp + 0.54F * diveTuck - 0.10F * glideOpen - windTip * 0.70F);

        float featherFlex = (downstrokeLoad * 0.26F * amp) + (0.10F + windTip * 0.95F) * glideOpen - 0.18F * diveTuck;
        model.FingerL1.di$addRotX(featherFlex * 0.65F);
        model.FingerL2.di$addRotX(featherFlex * 0.90F);
        model.FingerL3.di$addRotX(featherFlex * 1.15F);
        model.FingerL4.di$addRotX(featherFlex * 1.40F);
        model.FingerR1.di$addRotX(featherFlex * 0.65F);
        model.FingerR2.di$addRotX(featherFlex * 0.90F);
        model.FingerR3.di$addRotX(featherFlex * 1.15F);
        model.FingerR4.di$addRotX(featherFlex * 1.40F);

        float bodyLift = -Mth.sin(warped - 0.48F) * 1.55F * amp
                + Mth.sin(ageInTicks * 0.10F) * 0.28F * glideOpen;
        model.Body.di$addPosY(bodyLift);
        float bodyPitchImpulse = Mth.cos(warped - 0.42F) * 0.085F * amp;
        model.Body.di$addRotX((bodyPitchImpulse + pitchRad * 0.66F + 0.11F * diveTuck - 0.11F * takeoff) * weight);
        model.Body.di$addRotZ((bankRad * 0.86F + windMicro * 0.65F) * weight);

        float neckTurn0 = Mth.clamp(turn0 * 0.024F, -0.28F, 0.28F) * weight;
        float neckTurn1 = Mth.clamp(turn1 * 0.026F, -0.30F, 0.30F) * weight;
        if (!attacking) {
            model.Neck.di$addRotX(-((bodyPitchImpulse * 0.85F + pitchRad * 0.30F - 0.08F * diveTuck) * weight));
            model.Neck2.di$addRotX(-((pitchRad * 0.16F + 0.06F * diveTuck) * weight));
            model.Neck.di$addRotY(neckTurn0 * 0.55F);
            model.Neck2.di$addRotY(neckTurn1 * 0.65F);
            model.Head.di$addRotY(neckTurn0 * 0.45F);
            model.Head.di$addRotZ(-(bankRad * 0.56F * weight));
        }

        float streamline = (0.14F * glide + 0.32F * dive + 0.18F * speedIntensity - 0.36F * takeoff) * weight;
        float legWave = Mth.sin(warped - 0.88F) * 0.085F * amp;
        model.BackLegR1.di$addRotX(streamline + legWave);
        model.BackLegR1_1.di$addRotX(streamline + legWave);
        model.BackLegR2.di$addRotX(-(streamline * 0.45F - legWave * 0.6F));
        model.BackLegR2_1.di$addRotX(-(streamline * 0.45F - legWave * 0.6F));
        model.HindThighR.di$addRotX(streamline * 1.05F + legWave);
        model.HindThighL.di$addRotX(streamline * 1.05F + legWave);
        model.HindLegR.di$addRotX(streamline * 0.40F + legWave * 0.55F);
        model.HindLegL.di$addRotX(streamline * 0.40F + legWave * 0.55F);
        model.HindFootR.di$addRotX(streamline * 0.35F + legWave * 0.45F);
        model.HindFootL.di$addRotX(streamline * 0.35F + legWave * 0.45F);

        float tailFreq = 0.21F + 0.11F * speedIntensity;
        float tailAmp = 0.055F + 0.045F * speedIntensity;
        float tailDownwash = Mth.sin(warped - 1.25F) * 0.065F * amp;
        float tailLag1 = Mth.clamp(-turn1 * 0.028F, -0.34F, 0.34F) * weight;
        float tailLag2 = Mth.clamp(-turn2 * 0.034F, -0.40F, 0.40F) * weight;
        float tailLag3 = Mth.clamp(-turn3 * 0.038F, -0.44F, 0.44F) * weight;
        model.Tail1.di$addRotX((0.28F + 0.24F * dive - pitchRad * 0.24F + Mth.sin(ageInTicks * tailFreq) * tailAmp + tailDownwash) * weight);
        model.Tail2.di$addRotX((Mth.sin(ageInTicks * tailFreq - 0.85F) * (tailAmp * 1.45F) + tailDownwash * 0.75F - pitchRad * 0.14F) * weight);
        model.Tail3.di$addRotX((Mth.sin(ageInTicks * tailFreq - 1.65F) * (tailAmp * 1.95F) + tailDownwash * 0.55F) * weight);
        model.Tail1.di$addRotY(tailLag1);
        model.Tail2.di$addRotY(tailLag2);
        model.Tail3.di$addRotY(tailLag3);
        model.Tail1.di$addRotZ(-(bankRad * 0.22F * weight));

        if (flare > 0.005F) {
            model.Body.di$addRotX(-(0.32F * flare));
            if (!attacking) {
                model.Neck.di$addRotX(0.24F * flare);
                model.Head.di$addRotX(0.15F * flare);
            }
            model.WingL.di$addRotX(-(0.58F * flare));
            model.WingR.di$addRotX(-(0.58F * flare));
            model.WingL.di$addRotZ(0.20F * flare);
            model.WingR.di$addRotZ(-(0.20F * flare));
            model.WingL2.di$addRotX(0.34F * flare);
            model.WingR2.di$addRotX(0.34F * flare);
            model.WingL3.di$addRotX(0.24F * flare);
            model.WingR3.di$addRotX(0.24F * flare);

            float fan = 0.26F * flare;
            model.FingerL1.di$addRotX(fan * 0.65F);
            model.FingerL2.di$addRotX(fan * 0.90F);
            model.FingerL3.di$addRotX(fan * 1.15F);
            model.FingerL4.di$addRotX(fan * 1.35F);
            model.FingerR1.di$addRotX(fan * 0.65F);
            model.FingerR2.di$addRotX(fan * 0.90F);
            model.FingerR3.di$addRotX(fan * 1.15F);
            model.FingerR4.di$addRotX(fan * 1.35F);

            model.BackLegR1.di$addRotX(-(1.08F * flare));
            model.BackLegR1_1.di$addRotX(-(1.08F * flare));
            model.BackLegR2.di$addRotX(0.94F * flare);
            model.BackLegR2_1.di$addRotX(0.94F * flare);
            model.HindThighR.di$addRotX(-(0.74F * flare));
            model.HindThighL.di$addRotX(-(0.74F * flare));
            model.HindLegR.di$addRotX(0.30F * flare);
            model.HindLegL.di$addRotX(0.30F * flare);
            model.ToeR2.di$addRotX(-(0.44F * flare));
            model.ToeR2_1.di$addRotX(-(0.44F * flare));
            model.ToeR3.di$addRotX(-(0.44F * flare));
            model.ToeR3_1.di$addRotX(-(0.44F * flare));
            model.ToeL4.di$addRotX(-(0.44F * flare));
            model.ToeL4_1.di$addRotX(-(0.44F * flare));

            model.Tail1.di$addRotX(-(0.44F * flare));
            model.Tail2.di$addRotX(-(0.26F * flare));
            model.Tail3.di$addRotX(-(0.18F * flare));
        }
    }

    private static void applyGroundMotion(
            Rig model,
            float ageInTicks,
            float gaitPhase,
            float walkWeight,
            float touchdownSettle,
            float netHeadYaw,
            float headPitch,
            float weight,
            boolean attacking
    ) {
        float w = smoothstep(walkWeight) * weight;
        float gallop = smoothstep((walkWeight - 0.42F) / 0.48F);

        if (w > 0.005F && !attacking) {
            float frontLeadOffset = Mth.lerp(gallop, Mth.PI, 0.58F);
            float hindRightOffset = Mth.PI;
            float hindLeftOffset = Mth.lerp(gallop, 0.0F, Mth.PI + 0.58F);

            float fL = gaitPhase;
            float fR = gaitPhase + frontLeadOffset;
            float hR = gaitPhase + hindRightOffset;
            float hL = gaitPhase + hindLeftOffset;

            float strideScale = Mth.lerp(gallop, 0.56F, 0.84F) * w;

            float flSwing = Mth.sin(fL);
            float frSwing = Mth.sin(fR);
            float flLift = Math.max(0.0F, Mth.cos(fL));
            float frLift = Math.max(0.0F, Mth.cos(fR));

            model.BackLegR1_1.di$addRotX(flSwing * strideScale);
            model.BackLegR1.di$addRotX(frSwing * strideScale);
            model.BackLegR2_1.di$addRotX(-(flLift * (0.48F + 0.26F * gallop) * w));
            model.BackLegR2.di$addRotX(-(frLift * (0.48F + 0.26F * gallop) * w));

            float hrSwing = Mth.sin(hR);
            float hlSwing = Mth.sin(hL);
            float hrLift = Math.max(0.0F, Mth.cos(hR));
            float hlLift = Math.max(0.0F, Mth.cos(hL));

            model.HindThighR.di$addRotX(hrSwing * strideScale * 0.95F);
            model.HindThighL.di$addRotX(hlSwing * strideScale * 0.95F);
            model.HindLegR.di$addRotX(hrLift * (0.50F + 0.28F * gallop) * w);
            model.HindLegL.di$addRotX(hlLift * (0.50F + 0.28F * gallop) * w);
            model.HindFootR.di$addRotX(-(Mth.sin(hR + 0.85F) * 0.42F * w));
            model.HindFootL.di$addRotX(-(Mth.sin(hL + 0.85F) * 0.42F * w));

            float bounce = Mth.lerp(gallop, Mth.cos(2.0F * gaitPhase) * 0.55F, Mth.sin(gaitPhase - 0.65F) * 1.15F) * w;
            model.Body.di$addPosY(-(bounce));
            model.BackLegR1.di$addPosY(bounce * 0.45F);
            model.BackLegR1_1.di$addPosY(bounce * 0.45F);
            model.HindThighR.di$addPosY(bounce * 0.45F);
            model.HindThighL.di$addPosY(bounce * 0.45F);

            float bodyRock = Mth.lerp(gallop, Mth.sin(2.0F * gaitPhase) * 0.035F, Mth.cos(gaitPhase - 0.35F) * 0.125F) * w;
            model.Body.di$addRotX(bodyRock);
            model.Body.di$addRotZ(Mth.sin(gaitPhase) * 0.032F * (1.0F - gallop * 0.6F) * w);

            model.Neck.di$addRotX(-(bodyRock * 0.85F + Mth.sin(gaitPhase - 0.4F) * (0.04F + 0.07F * gallop) * w));
            model.Neck2.di$addRotX(Mth.sin(gaitPhase - 1.1F) * (0.035F + 0.05F * gallop) * w);

            float wingJostle = (0.04F + 0.06F * gallop) * w;
            float wingBounce = Math.max(0.0F, Mth.sin(gaitPhase - 0.4F)) * wingJostle;
            model.WingL.di$addRotZ(-(wingBounce));
            model.WingR.di$addRotZ(wingBounce);
            model.WingL.di$addRotX(-(wingBounce * 0.55F));
            model.WingR.di$addRotX(-(wingBounce * 0.55F));

            model.Tail1.di$addRotX((0.35F + 0.35F * gallop + Mth.sin(gaitPhase - 0.6F) * 0.14F) * w);
            model.Tail2.di$addRotX(Mth.sin(gaitPhase - 1.3F) * 0.18F * w);
            model.Tail3.di$addRotX(Mth.sin(gaitPhase - 2.0F) * 0.22F * w);
        } else if (!attacking) {
            float idle = weight * (1.0F - w);
            model.Tail1.di$addRotY(Mth.sin(ageInTicks * 0.052F) * 0.06F * idle);
            model.Tail2.di$addRotY(Mth.sin(ageInTicks * 0.052F - 0.85F) * 0.075F * idle);
            model.Tail3.di$addRotY(Mth.sin(ageInTicks * 0.052F - 1.65F) * 0.085F * idle);
            float wingBreath = Mth.sin(ageInTicks * 0.06F - 0.3F) * 0.028F * idle;
            model.WingL.di$addRotZ(-(wingBreath));
            model.WingR.di$addRotZ(wingBreath);
        }

        if (touchdownSettle > 0.005F) {
            float s = Mth.sin(touchdownSettle * Mth.PI) * weight;
            float dip = s * 1.25F;
            model.Body.di$addPosY(dip);
            model.BackLegR1.di$addPosY(-(dip * 0.65F));
            model.BackLegR1_1.di$addPosY(-(dip * 0.65F));
            model.HindThighR.di$addPosY(-(dip * 0.65F));
            model.HindThighL.di$addPosY(-(dip * 0.65F));
            model.Body.di$addRotX(-(0.11F * s));
            model.WingL.di$addRotZ(-(0.45F * s));
            model.WingR.di$addRotZ(0.45F * s);
            model.WingL.di$addRotX(-(0.18F * s));
            model.WingR.di$addRotX(-(0.18F * s));
        }

        if (!attacking) {
            float yawRad = Mth.clamp(netHeadYaw, -65.0F, 65.0F) * Mth.DEG_TO_RAD * weight;
            float pitchRad = Mth.clamp(headPitch, -38.0F, 38.0F) * Mth.DEG_TO_RAD * weight;
            model.Neck.di$addRotY(yawRad * 0.26F);
            model.Neck2.di$addRotY(yawRad * 0.34F);
            model.Head.di$addRotY(yawRad * 0.40F);
            model.Neck.di$addRotX(pitchRad * 0.25F);
            model.Neck2.di$addRotX(pitchRad * 0.25F);
            model.Head.di$addRotX(pitchRad * 0.50F);
        }
    }

    private static void applyFlightPose(Rig m, float t) {
        lerpRot(m.WingL, t, 0.08726646F, 0.0F, -1.3962634F);
        lerpRot(m.WingR, t, 0.08726646F, 0.0F, 1.3962634F);
        lerpRot(m.WingL2, t, -0.34906585F, 0.0F, -0.17453292F);
        lerpRot(m.WingR2, t, -0.34906585F, 0.0F, 0.17453292F);
        lerpRot(m.WingL3, t, 0.5235988F, 0.0F, 0.0F);
        lerpRot(m.WingR3, t, 0.5235988F, 0.0F, 0.0F);
        lerpRot(m.FingerL1, t, 0.034906585F, 0.0F, 0.0F);
        lerpRot(m.FingerL2, t, 0.2268928F, 0.0F, 0.0F);
        lerpRot(m.FingerL3, t, 0.40142572F, 0.0F, 0.0F);
        lerpRot(m.FingerL4, t, 0.6981317F, 0.0F, 0.0F);
        lerpRot(m.FingerR1, t, 0.034906585F, 0.0F, 0.0F);
        lerpRot(m.FingerR2, t, 0.2268928F, 0.0F, 0.0F);
        lerpRot(m.FingerR3, t, 0.40142572F, 0.0F, 0.0F);
        lerpRot(m.FingerR4, t, 0.6981317F, 0.0F, 0.0F);

        lerpRot(m.Neck, t, 1.1838568F, 0.0F, 0.0F);
        lerpRot(m.Neck2, t, -0.59184116F, 0.0F, 0.0F);
        lerpRot(m.HeadPivot, t, -0.13665928F, 0.0F, 0.0F);
        lerpRot(m.Tail1, t, -0.7285004F, 0.0F, 0.0F);
        lerpRot(m.Tail3, t, 0.27314404F, 0.0F, 0.0F);

        lerpRot(m.BackLegR1, t, 0.80F, 0.0F, 0.0F);
        lerpRot(m.BackLegR1_1, t, 0.80F, 0.0F, 0.0F);
        lerpRot(m.BackLegR2, t, -1.52F, 0.0F, 0.0F);
        lerpRot(m.BackLegR2_1, t, -1.52F, 0.0F, 0.0F);
        lerpRot(m.ToeR1, t, -0.7679449F, Mth.PI, 0.0F);
        lerpRot(m.ToeR1_1, t, -0.7679449F, Mth.PI, 0.0F);
        lerpRot(m.ToeR2, t, 0.4537856F, -0.4537856F, -0.4537856F);
        lerpRot(m.ToeR2_1, t, 0.4537856F, -0.4537856F, -0.4537856F);
        lerpRot(m.ToeR3, t, 0.4537856F, 0.0F, 0.0F);
        lerpRot(m.ToeR3_1, t, 0.4537856F, 0.0F, 0.0F);
        lerpRot(m.ToeL4, t, 0.4537856F, 0.4537856F, 0.4537856F);
        lerpRot(m.ToeL4_1, t, 0.4537856F, 0.4537856F, 0.4537856F);

        lerpRot(m.HindThighL, t, 0.94F, 0.0F, 0.0F);
        lerpRot(m.HindThighR, t, 0.94F, 0.0F, 0.0F);
        lerpRot(m.HindLegL, t, 0.16F, 0.0F, 0.0F);
        lerpRot(m.HindLegR, t, 0.16F, 0.0F, 0.0F);
        lerpRot(m.HindFootL, t, 0.42F, 0.0F, 0.0F);
        lerpRot(m.HindFootR, t, 0.42F, 0.0F, 0.0F);
        m.HindThighL.di$addPosY(-(0.75F * t));
        m.HindThighR.di$addPosY(-(0.75F * t));
    }

    private static void applySitPose(Rig m, float t) {
        lerpRot(m.Body, t, 0.045553093F, 0.0F, 0.0F);
        lerpRot(m.HeadPivot, t, -0.13665928F, 0.0F, 0.0F);
        lerpRot(m.Head, t, 0.3642502F, 0.0F, 0.0F);
        lerpRot(m.WingL, t, -0.2617994F, 0.2617994F, -0.4537856F);
        lerpRot(m.WingR, t, -0.2617994F, -0.2617994F, 0.4537856F);
        lerpRot(m.BackLegR1, t, 1.1838568F, 0.0F, 0.0F);
        lerpRot(m.BackLegR1_1, t, 1.1383038F, 0.0F, 0.0F);
        lerpRot(m.BackLegR2, t, -2.1399481F, 0.0F, 0.0F);
        lerpRot(m.BackLegR2_1, t, -2.1399481F, 0.0F, 0.0F);
        lerpRot(m.ToeR1, t, -2.443461F, Mth.PI, 0.0F);
        lerpRot(m.ToeR1_1, t, -2.443461F, Mth.PI, 0.0F);
        lerpRot(m.ToeR2, t, -0.2268928F, -0.2268928F, -0.34906585F);
        lerpRot(m.ToeR2_1, t, -0.2268928F, -0.2268928F, -0.34906585F);
        lerpRot(m.ToeR3, t, -0.2617994F, 0.0F, 0.0F);
        lerpRot(m.ToeR3_1, t, -0.2617994F, 0.0F, 0.0F);
        lerpRot(m.ToeL4, t, -0.2268928F, 0.2268928F, 0.34906585F);
        lerpRot(m.ToeL4_1, t, -0.2268928F, 0.2268928F, 0.34906585F);
        lerpRot(m.HindLegL, t, 1.548107F, 0.0F, 0.0F);
        lerpRot(m.HindLegR, t, 1.548107F, 0.0F, 0.0F);
        m.HindThighL.di$addPosY(-(0.75F * t));
        m.HindThighR.di$addPosY(-(0.75F * t));
    }

    private static void lerpRot(ModelBoxAccess box, float t, float rx, float ry, float rz) {
        box.di$addRotX(t * (rx - box.di$getDefaultRotX()));
        box.di$addRotY(t * (ry - box.di$getDefaultRotY()));
        box.di$addRotZ(t * (rz - box.di$getDefaultRotZ()));
    }

    private static void lerpPos(ModelBoxAccess box, float t, float x, float y, float z) {
        box.di$addPosX(t * (x - box.di$getDefaultPosX()));
        box.di$addPosY(t * (y - box.di$getDefaultPosY()));
        box.di$addPosZ(t * (z - box.di$getDefaultPosZ()));
    }

    private static float smoothstep(float x) {
        float t = Mth.clamp(x, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }
}
