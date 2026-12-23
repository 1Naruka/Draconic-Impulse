package com.draconicimpulse.mixin.client;

import com.draconicimpulse.client.animation.MountRiderPose;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;

@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin<T extends LivingEntity> {
    @Unique
    private boolean draconicimpulse$mountPosed;

    @Inject(
            method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            at = @At("TAIL")
    )
    private void draconicimpulse$applyMountRiderPose(
            T entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch,
            CallbackInfo ci
    ) {
        HumanoidModel<?> self = (HumanoidModel<?>) (Object) this;
        if (this.draconicimpulse$mountPosed) {
            MountRiderPose.resetExtraFields(self);
            this.draconicimpulse$mountPosed = false;
        }
        if (MountRiderPose.apply(self, entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch)) {
            this.draconicimpulse$mountPosed = true;
        }
    }
}
