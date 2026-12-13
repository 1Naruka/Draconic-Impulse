package com.draconicimpulse.mixin.compat.iaf.client;

import com.github.alexthe666.iceandfire.entity.util.ReversedBuffer;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ReversedBuffer.class)
public abstract class ReversedBufferMixin {
    @Inject(method = "getPartialTicks()F", at = @At("HEAD"), cancellable = true, remap = false)
    private void draconicimpulse$useFrozenPausePartialTick(CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(Minecraft.getInstance().getPartialTick());
    }
}
