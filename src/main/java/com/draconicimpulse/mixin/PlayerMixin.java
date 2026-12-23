package com.draconicimpulse.mixin;

import com.draconicimpulse.entity.CyclopsGrab;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.entity.player.Player;

@Mixin(Player.class)
public abstract class PlayerMixin {
    @Inject(method = "wantsToStopRiding()Z", at = @At("HEAD"), cancellable = true)
    private void draconicimpulse$blockCyclopsGrabDismount(CallbackInfoReturnable<Boolean> cir) {
        if (CyclopsGrab.isGrabLocked((Player) (Object) this)) {
            cir.setReturnValue(false);
        }
    }
}
