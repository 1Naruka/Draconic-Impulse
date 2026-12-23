package com.draconicimpulse.client.animation;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.ModelBoxAccess;
import com.draconicimpulse.entity.PixieMotionAccess;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.TamableAnimal;

public final class PixieAnimator {
    public static final class Rig {
        public final ModelBoxAccess body, head, dress;
        public final ModelBoxAccess leftArm, rightArm, leftLeg, rightLeg;
        public final ModelBoxAccess leftWing, leftWing2, rightWing, rightWing2;
        public final Runnable resetToDefaultPose;

        public Rig(
                ModelBoxAccess body, ModelBoxAccess head, ModelBoxAccess dress,
                ModelBoxAccess leftArm, ModelBoxAccess rightArm,
                ModelBoxAccess leftLeg, ModelBoxAccess rightLeg,
                ModelBoxAccess leftWing, ModelBoxAccess leftWing2,
                ModelBoxAccess rightWing, ModelBoxAccess rightWing2,
                Runnable resetToDefaultPose
        ) {
            this.body = body;
            this.head = head;
            this.dress = dress;
            this.leftArm = leftArm;
            this.rightArm = rightArm;
            this.leftLeg = leftLeg;
            this.rightLeg = rightLeg;
            this.leftWing = leftWing;
            this.leftWing2 = leftWing2;
            this.rightWing = rightWing;
            this.rightWing2 = rightWing2;
            this.resetToDefaultPose = resetToDefaultPose;
        }
    }

    private PixieAnimator() {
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
        m.resetToDefaultPose.run();

        float partialTick = Minecraft.getInstance().getPartialTick();
        float phaseOff = (entity.getId() & 31) * 1.37F;
        boolean sitting = IafCompat.pixie(entity).iaf$isPixieSitting();
        boolean holdingItem = !entity.getItemInHand(InteractionHand.MAIN_HAND).isEmpty();

        if (sitting) {
            applySittingPose(m, ageInTicks, phaseOff, netHeadYaw, headPitch);
            return;
        }

        float leanPitch = Mth.clamp(limbSwingAmount * 0.45F, 0.0F, 0.45F);
        float leanRoll = 0.0F;
        float wingPhase = ageInTicks * 1.65F + phaseOff;
        float speed = Mth.clamp(limbSwingAmount, 0.0F, 1.0F);

        if (entity instanceof PixieMotionAccess access) {
            leanPitch = access.draconicimpulse$getLeanPitch(partialTick);
            leanRoll = access.draconicimpulse$getLeanRoll(partialTick);
            wingPhase = access.draconicimpulse$getWingPhase(partialTick) + phaseOff;
            speed = Mth.clamp(access.draconicimpulse$getFlightSpeed(partialTick), 0.0F, 1.0F);
        }

        float hoverBob = Mth.sin(ageInTicks * 0.14F + phaseOff) * 1.35F
                + Mth.sin(ageInTicks * 0.28F + phaseOff * 1.3F) * 0.20F;
        float hoverSway = Mth.sin(ageInTicks * 0.085F + phaseOff) * 0.32F;

        m.body.di$addPosY(hoverBob);
        m.body.di$addPosX(hoverSway);

        float bodyPitch = 0.08F + leanPitch + (holdingItem ? 0.14F : 0.0F)
                + Mth.cos(ageInTicks * 0.14F + phaseOff) * 0.045F;
        m.body.di$addRotX(bodyPitch);
        m.body.di$addRotZ(leanRoll);

        m.head.di$addRotX(headPitch * Mth.DEG_TO_RAD - bodyPitch * 0.72F);
        m.head.di$addRotY(netHeadYaw * Mth.DEG_TO_RAD);
        m.head.di$addRotZ(-(leanRoll * 0.45F));

        float legTrail = 0.20F + bodyPitch * 0.62F;
        float legFlutter = Mth.sin(ageInTicks * 0.17F + phaseOff) * 0.11F;
        m.leftLeg.di$addRotX(legTrail + legFlutter);
        m.rightLeg.di$addRotX(legTrail - legFlutter);
        m.leftLeg.di$addRotZ(-(0.05F + speed * 0.04F));
        m.rightLeg.di$addRotZ(0.05F + speed * 0.04F);

        m.dress.di$addRotX(0.08F + bodyPitch * 0.52F
                + Mth.sin(ageInTicks * 0.22F + phaseOff) * (0.045F + 0.04F * speed));

        if (holdingItem) {
            m.leftArm.di$addRotX(-0.62F);
            m.rightArm.di$addRotX(-0.62F);
            m.leftArm.di$addRotZ(0.10F);
            m.rightArm.di$addRotZ(-0.10F);
        } else {
            float armDrift = Mth.sin(ageInTicks * 0.14F + phaseOff - 0.5F) * 0.10F;
            m.leftArm.di$addRotX(0.12F + bodyPitch * 0.35F + armDrift);
            m.rightArm.di$addRotX(0.12F + bodyPitch * 0.35F - armDrift);
            m.leftArm.di$addRotZ(-(0.08F + speed * 0.08F));
            m.rightArm.di$addRotZ(0.08F + speed * 0.08F);
        }

        float foreBeat = Mth.sin(wingPhase);
        float foreFeather = Mth.cos(wingPhase);
        float foreAmp = 0.72F + 0.12F * speed;
        m.leftWing.di$addRotY(foreBeat * foreAmp);
        m.rightWing.di$addRotY(-(foreBeat * foreAmp));
        m.leftWing.di$addRotZ(foreFeather * 0.24F);
        m.rightWing.di$addRotZ(-(foreFeather * 0.24F));
        m.leftWing.di$addRotX(foreBeat * 0.13F);
        m.rightWing.di$addRotX(foreBeat * 0.13F);

        float hindBeat = Mth.sin(wingPhase - 0.55F);
        float hindFeather = Mth.cos(wingPhase - 0.55F);
        float hindAmp = 0.62F + 0.10F * speed;
        m.leftWing2.di$addRotY(hindBeat * hindAmp);
        m.rightWing2.di$addRotY(-(hindBeat * hindAmp));
        m.leftWing2.di$addRotZ(hindFeather * 0.19F);
        m.rightWing2.di$addRotZ(-(hindFeather * 0.19F));
        m.leftWing2.di$addRotX(hindBeat * 0.09F);
        m.rightWing2.di$addRotX(hindBeat * 0.09F);
    }

