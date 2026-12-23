package com.draconicimpulse.mixin.compat.iafce;

import com.draconicimpulse.world.DragonRoostTerrainCheck;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

@Mixin(targets = "com.iafenvoy.iceandfire.world.structure.DragonRoostStructure$DragonRoostPiece")
public abstract class CeDragonRoostPieceMixin {
    @Inject(method = "postProcess", at = @At("HEAD"), cancellable = true)
    private void draconicimpulse$validateRealRoostHeight(
            WorldGenLevel level,
            StructureManager structureManager,
            ChunkGenerator generator,
            RandomSource random,
            BoundingBox chunkBox,
            ChunkPos chunkPos,
            BlockPos pivot,
            CallbackInfo ci
    ) {
        if (!DragonRoostTerrainCheck.isValidRealStructurePlacement(level, chunkPos, pivot)) {
            ci.cancel();
        }
    }
}
