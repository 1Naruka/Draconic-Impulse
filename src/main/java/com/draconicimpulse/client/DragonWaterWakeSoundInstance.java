package com.draconicimpulse.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

public class DragonWaterWakeSoundInstance extends AbstractTickableSoundInstance {
    private final boolean windLayer;

    public DragonWaterWakeSoundInstance(SoundEvent sound, boolean windLayer) {
        super(sound, SoundSource.AMBIENT, RandomSource.create());
        this.windLayer = windLayer;
        this.looping = true;
        this.delay = 0;
        this.relative = true;
        this.attenuation = Attenuation.NONE;
        this.volume = 0.01F;
        this.pitch = 1.0F;
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) {
            this.volume = 0.0F;
            this.stop();
            return;
        }
        float strength = DownwashFX.getWaterWakeAudioStrength();
        if (strength < 0.03F) {
            this.volume = 0.0F;
            this.stop();
            return;
        }
        float speedNorm = DownwashFX.getWaterWakeSpeedNorm();
        float prox = DownwashFX.getWaterWakeProx();

        if (this.windLayer) {
            float sprintDamp = 1.0F - DragonClientEffects.getCurrentIntensity(1.0F) * 0.65F;
            this.volume = Mth.clamp(strength * 0.55F * sprintDamp, 0.0F, 0.60F);
            this.pitch = Mth.clamp(0.76F + 0.50F * speedNorm + 0.16F * prox, 0.72F, 1.48F);
        } else {
            this.volume = Mth.clamp(strength * (0.48F + 0.52F * prox), 0.0F, 0.92F);
            this.pitch = Mth.clamp(0.86F + 0.52F * speedNorm + 0.24F * prox, 0.80F, 1.65F);
        }
    }

    public void forceStop() {
        this.volume = 0.0F;
        this.stop();
    }
}
