package com.draconicimpulse.mixin.compat.iaf;

import com.draconicimpulse.compat.irons.IronsCompat;
import com.draconicimpulse.entity.DragonBreathMath;
import com.draconicimpulse.entity.DragonBreathServerHandler;
import com.github.alexthe666.iceandfire.entity.EntityDragonBase;
import com.github.alexthe666.iceandfire.entity.EntityFireDragon;
import com.github.alexthe666.iceandfire.entity.EntityIceDragon;
import com.github.alexthe666.iceandfire.entity.EntityLightningDragon;
import com.github.alexthe666.iceandfire.misc.IafSoundRegistry;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({EntityFireDragon.class, EntityIceDragon.class, EntityLightningDragon.class})
public abstract class DragonBreathMixin {
    @Inject(method = "riderShootFire(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void draconicimpulse$forceContinuousLongRangeRiderBreath(Entity controller, CallbackInfo ci) {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (controller instanceof Player rider && IronsCompat.shouldBlockNonBreathDragonFire(rider)) {
            if (self.isBreathingFire()) {
                self.setBreathingFire(false);
            }
            self.fireStopTicks = 0;
            ci.cancel();
            return;
        }
        if (self.isBreathingFire()) {
            if (self.isActuallyBreathingFire()) {
                self.setYRot(self.yBodyRot);
                if (self instanceof EntityLightningDragon) {
                    if (self.tickCount % 7 == 0) {
                        self.playSound(IafSoundRegistry.LIGHTNINGDRAGON_BREATH, 4.0F, 1.0F);
                    }
                } else if (self.tickCount % 5 == 0) {
                    self.playSound(self instanceof EntityIceDragon
                            ? IafSoundRegistry.ICEDRAGON_BREATH
                            : IafSoundRegistry.FIREDRAGON_BREATH, 4.0F, 1.0F);
                }
                HitResult mop = self.rayTraceRider(controller, DragonBreathMath.getBreathRange(self), 1.0F);
                if (mop != null) {
                    self.stimulateFire(mop.getLocation().x, mop.getLocation().y, mop.getLocation().z, 1);
                }
            }
        } else {
            self.setBreathingFire(true);
        }
        ci.cancel();
    }

    @ModifyVariable(method = "stimulateFire(DDDI)V", at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false)
    private int draconicimpulse$redirectChargeSyncToBreath(int syncType) {
        return (syncType > 2 && syncType < 6) ? 1 : syncType;
    }

    @Inject(method = "stimulateFire(DDDI)V", at = @At("TAIL"), remap = false)
    private void draconicimpulse$applyConsistentBreathBlocks(double burnX, double burnY, double burnZ, int syncType, CallbackInfo ci) {
        DragonBreathServerHandler.onStimulateBreath((EntityDragonBase) (Object) this, burnX, burnY, burnZ);
    }
}
