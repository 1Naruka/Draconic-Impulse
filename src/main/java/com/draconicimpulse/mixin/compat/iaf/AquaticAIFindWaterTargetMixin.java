package com.draconicimpulse.mixin.compat.iaf;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.entity.HippocampusSubmersion;

import com.github.alexthe666.iceandfire.entity.EntityHippocampus;
import com.github.alexthe666.iceandfire.entity.ai.AquaticAIFindWaterTarget;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;

@Mixin(AquaticAIFindWaterTarget.class)
public abstract class AquaticAIFindWaterTargetMixin {
    @Shadow(remap = false)
    @Final
    private Mob mob;

    @Inject(method = "findWaterTarget", at = @At("RETURN"), cancellable = true, remap = false)
    private void draconicimpulse$preferSubmergedTarget(CallbackInfoReturnable<BlockPos> cir) {
        if (!(this.mob instanceof EntityHippocampus hippo) || !DraconicImpulseConfig.isHippocampusSubmergedBehaviorEnabled()) {
            return;
        }
        BlockPos pos = cir.getReturnValue();
        if (pos != null) {
            BlockPos adjusted = HippocampusSubmersion.adjustWaterTarget(hippo, pos);
            if (!adjusted.equals(pos)) {
                cir.setReturnValue(adjusted);
            }
        }
    }
}
