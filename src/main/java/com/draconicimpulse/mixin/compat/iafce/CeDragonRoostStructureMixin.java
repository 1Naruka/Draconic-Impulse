package com.draconicimpulse.mixin.compat.iafce;

import com.draconicimpulse.world.DragonRoostTerrainCheck;

import com.iafenvoy.iceandfire.world.structure.DragonRoostStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.Optional;

@Mixin(DragonRoostStructure.class)
public abstract class CeDragonRoostStructureMixin {
    @ModifyVariable(
            method = "findGenerationPoint",
            at = @At(
                    value = "INVOKE_ASSIGN",
                    target = "Lcom/iafenvoy/iceandfire/world/structure/DragonRoostStructure;getLowestYIn5by5BoxOffset7Blocks(Lnet/minecraft/world/level/levelgen/structure/Structure$GenerationContext;Lnet/minecraft/world/level/block/Rotation;)Lnet/minecraft/core/BlockPos;"
            )
    )
    private BlockPos draconicimpulse$snapRoostToChunkPeak(
            BlockPos initialPos,
            Structure.GenerationContext context
    ) {
        return DragonRoostTerrainCheck.findHighestNoisePeakInChunk(
                context.chunkGenerator(),
                context.heightAccessor(),
                context.randomState(),
                context.chunkPos(),
                initialPos
        );
    }

    @Inject(method = "findGenerationPoint", at = @At("RETURN"), cancellable = true)
    private void draconicimpulse$filterRoostPeakTerrain(
            Structure.GenerationContext context,
            CallbackInfoReturnable<Optional<Structure.GenerationStub>> cir
    ) {
        Optional<Structure.GenerationStub> result = cir.getReturnValue();
        if (result == null || result.isEmpty()) {
            return;
        }
        if (!DragonRoostTerrainCheck.isAllowedStructurePeak(
                context.chunkGenerator(),
                context.heightAccessor(),
                context.randomState(),
                result.get().position()
        )) {
            cir.setReturnValue(Optional.empty());
        }
    }
}
