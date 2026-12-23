package com.draconicimpulse.mixin.compat.iafce;

import com.draconicimpulse.compat.irons.IronsCompat;
import com.draconicimpulse.entity.DragonBreathMath;
import com.draconicimpulse.entity.DragonBreathServerHandler;
import com.draconicimpulse.entity.DragonSeats;

import com.iafenvoy.iceandfire.entity.EntityDragonBase;
import com.iafenvoy.iceandfire.entity.EntityFireDragon;
import com.iafenvoy.iceandfire.entity.EntityIceDragon;
import com.iafenvoy.iceandfire.entity.EntityLightningDragon;
import com.iafenvoy.iceandfire.particle.DragonFlameParticleType;
import com.iafenvoy.iceandfire.particle.DragonFrostParticleType;
import com.iafenvoy.iceandfire.registry.IafSounds;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;

@Mixin({EntityFireDragon.class, EntityIceDragon.class, EntityLightningDragon.class})
public abstract class CeDragonBreathMixin {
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
                    if (self.fireBreathTicks % 7 == 0) {
                        self.playSound(IafSounds.LIGHTNINGDRAGON_BREATH.get(), 4.0F, 1.0F);
                    }
                } else if (self.tickCount % 5 == 0) {
                    self.playSound((self instanceof EntityIceDragon
                            ? IafSounds.ICEDRAGON_BREATH
                            : IafSounds.FIREDRAGON_BREATH).get(), 4.0F, 1.0F);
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

    @Redirect(
            method = "stimulateFire(DDDI)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;sendParticles(Lnet/minecraft/core/particles/ParticleOptions;DDDIDDDD)I",
                    remap = true
            ),
            require = 0,
            remap = false
    )
    private <T extends ParticleOptions> int draconicimpulse$softenWildBreathNativeParticles(
            ServerLevel level,
            T particle,
            double x,
            double y,
            double z,
            int count,
            double dx,
            double dy,
            double dz,
            double speed
    ) {
        EntityDragonBase self = (EntityDragonBase) (Object) this;
        if (DragonSeats.isOwnerPiloting(self)) {
            return level.sendParticles(particle, x, y, z, count, dx, dy, dz, speed);
        }
        if (self.getRandom().nextFloat() >= 0.35F) {
            return 0;
        }
        ParticleOptions adjusted = particle;
        if (particle instanceof DragonFlameParticleType flame) {
            adjusted = new DragonFlameParticleType(flame.getScale() * 0.58F);
        } else if (particle instanceof DragonFrostParticleType frost) {
            adjusted = new DragonFrostParticleType(frost.getScale() * 0.58F);
        }
        return level.sendParticles(adjusted, x, y, z, count, dx, dy, dz, speed);
    }

    @Inject(method = "stimulateFire(DDDI)V", at = @At("TAIL"), remap = false)
    private void draconicimpulse$applyConsistentBreathBlocks(double burnX, double burnY, double burnZ, int syncType, CallbackInfo ci) {
        DragonBreathServerHandler.onStimulateBreath((EntityDragonBase) (Object) this, burnX, burnY, burnZ);
    }
}
