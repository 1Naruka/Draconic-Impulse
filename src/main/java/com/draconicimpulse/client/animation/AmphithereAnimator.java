package com.draconicimpulse.client.animation;

import com.draconicimpulse.compat.iaf.IafAmphithere;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.ModelBoxAccess;
import com.draconicimpulse.entity.DragonMath;
import com.draconicimpulse.entity.LightMountFlightAccess;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.TamableAnimal;

import java.util.function.BooleanSupplier;

public final class AmphithereAnimator {
    @FunctionalInterface
    public interface VanillaAnimate {
        void animate(TamableAnimal entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, float scale);
    }

    public static final class Rig {
        public final ModelBoxAccess BodyUpper, BodyLower, Head, HeadFront, Jaw;
        public final ModelBoxAccess Neck1, Neck2, Neck3;
        public final ModelBoxAccess Tail1, Tail2, Tail3, Tail4, Club, TailL1, TailL2, TailR1, TailR2;
        public final ModelBoxAccess WingL, WingL2, WingL3, WingR, WingR2, WingR3;
        public final ModelBoxAccess FingerL1, FingerL2, FingerL3, FingerL4, FingerR1, FingerR2, FingerR3, FingerR4;
        public final BooleanSupplier isYoung;
        public final Runnable resetToDefaultPose;
        public final VanillaAnimate animate;

        public Rig(
                ModelBoxAccess BodyUpper, ModelBoxAccess BodyLower, ModelBoxAccess Head, ModelBoxAccess HeadFront, ModelBoxAccess Jaw,
                ModelBoxAccess Neck1, ModelBoxAccess Neck2, ModelBoxAccess Neck3,
                ModelBoxAccess Tail1, ModelBoxAccess Tail2, ModelBoxAccess Tail3, ModelBoxAccess Tail4, ModelBoxAccess Club,
                ModelBoxAccess TailL1, ModelBoxAccess TailL2, ModelBoxAccess TailR1, ModelBoxAccess TailR2,
                ModelBoxAccess WingL, ModelBoxAccess WingL2, ModelBoxAccess WingL3, ModelBoxAccess WingR, ModelBoxAccess WingR2, ModelBoxAccess WingR3,
                ModelBoxAccess FingerL1, ModelBoxAccess FingerL2, ModelBoxAccess FingerL3, ModelBoxAccess FingerL4,
                ModelBoxAccess FingerR1, ModelBoxAccess FingerR2, ModelBoxAccess FingerR3, ModelBoxAccess FingerR4,
                BooleanSupplier isYoung, Runnable resetToDefaultPose, VanillaAnimate animate
        ) {
            this.BodyUpper = BodyUpper; this.BodyLower = BodyLower; this.Head = Head; this.HeadFront = HeadFront; this.Jaw = Jaw;
            this.Neck1 = Neck1; this.Neck2 = Neck2; this.Neck3 = Neck3;
            this.Tail1 = Tail1; this.Tail2 = Tail2; this.Tail3 = Tail3; this.Tail4 = Tail4; this.Club = Club;
            this.TailL1 = TailL1; this.TailL2 = TailL2; this.TailR1 = TailR1; this.TailR2 = TailR2;
            this.WingL = WingL; this.WingL2 = WingL2; this.WingL3 = WingL3; this.WingR = WingR; this.WingR2 = WingR2; this.WingR3 = WingR3;
            this.FingerL1 = FingerL1; this.FingerL2 = FingerL2; this.FingerL3 = FingerL3; this.FingerL4 = FingerL4;
            this.FingerR1 = FingerR1; this.FingerR2 = FingerR2; this.FingerR3 = FingerR3; this.FingerR4 = FingerR4;
            this.isYoung = isYoung; this.resetToDefaultPose = resetToDefaultPose; this.animate = animate;
        }
    }

