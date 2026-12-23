package com.draconicimpulse.mixin.client;

import com.draconicimpulse.client.DragonCameraAccess;
import com.draconicimpulse.client.SirenAtmosphereClient;
import com.draconicimpulse.compat.iaf.IafCompat;

import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.TamableAnimal;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Unique
    private static final Quaternionf DRACONICIMPULSE_IDENTITY = new Quaternionf();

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

    @ModifyArg(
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
            ),
            index = 0
    )
    private Quaternionf draconicimpulse$applyQuaternionViewRotation0(Quaternionf quaternion) {
        if (this.mainCamera instanceof DragonCameraAccess camAccess && camAccess.draconicimpulse$isUsingQuaternionCamera()) {
            return new Quaternionf()
                    .rotationY(Mth.PI)
                    .mul(new Quaternionf(this.mainCamera.rotation()).conjugate());
        }
        return quaternion;
    }

    @ModifyArg(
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
            ),
            index = 0
    )
    private Quaternionf draconicimpulse$skipEulerPitchWhenQuaternionActive(Quaternionf quaternion) {
        if (this.mainCamera instanceof DragonCameraAccess camAccess && camAccess.draconicimpulse$isUsingQuaternionCamera()) {
            return DRACONICIMPULSE_IDENTITY;
        }
        return quaternion;
    }

    @ModifyArg(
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
            ),
            index = 0
    )
    private Quaternionf draconicimpulse$skipEulerYawWhenQuaternionActive(Quaternionf quaternion) {
        if (this.mainCamera instanceof DragonCameraAccess camAccess && camAccess.draconicimpulse$isUsingQuaternionCamera()) {
            return DRACONICIMPULSE_IDENTITY;
        }
        return quaternion;
    }
}
