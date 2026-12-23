package com.draconicimpulse.mixin.compat.iaf.client;

import com.draconicimpulse.client.animation.TrollAttackAnimator;
import com.draconicimpulse.compat.iaf.ModelBoxAccess;

import com.github.alexthe666.citadel.animation.Animation;
import com.github.alexthe666.iceandfire.client.model.ModelTroll;
import com.github.alexthe666.iceandfire.entity.EntityTroll;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

@Mixin(ModelTroll.class)
public abstract class ModelTrollMixin {
    @Unique
    private TrollAttackAnimator.Rig draconicimpulse$rig;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V", at = @At("TAIL"))
    private void draconicimpulse$trollAttackAnim(
            Entity entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch,
            CallbackInfo ci
    ) {
        if (!(entity instanceof EntityTroll troll)) {
            return;
        }
        Animation anim = troll.getAnimation();
        if (anim == EntityTroll.ANIMATION_STRIKE_VERTICAL) {
            TrollAttackAnimator.applyVertical(draconicimpulse$rig(), troll.getAnimationTick() + Minecraft.getInstance().getPartialTick());
        } else if (anim == EntityTroll.ANIMATION_STRIKE_HORIZONTAL) {
            TrollAttackAnimator.applyHorizontal(draconicimpulse$rig(), troll.getAnimationTick() + Minecraft.getInstance().getPartialTick());
        }
    }

    @Unique
    private TrollAttackAnimator.Rig draconicimpulse$rig() {
        if (this.draconicimpulse$rig == null) {
            ModelTroll m = (ModelTroll) (Object) this;
            this.draconicimpulse$rig = new TrollAttackAnimator.Rig(
                    (ModelBoxAccess) (Object) m.body,
                    (ModelBoxAccess) (Object) m.upperBody,
                    (ModelBoxAccess) (Object) m.head,
                    (ModelBoxAccess) (Object) m.jaw,
                    (ModelBoxAccess) (Object) m.leftarm,
                    (ModelBoxAccess) (Object) m.leftarm2,
                    (ModelBoxAccess) (Object) m.rightarm,
                    (ModelBoxAccess) (Object) m.rightarm2,
                    (ModelBoxAccess) (Object) m.leftleg,
                    (ModelBoxAccess) (Object) m.leftleg2,
                    (ModelBoxAccess) (Object) m.rightleg,
                    (ModelBoxAccess) (Object) m.rightleg2,
                    (ModelBoxAccess) (Object) m.log1
            );
        }
        return this.draconicimpulse$rig;
    }
}
