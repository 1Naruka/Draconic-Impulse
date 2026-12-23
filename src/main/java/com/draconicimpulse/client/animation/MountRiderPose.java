package com.draconicimpulse.client.animation;

import com.draconicimpulse.client.DragonClientEffects;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafDragon;
import com.draconicimpulse.entity.DragonBankingAccess;
import com.draconicimpulse.entity.DragonMomentumAccess;
import com.draconicimpulse.entity.DragonSeats;
import com.draconicimpulse.entity.HippocampusSwimAccess;
import com.draconicimpulse.entity.LightMountFlightAccess;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;

public final class MountRiderPose {
    private MountRiderPose() {
    }

    public static void resetExtraFields(HumanoidModel<?> model) {
        // HumanoidModel#setupAnim does not reset these 6 properties between entities or on dismount
        PartPose bodyInit = model.body.getInitialPose();
        model.body.z = bodyInit.z;
        model.body.zRot = bodyInit.zRot;

        PartPose headInit = model.head.getInitialPose();
        model.head.z = headInit.z;
        model.head.zRot = headInit.zRot;
        model.hat.copyFrom(model.head);

        model.rightLeg.x = model.rightLeg.getInitialPose().x;
        model.leftLeg.x = model.leftLeg.getInitialPose().x;
    }

