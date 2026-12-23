package com.draconicimpulse.mixin.compat.iaf.client;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.client.animation.CyclopsAnimator;
import com.draconicimpulse.compat.iaf.ModelBoxAccess;

import com.github.alexthe666.iceandfire.client.model.ModelCyclops;
import com.github.alexthe666.iceandfire.entity.EntityCyclops;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelCyclops.class)
public abstract class ModelCyclopsMixin {
    @Unique
    private CyclopsAnimator.Rig draconicimpulse$rig;

    @Inject(
            method = "setupAnim(Lcom/github/alexthe666/iceandfire/entity/EntityCyclops;FFFFF)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void draconicimpulse$overrideCyclopsAnim(
            EntityCyclops entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch,
            CallbackInfo ci
    ) {
        if (!DraconicImpulseConfig.isCyclopsAnimationOverhaulEnabled()) {
            return;
        }
        CyclopsAnimator.setupAnim(draconicimpulse$rig(), entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        ci.cancel();
    }

    @Unique
    private CyclopsAnimator.Rig draconicimpulse$rig() {
        if (this.draconicimpulse$rig == null) {
            ModelCyclops m = (ModelCyclops) (Object) this;
            this.draconicimpulse$rig = new CyclopsAnimator.Rig(
                    (ModelBoxAccess) (Object) m.body, (ModelBoxAccess) (Object) m.UpperBody, (ModelBoxAccess) (Object) m.Belly,
                    (ModelBoxAccess) (Object) m.Head, (ModelBoxAccess) (Object) m.Jaw,
                    (ModelBoxAccess) (Object) m.Loin, (ModelBoxAccess) (Object) m.LoinBack,
                    (ModelBoxAccess) (Object) m.leftarm, (ModelBoxAccess) (Object) m.leftarm2,
                    (ModelBoxAccess) (Object) m.rightarm, (ModelBoxAccess) (Object) m.rightarm2,
                    (ModelBoxAccess) (Object) m.leftleg, (ModelBoxAccess) (Object) m.leftleg2,
                    (ModelBoxAccess) (Object) m.rightleg, (ModelBoxAccess) (Object) m.rightleg2,
                    m::resetToDefaultPose,
                    (e, ls, lsa, age, yaw, pitch) -> m.animate((EntityCyclops) e, ls, lsa, age, yaw, pitch)
            );
        }
        return this.draconicimpulse$rig;
    }
}
