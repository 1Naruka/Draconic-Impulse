package com.draconicimpulse.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

public class DragonWindSoundInstance extends AbstractTickableSoundInstance {
    public DragonWindSoundInstance() {
        super(SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, RandomSource.create());
        this.looping = true;
        this.delay = 0;
        this.relative = true;
        this.attenuation = Attenuation.NONE;
        this.volume = 0.0F;
        this.pitch = 0.8F;
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !DragonClientEffects.isRidingAirborneDragon()) {
            this.volume = 0.0F;
            this.stop();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        float intensity = DragonClientEffects.getCurrentIntensity(1.0F);
        if (intensity < 0.05F) {
            this.volume = 0.0F;
            this.stop();
            return;
        }
        this.volume = Mth.clamp(intensity * 1.10F, 0.0F, 1.0F) * 0.90F;
        this.pitch = 0.72F + 0.68F * intensity;
    }

    public void forceStop() {
        this.volume = 0.0F;
        this.stop();
    }
}