    private AmphithereAnimator() {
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
        model.resetToDefaultPose.run();
        model.animate.animate(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, 0.0F);

        if (model.isYoung.getAsBoolean()) {
            model.BodyUpper.di$setShouldScaleChildren(true);
            model.HeadFront.di$setShouldScaleChildren(true);
            model.Jaw.di$setShouldScaleChildren(true);
            model.BodyUpper.di$setScale(0.5F, 0.5F, 0.5F);
            model.Head.di$setScale(1.5F, 1.5F, 1.5F);
            model.HeadFront.di$setScale(1.0F, 1.0F, 1.0F);
            model.HeadFront.di$setOffsetZ(-2.0F);
            model.Jaw.di$setOffsetZ(-4.5F);
        } else {
            model.BodyUpper.di$setScale(1.0F, 1.0F, 1.0F);
            model.Head.di$setScale(1.0F, 1.0F, 1.0F);
            model.HeadFront.di$setScale(1.0F, 1.0F, 1.0F);
        }

        float pt = Minecraft.getInstance().getPartialTick();
        IafAmphithere amp = IafCompat.amphithere(entity);
        float airBlend = amp.iaf$isFlying() && !entity.onGround() ? 1.0F : 0.0F;
        float sitBlend = DragonMath.smoothstep(amp.iaf$getSitProgress() / 20.0F);
        float wingPhase = ageInTicks * 0.30F;
        float flapAmp = IafCompat.amphithere(entity).iaf$isFlapping() ? 0.92F : 0.55F;
        float glideFactor = 0.0F;
        float diveFactor = Mth.clamp(amp.iaf$getDiveProgress() / 20.0F, 0.0F, 1.0F);
        float takeoffFactor = 0.0F;
        float bankDeg = 0.0F;
        float pitchDeg = 0.0F;
        float turn0 = 0.0F;
        float turn1 = 0.0F;
        float turn2 = 0.0F;
        float turn3 = 0.0F;
        float turn4 = 0.0F;
        float turn5 = 0.0F;
        float gaitPhase = limbSwing * 0.55F;
        float walkWeight = Mth.clamp(limbSwingAmount, 0.0F, 1.0F);
        float wavePhase = ageInTicks * 0.22F;
        float landingFlare = 0.0F;
        float touchdownSettle = 0.0F;

        if (entity instanceof LightMountFlightAccess flight) {
            airBlend = Mth.clamp(flight.draconicimpulse$getAirBlend(pt), 0.0F, 1.0F);
            sitBlend = DragonMath.smoothstep(flight.draconicimpulse$getSitBlend(pt));
            wingPhase = flight.draconicimpulse$getWingPhase(pt);
            flapAmp = Mth.clamp(flight.draconicimpulse$getFlapAmp(pt), 0.0F, 1.25F);
            glideFactor = Mth.clamp(flight.draconicimpulse$getGlideFactor(pt), 0.0F, 1.0F);
            diveFactor = Mth.clamp(flight.draconicimpulse$getDiveFactor(pt), 0.0F, 1.0F);
            takeoffFactor = Mth.clamp(flight.draconicimpulse$getTakeoffFactor(pt), 0.0F, 1.0F);
            bankDeg = flight.draconicimpulse$getBankAngle(pt);
            pitchDeg = flight.draconicimpulse$getPitchAngle(pt);
            turn0 = flight.draconicimpulse$getTurnLag(0, pt);
            turn1 = flight.draconicimpulse$getTurnLag(1, pt);
            turn2 = flight.draconicimpulse$getTurnLag(2, pt);
            turn3 = flight.draconicimpulse$getTurnLag(3, pt);
            turn4 = flight.draconicimpulse$getTurnLag(4, pt);
            turn5 = flight.draconicimpulse$getTurnLag(5, pt);
            gaitPhase = flight.draconicimpulse$getGaitPhase(pt);
            walkWeight = Mth.clamp(Math.max(flight.draconicimpulse$getWalkWeight(pt), limbSwingAmount * 0.85F), 0.0F, 1.0F);
            wavePhase = flight.draconicimpulse$getBodyWavePhase(pt);
            landingFlare = Mth.clamp(flight.draconicimpulse$getLandingFlare(pt), 0.0F, 1.0F);
            touchdownSettle = Mth.clamp(flight.draconicimpulse$getTouchdownSettle(pt), 0.0F, 1.0F);
        }

        float airSmooth = DragonMath.smoothstep(airBlend);
        float airWeight = airSmooth * (1.0F - sitBlend);
        float groundWeight = (1.0F - airSmooth) * (1.0F - sitBlend);
        boolean wingBlast = amp.iaf$isWingBlastAnim();
        boolean biting = amp.iaf$isBiteAnim();

        float groundPose = 1.0F - airSmooth;
        if (diveFactor * airWeight > 0.004F && !wingBlast) {
            applyDivePose(model, DragonMath.smoothstep(diveFactor) * airWeight);
        }
        if (groundPose > 0.004F) {
            applyGroundPose(model, groundPose);
        }
        if (sitBlend > 0.004F) {
            applySitPose(model, sitBlend);
        }

        if (airWeight > 0.004F) {
            applyFlightMotion(model, ageInTicks, wingPhase, wavePhase, flapAmp, glideFactor, diveFactor,
                    takeoffFactor, landingFlare, bankDeg, pitchDeg,
                    turn0, turn1, turn2, turn3, turn4, turn5, airWeight, wingBlast, biting);
        }

        if (groundWeight > 0.004F) {
            applyGroundMotion(model, ageInTicks, gaitPhase, walkWeight, touchdownSettle,
                    netHeadYaw, headPitch, groundWeight, biting);
        }

        float breath = Mth.sin(ageInTicks * 0.055F);
        float breathScale = 1.0F - airWeight * 0.55F;
        model.Neck1.di$addRotX(breath * 0.042F * breathScale);
        model.Neck2.di$addRotX(Mth.sin(ageInTicks * 0.055F - 0.7F) * 0.046F * breathScale);
        model.Neck3.di$addRotX(Mth.sin(ageInTicks * 0.055F - 1.4F) * 0.036F * breathScale);
        if (!biting) {
            model.Head.di$addRotX(-(breath * 0.032F * breathScale));
        }
    }

