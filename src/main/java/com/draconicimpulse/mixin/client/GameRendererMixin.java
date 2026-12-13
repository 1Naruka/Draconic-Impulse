package com.draconicimpulse.mixin.client;

import com.draconicimpulse.client.DragonCameraAccess;
import com.draconicimpulse.client.SirenAtmosphereClient;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.TamableAnimal;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    @Final
    private Camera mainCamera;

    @Inject(method = "bobView(Lcom/mojang/blaze3d/vertex/PoseStack;F)V", at = @At("HEAD"), cancellable = true)
    private void draconicimpulse$skipBobViewOnDragon(PoseStack poseStack, float partialTicks, CallbackInfo ci) {
        if (this.minecraft.player != null
                && IafCompat.asDragonObj(this.minecraft.player.getVehicle()) instanceof TamableAnimal dragon
                && !IafCompat.dragon(dragon).iaf$isModelDead()) {
            ci.cancel();
        }
    }

    @Inject(method = "loadEffect(Lnet/minecraft/resources/ResourceLocation;)V", at = @At("HEAD"), cancellable = true)
    private void draconicimpulse$skipIafSirenPostShader(ResourceLocation effect, CallbackInfo ci) {
        if (SirenAtmosphereClient.isIafSirenShader(effect)) {
            ci.cancel();
        }
    }

    @Redirect(
            method = "renderLevel(FJLcom/mojang/blaze3d/vertex/PoseStack;)V",
            slice = @Slice(
                    from = @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/Camera;setup(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/world/entity/Entity;ZZF)V"
                    ),
                    to = @At(
                            value = "INVOKE",
                            target = "Lcom/mojang/blaze3d/systems/RenderSystem;setInverseViewRotationMatrix(Lorg/joml/Matrix3f;)V"
                    )
            ),
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionf;)V",
                    ordinal = 0
            )
    )
    private void draconicimpulse$applyQuaternionViewRotation0(PoseStack poseStack, Quaternionf quaternion) {
        if (this.mainCamera instanceof DragonCameraAccess camAccess && camAccess.draconicimpulse$isUsingQuaternionCamera()) {
            Quaternionf viewQuat = new Quaternionf()
                    .rotationY(Mth.PI)
                    .mul(new Quaternionf(this.mainCamera.rotation()).conjugate());
            poseStack.mulPose(viewQuat);
        } else {
            poseStack.mulPose(quaternion);
        }
    }

    @Redirect(
            method = "renderLevel(FJLcom/mojang/blaze3d/vertex/PoseStack;)V",
            slice = @Slice(
                    from = @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/Camera;setup(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/world/entity/Entity;ZZF)V"
                    ),
                    to = @At(
                            value = "INVOKE",
                            target = "Lcom/mojang/blaze3d/systems/RenderSystem;setInverseViewRotationMatrix(Lorg/joml/Matrix3f;)V"
                    )
            ),
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionf;)V",
                    ordinal = 1
            )
    )
    private void draconicimpulse$skipEulerPitchWhenQuaternionActive(PoseStack poseStack, Quaternionf quaternion) {
        if (this.mainCamera instanceof DragonCameraAccess camAccess && camAccess.draconicimpulse$isUsingQuaternionCamera()) {
            return;
        }
        poseStack.mulPose(quaternion);
    }

    @Redirect(
            method = "renderLevel(FJLcom/mojang/blaze3d/vertex/PoseStack;)V",
            slice = @Slice(
                    from = @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/Camera;setup(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/world/entity/Entity;ZZF)V"
                    ),
                    to = @At(
                            value = "INVOKE",
                            target = "Lcom/mojang/blaze3d/systems/RenderSystem;setInverseViewRotationMatrix(Lorg/joml/Matrix3f;)V"
                    )
            ),
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionf;)V",
                    ordinal = 2
            )
    )
    private void draconicimpulse$skipEulerYawWhenQuaternionActive(PoseStack poseStack, Quaternionf quaternion) {
        if (this.mainCamera instanceof DragonCameraAccess camAccess && camAccess.draconicimpulse$isUsingQuaternionCamera()) {
            return;
        }
        poseStack.mulPose(quaternion);
    }
}
