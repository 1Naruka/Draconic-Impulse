package com.draconicimpulse.client;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafDragon;
import com.draconicimpulse.entity.DragonBankingAccess;
import com.draconicimpulse.entity.DragonDeathCrashAccess;
import com.draconicimpulse.entity.DragonFlightOrientationAccess;
import com.draconicimpulse.entity.DragonMath;
import com.draconicimpulse.entity.DragonRollAccess;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.joml.Quaternionf;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.TamableAnimal;

public final class DragonAerobaticRenderer {
    private DragonAerobaticRenderer() {
    }

    public static void applyAerobaticRotations(TamableAnimal entity, PoseStack matrixStackIn, float partialTickTime) {
        if (entity == null || !IafCompat.isDragon(entity) || DragonClientEffects.isRenderingScreen()) {
            return;
        }
        IafDragon dragon = IafCompat.dragon(entity);
        if (dragon.iaf$isModelDead()) {
            if (entity instanceof DragonDeathCrashAccess crash && crash.draconicimpulse$isFallingCrash()) {
                float pitch = crash.draconicimpulse$getCrashPitchDeg(partialTickTime);
                float roll = crash.draconicimpulse$getCrashRollDeg(partialTickTime);
                matrixStackIn.translate(0.0F, -0.73F, -0.10F);
                matrixStackIn.mulPose(Axis.XP.rotationDegrees(pitch));
                matrixStackIn.mulPose(Axis.ZP.rotationDegrees(roll));
                matrixStackIn.translate(0.0F, 0.73F, 0.10F);
            }
            return;
        }

        boolean hasFreeFlight = entity instanceof DragonFlightOrientationAccess orientation
                && orientation.draconicimpulse$isFreeFlightOrientationActive()
                && orientation.draconicimpulse$getInterpolatedFreeFlightBlend(partialTickTime) > 0.002F;

        float pivotY = -0.73F;
        float pivotZ = -0.10F;

        if (hasFreeFlight) {
            float bodyYaw = Mth.rotLerp(partialTickTime, entity.yBodyRotO, entity.yBodyRot);
            float dragonPitch = Mth.lerp(partialTickTime, dragon.iaf$getPrevDragonPitch(), dragon.iaf$getDragonPitch());
            Quaternionf existing = new Quaternionf()
                    .rotationY(-bodyYaw * Mth.DEG_TO_RAD)
                    .rotateX(Mth.PI)
                    .rotateX(dragonPitch * Mth.DEG_TO_RAD);
            Quaternionf desired = DragonMath.computeDragonBodyQuaternion(entity, partialTickTime, 1.0F, 1.0F)
                    .rotateX(Mth.PI);
            Quaternionf delta = existing.conjugate().mul(desired).normalize();
            matrixStackIn.translate(0.0F, pivotY, pivotZ);
            matrixStackIn.mulPose(delta);
            matrixStackIn.translate(0.0F, -pivotY, -pivotZ);
            return;
        }

        float totalRoll = 0.0F;
        if (entity instanceof DragonBankingAccess banking) {
            totalRoll += banking.draconicimpulse$getInterpolatedBankAngle(partialTickTime);
        }
        if (entity instanceof DragonRollAccess roll) {
            totalRoll += roll.draconicimpulse$getInterpolatedRollAngle(partialTickTime);
        }
        if (Math.abs(totalRoll) > 0.001F) {
            matrixStackIn.translate(0.0F, pivotY, pivotZ);
            matrixStackIn.mulPose(Axis.ZP.rotationDegrees(-totalRoll));
            matrixStackIn.translate(0.0F, -pivotY, -pivotZ);
        }
    }
}