    private static void applyFlightMotion(
            Rig model,
            float ageInTicks,
            float wingPhase,
            float wavePhase,
            float flapAmp,
            float glideFactor,
            float diveFactor,
            float takeoffFactor,
            float landingFlare,
            float bankDeg,
            float pitchDeg,
            float turn0,
            float turn1,
            float turn2,
            float turn3,
            float turn4,
            float turn5,
            float weight,
            boolean wingBlast,
            boolean biting
    ) {
        float flare = DragonMath.smoothstep(landingFlare) * weight * (wingBlast ? 0.0F : 1.0F);
        float takeoff = DragonMath.smoothstep(takeoffFactor) * weight * (1.0F - flare) * (wingBlast ? 0.0F : 1.0F);
        float effDive = DragonMath.smoothstep(diveFactor) * (1.0F - flare * 0.90F) * (1.0F - takeoff * 0.85F);
        float strokeWeight = weight * (1.0F - effDive * 0.88F) * (wingBlast ? 0.14F : 1.0F);
        float glideWeight = DragonMath.smoothstep(glideFactor) * weight * (1.0F - effDive * 0.88F) * (1.0F - flare * 0.88F)
                * (1.0F - takeoff * 0.90F) * (wingBlast ? 0.0F : 1.0F);
        float bankRad = bankDeg * Mth.DEG_TO_RAD;
        float pitchRad = pitchDeg * Mth.DEG_TO_RAD;

        float primary = Mth.sin(wingPhase) + 0.24F * Mth.sin(2.0F * wingPhase - 0.60F);
        float midWave = Mth.sin(wingPhase - 0.62F) + 0.16F * Mth.sin(2.0F * (wingPhase - 0.62F) - 0.45F);
        float tipWave = Mth.sin(wingPhase - 1.15F);
        float featherWave = Mth.sin(wingPhase - 1.50F);
        float upstrokeMask = Math.max(0.0F, -Mth.cos(wingPhase - 0.12F));
        float sweepWave = Mth.cos(wingPhase - 0.24F);

        float windMicro = (Mth.sin(ageInTicks * 0.10F) * 0.036F + Mth.sin(ageInTicks * 0.24F + 1.1F) * 0.015F) * glideWeight;
        float windTip = (Mth.cos(ageInTicks * 0.18F) * 0.048F + Mth.sin(ageInTicks * 0.34F) * 0.022F) * glideWeight;

        float amp = flapAmp * strokeWeight * (1.0F + 0.18F * takeoff);
        float wingBaseZ = primary * 0.76F * amp + windMicro;
        float wingMidZ = midWave * 0.58F * amp + windMicro * 0.72F;
        float wingTipZ = tipWave * 0.38F * amp + windTip;

        model.WingL.di$addRotZ(wingBaseZ - 0.17F * glideWeight - 0.08F * takeoff);
        model.WingR.di$addRotZ(-(wingBaseZ - 0.17F * glideWeight - 0.08F * takeoff));
        model.WingL.di$addRotX(sweepWave * 0.18F * amp - 0.06F * glideWeight - 0.12F * takeoff);
        model.WingR.di$addRotX(sweepWave * 0.18F * amp - 0.06F * glideWeight - 0.12F * takeoff);

        model.WingL2.di$addRotZ(wingMidZ + 0.11F * glideWeight);
        model.WingR2.di$addRotZ(-(wingMidZ + 0.11F * glideWeight));
        model.WingL2.di$addRotX(upstrokeMask * 0.25F * amp - 0.05F * glideWeight);
        model.WingR2.di$addRotX(upstrokeMask * 0.25F * amp - 0.05F * glideWeight);

        model.WingL3.di$addRotZ(wingTipZ + 0.08F * glideWeight);
        model.WingR3.di$addRotZ(-(wingTipZ + 0.08F * glideWeight));
        model.WingL3.di$addRotX(Mth.cos(wingPhase - 0.90F) * 0.15F * amp - 0.07F * glideWeight + windTip * 0.6F);
        model.WingR3.di$addRotX(Mth.cos(wingPhase - 0.90F) * 0.15F * amp - 0.07F * glideWeight - windTip * 0.6F);

        float featherFlex = featherWave * 0.19F * amp + windTip * 0.65F;
        float featherFan = 0.07F * glideWeight;
        model.FingerL1.di$addRotX(featherFlex * 0.70F - featherFan);
        model.FingerL2.di$addRotX(featherFlex * 0.92F);
        model.FingerL3.di$addRotX(featherFlex * 1.15F + featherFan * 0.65F);
        model.FingerL4.di$addRotX(featherFlex * 1.32F + featherFan);
        model.FingerR1.di$addRotX(featherFlex * 0.70F - featherFan);
        model.FingerR2.di$addRotX(featherFlex * 0.92F);
        model.FingerR3.di$addRotX(featherFlex * 1.15F + featherFan * 0.65F);
        model.FingerR4.di$addRotX(featherFlex * 1.32F + featherFan);

        float liftHeave = -Mth.sin(wingPhase - 0.54F) * 1.20F * amp + Mth.sin(ageInTicks * 0.10F) * 0.26F * glideWeight;
        model.BodyUpper.di$addPosY(liftHeave);
        model.BodyUpper.di$addRotX((Mth.cos(wingPhase - 0.45F) * 0.065F * amp + pitchRad * 0.56F + 0.08F * effDive - 0.10F * takeoff) * weight);
        model.BodyUpper.di$addRotZ((bankRad * 0.80F + windMicro * 0.55F) * weight);

        float vertAmp = (0.082F + 0.048F * (1.0F - effDive) + 0.025F * takeoff) * weight;
        float latWavePhase = wavePhase * 0.58F;
        float latAmp = (0.052F + 0.040F * glideFactor) * (1.0F - effDive * 0.45F) * weight;

        model.BodyLower.di$addRotX(Mth.sin(wavePhase - 0.62F) * vertAmp * 0.80F - pitchRad * 0.08F * weight);
        model.Tail1.di$addRotX(Mth.sin(wavePhase - 1.24F) * vertAmp * 1.12F - pitchRad * 0.06F * weight);
        model.Tail2.di$addRotX(Mth.sin(wavePhase - 1.86F) * vertAmp * 1.35F);
        model.Tail3.di$addRotX(Mth.sin(wavePhase - 2.48F) * vertAmp * 1.56F);
        model.Tail4.di$addRotX(Mth.sin(wavePhase - 3.10F) * vertAmp * 1.72F);
        model.Club.di$addRotX(Mth.sin(wavePhase - 3.68F) * vertAmp * 1.42F);

        float lag1 = Mth.clamp(-turn1 * 0.026F, -0.34F, 0.34F) * weight;
        float lag2 = Mth.clamp(-turn2 * 0.032F, -0.40F, 0.40F) * weight;
        float lag3 = Mth.clamp(-turn3 * 0.036F, -0.44F, 0.44F) * weight;
        float lag4 = Mth.clamp(-turn4 * 0.038F, -0.46F, 0.46F) * weight;
        float lag5 = Mth.clamp(-turn5 * 0.036F, -0.44F, 0.44F) * weight;

        model.BodyLower.di$addRotY(Mth.sin(latWavePhase - 0.55F) * latAmp * 0.90F + lag1 * 0.65F);
        model.Tail1.di$addRotY(Mth.sin(latWavePhase - 1.20F) * latAmp * 1.18F + lag2 * 0.85F);
        model.Tail2.di$addRotY(Mth.sin(latWavePhase - 1.85F) * latAmp * 1.38F + lag3 * 0.95F);
        model.Tail3.di$addRotY(Mth.sin(latWavePhase - 2.50F) * latAmp * 1.55F + lag4);
        model.Tail4.di$addRotY(Mth.sin(latWavePhase - 3.15F) * latAmp * 1.68F + lag5);
        model.Club.di$addRotY(Mth.sin(latWavePhase - 3.75F) * latAmp * 1.35F + lag5 * 0.72F);

        model.BodyLower.di$addRotZ(-lag1 * 0.25F);
        model.Tail1.di$addRotZ(-lag2 * 0.22F);
        model.Tail2.di$addRotZ(-lag3 * 0.18F);

        float plumeFlutter = Mth.sin(wavePhase - 4.05F) * 0.095F * weight;
        model.TailL1.di$addRotX(plumeFlutter);
        model.TailR1.di$addRotX(plumeFlutter);
        model.TailL2.di$addRotY(0.07F * glideWeight + plumeFlutter * 0.55F);
        model.TailR2.di$addRotY(-(0.07F * glideWeight + plumeFlutter * 0.55F));

        float headLead = Mth.clamp(turn0 * 0.025F, -0.30F, 0.30F) * weight;
        if (!biting) {
            model.Neck1.di$addRotX(-(Mth.sin(wavePhase) * vertAmp * 0.58F + pitchRad * 0.20F * weight));
            model.Neck2.di$addRotX(-(Mth.sin(wavePhase + 0.45F) * vertAmp * 0.42F + pitchRad * 0.12F * weight));
            model.Neck3.di$addRotX(-(pitchRad * 0.08F * weight));
            model.Neck1.di$addRotY(headLead * 0.62F);
            model.Neck2.di$addRotY(headLead * 0.58F);
            model.Neck3.di$addRotY(headLead * 0.45F);
            model.Head.di$addRotY(headLead * 0.38F);
            model.Head.di$addRotZ(-(bankRad * 0.48F * weight));
        }

        if (flare > 0.005F) {
            model.BodyUpper.di$addRotX(-(0.30F * flare));
            model.BodyLower.di$addRotX(-(0.18F * flare));
            if (!biting) {
                model.Neck1.di$addRotX(0.22F * flare);
                model.Head.di$addRotX(0.15F * flare);
            }
            model.WingL.di$addRotX(-(0.56F * flare));
            model.WingR.di$addRotX(-(0.56F * flare));
            model.WingL.di$addRotZ(0.22F * flare);
            model.WingR.di$addRotZ(-(0.22F * flare));
            model.WingL2.di$addRotX(0.32F * flare);
            model.WingR2.di$addRotX(0.32F * flare);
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

            model.Tail1.di$addRotX(-(0.26F * flare));
            model.Tail2.di$addRotX(-(0.22F * flare));
            model.Tail3.di$addRotX(-(0.18F * flare));
            model.TailL2.di$addRotY(0.26F * flare);
            model.TailR2.di$addRotY(-(0.26F * flare));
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
            boolean biting
    ) {
        float w = DragonMath.smoothstep(walkWeight) * weight;

        if (w > 0.005F) {
            float slither0 = Mth.sin(gaitPhase);
            float slither1 = Mth.sin(gaitPhase - 0.72F);
            float slither2 = Mth.sin(gaitPhase - 1.44F);
            float slither3 = Mth.sin(gaitPhase - 2.16F);
            float slither4 = Mth.sin(gaitPhase - 2.88F);
            float slither5 = Mth.sin(gaitPhase - 3.55F);

            model.BodyUpper.di$addPosX(slither0 * 0.95F * w);
            model.BodyUpper.di$addPosY(Math.abs(Mth.sin(gaitPhase)) * -0.28F * w);
            model.BodyUpper.di$addRotY(slither0 * 0.17F * w);
            model.BodyLower.di$addRotY(slither1 * 0.24F * w);
            model.Tail1.di$addRotY(slither2 * 0.28F * w);
            model.Tail2.di$addRotY(slither3 * 0.30F * w);
            model.Tail3.di$addRotY(slither4 * 0.32F * w);
            model.Tail4.di$addRotY(slither5 * 0.28F * w);
            model.Club.di$addRotY(Mth.sin(gaitPhase - 4.15F) * 0.20F * w);

            float wingShift = Mth.sin(gaitPhase - 0.35F) * 0.055F * w;
            model.WingL.di$addRotZ(wingShift);
            model.WingR.di$addRotZ(wingShift);
            model.WingL.di$addRotX(Math.abs(slither0) * 0.035F * w);
            model.WingR.di$addRotX(Math.abs(slither0) * 0.035F * w);

            if (!biting) {
                model.Neck1.di$addRotY(-(slither0 * 0.14F * w));
                model.Neck2.di$addRotY(-(slither0 * 0.12F * w));
                model.Neck3.di$addRotY(slither1 * 0.06F * w);
                model.Neck1.di$addRotX(Mth.cos(2.0F * gaitPhase) * 0.035F * w);
            }
        }

        float idleWeight = weight * (1.0F - w * 0.70F);
        model.Tail1.di$addRotY(Mth.sin(ageInTicks * 0.058F) * 0.06F * idleWeight);
        model.Tail2.di$addRotY(Mth.sin(ageInTicks * 0.058F - 0.85F) * 0.075F * idleWeight);
        model.Tail3.di$addRotY(Mth.sin(ageInTicks * 0.058F - 1.70F) * 0.085F * idleWeight);
        model.Tail4.di$addRotY(Mth.sin(ageInTicks * 0.058F - 2.50F) * 0.080F * idleWeight);

        if (touchdownSettle > 0.005F) {
            float s = Mth.sin(touchdownSettle * Mth.PI) * weight;
            model.BodyUpper.di$addPosY(s * 0.90F);
            model.BodyUpper.di$addRotX(-(0.08F * s));
            model.WingL.di$addRotZ(-(0.40F * s));
            model.WingR.di$addRotZ(0.40F * s);
            model.WingL.di$addRotX(-(0.15F * s));
            model.WingR.di$addRotX(-(0.15F * s));
        }

        if (!biting) {
            float yawRad = Mth.clamp(netHeadYaw, -70.0F, 70.0F) * Mth.DEG_TO_RAD * weight;
            float pitchRad = Mth.clamp(headPitch, -40.0F, 40.0F) * Mth.DEG_TO_RAD * weight;
            model.Neck1.di$addRotY(yawRad * 0.22F);
            model.Neck2.di$addRotY(yawRad * 0.28F);
            model.Neck3.di$addRotY(yawRad * 0.24F);
            model.Head.di$addRotY(yawRad * 0.26F);
            model.Neck2.di$addRotX(pitchRad * 0.25F);
            model.Head.di$addRotX(pitchRad * 0.55F);
        }
    }

    private static void applyDivePose(Rig m, float t) {
        lerpRot(m.WingL, t, 0.55850536F, 0.0F, -1.6580628F);
        lerpRot(m.WingR, t, 0.55850536F, 0.0F, 1.6580628F);
        lerpRot(m.WingL2, t, -0.34906585F, 0.0F, 0.34906585F);
        lerpRot(m.WingR2, t, -0.34906585F, 0.0F, -0.34906585F);
        lerpRot(m.WingL3, t, 1.4835299F, 0.0F, 0.0F);
        lerpRot(m.WingR3, t, 1.4835299F, 0.0F, 0.0F);
        lerpRot(m.FingerL1, t, 0.034906585F, 0.0F, 0.0F);
        lerpRot(m.FingerL2, t, 0.06981317F, 0.0F, 0.0F);
        lerpRot(m.FingerL3, t, 0.13962634F, 0.0F, 0.0F);
        lerpRot(m.FingerL4, t, 0.2617994F, 0.0F, 0.0F);
        lerpRot(m.FingerR1, t, 0.034906585F, 0.0F, 0.0F);
        lerpRot(m.FingerR2, t, 0.06981317F, 0.0F, 0.0F);
        lerpRot(m.FingerR3, t, 0.13962634F, 0.0F, 0.0F);
        lerpRot(m.FingerR4, t, 0.2617994F, 0.0F, 0.0F);
    }

    private static void applyGroundPose(Rig m, float t) {
        lerpPos(m.BodyUpper, t, 0.0F, 18.0F, 0.0F);
        lerpRot(m.BodyUpper, t, 0.0F, 0.0F, 0.0F);
        lerpRot(m.BodyLower, t, -0.13665928F, 0.0F, 0.0F);
        lerpRot(m.Tail1, t, -0.045553093F, 0.0F, 0.0F);
        lerpRot(m.Tail2, t, 0.091106187F, 0.0F, 0.0F);
        lerpRot(m.Tail3, t, 0.045553093F, 0.0F, 0.0F);
        lerpRot(m.Tail4, t, -0.045553093F, 0.0F, 0.0F);
        lerpRot(m.Club, t, 0.18203785F, 0.0F, 0.0F);
        lerpRot(m.Neck1, t, -0.18203785F, 0.0F, -0.045553093F);
        lerpRot(m.Neck2, t, -0.4553564F, 0.0F, 0.0F);
        lerpRot(m.Neck3, t, 0.18203785F, 0.0F, 0.0F);
        lerpRot(m.Head, t, 0.8196066F, 0.0F, 0.0F);
        lerpRot(m.Jaw, t, -0.31869712F, 0.0F, 0.0F);
        lerpRot(m.WingL, t, 0.08726646F, 0.0F, -1.134464F);
        lerpRot(m.WingR, t, 0.08726646F, 0.0F, 1.134464F);
        lerpRot(m.WingL2, t, 1.4835299F, 0.0F, -0.17453292F);
        lerpRot(m.WingR2, t, 1.4835299F, 0.0F, 0.17453292F);
        lerpRot(m.WingL3, t, 0.12217305F, 0.17453292F, 0.12217305F);
        lerpRot(m.WingR3, t, 0.12217305F, -0.17453292F, -0.12217305F);
        lerpRot(m.FingerL1, t, 0.13962634F, 0.0F, 0.0F);
        lerpRot(m.FingerL2, t, 0.0F, 0.0F, 0.0F);
        lerpRot(m.FingerL3, t, -0.13962634F, 0.0F, 0.0F);
        lerpRot(m.FingerL4, t, -0.2617994F, 0.0F, 0.0F);
        lerpRot(m.FingerR1, t, 0.13962634F, 0.0F, 0.0F);
        lerpRot(m.FingerR2, t, 0.0F, 0.0F, 0.0F);
        lerpRot(m.FingerR3, t, -0.13962634F, 0.0F, 0.0F);
        lerpRot(m.FingerR4, t, -0.2617994F, 0.0F, 0.0F);
    }

    private static void applySitPose(Rig m, float t) {
        m.BodyLower.di$addRotZ(t * 0.13665928F);
        m.Tail1.di$addRotY(t * 0.7285004F);
        m.Tail1.di$addRotZ(t * 0.045553093F);
        m.Tail2.di$addRotY(t * 0.3642502F);
        m.Tail3.di$addRotY(t * 0.3642502F);
        m.Tail4.di$addRotY(t * 0.5009095F);
        m.Club.di$addRotX(t * 0.08580165F);
        m.Club.di$addRotY(t * 0.7285004F);
        m.Club.di$addRotZ(t * 0.08580165F);
        m.Neck1.di$addRotX(-(t * 0.3642502F));
        m.Head.di$addRotX(t * 0.5462881F);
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
}
