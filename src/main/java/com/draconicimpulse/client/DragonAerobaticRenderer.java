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
import org.joml.Vector3f;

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

        float pivotY = -(float) DragonMath.SPINE_PIVOT_UP;
        float pivotZ = -0.10F;

        if (entity instanceof DragonFlightOrientationAccess orientation && orientation.draconicimpulse$isFreeFlightOrientationActive()) {
            float blend = orientation.draconicimpulse$getInterpolatedFreeFlightBlend(partialTickTime);
            pivotZ *= 1.0F - blend;
            Quaternionf inverse = DragonMath.computeBaseBodyQuaternion(entity, partialTickTime).rotateX(Mth.PI).conjugate();
            Vector3f pivot = inverse.transform(DragonMath.computeSpinePivotOffset(entity, partialTickTime));
            Quaternionf desired = DragonMath.computeDragonBodyQuaternion(entity, partialTickTime, 1.0F, 1.0F)
                    .rotateX(Mth.PI);
            matrixStackIn.translate(pivot.x(), pivot.y(), pivot.z() + pivotZ);
            matrixStackIn.mulPose(inverse.mul(desired).normalize());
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
