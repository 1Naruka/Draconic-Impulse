package com.draconicimpulse.entity;

import com.draconicimpulse.compat.iaf.DragonKind;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.item.DragonTrophyItem;
import com.draconicimpulse.network.ModNetworking;
import com.draconicimpulse.network.S2CDragonSacrificeStatePacket;

import org.joml.Vector3f;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;

public final class DragonSacrificeHandler {
    private static final String TAG_SACRIFICING = "DraconicSacrificing";
    private static final String TAG_TICKS = "DraconicSacrificeTicks";
    private static final String TAG_OWNER = "DraconicSacrificeOwner";
    private static final String TAG_AIRBORNE = "DraconicSacrificeAirborne";
    private static final String TAG_LOCKED_Y = "DraconicSacrificeLockedY";
    private static final String TAG_LOCKED_YAW = "DraconicSacrificeLockedYaw";

    private static final DustParticleOptions FIRE_ASH = new DustParticleOptions(new Vector3f(1.0F, 0.72F, 0.24F), 2.2F);
    private static final DustParticleOptions ICE_ASH = new DustParticleOptions(new Vector3f(0.76F, 0.96F, 1.0F), 2.2F);
    private static final DustParticleOptions LIGHTNING_ASH = new DustParticleOptions(new Vector3f(0.74F, 0.56F, 1.0F), 2.2F);

    private boolean sacrificing = false;
    private int sacrificeTicks = 0;
    private int prevSacrificeTicks = 0;
    private boolean holdAirborne = false;
    private double lockedY = 0.0D;
    private float lockedYaw = 0.0F;
    @Nullable
    private UUID ownerUuid = null;

    public boolean isSacrificing() {
        return sacrificing;
    }

    public int getSacrificeTicks() {
        return sacrificeTicks;
    }

    public float getInterpolatedProgress(float partialTick) {
        if (!sacrificing) {
            return 0.0F;
        }
        float interp = Mth.lerp(partialTick, prevSacrificeTicks, sacrificeTicks);
        return Mth.clamp(interp / (float) DragonSacrificeAccess.SACRIFICE_DURATION_TICKS, 0.0F, 1.0F);
    }

