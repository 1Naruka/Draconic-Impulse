package com.draconicimpulse.mixin.compat.iaf.client;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.client.animation.HippogryphAnimator;
import com.draconicimpulse.compat.iaf.ModelBoxAccess;

import com.github.alexthe666.iceandfire.client.model.ModelHippogryph;
import com.github.alexthe666.iceandfire.entity.EntityHippogryph;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelHippogryph.class)
public abstract class ModelHippogryphMixin {
    @Unique
    private HippogryphAnimator.Rig draconicimpulse$rig;

    @Inject(
            method = "setupAnim(Lcom/github/alexthe666/iceandfire/entity/EntityHippogryph;FFFFF)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void draconicimpulse$overrideHippogryphAnim(
            EntityHippogryph entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch,
            CallbackInfo ci
    ) {
        if (!DraconicImpulseConfig.isHippogryphAnimationOverhaulEnabled()) {
            return;
        }
        HippogryphAnimator.setupAnim(draconicimpulse$rig(), entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        ci.cancel();
    }

    @Unique
    private HippogryphAnimator.Rig draconicimpulse$rig() {
        if (this.draconicimpulse$rig == null) {
            ModelHippogryph m = (ModelHippogryph) (Object) this;
            this.draconicimpulse$rig = new HippogryphAnimator.Rig(
                    (ModelBoxAccess) (Object) m.Body, (ModelBoxAccess) (Object) m.Neck, (ModelBoxAccess) (Object) m.Neck2,
                    (ModelBoxAccess) (Object) m.Head, (ModelBoxAccess) (Object) m.HeadPivot,
                    (ModelBoxAccess) (Object) m.Beak, (ModelBoxAccess) (Object) m.Quill_L, (ModelBoxAccess) (Object) m.Quill_R,
                    (ModelBoxAccess) (Object) m.Tail1, (ModelBoxAccess) (Object) m.Tail2, (ModelBoxAccess) (Object) m.Tail3,
                    (ModelBoxAccess) (Object) m.WingL, (ModelBoxAccess) (Object) m.WingL2, (ModelBoxAccess) (Object) m.WingL3,
                    (ModelBoxAccess) (Object) m.WingR, (ModelBoxAccess) (Object) m.WingR2, (ModelBoxAccess) (Object) m.WingR3,
                    (ModelBoxAccess) (Object) m.FingerL1, (ModelBoxAccess) (Object) m.FingerL2,
                    (ModelBoxAccess) (Object) m.FingerL3, (ModelBoxAccess) (Object) m.FingerL4,
                    (ModelBoxAccess) (Object) m.FingerR1, (ModelBoxAccess) (Object) m.FingerR2,
                    (ModelBoxAccess) (Object) m.FingerR3, (ModelBoxAccess) (Object) m.FingerR4,
                    (ModelBoxAccess) (Object) m.BackLegR1, (ModelBoxAccess) (Object) m.BackLegR1_1,
                    (ModelBoxAccess) (Object) m.BackLegR2, (ModelBoxAccess) (Object) m.BackLegR2_1,
                    (ModelBoxAccess) (Object) m.ToeR1, (ModelBoxAccess) (Object) m.ToeR1_1,
                    (ModelBoxAccess) (Object) m.ToeR2, (ModelBoxAccess) (Object) m.ToeR2_1,
                    (ModelBoxAccess) (Object) m.ToeR3, (ModelBoxAccess) (Object) m.ToeR3_1,
                    (ModelBoxAccess) (Object) m.ToeL4, (ModelBoxAccess) (Object) m.ToeL4_1,
                    (ModelBoxAccess) (Object) m.HindThighL, (ModelBoxAccess) (Object) m.HindThighR,
                    (ModelBoxAccess) (Object) m.HindLegL, (ModelBoxAccess) (Object) m.HindLegR,
                    (ModelBoxAccess) (Object) m.HindFootL, (ModelBoxAccess) (Object) m.HindFootR,
                    () -> m.young,
                    (e, ls, lsa, age, yaw, pitch, scale) -> m.animate((EntityHippogryph) e, ls, lsa, age, yaw, pitch, scale)
            );
        }
        return this.draconicimpulse$rig;
    }
}
