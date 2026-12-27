package com.draconicimpulse.client.animation;

import com.draconicimpulse.compat.iaf.ModelBoxAccess;
import com.draconicimpulse.entity.DragonMath;

import net.minecraft.util.Mth;

public final class TrollAttackAnimator {
    public static final class Rig {
        public final ModelBoxAccess body, upperBody, head, jaw;
        public final ModelBoxAccess leftArm, leftArm2, rightArm, rightArm2;
        public final ModelBoxAccess leftLeg, leftLeg2, rightLeg, rightLeg2;
        public final ModelBoxAccess weapon;

        public Rig(
                ModelBoxAccess body, ModelBoxAccess upperBody, ModelBoxAccess head, ModelBoxAccess jaw,
                ModelBoxAccess leftArm, ModelBoxAccess leftArm2, ModelBoxAccess rightArm, ModelBoxAccess rightArm2,
                ModelBoxAccess leftLeg, ModelBoxAccess leftLeg2, ModelBoxAccess rightLeg, ModelBoxAccess rightLeg2,
                ModelBoxAccess weapon
        ) {
            this.body = body;
            this.upperBody = upperBody;
            this.head = head;
            this.jaw = jaw;
            this.leftArm = leftArm;
            this.leftArm2 = leftArm2;
            this.rightArm = rightArm;
            this.rightArm2 = rightArm2;
            this.leftLeg = leftLeg;
            this.leftLeg2 = leftLeg2;
            this.rightLeg = rightLeg;
            this.rightLeg2 = rightLeg2;
            this.weapon = weapon;
        }
    }

    private TrollAttackAnimator() {
    }

    public static void applyVertical(Rig m, float animTime) {
        float t = Mth.clamp(animTime, 0.0F, 20.0F);
        if (t <= 0.001F || t >= 19.999F) {
            return;
        }

        float windup = DragonMath.smoothstep(0.0F, 6.2F, t) * (1.0F - DragonMath.smoothstep(6.8F, 9.5F, t));
        float drop = DragonMath.smoothstep(7.2F, 12.0F, t);
        float recovery = 1.0F - DragonMath.smoothstep(13.0F, 19.6F, t);
        float slam = drop * drop * drop * recovery;
        float crouch = DragonMath.smoothstep(10.5F, 12.2F, t) * (1.0F - DragonMath.smoothstep(13.5F, 19.2F, t));

        float vib = 0.0F;
        if (t > 11.8F) {
            float dt = t - 11.8F;
            vib = Mth.sin(dt * 3.2F) * (float) Math.exp(-dt * 0.75F) * (1.0F - DragonMath.smoothstep(15.5F, 18.0F, t));
        }

        m.body.di$addPosY(-0.85F * windup + 2.1F * crouch + 0.35F * vib);
        m.body.di$addPosZ(-0.9F * slam);
        m.body.di$addRotX(-0.06F * windup + 0.12F * slam + 0.03F * vib);

        m.upperBody.di$addRotX(-0.22F * windup + 0.34F * slam + 0.045F * vib);
        m.head.di$addRotX(-0.16F * windup + 0.18F * slam + 0.03F * vib);
        m.jaw.di$addRotX(0.18F * windup + 0.10F * slam + 0.05F * Math.abs(vib));

        m.rightArm.di$addRotX(-0.24F * windup + 0.28F * slam - 0.06F * vib);
        m.rightArm.di$addRotZ(0.08F * windup);
        m.rightArm2.di$addRotX(-0.14F * windup + 0.14F * slam - 0.05F * vib);

        m.leftArm.di$addRotX(-0.20F * windup + 0.22F * slam);
        m.leftArm.di$addRotZ(-0.08F * windup);

        m.weapon.di$addRotX(-0.22F * windup + 0.26F * slam - 0.10F * vib);

        float legBend = 0.06F * windup - 0.24F * crouch;
        float kneeBend = 0.38F * crouch;
        m.leftLeg.di$addRotX(legBend);
        m.rightLeg.di$addRotX(legBend);
        m.leftLeg2.di$addRotX(kneeBend);
        m.rightLeg2.di$addRotX(kneeBend);
    }

    public static void applyHorizontal(Rig m, float animTime) {
        float t = Mth.clamp(animTime, 0.0F, 20.0F);
        if (t <= 0.001F || t >= 19.999F) {
            return;
        }

        float coil = DragonMath.smoothstep(0.0F, 8.8F, t) * (1.0F - DragonMath.smoothstep(9.5F, 12.2F, t));
        float drive = DragonMath.smoothstep(9.6F, 14.6F, t);
        float sweep = drive * drive * (1.0F - DragonMath.smoothstep(14.8F, 19.7F, t));
        float apex = Mth.sin(Mth.clamp((t - 10.5F) / 6.0F, 0.0F, 1.0F) * Mth.PI);

        m.body.di$addPosY(0.65F * coil + 1.15F * apex);
        m.body.di$addPosZ(-1.0F * apex);
        m.body.di$addRotX(0.10F * apex);
        m.body.di$addRotY(0.18F * coil - 0.30F * sweep);
        m.body.di$addRotZ(0.07F * coil - 0.08F * sweep);

        m.upperBody.di$addRotX(-0.08F * coil + 0.18F * apex);
        m.upperBody.di$addRotY(0.30F * coil - 0.42F * sweep);
        m.upperBody.di$addRotZ(0.08F * coil - 0.09F * sweep);

        m.head.di$addRotX(-0.08F * apex);
        m.head.di$addRotY(-0.28F * coil + 0.32F * sweep);
        m.jaw.di$addRotX(0.16F * apex);

        m.rightArm.di$addRotX(0.10F * coil - 0.18F * sweep);
        m.rightArm.di$addRotY(0.24F * coil - 0.34F * sweep);
        m.rightArm.di$addRotZ(0.16F * coil - 0.14F * sweep);

        m.rightArm2.di$addRotX(0.10F * sweep);
        m.rightArm2.di$addRotY(0.14F * coil - 0.18F * sweep);

        m.leftArm.di$addRotX(-0.16F * coil + 0.24F * sweep);
        m.leftArm.di$addRotY(0.12F * coil);
        m.leftArm.di$addRotZ(-0.12F * sweep);

        m.weapon.di$addRotX(0.22F * sweep);
        m.weapon.di$addRotY(0.18F * coil - 0.20F * sweep);
        m.weapon.di$addRotZ(0.12F * coil);

        m.leftLeg.di$addRotX(-0.06F * coil - 0.18F * apex);
        m.leftLeg2.di$addRotX(0.10F * coil + 0.26F * apex);
        m.rightLeg.di$addRotX(-0.10F * coil - 0.10F * apex);
        m.rightLeg2.di$addRotX(0.16F * coil + 0.16F * apex);
    }
}
