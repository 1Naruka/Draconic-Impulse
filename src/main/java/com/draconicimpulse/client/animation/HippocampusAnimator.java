package com.draconicimpulse.client.animation;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafHippocampus;
import com.draconicimpulse.compat.iaf.ModelBoxAccess;
import com.draconicimpulse.entity.HippocampusSwimAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.TamableAnimal;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public final class HippocampusAnimator {
    @FunctionalInterface
    public interface VanillaAnimate {
        void animate(TamableAnimal entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, float scale);
    }

    public static final class Rig {
        public final ModelBoxAccess body, neck, head, mane, topJaw, bottomJaw;
        public final ModelBoxAccess tail1, tail2, tail3, flukeL, flukeR, fin;
        public final ModelBoxAccess frontThighL, frontThighR, frontLegL, frontLegR, frontFootL, frontFootR;
        public final ModelBoxAccess finL, finR, finLBack, finRBack;
        public final BooleanSupplier isYoung;
        public final VanillaAnimate animate;
        public final Consumer<TamableAnimal> applyTailBuffer;

        public Rig(
                ModelBoxAccess body, ModelBoxAccess neck, ModelBoxAccess head, ModelBoxAccess mane,
                ModelBoxAccess topJaw, ModelBoxAccess bottomJaw,
                ModelBoxAccess tail1, ModelBoxAccess tail2, ModelBoxAccess tail3,
                ModelBoxAccess flukeL, ModelBoxAccess flukeR, ModelBoxAccess fin,
                ModelBoxAccess frontThighL, ModelBoxAccess frontThighR,
                ModelBoxAccess frontLegL, ModelBoxAccess frontLegR,
                ModelBoxAccess frontFootL, ModelBoxAccess frontFootR,
                ModelBoxAccess finL, ModelBoxAccess finR, ModelBoxAccess finLBack, ModelBoxAccess finRBack,
                BooleanSupplier isYoung, VanillaAnimate animate, Consumer<TamableAnimal> applyTailBuffer
        ) {
            this.body = body;
            this.neck = neck;
            this.head = head;
            this.mane = mane;
            this.topJaw = topJaw;
            this.bottomJaw = bottomJaw;
            this.tail1 = tail1;
            this.tail2 = tail2;
            this.tail3 = tail3;
            this.flukeL = flukeL;
            this.flukeR = flukeR;
            this.fin = fin;
            this.frontThighL = frontThighL;
            this.frontThighR = frontThighR;
            this.frontLegL = frontLegL;
            this.frontLegR = frontLegR;
            this.frontFootL = frontFootL;
            this.frontFootR = frontFootR;
            this.finL = finL;
            this.finR = finR;
            this.finLBack = finLBack;
            this.finRBack = finRBack;
            this.isYoung = isYoung;
            this.animate = animate;
            this.applyTailBuffer = applyTailBuffer;
        }
    }

    private HippocampusAnimator() {
    }

    public static void setupAnim(
            Rig m,
            TamableAnimal entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
        m.animate.animate(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, 1.0F);

        if (m.isYoung.getAsBoolean()) {
            m.body.di$setShouldScaleChildren(true);
            m.body.di$setScale(0.5F, 0.5F, 0.5F);
            m.head.di$setScale(1.5F, 1.5F, 1.5F);
            m.topJaw.di$setPos(0.0F, -0.1F, -7.6F);
            m.body.di$setPos(0.0F, 12.5F, 4.0F);
            m.bottomJaw.di$setPos(0.0F, 0.3F, -7.5F);
        } else {
            m.body.di$setScale(1.0F, 1.0F, 1.0F);
            m.head.di$setScale(1.0F, 1.0F, 1.0F);
        }

        IafHippocampus hippo = IafCompat.hippocampus(entity);
        float partialTick = Minecraft.getInstance().getPartialTick();
        float swimFactor = entity.isInWater() ? 1.0F : 0.0F;
        float swimPhase = ageInTicks * 0.24F;
        float swimSpeed = Mth.clamp(limbSwingAmount, 0.0F, 1.0F);
        float turnBank = 0.0F;
        float swimPitch = 0.0F;

        if (entity instanceof HippocampusSwimAccess access) {
            swimFactor = Mth.clamp(access.draconicimpulse$getSwimFactor(partialTick), 0.0F, 1.0F);
            swimPhase = access.draconicimpulse$getSwimPhase(partialTick);
            swimSpeed = Mth.clamp(access.draconicimpulse$getSwimSpeed(partialTick), 0.0F, 1.0F);
            turnBank = access.draconicimpulse$getTurnBank(partialTick);
            swimPitch = access.draconicimpulse$getSwimPitch(partialTick);
        }

        applyLandAndSitPoses(m, entity, hippo);

        float sitBlend = Mth.clamp(hippo.iaf$getSitProgress() / 20.0F, 0.0F, 1.0F);
        float waterWeight = smoothstep(swimFactor) * (1.0F - sitBlend * 0.85F);
        float landWeight = (1.0F - smoothstep(swimFactor)) * (1.0F - sitBlend);

        if (waterWeight > 0.004F) {
            applyFluidSwim(m, swimPhase, swimSpeed, turnBank, swimPitch, waterWeight);
        }

        if (landWeight > 0.004F) {
            applyLandMotion(m, limbSwing, limbSwingAmount, ageInTicks, landWeight);
        }

        float neckIdle = Mth.sin(ageInTicks * 0.055F) * 0.06F;
        m.neck.di$addRotX(neckIdle);
        m.head.di$addRotX(-(neckIdle * 0.65F));

        if (landWeight > 0.05F) {
            m.applyTailBuffer.accept(entity);
        }
    }

    private static void applyFluidSwim(
            Rig m,
            float phase,
            float speed,
            float turnBank,
            float swimPitch,
            float weight
    ) {
        float waveAmp = (0.13F + 0.30F * speed) * weight;

        float bodyWave = Mth.sin(phase);
        float tail1Wave = Mth.sin(phase - 0.85F);
        float tail2Wave = Mth.sin(phase - 1.75F);
        float tail3Wave = Mth.sin(phase - 2.65F);
        float flukeWave = Mth.sin(phase - 3.45F);

        m.body.di$addPosY(Mth.sin(phase + 0.75F) * (0.45F + 0.80F * speed) * weight);
        m.body.di$addRotX(bodyWave * waveAmp * 0.24F + swimPitch * weight);
        m.body.di$addRotZ(turnBank * weight);

        m.neck.di$addRotX(-(bodyWave * waveAmp * 0.28F + swimPitch * 0.45F * weight));
        m.neck.di$addRotY(-(turnBank * 0.55F * weight));
        m.neck.di$addRotZ(-(turnBank * 0.38F * weight));
        m.head.di$addRotX(bodyWave * waveAmp * 0.14F - swimPitch * 0.25F * weight);
        m.head.di$addRotY(-(turnBank * 0.45F * weight));
        m.head.di$addRotZ(-(turnBank * 0.25F * weight));
        m.mane.di$addRotZ(-((turnBank * 0.35F + Mth.sin(phase - 0.5F) * 0.08F * speed) * weight));

        m.tail1.di$addRotX(tail1Wave * waveAmp * 0.72F);
        m.tail2.di$addRotX(tail2Wave * waveAmp * 1.05F);
        m.tail3.di$addRotX(tail3Wave * waveAmp * 1.38F);
        m.flukeL.di$addRotX(flukeWave * waveAmp * 1.50F);
        m.flukeR.di$addRotX(flukeWave * waveAmp * 1.50F);
        m.fin.di$addRotZ((turnBank * 0.30F + tail1Wave * 0.06F) * weight);

        m.tail1.di$addRotZ(turnBank * 0.38F * weight);
        m.tail2.di$addRotZ(turnBank * 0.52F * weight);
        m.tail3.di$addRotZ(turnBank * 0.62F * weight);

        float legPhaseL = phase - 0.35F;
        float legPhaseR = phase - 0.35F + Mth.lerp(speed, 1.35F, 0.22F);
        float sweepBack = (0.32F + 0.52F * speed) * weight;
        float strokeAmp = (0.28F + 0.26F * speed) * weight;

        float lThigh = Mth.sin(legPhaseL);
        float rThigh = Mth.sin(legPhaseR);
        float lKnee = Mth.sin(legPhaseL - 0.80F);
        float rKnee = Mth.sin(legPhaseR - 0.80F);
        float lFoot = Mth.sin(legPhaseL - 1.45F);
        float rFoot = Mth.sin(legPhaseR - 1.45F);

        m.frontThighL.di$addRotX(sweepBack + lThigh * strokeAmp);
        m.frontThighR.di$addRotX(sweepBack + rThigh * strokeAmp);
        m.frontThighL.di$addRotZ(-((0.10F + Math.max(0.0F, lThigh) * 0.16F) * weight));
        m.frontThighR.di$addRotZ((0.10F + Math.max(0.0F, rThigh) * 0.16F) * weight);

        m.frontLegL.di$addRotX((0.20F + lKnee * 0.38F) * weight);
        m.frontLegR.di$addRotX((0.20F + rKnee * 0.38F) * weight);

        m.frontFootL.di$addRotX((0.18F + lFoot * 0.34F) * weight);
        m.frontFootR.di$addRotX((0.18F + rFoot * 0.34F) * weight);
        m.finL.di$addRotY(lFoot * 0.24F * weight);
        m.finR.di$addRotY(-(rFoot * 0.24F * weight));

        float rearFinWave = Mth.sin(phase - 1.15F) * (0.18F + 0.20F * speed) * weight;
        m.finLBack.di$addRotY(rearFinWave);
        m.finRBack.di$addRotY(-rearFinWave);
        m.finLBack.di$addRotZ(-((0.12F + turnBank * 0.45F) * weight));
        m.finRBack.di$addRotZ((0.12F - turnBank * 0.45F) * weight);
    }

    private static void applyLandAndSitPoses(Rig m, TamableAnimal entity, IafHippocampus hippo) {
        float land = hippo.iaf$getOnLandProgress();
        float sit = hippo.iaf$getSitProgress();
        float sitLand = sit * land * 0.05F;

        addProgressRotation(m.body, land, -5.0F, 0.0F, 0.0F);
        addProgressRotation(m.frontThighL, Math.max(0.0F, land), 0.0F, 0.0F, -65.0F);
        addProgressRotation(m.frontThighR, Math.max(0.0F, land), 0.0F, 0.0F, 65.0F);
        addProgressPosition(m.body, land, 0.0F, 20.0F, 0.0F);

        addProgressRotation(m.body, sit, -5.0F, 0.0F, 0.0F);
        addProgressRotation(m.tail1, sit, 55.0F, 0.0F, 0.0F);
        addProgressRotation(m.tail2, sit, -26.0F, 0.0F, 0.0F);
        addProgressRotation(m.tail3, sit, -33.0F, 0.0F, 0.0F);
        addProgressRotation(m.flukeR, Math.max(0.0F, sit), -50.0F, 5.0F, 30.0F);
        addProgressRotation(m.flukeL, Math.max(0.0F, sit), -50.0F, -5.0F, -30.0F);
        addProgressRotation(m.body, sitLand, -5.0F, -5.0F, 85.0F);
        addProgressPosition(m.body, sitLand, 0.0F, 10.0F, 0.0F);
        if (entity.onGround() && !entity.isInWater()) {
            addProgressRotation(m.frontThighL, Math.max(0.0F, sit), 0.0F, 0.0F, 60.0F);
            addProgressRotation(m.frontThighR, Math.max(0.0F, sit), 0.0F, 0.0F, -60.0F);
        }
        addProgressRotation(m.tail2, sitLand, -7.0F, -25.0F, 1.0F);
        addProgressRotation(m.tail3, sitLand, 20.0F, -36.0F, 36.0F);
    }

    private static void applyLandMotion(Rig m, float limbSwing, float limbSwingAmount, float ageInTicks, float weight) {
        float walkAmp = limbSwingAmount * weight;
        float walkWave = Mth.sin(limbSwing * 0.9F);
        float walkWaveLag = Mth.sin(limbSwing * 0.9F - 0.9F);
        float idleWave = Mth.sin(ageInTicks * 0.05F) * 0.12F * weight;

        m.frontThighL.di$addRotX(walkWave * 0.65F * walkAmp + idleWave);
        m.frontThighR.di$addRotX(walkWave * 0.65F * walkAmp + idleWave);
        m.frontLegL.di$addRotX(walkWaveLag * 0.55F * walkAmp + idleWave);
        m.frontLegR.di$addRotX(walkWaveLag * 0.55F * walkAmp + idleWave);
        m.body.di$addRotX(walkWave * 0.075F * walkAmp);
        m.tail1.di$addRotX(Mth.sin(limbSwing * 0.9F + 1.0F) * 0.075F * walkAmp);
        m.tail2.di$addRotX(Mth.sin(limbSwing * 0.9F + 2.0F) * 0.075F * walkAmp);
        m.finLBack.di$addRotY(idleWave);
        m.finRBack.di$addRotY(-idleWave);
    }

    private static void addProgressRotation(ModelBoxAccess box, float progress, float degX, float degY, float degZ) {
        float frac = progress / 20.0F;
        box.di$addRotX(frac * (degX * Mth.DEG_TO_RAD - box.di$getDefaultRotX()));
        box.di$addRotY(frac * (degY * Mth.DEG_TO_RAD - box.di$getDefaultRotY()));
        box.di$addRotZ(frac * (degZ * Mth.DEG_TO_RAD - box.di$getDefaultRotZ()));
    }

    private static void addProgressPosition(ModelBoxAccess box, float progress, float x, float y, float z) {
        float frac = progress / 20.0F;
        box.di$addPosX(frac * (x - box.di$getDefaultPosX()));
        box.di$addPosY(frac * (y - box.di$getDefaultPosY()));
        box.di$addPosZ(frac * (z - box.di$getDefaultPosZ()));
    }

    private static float smoothstep(float x) {
        float t = Mth.clamp(x, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }
}
