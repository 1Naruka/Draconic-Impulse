package com.draconicimpulse.mixin.compat.iaf;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.entity.HippocampusSubmersion;

import com.github.alexthe666.iceandfire.entity.EntityHippocampus;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;

@Mixin(targets = "com.github.alexthe666.iceandfire.entity.EntityHippocampus$HippoMoveControl")
public abstract class HippoMoveControlMixin extends MoveControl {
    @Shadow(remap = false)
    @Final
    private EntityHippocampus hippo;

    @Unique private double draconicimpulse$lastClampedX = Double.NaN;
    @Unique private double draconicimpulse$lastClampedY = Double.NaN;
    @Unique private double draconicimpulse$lastClampedZ = Double.NaN;

    protected HippoMoveControlMixin(Mob mob) {
        super(mob);
    }

    @Inject(method = "updateSpeed", at = @At("HEAD"), cancellable = true, remap = false)
    private void draconicimpulse$removeWaterBuoyancy(CallbackInfo ci) {
        if (DraconicImpulseConfig.isHippocampusSubmergedBehaviorEnabled() && this.hippo.isInWater()) {
            ci.cancel();
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void draconicimpulse$clampWantedDepth(CallbackInfo ci) {
        if (this.operation != MoveControl.Operation.MOVE_TO || !this.hippo.isInWater()) {
            return;
        }
        if (this.wantedX == this.draconicimpulse$lastClampedX
                && this.wantedY == this.draconicimpulse$lastClampedY
                && this.wantedZ == this.draconicimpulse$lastClampedZ) {
            return;
        }
        if (!DraconicImpulseConfig.isHippocampusSubmergedBehaviorEnabled()) {
            return;
        }
        this.wantedY = HippocampusSubmersion.clampSubmergedTargetY(this.hippo, this.wantedX, this.wantedY, this.wantedZ);
        this.draconicimpulse$lastClampedX = this.wantedX;
        this.draconicimpulse$lastClampedY = this.wantedY;
        this.draconicimpulse$lastClampedZ = this.wantedZ;
    }
}
