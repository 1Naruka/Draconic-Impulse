package com.draconicimpulse.mixin.compat.iafce.client;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.client.animation.PixieAnimator;
import com.draconicimpulse.compat.iaf.ModelBoxAccess;

import com.iafenvoy.iceandfire.entity.EntityPixie;
import com.iafenvoy.iceandfire.render.model.ModelPixie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelPixie.class)
public abstract class CeModelPixieMixin {
    @Unique
    private PixieAnimator.Rig draconicimpulse$rig;

    // IaF:CE specialized model overrides retain their Yarn method name (setAngles) in Forge SRG jars
    @Inject(
            method = "setAngles(Lcom/iafenvoy/iceandfire/entity/EntityPixie;FFFFF)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void draconicimpulse$overridePixieAnim(
            EntityPixie entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch,
            CallbackInfo ci
    ) {
        if (!DraconicImpulseConfig.isPixieAnimationOverhaulEnabled()) {
            return;
        }
        PixieAnimator.setupAnim(draconicimpulse$rig(), entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        ci.cancel();
    }

    @Unique
    private PixieAnimator.Rig draconicimpulse$rig() {
        if (this.draconicimpulse$rig == null) {
            ModelPixie m = (ModelPixie) (Object) this;
            this.draconicimpulse$rig = new PixieAnimator.Rig(
                    (ModelBoxAccess) (Object) m.Body, (ModelBoxAccess) (Object) m.Head, (ModelBoxAccess) (Object) m.Dress,
                    (ModelBoxAccess) (Object) m.Left_Arm, (ModelBoxAccess) (Object) m.Right_Arm,
                    (ModelBoxAccess) (Object) m.Left_Leg, (ModelBoxAccess) (Object) m.Right_Leg,
                    (ModelBoxAccess) (Object) m.Left_Wing, (ModelBoxAccess) (Object) m.Left_Wing2,
                    (ModelBoxAccess) (Object) m.Right_Wing, (ModelBoxAccess) (Object) m.Right_Wing2,
                    m::resetToDefaultPose
            );
        }
        return this.draconicimpulse$rig;
    }
}