    private static void applySittingPose(Rig m, float ageInTicks, float phaseOff, float netHeadYaw, float headPitch) {
        m.head.di$addRotX(headPitch * Mth.DEG_TO_RAD);
        m.head.di$addRotY(netHeadYaw * Mth.DEG_TO_RAD);

        m.rightArm.di$addRotX(-(float) (Math.PI / 5.0D));
        m.leftArm.di$addRotX(-(float) (Math.PI / 5.0D));
        m.rightLeg.di$setRotX(-1.4137167F);
        m.rightLeg.di$setRotY((float) (Math.PI / 10.0D));
        m.rightLeg.di$setRotZ(0.07853982F);
        m.leftLeg.di$setRotX(-1.4137167F);
        m.leftLeg.di$setRotY(-(float) (Math.PI / 10.0D));
        m.leftLeg.di$setRotZ(-0.07853982F);
        m.dress.di$addRotX(-(50.0F * Mth.DEG_TO_RAD));
        m.dress.di$addPosZ(0.25F);
        m.dress.di$addPosY(0.35F);

        float restFlutter = Mth.sin(ageInTicks * 0.08F + phaseOff) * 0.04F;
        m.leftWing.di$setRotZ(-28.0F * Mth.DEG_TO_RAD + restFlutter);
        m.rightWing.di$setRotZ(28.0F * Mth.DEG_TO_RAD - restFlutter);
        m.leftWing2.di$setRotZ(-8.0F * Mth.DEG_TO_RAD + restFlutter * 0.7F);
        m.rightWing2.di$setRotZ(8.0F * Mth.DEG_TO_RAD - restFlutter * 0.7F);
    }
}
