package com.draconicimpulse.entity;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafCompat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class DragonFoliageBreaker {
    private static final int MAX_BLOCKS_BROKEN_PER_TICK = 48;

    private DragonFoliageBreaker() {
    }

    public static void tickSprintFoliageBreak(TamableAnimal dragon, DragonFlightPhysics physics) {
        if (!(dragon.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!DraconicImpulseConfig.isSprintFoliageBreakEnabled()) {
            return;
        }
        if (!physics.isAerialSprinting() && physics.getBoostFactor() <= 0.35F) {
            return;
        }
        if (dragon.onGround()
                || IafCompat.dragon(dragon).iaf$isModelDead()
                || (!IafCompat.dragon(dragon).iaf$isFlying() && !IafCompat.dragon(dragon).iaf$isHovering())
                || !(dragon.getControllingPassenger() instanceof Player)) {
            return;
        }
        if (!serverLevel.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return;
        }

        Vec3 vel = dragon.getDeltaMovement();
        Vec3 forward;
        if (vel.lengthSqr() > 0.04D) {
            forward = vel.normalize();
        } else {
            float yawRad = dragon.yBodyRot * Mth.DEG_TO_RAD;
            forward = new Vec3(-Mth.sin(yawRad), 0.0D, Mth.cos(yawRad));
        }

        float scale = Mth.clamp(IafCompat.dragon(dragon).iaf$getRenderSize() / 3.0F, 0.55F, 2.5F);
        double lookAhead = Mth.clamp(1.35D + vel.length() * 1.45D + scale * 0.45D, 1.5D, 4.0D);
        double inflateXZ = Mth.clamp(0.45D + scale * 0.30D, 0.55D, 1.35D);
        double inflateY = Mth.clamp(0.35D + scale * 0.20D, 0.45D, 0.95D);

        AABB frontBox = dragon.getBoundingBox()
                .move(forward.scale(lookAhead))
                .inflate(inflateXZ, inflateY, inflateXZ);

        int minX = Mth.floor(frontBox.minX);
        int minY = Mth.floor(frontBox.minY);
        int minZ = Mth.floor(frontBox.minZ);
        int maxX = Mth.floor(frontBox.maxX);
        int maxY = Mth.floor(frontBox.maxY);
        int maxZ = Mth.floor(frontBox.maxZ);

        int broken = 0;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX && broken < MAX_BLOCKS_BROKEN_PER_TICK; x++) {
            for (int y = minY; y <= maxY && broken < MAX_BLOCKS_BROKEN_PER_TICK; y++) {
                for (int z = minZ; z <= maxZ && broken < MAX_BLOCKS_BROKEN_PER_TICK; z++) {
                    cursor.set(x, y, z);
                    BlockState state = serverLevel.getBlockState(cursor);
                    if (!isBreakableFoliage(state)) {
                        continue;
                    }
                    BlockPos pos = cursor.immutable();
                    if (serverLevel.destroyBlock(pos, false, dragon)) {
                        broken++;
                        serverLevel.sendParticles(
                                new BlockParticleOption(ParticleTypes.BLOCK, state),
                                pos.getX() + 0.5D,
                                pos.getY() + 0.5D,
                                pos.getZ() + 0.5D,
                                4,
                                0.30D,
                                0.30D,
                                0.30D,
                                0.08D
                        );
                    }
                }
            }
        }
    }

    private static boolean isBreakableFoliage(BlockState state) {
        if (state.isAir()) {
            return false;
        }
        return state.is(BlockTags.LEAVES)
                || state.is(Blocks.SNOW)
                || state.is(BlockTags.REPLACEABLE_BY_TREES)
                || state.getBlock() instanceof VineBlock;
    }
}
