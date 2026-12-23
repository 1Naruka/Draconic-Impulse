package com.draconicimpulse.mixin;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.DragonPlatform;
import com.draconicimpulse.entity.DragonRemount;
import com.draconicimpulse.entity.LightMounts;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;

@Mixin(LivingEntity.class)
public abstract class LivingEntityPushMixin {
    @Inject(method = "isPushable()Z", at = @At("HEAD"), cancellable = true)
    private void draconicimpulse$preventMountedDragonOrRiderBeingPushed(CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self instanceof Player) {
            if (self.isPassenger()) {
                Entity root = self.getRootVehicle();
                if (IafCompat.isDragon(root) || LightMounts.isLightMount(root)) {
                    cir.setReturnValue(false);
                }
            }
            return;
        }
        if (IafCompat.asDragonObj(self) instanceof TamableAnimal dragon) {
            if (dragon.getControllingPassenger() instanceof Player) {
                cir.setReturnValue(false);
            }
            return;
        }
        if (LightMounts.isControlledLightMount(self)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "pushEntities()V", at = @At("HEAD"), cancellable = true)
    private void draconicimpulse$overrideMountedDragonPushEntities(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self instanceof Player) {
            if (self.isPassenger()) {
                Entity root = self.getRootVehicle();
                if (IafCompat.isDragon(root) || LightMounts.isLightMount(root)) {
                    ci.cancel();
                }
            }
            return;
        }
        if (IafCompat.asDragonObj(self) instanceof TamableAnimal dragon) {
            if (dragon.getControllingPassenger() instanceof Player) {
                DragonRemount.nudgeOverlappingMobsForMountedDragon(dragon);
                ci.cancel();
            }
            return;
        }
        if (LightMounts.isControlledLightMount(self)) {
            LightMounts.nudgeOverlappingMobs(self);
            ci.cancel();
        }
    }

    @Inject(method = "doPush(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void draconicimpulse$preventDragonPlatformDoPush(Entity other, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!DragonPlatform.isPushRelevant(self) && !DragonPlatform.isPushRelevant(other)) {
            return;
        }
        if (DragonPlatform.handlePushCollision(self, other)) {
            ci.cancel();
        }
    }
}
