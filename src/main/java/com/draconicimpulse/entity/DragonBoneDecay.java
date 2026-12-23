package com.draconicimpulse.entity;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafDragon;

import org.joml.Vector3f;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

public final class DragonBoneDecay {
    public static final String NBT_KEY = "di_bone_decay_ticks";
    private static final int CHECK_INTERVAL_TICKS = 20;
    private static final double LOOT_PAUSE_RADIUS = 8.0D;
    private static final DustParticleOptions BONE_DUST =
            new DustParticleOptions(new Vector3f(0.86F, 0.84F, 0.76F), 1.15F);

    private int decayTicks = 0;

    public void saveData(CompoundTag tag) {
        if (this.decayTicks > 0) {
            tag.putInt(NBT_KEY, this.decayTicks);
        }
    }

    public void loadData(CompoundTag tag) {
        this.decayTicks = Math.max(0, tag.getInt(NBT_KEY));
    }

    public void tickServer(TamableAnimal self, boolean fallingCrash) {
        if (!DraconicImpulseConfig.isDragonBoneDecayEnabled()) {
            return;
        }
        IafDragon dragon = IafCompat.dragon(self);
        if (!dragon.iaf$isModelDead() && !dragon.iaf$isSkeletal()) {
            this.decayTicks = 0;
            return;
        }
        if (fallingCrash || self.hasCustomName()) {
            return;
        }
        if (self.tickCount % CHECK_INTERVAL_TICKS != 0) {
            return;
        }

        if (isPlayerNearby(self)) {
            return;
        }

        this.decayTicks += CHECK_INTERVAL_TICKS;
        int maxTicks = Math.max(1, DraconicImpulseConfig.getDragonBoneDecayMinutes()) * 60 * 20;
        if (this.decayTicks >= maxTicks) {
            spawnBoneDust(self);
            self.discard();
        }
    }

    private static boolean isPlayerNearby(TamableAnimal self) {
        return self.level().getNearestPlayer(
                self.getX(), self.getY(), self.getZ(),
                LOOT_PAUSE_RADIUS,
                entity -> entity instanceof Player p && !p.isSpectator()
        ) != null;
    }

    private static void spawnBoneDust(TamableAnimal self) {
        if (!(self.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        AABB box = self.getBoundingBox();
        double cx = (box.minX + box.maxX) * 0.5D;
        double cy = box.minY + Math.max(0.4D, box.getYsize() * 0.4D);
        double cz = (box.minZ + box.maxZ) * 0.5D;
        double sx = Math.max(0.6D, box.getXsize() * 0.35D);
        double sy = Math.max(0.3D, box.getYsize() * 0.25D);
        double sz = Math.max(0.6D, box.getZsize() * 0.35D);

        serverLevel.sendParticles(BONE_DUST, cx, cy, cz, 24, sx, sy, sz, 0.02D);
        serverLevel.sendParticles(ParticleTypes.POOF, cx, cy, cz, 10, sx, sy, sz, 0.03D);
    }
}
