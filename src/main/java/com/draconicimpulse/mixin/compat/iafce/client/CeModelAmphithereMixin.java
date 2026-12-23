package com.draconicimpulse.mixin.compat.iafce.client;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.client.animation.AmphithereAnimator;
import com.draconicimpulse.compat.iaf.ModelBoxAccess;

import com.iafenvoy.iceandfire.entity.EntityAmphithere;
import com.iafenvoy.iceandfire.render.model.ModelAmphithere;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelAmphithere.class)
public abstract class CeModelAmphithereMixin {
    @Unique
    private AmphithereAnimator.Rig draconicimpulse$rig;

    // IaF:CE specialized model overrides retain their Yarn method name (setAngles) in Forge SRG jars
    @Inject(
            method = "setAngles(Lcom/iafenvoy/iceandfire/entity/EntityAmphithere;FFFFF)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void draconicimpulse$overrideAmphithereAnim(
            EntityAmphithere entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch,
            CallbackInfo ci
    ) {
        if (!DraconicImpulseConfig.isAmphithereAnimationOverhaulEnabled()) {
            return;
        }
        AmphithereAnimator.setupAnim(draconicimpulse$rig(), entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        ci.cancel();
    }

    @Unique
    private AmphithereAnimator.Rig draconicimpulse$rig() {
        if (this.draconicimpulse$rig == null) {
            ModelAmphithere m = (ModelAmphithere) (Object) this;
            this.draconicimpulse$rig = new AmphithereAnimator.Rig(
                    (ModelBoxAccess) (Object) m.BodyUpper, (ModelBoxAccess) (Object) m.BodyLower,
                    (ModelBoxAccess) (Object) m.Head, (ModelBoxAccess) (Object) m.HeadFront, (ModelBoxAccess) (Object) m.Jaw,
                    (ModelBoxAccess) (Object) m.Neck1, (ModelBoxAccess) (Object) m.Neck2, (ModelBoxAccess) (Object) m.Neck3,
                    (ModelBoxAccess) (Object) m.Tail1, (ModelBoxAccess) (Object) m.Tail2, (ModelBoxAccess) (Object) m.Tail3,
                    (ModelBoxAccess) (Object) m.Tail4, (ModelBoxAccess) (Object) m.Club,
                    (ModelBoxAccess) (Object) m.TailL1, (ModelBoxAccess) (Object) m.TailL2,
                    (ModelBoxAccess) (Object) m.TailR1, (ModelBoxAccess) (Object) m.TailR2,
                    (ModelBoxAccess) (Object) m.WingL, (ModelBoxAccess) (Object) m.WingL2, (ModelBoxAccess) (Object) m.WingL3,
                    (ModelBoxAccess) (Object) m.WingR, (ModelBoxAccess) (Object) m.WingR2, (ModelBoxAccess) (Object) m.WingR3,
                    (ModelBoxAccess) (Object) m.FingerL1, (ModelBoxAccess) (Object) m.FingerL2,
                    (ModelBoxAccess) (Object) m.FingerL3, (ModelBoxAccess) (Object) m.FingerL4,
                    (ModelBoxAccess) (Object) m.FingerR1, (ModelBoxAccess) (Object) m.FingerR2,
                    (ModelBoxAccess) (Object) m.FingerR3, (ModelBoxAccess) (Object) m.FingerR4,
                    () -> m.young,
                    m::resetToDefaultPose,
                    (e, ls, lsa, age, yaw, pitch, scale) -> m.animate((EntityAmphithere) e, ls, lsa, age, yaw, pitch, scale)
            );
        }
        return this.draconicimpulse$rig;
    }
}