    public void beginSacrifice(
            TamableAnimal self,
            @Nullable Player owner,
            DragonHoverRecallHandler hoverRecall,
            DragonRescueHandler rescueHandler
    ) {
        if (sacrificing || self.level().isClientSide) {
            return;
        }

        hoverRecall.clearHoverPlatformState();
        hoverRecall.cancelWhistleRecall();
        hoverRecall.cancelOrbitMode(self);
        rescueHandler.cancelAerialRescue(self);

        IafCompat.dragon(self).iaf$setBreathingFire(false);
        IafCompat.dragon(self).iaf$setFireStopTicks(0);

        boolean airborne = !self.onGround()
                && (IafCompat.dragon(self).iaf$isFlying() || IafCompat.dragon(self).iaf$isHovering() || DragonPlatform.isAirborneAboveGround(self, 1.5D));

        List<Entity> passengers = new ArrayList<>(self.getPassengers());
        for (int i = 0; i < passengers.size(); i++) {
            Entity passenger = passengers.get(i);
            passenger.stopRiding();
            passenger.resetFallDistance();
            passenger.fallDistance = 0.0F;
            if (passenger instanceof LivingEntity living && (airborne || !living.onGround())) {
                living.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 240, 0, false, true, true));
            }
            double sideAngle = (self.yBodyRot * Mth.DEG_TO_RAD) + (i % 2 == 0 ? Mth.HALF_PI : -Mth.HALF_PI);
            double pushScale = 0.30D + i * 0.08D;
            passenger.setDeltaMovement(
                    Math.cos(sideAngle) * pushScale,
                    airborne ? 0.18D : 0.10D,
                    Math.sin(sideAngle) * pushScale
            );
            passenger.hurtMarked = true;
        }

        this.sacrificing = true;
        this.sacrificeTicks = 0;
        this.prevSacrificeTicks = 0;
        this.holdAirborne = airborne;
        this.lockedY = self.getY();
        this.lockedYaw = self.yBodyRot;
        this.ownerUuid = owner != null ? owner.getUUID() : self.getOwnerUUID();

        self.setInvulnerable(true);
        self.setTarget(null);
        self.setLastHurtByMob(null);
        self.getNavigation().stop();
        self.setDeltaMovement(Vec3.ZERO);
        self.clearFire();
        self.fallDistance = 0.0F;

        if (airborne) {
            self.setNoGravity(true);
            IafCompat.dragon(self).iaf$setFlying(true);
            IafCompat.dragon(self).iaf$setHovering(true);
            self.setOrderedToSit(false);
            IafCompat.dragon(self).iaf$setInSittingPose(false);
        } else {
            self.setNoGravity(false);
            IafCompat.dragon(self).iaf$setFlying(false);
            IafCompat.dragon(self).iaf$setHovering(false);
            self.setOrderedToSit(false);
            IafCompat.dragon(self).iaf$setInSittingPose(false);
        }

        broadcastState(self, owner instanceof ServerPlayer sp ? sp : null);
    }

    public boolean handleTravel(TamableAnimal self) {
        if (!sacrificing) {
            return false;
        }
        if (!self.level().isClientSide && !holdAirborne && !self.onGround()) {
            self.move(MoverType.SELF, new Vec3(0.0D, -0.22D, 0.0D));
        }
        self.setDeltaMovement(Vec3.ZERO);
        self.calculateEntityAnimation(false);
        return true;
    }

    public void tickServer(TamableAnimal self) {
        if (!sacrificing || !(self.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        this.prevSacrificeTicks = this.sacrificeTicks;

        self.setInvulnerable(true);
        self.setTarget(null);
        self.setLastHurtByMob(null);
        self.getNavigation().stop();
        IafCompat.dragon(self).iaf$setBreathingFire(false);
        IafCompat.dragon(self).iaf$setFireStopTicks(0);
        self.clearFire();
        self.fallDistance = 0.0F;

        if (!self.getPassengers().isEmpty()) {
            for (Entity p : new ArrayList<>(self.getPassengers())) {
                p.stopRiding();
            }
        }

        if (holdAirborne) {
            self.setNoGravity(true);
            IafCompat.dragon(self).iaf$setFlying(true);
            IafCompat.dragon(self).iaf$setHovering(true);
            IafCompat.dragon(self).iaf$setFlyTicks(40);
            IafCompat.dragon(self).iaf$setHoverTicks(0);
            double dy = Mth.clamp((lockedY - self.getY()) * 0.25D, -0.06D, 0.06D);
            if (Math.abs(dy) > 0.002D) {
                self.setPos(self.getX(), self.getY() + dy, self.getZ());
            }
            self.setDeltaMovement(Vec3.ZERO);
        } else {
            self.setNoGravity(false);
            IafCompat.dragon(self).iaf$setFlying(false);
            IafCompat.dragon(self).iaf$setHovering(false);
            self.setDeltaMovement(Vec3.ZERO);
        }

        self.yBodyRot = lockedYaw;
        self.setYRot(lockedYaw);
        self.yHeadRot = lockedYaw;
        IafCompat.dragon(self).iaf$setDragonPitch(Mth.lerp(0.15F, IafCompat.dragon(self).iaf$getDragonPitch(), 0.0F));

        this.sacrificeTicks++;

        if (this.sacrificeTicks % 40 == 0 && this.sacrificeTicks < DragonSacrificeAccess.SACRIFICE_DURATION_TICKS) {
            broadcastState(self, null);
        }

        if (this.sacrificeTicks >= DragonSacrificeAccess.SACRIFICE_DURATION_TICKS) {
            completeSacrifice(self, serverLevel);
        }
    }

    public void tickClient(TamableAnimal self) {
        this.prevSacrificeTicks = this.sacrificeTicks;
        if (!sacrificing) {
            return;
        }
        if (this.sacrificeTicks < DragonSacrificeAccess.SACRIFICE_DURATION_TICKS) {
            this.sacrificeTicks++;
        }
        self.setDeltaMovement(Vec3.ZERO);
    }

    public void applyClientState(boolean active, int ticks) {
        this.sacrificing = active;
        int clamped = Mth.clamp(ticks, 0, DragonSacrificeAccess.SACRIFICE_DURATION_TICKS);
        if (!active) {
            this.sacrificeTicks = 0;
            this.prevSacrificeTicks = 0;
        } else if (Math.abs(this.sacrificeTicks - clamped) > 4 || this.prevSacrificeTicks == 0) {
            this.sacrificeTicks = clamped;
            this.prevSacrificeTicks = Math.max(0, clamped - 1);
        }
    }

    public void syncToPlayer(TamableAnimal self, ServerPlayer target) {
        if (!sacrificing || self.level().isClientSide) {
            return;
        }
        ModNetworking.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> target),
                new S2CDragonSacrificeStatePacket(self.getId(), true, sacrificeTicks)
        );
    }

    public void saveData(CompoundTag tag) {
        if (!sacrificing) {
            return;
        }
        tag.putBoolean(TAG_SACRIFICING, true);
        tag.putInt(TAG_TICKS, sacrificeTicks);
        tag.putBoolean(TAG_AIRBORNE, holdAirborne);
        tag.putDouble(TAG_LOCKED_Y, lockedY);
        tag.putFloat(TAG_LOCKED_YAW, lockedYaw);
        if (ownerUuid != null) {
            tag.putUUID(TAG_OWNER, ownerUuid);
        }
    }

    public void loadData(CompoundTag tag) {
        this.sacrificing = tag.getBoolean(TAG_SACRIFICING);
        this.sacrificeTicks = Mth.clamp(tag.getInt(TAG_TICKS), 0, DragonSacrificeAccess.SACRIFICE_DURATION_TICKS);
        this.prevSacrificeTicks = this.sacrificeTicks;
        this.holdAirborne = tag.getBoolean(TAG_AIRBORNE);
        this.lockedY = tag.getDouble(TAG_LOCKED_Y);
        this.lockedYaw = tag.getFloat(TAG_LOCKED_YAW);
        this.ownerUuid = tag.hasUUID(TAG_OWNER) ? tag.getUUID(TAG_OWNER) : null;
    }

    private void broadcastState(TamableAnimal self, @Nullable ServerPlayer extraRecipient) {
        S2CDragonSacrificeStatePacket packet = new S2CDragonSacrificeStatePacket(self.getId(), sacrificing, sacrificeTicks);
        ModNetworking.CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> self), packet);
        if (extraRecipient != null) {
            ModNetworking.CHANNEL.send(PacketDistributor.PLAYER.with(() -> extraRecipient), packet);
        }
    }

    private void completeSacrifice(TamableAnimal self, ServerLevel level) {
        Vec3 center = DragonMath.computeSpinePivotPos(self, 1.0F);
        float scale = Math.max(0.8F, IafCompat.dragon(self).iaf$getRenderSize() / 3.0F);

        level.playSound(null, center.x, center.y, center.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.NEUTRAL, 2.2F, 0.72F);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 2.4F, 0.65F);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.SOUL_ESCAPE, SoundSource.NEUTRAL, 2.0F, 0.85F);

        ParticleOptions dust;
        ParticleOptions accent;
        if (IafCompat.dragon(self).iaf$getDragonKind() == DragonKind.ICE) {
            dust = ICE_ASH;
            accent = ParticleTypes.SNOWFLAKE;
        } else if (IafCompat.dragon(self).iaf$getDragonKind() == DragonKind.LIGHTNING) {
            dust = LIGHTNING_ASH;
            accent = ParticleTypes.ELECTRIC_SPARK;
        } else {
            dust = FIRE_ASH;
            accent = ParticleTypes.FLAME;
        }

        double spreadXZ = 2.4D * scale;
        double spreadY = 1.4D * scale;
        sendLongRangeParticles(level, dust, center.x, center.y, center.z, 90, spreadXZ, spreadY, spreadXZ, 0.08D);
        sendLongRangeParticles(level, accent, center.x, center.y, center.z, 65, spreadXZ, spreadY, spreadXZ, 0.12D);
        sendLongRangeParticles(level, ParticleTypes.END_ROD, center.x, center.y + 0.5D, center.z, 35, spreadXZ * 0.8D, spreadY, spreadXZ * 0.8D, 0.09D);

        UUID resolvedOwner = this.ownerUuid != null ? this.ownerUuid : self.getOwnerUUID();
        if (resolvedOwner != null) {
            ServerPlayer ownerPlayer = level.getServer().getPlayerList().getPlayer(resolvedOwner);
            if (ownerPlayer != null) {
                ownerPlayer.displayClientMessage(
                        Component.translatable("message.draconicimpulse.dragon_sacrifice_complete", self.getDisplayName())
                                .withStyle(ChatFormatting.GRAY),
                        true
                );
            }
        }

        ItemStack trophy = DragonTrophyItem.createForDragon(self, level);
        ItemEntity drop = new ItemEntity(level, center.x, center.y, center.z, trophy);
        drop.setNoGravity(true);
        drop.setInvulnerable(true);
        drop.setDeltaMovement(Vec3.ZERO);
        drop.setDefaultPickUpDelay();
        drop.setUnlimitedLifetime();
        level.addFreshEntity(drop);

        self.discard();
    }

    private static void sendLongRangeParticles(
            ServerLevel level,
            ParticleOptions particle,
            double x, double y, double z,
            int count,
            double dx, double dy, double dz,
            double speed
    ) {
        final double maxDistSq = 224.0D * 224.0D;
        for (ServerPlayer viewer : level.players()) {
            if (viewer.distanceToSqr(x, y, z) <= maxDistSq) {
                level.sendParticles(viewer, particle, true, x, y, z, count, dx, dy, dz, speed);
            }
        }
    }
}
