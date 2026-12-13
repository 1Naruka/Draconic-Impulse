package com.draconicimpulse.client.animation;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafCyclops;
import com.draconicimpulse.compat.iaf.ModelBoxAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

public final class CyclopsAnimator {
    @FunctionalInterface
    public interface VanillaAnimate {
        void animate(Mob entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch);
    }

    public static final class Rig {
        public final ModelBoxAccess body, upperBody, belly, head, jaw, loin, loinBack;
        public final ModelBoxAccess leftArm, leftArm2, rightArm, rightArm2;
        public final ModelBoxAccess leftLeg, leftLeg2, rightLeg, rightLeg2;
        public final Runnable resetToDefaultPose;
        public final VanillaAnimate animate;

        public Rig(
                ModelBoxAccess body, ModelBoxAccess upperBody, ModelBoxAccess belly,
                ModelBoxAccess head, ModelBoxAccess jaw, ModelBoxAccess loin, ModelBoxAccess loinBack,
                ModelBoxAccess leftArm, ModelBoxAccess leftArm2, ModelBoxAccess rightArm, ModelBoxAccess rightArm2,
                ModelBoxAccess leftLeg, ModelBoxAccess leftLeg2, ModelBoxAccess rightLeg, ModelBoxAccess rightLeg2,
                Runnable resetToDefaultPose, VanillaAnimate animate
        ) {
            this.body = body;
            this.upperBody = upperBody;
            this.belly = belly;
            this.head = head;
            this.jaw = jaw;
            this.loin = loin;
            this.loinBack = loinBack;
            this.leftArm = leftArm;
            this.leftArm2 = leftArm2;
            this.rightArm = rightArm;
            this.rightArm2 = rightArm2;
            this.leftLeg = leftLeg;
            this.leftLeg2 = leftLeg2;
            this.rightLeg = rightLeg;
            this.rightLeg2 = rightLeg2;
            this.resetToDefaultPose = resetToDefaultPose;
            this.animate = animate;
        }
    }

    private CyclopsAnimator() {
    }

