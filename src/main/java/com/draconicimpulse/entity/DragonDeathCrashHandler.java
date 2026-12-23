package com.draconicimpulse.entity;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.DragonKind;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafDragon;
import com.draconicimpulse.network.ModNetworking;
import com.draconicimpulse.network.S2CDragonDeathCrashPacket;

import org.joml.Vector3f;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;

@Mod.EventBusSubscriber(modid = DraconicImpulse.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DragonDeathCrashHandler {
    private static final double MIN_TRIGGER_HEIGHT = 3.0D;
    private static final double GRAVITY_ACCEL = 0.14D;
    private static final double TERMINAL_FALL_SPEED = 2.6D;
    private static final double HORIZ_DRAG = 0.965D;
    private static final int MAX_CRASH_TICKS = 180;
    private static final int MAX_CRATER_BLOCKS = 420;
    private static final double SYNC_BROADCAST_RANGE = 224.0D;
    // Distance 2 => level 31 (ENTITY_TICKING on dragon's chunk, 1-chunk BLOCK_TICKING border); 200t (10s) failsafe TTL
    private static final int CRASH_TICKET_DISTANCE = 2;
    private static final TicketType<Integer> CRASH_FALL_TICKET =
            TicketType.create("draconicimpulse_crash_fall", Integer::compareTo, 200);

    private static final DustParticleOptions FIRE_SPARK = new DustParticleOptions(new Vector3f(1.0F, 0.45F, 0.12F), 1.35F);
    private static final DustParticleOptions ICE_SPARK = new DustParticleOptions(new Vector3f(0.62F, 0.92F, 1.0F), 1.35F);
    private static final DustParticleOptions LIGHTNING_SPARK = new DustParticleOptions(new Vector3f(0.70F, 0.50F, 1.0F), 1.35F);

    private boolean fallingCrash = false;
    private boolean crashChecked = false;
    private double crashStartY = 0.0D;
    private int crashStage = 1;
    private int crashTicks = 0;
    private double crashVx = 0.0D;
    private double crashVy = 0.0D;
    private double crashVz = 0.0D;
    @Nullable
    private ChunkPos ticketChunk = null;
    private int ticketKey = 0;

    @SubscribeEvent
    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof DragonDeathCrashAccess crash) {
            crash.draconicimpulse$releaseCrashTicket();
        }
    }

    private float crashProgress = 0.0F;
    private float prevCrashProgress = 0.0F;
    private float crashPitchDeg = 0.0F;
    private float prevCrashPitchDeg = 0.0F;
    private float crashRollDeg = 0.0F;
    private float prevCrashRollDeg = 0.0F;

    public boolean isFallingCrash() {
        return this.fallingCrash;
    }

    public float getCrashProgress(float partialTick) {
        return Mth.lerp(partialTick, this.prevCrashProgress, this.crashProgress);
    }

    public float getCrashPitchDeg(float partialTick) {
        return Mth.lerp(partialTick, this.prevCrashPitchDeg, this.crashPitchDeg);
    }

    public float getCrashRollDeg(float partialTick) {
        return Mth.lerp(partialTick, this.prevCrashRollDeg, this.crashRollDeg);
    }

    public void applyClientState(boolean falling, double startY, int stage) {
        this.fallingCrash = falling;
        this.crashStartY = startY;
        this.crashStage = Mth.clamp(stage, 1, 5);
        if (!falling) {
            this.crashTicks = 0;
            this.crashProgress = 0.0F;
            this.prevCrashProgress = 0.0F;
            this.crashPitchDeg = 0.0F;
            this.prevCrashPitchDeg = 0.0F;
            this.crashRollDeg = 0.0F;
            this.prevCrashRollDeg = 0.0F;
        }
    }

    public void saveData(CompoundTag tag) {
        if (this.fallingCrash) {
            tag.putBoolean("di_falling_crash", true);
            tag.putDouble("di_crash_start_y", this.crashStartY);
            tag.putInt("di_crash_stage", this.crashStage);
        }
        if (this.crashChecked) {
            tag.putBoolean("di_crash_checked", true);
        }
    }

    public void loadData(CompoundTag tag) {
        this.fallingCrash = tag.getBoolean("di_falling_crash");
        this.crashStartY = tag.getDouble("di_crash_start_y");
        this.crashStage = Mth.clamp(tag.getInt("di_crash_stage"), 1, 5);
        this.crashChecked = tag.getBoolean("di_crash_checked");
    }

    public void tickServer(TamableAnimal self) {
        IafDragon dragon = IafCompat.dragon(self);
        boolean dead = dragon.iaf$isModelDead();
        if (!dead) {
            releaseCrashTicket(self);
            if (this.fallingCrash) {
                this.fallingCrash = false;
                syncState(self);
            }
            this.crashChecked = false;
            this.crashTicks = 0;
            return;
        }

        if (!this.crashChecked) {
            this.crashChecked = true;
            if (DraconicImpulseConfig.isDragonAerialDeathCrashEnabled()
                    && !dragon.iaf$isSkeletal()
                    && !self.onGround()
                    && !isInDeepWater(self)
                    && isAtLeastBlocksAboveGround(self, MIN_TRIGGER_HEIGHT)) {
                beginCrash(self, dragon);
            }
        }

        if (!this.fallingCrash) {
            releaseCrashTicket(self);
            return;
        }

        if (isInDeepWater(self)) {
            finishCrash(self, dragon, true);
            return;
        }

        updateCrashTicket(self);

        this.crashTicks++;
        this.crashVy = Math.max(-TERMINAL_FALL_SPEED, this.crashVy - GRAVITY_ACCEL);
        this.crashVx *= HORIZ_DRAG;
        this.crashVz *= HORIZ_DRAG;

        Vec3 motion = new Vec3(this.crashVx, this.crashVy, this.crashVz);
        self.setNoGravity(false);
        self.setDeltaMovement(motion);
        self.move(MoverType.SELF, motion);
        self.hasImpulse = true;
        if ((this.crashTicks & 3) == 0) {
            self.hurtMarked = true;
        }

        boolean hitWater = self.isInWater();
        boolean hitGround = self.onGround() || self.verticalCollisionBelow;
        if (hitWater || hitGround || this.crashTicks >= MAX_CRASH_TICKS || self.getY() <= self.level().getMinBuildHeight() + 1) {
            finishCrash(self, dragon, hitWater);
        }
    }

    public void tickClient(TamableAnimal self, boolean syncedFalling) {
        this.prevCrashProgress = this.crashProgress;
        this.prevCrashPitchDeg = this.crashPitchDeg;
        this.prevCrashRollDeg = this.crashRollDeg;

        IafDragon dragon = IafCompat.dragon(self);
        boolean active = dragon.iaf$isModelDead() && (this.fallingCrash || syncedFalling) && !self.onGround() && !self.isInWater();
        if (!active) {
            this.crashProgress = 0.0F;
            this.crashPitchDeg = 0.0F;
            this.crashRollDeg = 0.0F;
            this.crashTicks = 0;
            return;
        }

        this.crashTicks++;
        this.crashProgress = Mth.clamp(this.crashProgress + 0.09F, 0.0F, 1.0F);
        float targetPitch = 64.0F * this.crashProgress;
        float wobble = Mth.sin((self.tickCount + this.crashTicks) * 0.24F) * 14.0F * this.crashProgress;
        this.crashPitchDeg = Mth.lerp(0.25F, this.crashPitchDeg, targetPitch);
        this.crashRollDeg = Mth.lerp(0.22F, this.crashRollDeg, wobble);

        spawnFallTrailParticles(self, dragon);
    }

    private void beginCrash(TamableAnimal self, IafDragon dragon) {
        this.fallingCrash = true;
        this.crashStartY = self.getY();
        this.crashStage = Mth.clamp(dragon.iaf$getDragonStage(), 1, 5);
        this.crashTicks = 0;

        dragon.iaf$setFlying(false);
        dragon.iaf$setHovering(false);
        dragon.iaf$setBreathingFire(false);
        if (self.isVehicle()) {
            self.ejectPassengers();
        }

        Vec3 vel = self.getDeltaMovement();
        this.crashVx = Mth.clamp(vel.x, -0.65D, 0.65D);
        this.crashVz = Mth.clamp(vel.z, -0.65D, 0.65D);
        if (this.crashVx * this.crashVx + this.crashVz * this.crashVz < 0.01D) {
            float yawRad = self.yBodyRot * Mth.DEG_TO_RAD;
            this.crashVx = -Mth.sin(yawRad) * 0.18D;
            this.crashVz = Mth.cos(yawRad) * 0.18D;
        }
        this.crashVy = Math.min(vel.y, -0.25D);
        updateCrashTicket(self);
        syncState(self);
    }

    private void finishCrash(TamableAnimal self, IafDragon dragon, boolean waterImpact) {
        this.fallingCrash = false;
        this.crashTicks = 0;
        releaseCrashTicket(self);
        self.setDeltaMovement(Vec3.ZERO);
        syncState(self);

        double dropHeight = Math.max(MIN_TRIGGER_HEIGHT, this.crashStartY - self.getY());
        int stage = Mth.clamp(this.crashStage, 1, 5);
        float stageFactor = (stage - 1) / 4.0F;
        float heightFactor = Mth.clamp((float) ((dropHeight - MIN_TRIGGER_HEIGHT) / 45.0D), 0.0F, 1.0F);
        float power = Mth.clamp(0.28F + stageFactor * 0.45F + heightFactor * 0.45F, 0.28F, 1.25F);

        Level level = self.level();
        if (waterImpact) {
            level.playSound(null, self.getX(), self.getY(), self.getZ(),
                    SoundEvents.GENERIC_SPLASH, SoundSource.HOSTILE, 1.8F + power * 1.4F, 0.62F - power * 0.12F);
            level.playSound(null, self.getX(), self.getY(), self.getZ(),
                    SoundEvents.HOSTILE_SPLASH, SoundSource.HOSTILE, 1.4F + power, 0.55F);
        } else {
            level.playSound(null, self.getX(), self.getY(), self.getZ(),
                    SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.4F + power * 1.4F, 0.58F - power * 0.14F);
            level.playSound(null, self.getX(), self.getY(), self.getZ(),
                    SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.1F + power * 0.9F, 0.48F - power * 0.08F);
        }

        applyRadialImpact(self, stage, dropHeight, power, waterImpact);

        if (!waterImpact
                && DraconicImpulseConfig.isDragonDeathCrashBreaksBlocksEnabled()
                && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            carveCrater(self, stage, heightFactor);
        }

        ModNetworking.CHANNEL.send(
                PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                        self.getX(), self.getY(), self.getZ(), SYNC_BROADCAST_RANGE, self.level().dimension())),
                S2CDragonDeathCrashPacket.impact(
                        self.getId(),
                        self.getX(),
                        self.getY(),
                        self.getZ(),
                        (float) dropHeight,
                        stage,
                        waterImpact,
                        dragon.iaf$getDragonKind()
                )
        );
    }

    private void applyRadialImpact(TamableAnimal self, int stage, double dropHeight, float power, boolean waterImpact) {
        double radius = Mth.clamp(3.2D + stage * 1.45D + dropHeight * 0.08D, 3.8D, 14.0D);
        float maxDamage = Mth.clamp(3.0F + stage * 3.5F + (float) dropHeight * 0.35F, 4.0F, 42.0F);
        if (waterImpact) {
            maxDamage *= 0.45F;
        }

        AABB area = self.getBoundingBox().inflate(radius, 3.5D, radius);
        UUID ownerUuid = self.getOwnerUUID();
        LivingEntity owner = self.getOwner();

        List<LivingEntity> targets = self.level().getEntitiesOfClass(LivingEntity.class, area, target -> {
            if (target == self || !target.isAlive() || self.hasPassenger(target) || target.getRootVehicle() == self) {
                return false;
            }
            if (target instanceof Player p && (p.isCreative() || p.isSpectator())) {
                return false;
            }
            return !DragonFriendlyFire.isProtectedAlly(self, owner, ownerUuid, target);
        });

        if (targets.isEmpty()) {
            return;
        }

        DamageSource source = self.damageSources().mobAttack(self);
        double radiusSqr = radius * radius;
        double kbBase = 0.75D + power * 1.25D;
        double liftBase = 0.28D + power * 0.45D;

        for (LivingEntity target : targets) {
            double dx = target.getX() - self.getX();
            double dz = target.getZ() - self.getZ();
            double distSqr = dx * dx + dz * dz;
            if (distSqr > radiusSqr) {
                continue;
            }
            double dist = Math.max(0.25D, Math.sqrt(distSqr));
            double falloff = 1.0D - (dist / radius) * 0.65D;
            target.hurt(source, (float) (maxDamage * falloff));
            target.push((dx / dist) * kbBase * falloff, liftBase * falloff, (dz / dist) * kbBase * falloff);
            target.hurtMarked = true;
        }
    }

    private void carveCrater(TamableAnimal self, int stage, float heightFactor) {
        Level level = self.level();
        double radius = Mth.clamp(1.5D + stage * 0.85D + heightFactor * 2.1D, 1.8D, 7.2D);
        double depth = Mth.clamp(1.0D + stage * 0.45D + heightFactor * 1.35D, 1.2D, 4.0D);

        int cx = Mth.floor(self.getX());
        int cy = Mth.floor(self.getY());
        int cz = Mth.floor(self.getZ());
        int rCeil = Mth.ceil(radius);
        int dCeil = Mth.ceil(depth);
        int broken = 0;

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dy = 1; dy >= -dCeil && broken < MAX_CRATER_BLOCKS; dy--) {
            int y = cy + dy;
            if (y <= level.getMinBuildHeight() + 1) {
                continue;
            }
            double ny = dy < 0 ? (-dy / depth) : (dy / 1.5D);
            for (int dx = -rCeil; dx <= rCeil && broken < MAX_CRATER_BLOCKS; dx++) {
                for (int dz = -rCeil; dz <= rCeil && broken < MAX_CRATER_BLOCKS; dz++) {
                    double nx = dx / radius;
                    double nz = dz / radius;
                    if (nx * nx + nz * nz + ny * ny > 1.0D) {
                        continue;
                    }
                    pos.set(cx + dx, y, cz + dz);
                    if (!level.isLoaded(pos)) {
                        continue;
                    }
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir() || !state.getFluidState().isEmpty()) {
                        continue;
                    }
                    float hardness = state.getDestroySpeed(level, pos);
                    if (hardness < 0.0F || hardness >= 50.0F) {
                        continue;
                    }
                    if (state.hasBlockEntity() || level.getBlockEntity(pos) != null) {
                        continue;
                    }
                    if (state.is(BlockTags.WITHER_IMMUNE) || state.is(BlockTags.DRAGON_IMMUNE)) {
                        continue;
                    }
                    if (level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS)) {
                        broken++;
                    }
                }
            }
        }

        if (broken > 0) {
            double settleY = self.getY();
            for (int i = 1; i <= dCeil + 1; i++) {
                pos.set(cx, cy - i, cz);
                if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                    settleY = (cy - i) + 1.0D;
                    break;
                }
            }
            if (settleY < self.getY()) {
                self.setPos(self.getX(), settleY, self.getZ());
            }
        }
    }

    private void spawnFallTrailParticles(TamableAnimal self, IafDragon dragon) {
        Level level = self.level();
        RandomSource rng = level.random;
        float scale = Mth.clamp(dragon.iaf$getRenderSize() / 3.0F, 0.5F, 2.5F);
        double spread = 0.65D * scale;
        double x = self.getX();
        double y = self.getY() + self.getBbHeight() * 0.45D;
        double z = self.getZ();

        int smokeCount = 2 + (int) (scale * 1.5F);
        for (int i = 0; i < smokeCount; i++) {
            double ox = (rng.nextDouble() - 0.5D) * spread * 2.0D;
            double oy = (rng.nextDouble() - 0.5D) * spread;
            double oz = (rng.nextDouble() - 0.5D) * spread * 2.0D;
            level.addParticle(
                    rng.nextBoolean() ? ParticleTypes.CLOUD : ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    x + ox, y + oy, z + oz,
                    (rng.nextDouble() - 0.5D) * 0.08D, 0.16D + rng.nextDouble() * 0.18D, (rng.nextDouble() - 0.5D) * 0.08D
            );
        }

        DragonKind kind = dragon.iaf$getDragonKind();
        int sparkCount = 2 + (int) scale;
        for (int i = 0; i < sparkCount; i++) {
            double ox = (rng.nextDouble() - 0.5D) * spread * 2.2D;
            double oy = (rng.nextDouble() - 0.5D) * spread;
            double oz = (rng.nextDouble() - 0.5D) * spread * 2.2D;
            if (kind == DragonKind.ICE) {
                level.addParticle(rng.nextBoolean() ? ParticleTypes.SNOWFLAKE : ICE_SPARK,
                        x + ox, y + oy, z + oz,
                        (rng.nextDouble() - 0.5D) * 0.12D, 0.14D, (rng.nextDouble() - 0.5D) * 0.12D);
            } else if (kind == DragonKind.LIGHTNING) {
                level.addParticle(rng.nextBoolean() ? ParticleTypes.ELECTRIC_SPARK : LIGHTNING_SPARK,
                        x + ox, y + oy, z + oz,
                        (rng.nextDouble() - 0.5D) * 0.16D, 0.14D, (rng.nextDouble() - 0.5D) * 0.16D);
            } else {
                level.addParticle(rng.nextBoolean() ? ParticleTypes.FLAME : FIRE_SPARK,
                        x + ox, y + oy, z + oz,
                        (rng.nextDouble() - 0.5D) * 0.12D, 0.16D, (rng.nextDouble() - 0.5D) * 0.12D);
            }
        }
    }

    public void releaseCrashTicket(TamableAnimal self) {
        if (this.ticketChunk == null) {
            return;
        }
        if (self.level() instanceof ServerLevel serverLevel) {
            serverLevel.getChunkSource().removeRegionTicket(CRASH_FALL_TICKET, this.ticketChunk, CRASH_TICKET_DISTANCE, this.ticketKey);
        }
        this.ticketChunk = null;
    }

    private void updateCrashTicket(TamableAnimal self) {
        if (!(self.level() instanceof ServerLevel serverLevel) || !this.fallingCrash || self.isRemoved()) {
            releaseCrashTicket(self);
            return;
        }
        ChunkPos cur = self.chunkPosition();
        if (this.ticketChunk != null && !this.ticketChunk.equals(cur)) {
            serverLevel.getChunkSource().removeRegionTicket(CRASH_FALL_TICKET, this.ticketChunk, CRASH_TICKET_DISTANCE, this.ticketKey);
            this.ticketChunk = null;
        }
        if (this.ticketChunk == null) {
            this.ticketKey = self.getId();
            serverLevel.getChunkSource().addRegionTicket(CRASH_FALL_TICKET, cur, CRASH_TICKET_DISTANCE, this.ticketKey);
            this.ticketChunk = cur;
        }
    }

    private void syncState(TamableAnimal self) {
        if (self.level().isClientSide) {
            return;
        }
        ModNetworking.CHANNEL.send(
                PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                        self.getX(), self.getY(), self.getZ(), SYNC_BROADCAST_RANGE, self.level().dimension())),
                S2CDragonDeathCrashPacket.state(self.getId(), this.fallingCrash, this.crashStartY, this.crashStage)
        );
    }

    private static boolean isInDeepWater(TamableAnimal self) {
        if (!self.isInWater()) {
            return false;
        }
        if (self.getFluidHeight(FluidTags.WATER) >= 1.2D) {
            return true;
        }
        BlockPos feet = self.blockPosition();
        return self.level().getFluidState(feet).is(FluidTags.WATER)
                && self.level().getFluidState(feet.below()).is(FluidTags.WATER);
    }

    private static boolean isAtLeastBlocksAboveGround(TamableAnimal self, double minBlocks) {
        Level level = self.level();
        int bx = Mth.floor(self.getX());
        int bz = Mth.floor(self.getZ());
        int startY = Mth.floor(self.getY() - 0.05D);
        int checkDepth = Mth.ceil(minBlocks);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dy = 0; dy < checkDepth; dy++) {
            int y = startY - dy;
            if (y < level.getMinBuildHeight()) {
                return true;
            }
            pos.set(bx, y, bz);
            BlockState state = level.getBlockState(pos);
            if (!state.getFluidState().isEmpty() || !state.getCollisionShape(level, pos).isEmpty()) {
                double surfaceY = y + 1.0D;
                return (self.getY() - surfaceY) >= minBlocks;
            }
        }
        return true;
    }
}
