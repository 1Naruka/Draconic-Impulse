package com.draconicimpulse.mixin.compat.iaf;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.github.alexthe666.iceandfire.block.BlockIceSpikes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(BlockIceSpikes.class)
public abstract class BlockIceSpikesMixin extends Block {
    protected BlockIceSpikesMixin(Properties properties) {
        super(properties);
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        IafCompat.tickIceSpike(level, pos, random);
    }
}