    public static void setupAnim(
            Rig m,
            Mob entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
        float partialTick = Minecraft.getInstance().getPartialTick();
        IafCyclops cyclops = IafCompat.cyclops(entity);
        int anim = cyclops.iaf$getAnimationKind();
        boolean eating = anim == IafCyclops.ANIM_EATPLAYER;

        if (eating) {
            m.resetToDefaultPose.run();
        } else {
            m.animate.animate(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        }

        float animTime = anim != IafCyclops.ANIM_NONE
                ? cyclops.iaf$getAnimationTick() + partialTick
                : 0.0F;

        float hunchWeight = 1.0F;
        float walkWeight = 1.0F;
        if (!entity.isAlive() || entity.deathTime > 0) {
            float deathFade = Mth.clamp((entity.deathTime + partialTick) / 12.0F, 0.0F, 1.0F);
            hunchWeight = 1.0F - deathFade * 0.85F;
            walkWeight = 0.0F;
        } else if (anim == IafCyclops.ANIM_ROAR) {
            float roarEnv = Mth.sin(Mth.clamp(animTime / 30.0F, 0.0F, 1.0F) * Mth.PI);
            hunchWeight = 1.0F - roarEnv * 0.92F;
            walkWeight = 1.0F - roarEnv * 0.85F;
        } else if (anim == IafCyclops.ANIM_STOMP) {
            float stompEnv = Mth.sin(Mth.clamp(animTime / 27.0F, 0.0F, 1.0F) * Mth.PI);
            hunchWeight = 1.0F - stompEnv * 0.55F;
            walkWeight = 1.0F - stompEnv * 0.85F;
        } else if (anim == IafCyclops.ANIM_KICK) {
            float kickEnv = Mth.sin(Mth.clamp(animTime / 20.0F, 0.0F, 1.0F) * Mth.PI);
            hunchWeight = 1.0F - kickEnv * 0.55F;
            walkWeight = 1.0F - kickEnv * 0.85F;
        } else if (eating) {
            hunchWeight = 0.30F;
            walkWeight = 0.0F;
        }

        applyHunchedPosture(m, ageInTicks, hunchWeight, eating);

        if (eating) {
            applyEatAnimation(m, entity, animTime);
        } else {
            float walkAmp = Mth.clamp(limbSwingAmount, 0.0F, 1.0F) * walkWeight;
            if (walkAmp > 0.002F) {
                applyHeavyWalk(m, limbSwing, walkAmp);
            }
            m.head.di$addRotY(netHeadYaw * Mth.DEG_TO_RAD);
            m.head.di$addRotX(headPitch * Mth.DEG_TO_RAD);
        }

        float frontLoin = Math.min(0.0F, Math.min(m.leftLeg.di$getRotX(), m.rightLeg.di$getRotX()));
        m.loin.di$setRotX(frontLoin * 0.85F);
        m.loinBack.di$setRotX(m.loin.di$getRotX()
                - Math.max(m.leftLeg.di$getRotX(), m.rightLeg.di$getRotX()) * 0.85F);
    }

    private static void applyHunchedPosture(Rig m, float ageInTicks, float weight, boolean eating) {
        if (weight <= 0.001F) {
            return;
        }

        float breath = Mth.sin(ageInTicks * 0.065F);
        float jawBreath = Mth.sin(ageInTicks * 0.065F - 0.85F);

        m.body.di$addRotX(0.38F * weight);
        m.body.di$addPosY(1.06F * weight);
        m.body.di$addPosZ(2.40F * weight);

        m.upperBody.di$addRotX((0.80F + breath * 0.036F) * weight);
        m.upperBody.di$addPosZ(-(1.65F * weight));
        m.upperBody.di$addPosY(1.45F * weight);

        m.head.di$addRotX(-((1.10F + breath * 0.025F) * weight));
        m.head.di$addPosZ(-(2.10F * weight));
        m.head.di$addPosY(1.40F * weight);

        m.leftArm.di$addRotX(-(1.06F * weight));
        m.rightArm.di$addRotX(-(1.06F * weight));
        m.leftArm.di$addPosZ(-(1.10F * weight));
        m.rightArm.di$addPosZ(-(1.10F * weight));
        m.leftArm.di$addPosY(0.55F * weight);
        m.rightArm.di$addPosY(0.55F * weight);
        m.leftArm.di$addRotZ(-((0.16F + breath * 0.024F) * weight));
        m.rightArm.di$addRotZ((0.16F + breath * 0.024F) * weight);
        m.leftArm.di$addRotY(0.24F * weight);
        m.rightArm.di$addRotY(-(0.24F * weight));

        m.leftArm2.di$addRotX(-((0.68F - breath * 0.024F) * weight));
        m.rightArm2.di$addRotX(-((0.68F - breath * 0.024F) * weight));

        m.leftLeg.di$addRotX(-(0.64F * weight));
        m.rightLeg.di$addRotX(-(0.64F * weight));
        m.leftLeg2.di$addRotX(0.46F * weight);
        m.rightLeg2.di$addRotX(0.46F * weight);

        if (!eating) {
            m.jaw.di$addRotX((0.06F + jawBreath * 0.042F) * weight);
        }
    }

    private static void applyHeavyWalk(Rig m, float limbSwing, float walkAmp) {
        float phase = limbSwing * 0.33F;
        float stride = Mth.sin(phase);
        float strideCos = Mth.cos(phase);
        float doublePhase = phase * 2.0F;
        float heavyDrop = (1.0F - Mth.cos(doublePhase)) * 0.5F - Mth.sin(doublePhase) * 0.18F;

        m.body.di$addPosX(stride * 1.55F * walkAmp);
        m.body.di$addPosY(heavyDrop * 2.15F * walkAmp);
        m.body.di$addRotZ(stride * 0.115F * walkAmp);
        m.body.di$addRotY(stride * 0.15F * walkAmp);

        m.upperBody.di$addRotY(-(stride * 0.21F * walkAmp));
        m.upperBody.di$addRotZ(-(stride * 0.055F * walkAmp));
        m.upperBody.di$addRotX(heavyDrop * 0.09F * walkAmp);

        m.belly.di$addRotY(stride * 0.09F * walkAmp);
        m.head.di$addRotZ(-(stride * 0.05F * walkAmp));
        m.head.di$addRotX(-(heavyDrop * 0.055F * walkAmp));

        m.rightLeg.di$addRotX(-stride * 0.64F * walkAmp);
        m.leftLeg.di$addRotX(stride * 0.64F * walkAmp);

        float rightKnee = Math.max(0.0F, strideCos) * 0.60F + Math.max(0.0F, -stride) * 0.18F;
        float leftKnee = Math.max(0.0F, -strideCos) * 0.60F + Math.max(0.0F, stride) * 0.18F;
        m.rightLeg2.di$addRotX(rightKnee * walkAmp);
        m.leftLeg2.di$addRotX(leftKnee * walkAmp);

        m.rightArm.di$addRotX(stride * 0.68F * walkAmp);
        m.leftArm.di$addRotX(-stride * 0.68F * walkAmp);
        m.rightArm.di$addRotZ((0.05F + Math.abs(stride) * 0.06F) * walkAmp);
        m.leftArm.di$addRotZ(-((0.05F + Math.abs(stride) * 0.06F) * walkAmp));

        float armLag = Mth.sin(phase - 0.65F);
        m.rightArm2.di$addRotX((armLag * 0.36F - 0.14F) * walkAmp);
        m.leftArm2.di$addRotX((-armLag * 0.36F - 0.14F) * walkAmp);
    }

    private static void applyEatAnimation(Rig m, Mob entity, float t) {
        float ct = Mth.clamp(t, 0.0F, 40.0F);

        float crouch = smoothstep(0.0F, 9.5F, ct) * (1.0F - smoothstep(10.5F, 22.0F, ct));
        float reach = smoothstep(0.0F, 8.5F, ct) * (1.0F - smoothstep(9.5F, 19.5F, ct));
        float lift = smoothstep(9.0F, 22.5F, ct) * (1.0F - smoothstep(32.5F, 40.0F, ct));

        float heavePhase = smoothstep(9.0F, 23.0F, ct);
        float heaveRecoil = (ct > 9.0F && ct < 23.0F) ? Mth.sin(heavePhase * Mth.PI) : 0.0F;

        float headBack = smoothstep(12.0F, 25.0F, ct) * (1.0F - smoothstep(32.5F, 40.0F, ct));
        float jawOpen = smoothstep(17.5F, 27.0F, ct) * (1.0F - smoothstep(28.5F, 31.8F, ct));
        float biteLunge = smoothstep(27.5F, 31.5F, ct) * (1.0F - smoothstep(31.8F, 36.8F, ct));

        float chewEnv = 0.0F;
        float chewWave = 0.0F;
        float chewSway = 0.0F;
        if (ct > 31.4F && ct < 39.8F) {
            float chewT = (ct - 31.4F) / 8.4F;
            chewEnv = Mth.sin(chewT * Mth.PI);
            float chewOsc = (ct - 31.4F) * 0.78F;
            chewWave = Math.abs(Mth.sin(chewOsc));
            chewSway = Mth.sin(chewOsc);
        }

        float strain = (lift > 0.2F && entity.isVehicle())
                ? Mth.sin(ct * 1.65F) * 0.022F * lift
                : 0.0F;

        m.body.di$addPosY(crouch * 6.4F + heaveRecoil * 0.7F);
        m.body.di$addRotX(crouch * 0.36F - heaveRecoil * 0.12F + biteLunge * 0.08F);
        m.body.di$addRotZ(chewEnv * chewSway * 0.025F);

        m.leftLeg.di$addRotX(crouch * -0.18F - heaveRecoil * 0.08F);
        m.rightLeg.di$addRotX(crouch * -1.18F - heaveRecoil * 0.10F);
        m.leftLeg2.di$addRotX(crouch * 0.78F + heaveRecoil * 0.12F);
        m.rightLeg2.di$addRotX(crouch * 0.82F + heaveRecoil * 0.12F);
        m.leftLeg2.di$addPosY(crouch * 0.9F);
        m.leftLeg2.di$addPosZ(-(crouch * 1.6F));
        m.rightLeg2.di$addPosY(crouch * 0.9F);
        m.rightLeg2.di$addPosZ(-(crouch * 1.6F));

        m.upperBody.di$addRotX(crouch * 0.56F - heaveRecoil * 0.24F - headBack * 0.16F
                + biteLunge * 0.22F + chewEnv * chewWave * 0.055F);
        m.upperBody.di$addPosY(crouch * 1.4F);
        m.upperBody.di$addRotZ(chewEnv * chewSway * 0.035F);

        float rightArmX = reach * -1.18F + lift * -0.58F + heaveRecoil * 0.12F + strain;
        float leftArmX = reach * -1.18F + lift * -0.58F + heaveRecoil * 0.12F - strain;
        m.rightArm.di$addRotX(rightArmX);
        m.leftArm.di$addRotX(leftArmX);
        m.rightArm.di$addRotY(reach * -0.18F + lift * -0.46F);
        m.leftArm.di$addRotY(reach * 0.18F + lift * 0.46F);
        m.rightArm.di$addRotZ(reach * 0.15F + lift * 0.58F + heaveRecoil * 0.10F);
        m.leftArm.di$addRotZ(-(reach * 0.15F + lift * 0.58F + heaveRecoil * 0.10F));

        m.rightArm2.di$addRotX(reach * -0.22F + lift * -1.82F + strain * 1.4F);
        m.leftArm2.di$addRotX(reach * -0.22F + lift * -1.82F - strain * 1.4F);
        m.rightArm2.di$addRotZ(reach * -0.34F + lift * -0.10F);
        m.leftArm2.di$addRotZ(reach * 0.34F + lift * 0.10F);
        m.rightArm2.di$addPosY(lift * 1.15F);
        m.rightArm2.di$addPosZ(lift * 1.35F);
        m.leftArm2.di$addPosY(lift * 1.15F);
        m.leftArm2.di$addPosZ(lift * 1.35F);

        m.head.di$addRotX(crouch * -0.20F - headBack * 0.62F + biteLunge * 0.44F
                + chewEnv * (0.07F - chewWave * 0.13F));
        m.head.di$addRotY(chewEnv * chewSway * 0.09F);
        m.head.di$addRotZ(jawOpen * 0.08F - biteLunge * 0.06F + chewEnv * chewSway * 0.07F);
        m.head.di$addPosY(-(headBack * 0.70F));

        m.jaw.di$addRotX(crouch * 0.12F + jawOpen * 1.06F + biteLunge * 0.08F
                + chewEnv * chewWave * 0.46F);
    }

    private static float smoothstep(float edge0, float edge1, float x) {
        float t = Mth.clamp((x - edge0) / (edge1 - edge0), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }
}