    public static boolean apply(
            HumanoidModel<?> model,
            LivingEntity entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
        if (entity == null || !model.riding || DragonClientEffects.isRenderingScreen()) {
            return false;
        }
        // PlayerRenderer#renderHand invokes setupAnim with all-zero args for first-person arm rendering
        if (ageInTicks == 0.0F && limbSwing == 0.0F && limbSwingAmount == 0.0F
                && netHeadYaw == 0.0F && headPitch == 0.0F) {
            return false;
        }

        Entity vehicle = entity.getVehicle();
        if (vehicle == null) {
            return false;
        }

        float pt = Minecraft.getInstance().getPartialTick();
        float speed;
        float pitch;
        float bank;
        float straddleZ;
        float hipSpread;
        float legYaw = 0.22F;
        float baseLegPitch = -0.80F;

        TamableAnimal dragon = IafCompat.asDragon(vehicle);
        if (dragon != null) {
            if (DragonSeats.getSeatIndex(dragon, entity) < 0) {
                return false;
            }
            IafDragon dragonData = IafCompat.dragon(dragon);
            speed = 0.0F;
            pitch = 0.0F;
            bank = 0.0F;
            if (dragon instanceof DragonMomentumAccess mom) {
                float airSpeed = mom.draconicimpulse$getInterpolatedSpeedIntensity(pt);
                double horiz = mom.draconicimpulse$getRealHorizSpeed();
                double vert = mom.draconicimpulse$getRealVerticalSpeed();
                speed = Mth.clamp(Math.max(airSpeed, (float) horiz * 1.15F), 0.0F, 1.0F);
                if (dragonData.iaf$isFlying() || dragonData.iaf$isHovering() || !dragon.onGround()) {
                    pitch = Mth.clamp((float) (-Mth.atan2(vert, Math.max(0.20D, horiz)) / 0.85D), -1.0F, 1.0F);
                    if (mom.draconicimpulse$isDiving()) {
                        pitch = Math.max(pitch, 0.55F);
                    }
                }
            }
            if (dragon instanceof DragonBankingAccess banking) {
                bank = Mth.clamp(banking.draconicimpulse$getInterpolatedBankAngle(pt) / 38.0F, -1.0F, 1.0F);
            }
            float sizeT = Mth.clamp((dragonData.iaf$getAgeInDays() - 25.0F) / 75.0F, 0.0F, 1.0F);
            straddleZ = Mth.lerp(sizeT, 0.04F, 0.38F);
            hipSpread = Mth.lerp(sizeT, 0.0F, 0.44F);
            legYaw = Mth.lerp(sizeT, 0.08F, 0.24F);
            baseLegPitch = Mth.lerp(sizeT, -0.58F, -0.90F);
        } else if (IafCompat.isHippogryph(vehicle) || IafCompat.isAmphithere(vehicle)) {
            if (vehicle instanceof LightMountFlightAccess flight) {
                float horiz = flight.draconicimpulse$getHorizSpeed(pt);
                float dive = Mth.clamp(flight.draconicimpulse$getDiveFactor(pt), 0.0F, 1.0F);
                speed = Mth.clamp(Math.max(flight.draconicimpulse$getSpeedIntensity(pt), horiz * 1.35F), 0.0F, 1.0F);
                pitch = Mth.clamp(flight.draconicimpulse$getPitchAngle(pt) / 36.0F + dive * 0.35F, -1.0F, 1.0F);
                bank = Mth.clamp(flight.draconicimpulse$getBankAngle(pt) / 34.0F, -1.0F, 1.0F);
            } else {
                speed = 0.0F;
                pitch = 0.0F;
                bank = 0.0F;
            }
            boolean amph = IafCompat.isAmphithere(vehicle);
            straddleZ = amph ? 0.24F : 0.28F;
            hipSpread = amph ? 0.25F : 0.35F;
        } else if (IafCompat.isHippocampus(vehicle)) {
            if (vehicle instanceof HippocampusSwimAccess swim) {
                speed = Mth.clamp(swim.draconicimpulse$getSwimSpeed(pt), 0.0F, 1.0F);
                pitch = Mth.clamp(swim.draconicimpulse$getSwimPitch(pt) / 0.36F, -1.0F, 1.0F);
                bank = Mth.clamp(swim.draconicimpulse$getTurnBank(pt) / 0.34F, -1.0F, 1.0F);
            } else {
                speed = 0.0F;
                pitch = 0.0F;
                bank = 0.0F;
            }
            straddleZ = 0.28F;
            hipSpread = 0.35F;
        } else {
            return false;
        }

        float divePush = Math.max(0.0F, pitch);
        float climbPull = Math.max(0.0F, -pitch);
        float rideWave = Mth.sin(ageInTicks * (0.12F + speed * 0.10F)) * (0.018F + speed * 0.016F);

        float lean = Mth.clamp(0.22F + speed * 0.22F + divePush * 0.22F - climbPull * 0.08F + rideWave * 0.6F, 0.14F, 0.64F);

        float shoulderDz = -12.0F * Mth.sin(lean);
        float shoulderDy = 12.0F * (1.0F - Mth.cos(lean));

        model.body.xRot = lean;
        model.body.zRot = bank * 0.14F;
        model.body.y = shoulderDy;
        model.body.z = shoulderDz;

        model.head.y = shoulderDy;
        model.head.z = shoulderDz;
        model.head.zRot = -bank * 0.08F;
        model.hat.copyFrom(model.head);

        float legPitch = baseLegPitch - speed * 0.14F - divePush * 0.10F;
        model.rightLeg.x = model.rightLeg.getInitialPose().x - hipSpread;
        model.leftLeg.x = model.leftLeg.getInitialPose().x + hipSpread;
        model.rightLeg.y = 12.0F;
        model.leftLeg.y = 12.0F;
        model.rightLeg.z = 0.0F;
        model.leftLeg.z = 0.0F;
        model.rightLeg.xRot = legPitch;
        model.leftLeg.xRot = legPitch;
        model.rightLeg.yRot = legYaw;
        model.leftLeg.yRot = -legYaw;
        model.rightLeg.zRot = straddleZ + bank * 0.06F;
        model.leftLeg.zRot = -straddleZ + bank * 0.06F;

        model.rightArm.y += shoulderDy;
        model.rightArm.z += shoulderDz;
        model.leftArm.y += shoulderDy;
        model.leftArm.z += shoulderDz;

        boolean twoHanded = isTwoHandedPose(model.rightArmPose) || isTwoHandedPose(model.leftArmPose);
        HumanoidArm attackArm = entity.swingingArm == InteractionHand.MAIN_HAND
                ? entity.getMainArm()
                : entity.getMainArm().getOpposite();
        boolean usingItem = entity.isUsingItem();
        InteractionHand usedHand = entity.getUsedItemHand();

        boolean rightBusy = twoHanded
                || (model.attackTime > 0.0F && attackArm == HumanoidArm.RIGHT)
                || isArmPoseBusy(model.rightArmPose)
                || (usingItem && matchesArm(entity, usedHand, HumanoidArm.RIGHT));
        boolean leftBusy = twoHanded
                || (model.attackTime > 0.0F && attackArm == HumanoidArm.LEFT)
                || isArmPoseBusy(model.leftArmPose)
                || (usingItem && matchesArm(entity, usedHand, HumanoidArm.LEFT));

        float baseArmPitch = -0.86F - lean * 0.52F - speed * 0.16F - pitch * 0.16F + rideWave;
        float reinPull = bank * 0.18F;

        if (!rightBusy) {
            model.rightArm.xRot = baseArmPitch - reinPull;
            model.rightArm.yRot = -0.18F + bank * 0.08F;
            model.rightArm.zRot = 0.10F + bank * 0.08F;
        }
        if (!leftBusy) {
            model.leftArm.xRot = baseArmPitch + reinPull;
            model.leftArm.yRot = 0.18F + bank * 0.08F;
            model.leftArm.zRot = -0.10F + bank * 0.08F;
        }

        return true;
    }

    private static boolean isArmPoseBusy(HumanoidModel.ArmPose pose) {
        return pose != null && pose != HumanoidModel.ArmPose.EMPTY && pose != HumanoidModel.ArmPose.ITEM;
    }

    private static boolean isTwoHandedPose(HumanoidModel.ArmPose pose) {
        return pose == HumanoidModel.ArmPose.BOW_AND_ARROW
                || pose == HumanoidModel.ArmPose.CROSSBOW_CHARGE
                || pose == HumanoidModel.ArmPose.CROSSBOW_HOLD;
    }

    private static boolean matchesArm(LivingEntity entity, InteractionHand hand, HumanoidArm arm) {
        HumanoidArm handArm = hand == InteractionHand.MAIN_HAND
                ? entity.getMainArm()
                : entity.getMainArm().getOpposite();
        return handArm == arm;
    }
}
