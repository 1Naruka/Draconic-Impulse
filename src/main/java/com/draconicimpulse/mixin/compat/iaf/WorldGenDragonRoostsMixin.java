package com.draconicimpulse.mixin.compat.iaf;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.world.DragonRoostTerrainCheck;

import com.github.alexthe666.iceandfire.world.gen.WorldGenDragonRoosts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

@Mixin(WorldGenDragonRoosts.class)
public abstract class WorldGenDragonRoostsMixin {
    @Unique
    private static final ThreadLocal<Boolean> draconicimpulse$redirecting = ThreadLocal.withInitial(() -> Boolean.FALSE);

    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void draconicimpulse$filterRoostPeakTerrain(
            FeaturePlaceContext<NoneFeatureConfiguration> context,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (draconicimpulse$redirecting.get() || !DraconicImpulseConfig.isMountainPeakRoostsEnabled()) {
            return;
        }
        WorldGenLevel level = context.level();
        ServerLevel serverLevel = level.getLevel();
        BlockPos origin = context.origin();
        BlockPos bestPos = DragonRoostTerrainCheck.findValidRealPeakInChunk(
                level,
                context.chunkGenerator(),
                serverLevel.getChunkSource().randomState(),
                origin
        );
        if (bestPos == null) {
            cir.setReturnValue(false);
            return;
        }
        if (!bestPos.equals(origin)) {
            FeaturePlaceContext<NoneFeatureConfiguration> shifted = new FeaturePlaceContext<>(
                    context.topFeature(),
                    level,
                    context.chunkGenerator(),
                    context.random(),
                    bestPos,
                    context.config()
            );
            draconicimpulse$redirecting.set(Boolean.TRUE);
            try {
                cir.setReturnValue(((WorldGenDragonRoosts) (Object) this).place(shifted));
            } finally {
                draconicimpulse$redirecting.set(Boolean.FALSE);
            }
        }
    }
}
