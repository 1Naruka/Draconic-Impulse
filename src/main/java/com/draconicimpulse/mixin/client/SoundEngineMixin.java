package com.draconicimpulse.mixin.client;

import com.draconicimpulse.client.DragonClientEffects;
import com.draconicimpulse.client.SirenAtmosphereClient;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.util.Mth;

import java.util.Map;

@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
    @Shadow
    private boolean loaded;

    @Shadow
    @Final
    private Map<SoundInstance, ChannelAccess.ChannelHandle> instanceToChannel;

    @Shadow
    private float calculateVolume(SoundInstance sound) {
        return 0.0F;
    }

    @ModifyVariable(method = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)V", at = @At("HEAD"), argsOnly = true)
    private SoundInstance draconicimpulse$bringOccupiedDragonSoundCloser(SoundInstance sound) {
        return DragonClientEffects.adjustOccupiedDragonSound(sound);
    }

    @Inject(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("RETURN"), cancellable = true)
    private void draconicimpulse$muffleDuringSirenCharm(SoundInstance sound, CallbackInfoReturnable<Float> cir) {
        float mult = SirenAtmosphereClient.getSoundVolumeMultiplier(sound)
                * DragonClientEffects.getBreathSoundVolumeMultiplier(sound);
        if (mult < 0.999F) {
            cir.setReturnValue(Mth.clamp(cir.getReturnValue() * mult, 0.0F, 1.0F));
        }
    }

    @Inject(method = "tick(Z)V", at = @At("TAIL"))
    private void draconicimpulse$refreshMuffledChannels(boolean paused, CallbackInfo ci) {
        if (!this.loaded || !SirenAtmosphereClient.consumeAudioDirty()) {
            return;
        }
        this.instanceToChannel.forEach((sound, handle) -> {
            float volume = this.calculateVolume(sound);
            handle.execute(channel -> channel.setVolume(volume));
        });
    }
}
