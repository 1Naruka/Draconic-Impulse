package com.draconicimpulse.mixin.compat.iaf;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafPixie;
import com.draconicimpulse.entity.PixieMotionAccess;
import com.draconicimpulse.particle.ModParticles;

import com.github.alexthe666.iceandfire.CommonProxy;
import com.github.alexthe666.iceandfire.entity.EntityPixie;
import com.github.alexthe666.iceandfire.enums.EnumParticles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.util.Mth;

@Mixin(EntityPixie.class)
public abstract class EntityPixieMixin implements PixieMotionAccess, IafPixie {
    @Unique private float draconicimpulse$leanPitch;
    @Unique private float draconicimpulse$prevLeanPitch;
    @Unique private float draconicimpulse$leanRoll;
    @Unique private float draconicimpulse$prevLeanRoll;
    @Unique private float draconicimpulse$wingPhase;
    @Unique private float draconicimpulse$prevWingPhase;
    @Unique private float draconicimpulse$flightSpeed;
    @Unique private float draconicimpulse$prevFlightSpeed;
    @Unique private float draconicimpulse$lastYaw;
    @Unique private boolean draconicimpulse$yawInitialized;

    @Redirect(
            method = "aiStep",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/github/alexthe666/iceandfire/CommonProxy;spawnParticle(Lcom/github/alexthe666/iceandfire/enums/EnumParticles;DDDDDD)V",
                    remap = false
            ),
            require = 0
    )
    private void draconicimpulse$suppressPixieParticleSpam(
            CommonProxy proxy,
            EnumParticles name,
            double x, double y, double z,
            double motX, double motY, double motZ
    ) {
        if (!DraconicImpulseConfig.isPixieCustomTrailEnabled()) {
            proxy.spawnParticle(name, x, y, z, motX, motY, motZ);
        }
    }

    @Inject(method = "aiStep", at = @At("TAIL"))
    private void draconicimpulse$updatePixieFlightTelemetry(CallbackInfo ci) {
        EntityPixie self = (EntityPixie) (Object) this;
        if (!self.level().isClientSide) {
            return;
        }

        if (!this.draconicimpulse$yawInitialized) {
            this.draconicimpulse$lastYaw = self.yBodyRot;
            this.draconicimpulse$yawInitialized = true;
        }

        this.draconicimpulse$prevLeanPitch = this.draconicimpulse$leanPitch;
        this.draconicimpulse$prevLeanRoll = this.draconicimpulse$leanRoll;
        this.draconicimpulse$prevWingPhase = this.draconicimpulse$wingPhase;
        this.draconicimpulse$prevFlightSpeed = this.draconicimpulse$flightSpeed;

        boolean sitting = self.isPixieSitting();
        float targetSpeed = 0.0F;
        float targetPitch = 0.0F;
        float targetRoll = 0.0F;
        float climbBoost = 0.0F;
        if (sitting) {
            this.draconicimpulse$lastYaw = self.yBodyRot;
        } else {
            double dx = self.getX() - self.xo;
            double dy = self.getY() - self.yo;
            double dz = self.getZ() - self.zo;
            double horizSpeed = Math.sqrt(dx * dx + dz * dz);

            float yawRad = self.yBodyRot * Mth.DEG_TO_RAD;
            double fwdX = -Mth.sin(yawRad);
            double fwdZ = Mth.cos(yawRad);
            double rightX = -fwdZ;
            double rightZ = fwdX;

            double forwardVel = dx * fwdX + dz * fwdZ;
            double lateralVel = dx * rightX + dz * rightZ;

            float yawDelta = Mth.wrapDegrees(self.yBodyRot - this.draconicimpulse$lastYaw);
            this.draconicimpulse$lastYaw = self.yBodyRot;

            targetSpeed = Mth.clamp((float) (horizSpeed * 3.8D), 0.0F, 1.0F);
            targetPitch = Mth.clamp((float) (forwardVel * 1.45D - dy * 0.45D), -0.18F, 0.48F);
            targetRoll = Mth.clamp((float) (-lateralVel * 1.35D - yawDelta * 0.025D), -0.32F, 0.32F);
            if (dy > 0.01D) {
                climbBoost = Mth.clamp((float) (dy * 1.8D), 0.0F, 0.35F);
            }
        }

        this.draconicimpulse$flightSpeed = Mth.lerp(0.22F, this.draconicimpulse$flightSpeed, targetSpeed);
        this.draconicimpulse$leanPitch = Mth.lerp(0.20F, this.draconicimpulse$leanPitch, targetPitch);
        this.draconicimpulse$leanRoll = Mth.lerp(0.20F, this.draconicimpulse$leanRoll, targetRoll);

        if (!sitting) {
            this.draconicimpulse$wingPhase += 1.50F + this.draconicimpulse$flightSpeed * 0.55F + climbBoost;
            if (DraconicImpulseConfig.isPixieCustomTrailEnabled() && self.isAlive() && !self.isInvisible()) {
                ModParticles.spawnPixieDustTrail(self.level(), self.xo, self.yo, self.zo, self.getX(), self.getY(), self.getZ(), self.getColor(), self.getRandom());
            }
        }
    }

    @Override
    public float draconicimpulse$getLeanPitch(float partialTick) {
        return Mth.lerp(partialTick, this.draconicimpulse$prevLeanPitch, this.draconicimpulse$leanPitch);
    }

    @Override
    public float draconicimpulse$getLeanRoll(float partialTick) {
        return Mth.lerp(partialTick, this.draconicimpulse$prevLeanRoll, this.draconicimpulse$leanRoll);
    }

    @Override
    public float draconicimpulse$getWingPhase(float partialTick) {
        return Mth.lerp(partialTick, this.draconicimpulse$prevWingPhase, this.draconicimpulse$wingPhase);
    }

    @Override
    public float draconicimpulse$getFlightSpeed(float partialTick) {
        return Mth.lerp(partialTick, this.draconicimpulse$prevFlightSpeed, this.draconicimpulse$flightSpeed);
    }

    @Override
    public boolean iaf$isPixieSitting() {
        return ((EntityPixie) (Object) this).isPixieSitting();
    }

    @Override
    public int iaf$getColor() {
        return ((EntityPixie) (Object) this).getColor();
    }
}
