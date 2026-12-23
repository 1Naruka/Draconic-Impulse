package com.draconicimpulse.mixin.compat.iafce;

import com.draconicimpulse.entity.SirenCharmPhysics;

import com.iafenvoy.iceandfire.config.IafCommonConfig;
import com.iafenvoy.iceandfire.data.component.SirenData;
import com.iafenvoy.iceandfire.entity.EntitySiren;
import com.iafenvoy.iceandfire.entity.util.IHearsSiren;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

@Mixin(value = SirenData.class, remap = false)
public abstract class CeSirenDataMixin {
    @Shadow public EntitySiren charmedBy;
    @Shadow public int charmTime;
    @Shadow public boolean isCharmed;
    @Shadow private boolean isInitialized;
    @Shadow private void initialize(Level world) {}
    @Shadow public void clearCharm() {}

    @Inject(method = "tickCharmed(Lnet/minecraft/world/entity/LivingEntity;)V", at = @At("HEAD"), cancellable = true)
    private void draconicimpulse$smoothTickCharmed(LivingEntity entity, CallbackInfo ci) {
        ci.cancel();

        if (!(entity instanceof Player || entity instanceof AbstractVillager || entity instanceof IHearsSiren)) {
            return;
        }
        if (!this.isInitialized) {
            this.initialize(entity.level());
        }
        if (this.charmedBy == null) {
            return;
        }
        if (!entity.isAlive()) {
            if (!entity.level().isClientSide) {
                this.clearCharm();
            } else {
                this.isCharmed = false;
                this.charmedBy = null;
                this.charmTime = 0;
            }
            return;
        }
        if (!this.charmedBy.isActuallySinging()) {
            if (!entity.level().isClientSide) {
                this.clearCharm();
            } else if (!this.charmedBy.isAlive() || this.charmedBy.isRemoved()) {
                this.isCharmed = false;
                this.charmedBy = null;
                this.charmTime = 0;
            }
            return;
        }
        int maxSing = IafCommonConfig.INSTANCE.siren.maxSingTime.getValue();
        int cooldown = IafCommonConfig.INSTANCE.siren.timeBetweenSongs.getValue();
        if (EntitySiren.isWearingEarplugs(entity) || this.charmTime > maxSing) {
            this.charmedBy.singCooldown = cooldown;
            this.clearCharm();
            return;
        }
        if (!this.charmedBy.isAlive()
                || this.charmedBy.isRemoved()
                || entity.distanceTo(this.charmedBy) > 64.0F
                || (entity instanceof Player player && (player.isCreative() || player.isSpectator()))) {
            this.clearCharm();
            return;
        }
        if (entity.distanceTo(this.charmedBy) < 5.0F) {
            this.charmedBy.singCooldown = cooldown;
            this.charmedBy.setSinging(false);
            this.charmedBy.setTarget(entity);
            this.charmedBy.setAggressive(true);
            this.charmedBy.triggerOtherSirens(entity);
            this.clearCharm();
            return;
        }

        this.isCharmed = true;
        this.charmTime++;
        SirenCharmPhysics.applyCharmedMotionAndEffects(entity, this.charmedBy, this.charmTime);
    }
}
