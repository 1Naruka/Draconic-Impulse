package com.draconicimpulse.mixin.compat.iafce;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafHippocampus;
import com.draconicimpulse.entity.HippocampusSubmersion;
import com.draconicimpulse.entity.HippocampusSwimAccess;

import com.iafenvoy.iceandfire.entity.EntityHippocampus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

@Mixin(EntityHippocampus.class)
public abstract class CeEntityHippocampusMixin implements HippocampusSwimAccess, IafHippocampus {
    @Unique private float draconicimpulse$swimFactor;
    @Unique private float draconicimpulse$prevSwimFactor;
    @Unique private float draconicimpulse$swimPhase;
    @Unique private float draconicimpulse$prevSwimPhase;
    @Unique private float draconicimpulse$swimSpeed;
    @Unique private float draconicimpulse$prevSwimSpeed;
    @Unique private float draconicimpulse$turnBank;
    @Unique private float draconicimpulse$prevTurnBank;
    @Unique private float draconicimpulse$swimPitch;
    @Unique private float draconicimpulse$prevSwimPitch;
    @Unique private float draconicimpulse$lastYaw;
    @Unique private boolean draconicimpulse$yawInitialized;

    @Inject(method = "travel", at = @At("HEAD"))
    private void draconicimpulse$keepSubmergedInWater(Vec3 travelVector, CallbackInfo ci) {
        if (DraconicImpulseConfig.isHippocampusSubmergedBehaviorEnabled()) {
            HippocampusSubmersion.applySubmergedControl((EntityHippocampus) (Object) this);
        }
    }

    @Inject(method = "aiStep", at = @At("TAIL"))
    private void draconicimpulse$updateSwimTelemetry(CallbackInfo ci) {
        EntityHippocampus self = (EntityHippocampus) (Object) this;
        if (!((Entity) self).level().isClientSide) {
            HippocampusSubmersion.tickSubmergedComfort(self);
            return;
        }

        if (!this.draconicimpulse$yawInitialized) {
            this.draconicimpulse$lastYaw = self.yBodyRot;
            this.draconicimpulse$swimFactor = self.isInWater() ? 1.0F : 0.0F;
            this.draconicimpulse$prevSwimFactor = this.draconicimpulse$swimFactor;
            this.draconicimpulse$yawInitialized = true;
        }

        this.draconicimpulse$prevSwimFactor = this.draconicimpulse$swimFactor;
        this.draconicimpulse$prevSwimPhase = this.draconicimpulse$swimPhase;
        this.draconicimpulse$prevSwimSpeed = this.draconicimpulse$swimSpeed;
        this.draconicimpulse$prevTurnBank = this.draconicimpulse$turnBank;
        this.draconicimpulse$prevSwimPitch = this.draconicimpulse$swimPitch;

        boolean inWater = self.isInWater();
        this.draconicimpulse$swimFactor = Mth.lerp(0.18F, this.draconicimpulse$swimFactor, inWater ? 1.0F : 0.0F);

        double dx = self.getX() - self.xo;
        double dy = self.getY() - self.yo;
        double dz = self.getZ() - self.zo;
        float speed3d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        float targetSpeed = inWater ? Mth.clamp(speed3d * 2.9F, 0.0F, 1.0F) : 0.0F;
        this.draconicimpulse$swimSpeed = Mth.lerp(0.20F, this.draconicimpulse$swimSpeed, targetSpeed);

        float phaseStep = inWater ? (0.14F + this.draconicimpulse$swimSpeed * 0.34F) : 0.05F;
        this.draconicimpulse$swimPhase += phaseStep;

        float yawDelta = Mth.wrapDegrees(self.yBodyRot - this.draconicimpulse$lastYaw);
        this.draconicimpulse$lastYaw = self.yBodyRot;
        float targetBank = inWater ? Mth.clamp(-yawDelta * 0.042F, -0.34F, 0.34F) : 0.0F;
        this.draconicimpulse$turnBank = Mth.lerp(0.22F, this.draconicimpulse$turnBank, targetBank);

        float targetPitch = inWater ? Mth.clamp((float) (-dy * 1.65D), -0.36F, 0.36F) : 0.0F;
        this.draconicimpulse$swimPitch = Mth.lerp(0.20F, this.draconicimpulse$swimPitch, targetPitch);
    }

    @Override public float draconicimpulse$getSwimFactor(float partialTick) { return Mth.lerp(partialTick, this.draconicimpulse$prevSwimFactor, this.draconicimpulse$swimFactor); }
    @Override public float draconicimpulse$getSwimPhase(float partialTick) { return Mth.lerp(partialTick, this.draconicimpulse$prevSwimPhase, this.draconicimpulse$swimPhase); }
    @Override public float draconicimpulse$getSwimSpeed(float partialTick) { return Mth.lerp(partialTick, this.draconicimpulse$prevSwimSpeed, this.draconicimpulse$swimSpeed); }
    @Override public float draconicimpulse$getTurnBank(float partialTick) { return Mth.lerp(partialTick, this.draconicimpulse$prevTurnBank, this.draconicimpulse$turnBank); }
    @Override public float draconicimpulse$getSwimPitch(float partialTick) { return Mth.lerp(partialTick, this.draconicimpulse$prevSwimPitch, this.draconicimpulse$swimPitch); }

    @Override public boolean iaf$isGoingUp() { return ((EntityHippocampus) (Object) this).isGoingUp(); }
    @Override public float iaf$getOnLandProgress() { return ((EntityHippocampus) (Object) this).onLandProgress; }
    @Override public float iaf$getSitProgress() { return ((EntityHippocampus) (Object) this).sitProgress; }
}
