package com.draconicimpulse.mixin.compat.iafce.client;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.client.animation.HippocampusAnimator;
import com.draconicimpulse.compat.iaf.ModelBoxAccess;

import com.iafenvoy.iceandfire.entity.EntityHippocampus;
import com.iafenvoy.iceandfire.render.model.ModelHippocampus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelHippocampus.class)
public abstract class CeModelHippocampusMixin {
    @Unique
    private HippocampusAnimator.Rig draconicimpulse$rig;

    // IaF:CE specialized model overrides retain their Yarn method name (setAngles) in Forge SRG jars
    @Inject(
            method = "setAngles(Lcom/iafenvoy/iceandfire/entity/EntityHippocampus;FFFFF)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void draconicimpulse$overrideHippocampusAnim(
            EntityHippocampus entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch,
            CallbackInfo ci
    ) {
        if (!DraconicImpulseConfig.isHippocampusAnimationOverhaulEnabled()) {
            return;
        }
        HippocampusAnimator.setupAnim(draconicimpulse$rig(), entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        ci.cancel();
    }

    @Unique
    private HippocampusAnimator.Rig draconicimpulse$rig() {
        if (this.draconicimpulse$rig == null) {
            ModelHippocampus m = (ModelHippocampus) (Object) this;
            this.draconicimpulse$rig = new HippocampusAnimator.Rig(
                    (ModelBoxAccess) (Object) m.Body, (ModelBoxAccess) (Object) m.Neck, (ModelBoxAccess) (Object) m.Head,
                    (ModelBoxAccess) (Object) m.Mane, (ModelBoxAccess) (Object) m.TopJaw, (ModelBoxAccess) (Object) m.BottomJaw,
                    (ModelBoxAccess) (Object) m.Tail_1, (ModelBoxAccess) (Object) m.Tail_2, (ModelBoxAccess) (Object) m.Tail_3,
                    (ModelBoxAccess) (Object) m.FlukeL, (ModelBoxAccess) (Object) m.FlukeR, (ModelBoxAccess) (Object) m.Fin,
                    (ModelBoxAccess) (Object) m.FrontThighL, (ModelBoxAccess) (Object) m.FrontThighR,
                    (ModelBoxAccess) (Object) m.FrontLegL, (ModelBoxAccess) (Object) m.FrontLegR,
                    (ModelBoxAccess) (Object) m.FrontFootL, (ModelBoxAccess) (Object) m.FrontFootR,
                    (ModelBoxAccess) (Object) m.FinL, (ModelBoxAccess) (Object) m.FinR,
                    (ModelBoxAccess) (Object) m.FinLBack, (ModelBoxAccess) (Object) m.FinRBack,
                    () -> m.young,
                    (e, ls, lsa, age, yaw, pitch, scale) -> m.animate((EntityHippocampus) e, ls, lsa, age, yaw, pitch, scale),
                    e -> {
                        EntityHippocampus h = (EntityHippocampus) e;
                        if (h.tail_buffer != null) {
                            h.tail_buffer.applyChainSwingBuffer(m.Tail_1, m.Tail_2, m.Tail_3);
                        }
                    }
            );
        }
        return this.draconicimpulse$rig;
    }
}
