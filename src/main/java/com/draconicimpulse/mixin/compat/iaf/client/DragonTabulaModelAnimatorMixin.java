package com.draconicimpulse.mixin.compat.iaf.client;

import com.draconicimpulse.client.animation.DragonProceduralAnimator;
import com.draconicimpulse.compat.iaf.DragonPoseKind;
import com.draconicimpulse.compat.iaf.TabulaModelAccess;

import com.github.alexthe666.citadel.client.model.TabulaModel;
import com.github.alexthe666.iceandfire.client.model.animator.DragonTabulaModelAnimator;
import com.github.alexthe666.iceandfire.client.model.util.EnumDragonPoses;
import com.github.alexthe666.iceandfire.entity.EntityDragonBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;

@Mixin(DragonTabulaModelAnimator.class)
public abstract class DragonTabulaModelAnimatorMixin<T extends EntityDragonBase> {
    @Shadow(remap = false)
    protected abstract TabulaModel getModel(EnumDragonPoses pose);

    @Redirect(
            method = "setRotationAngles(Lcom/github/alexthe666/citadel/client/model/TabulaModel;Lcom/github/alexthe666/iceandfire/entity/EntityDragonBase;FFFFFF)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/Minecraft;getFrameTime()F",
                    remap = true
            ),
            require = 0,
            remap = false
    )
    private float draconicimpulse$fixPauseJitterInSetRotationAngles(Minecraft mc) {
        return mc.getPartialTick();
    }

    @Redirect(
            method = "setRotationsLoopDeath(Lcom/github/alexthe666/citadel/client/model/TabulaModel;Lcom/github/alexthe666/iceandfire/entity/EntityDragonBase;FZLcom/github/alexthe666/citadel/client/model/TabulaModel;Lcom/github/alexthe666/citadel/client/model/TabulaModel;FFLcom/github/alexthe666/citadel/client/model/AdvancedModelBox;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/Minecraft;getFrameTime()F",
                    remap = true
            ),
            require = 0,
            remap = false
    )
    private float draconicimpulse$fixPauseJitterInDeathLoop(Minecraft mc) {
        return mc.getPartialTick();
    }

    @Inject(
            method = "setRotationAngles(Lcom/github/alexthe666/citadel/client/model/TabulaModel;Lcom/github/alexthe666/iceandfire/entity/EntityDragonBase;FFFFFF)V",
            at = @At("TAIL"),
            remap = false
    )
    private void draconicimpulse$applyProceduralFlightAndBreathAnimations(
            TabulaModel model,
            T entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch,
            float scale,
            CallbackInfo ci
    ) {
        DragonProceduralAnimator.apply((TabulaModelAccess) (Object) model, entity, this::draconicimpulse$getPose, ageInTicks);
    }

    @Unique
    private TabulaModelAccess draconicimpulse$getPose(DragonPoseKind pose) {
        EnumDragonPoses target = switch (pose) {
            case GROUND -> EnumDragonPoses.GROUND_POSE;
            case SITTING -> EnumDragonPoses.SITTING_POSE;
            case FLYING -> EnumDragonPoses.FLYING_POSE;
            case DIVING -> EnumDragonPoses.DIVING_POSE;
        };
        return (TabulaModelAccess) (Object) this.getModel(target);
    }
}
