package com.draconicimpulse.mixin.compat.iafce.client;

import com.iafenvoy.iceandfire.render.model.IFChainBuffer;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(IFChainBuffer.class)
public abstract class CeIFChainBufferMixin {
    @Inject(method = "getPartialTicks()F", at = @At("HEAD"), cancellable = true, remap = false)
    private void draconicimpulse$useFrozenPausePartialTick(CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(Minecraft.getInstance().getPartialTick());
    }
}
