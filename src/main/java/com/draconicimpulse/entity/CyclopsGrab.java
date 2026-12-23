package com.draconicimpulse.entity;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafCyclops;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;

public final class CyclopsGrab {
    private static final double STOMP_RANGE_SQ = 12.0D;

    private CyclopsGrab() {
    }

    public static boolean isGrabLocked(Player player) {
        if (player == null || !player.isAlive() || player.isRemoved()) {
            return false;
        }
        if (player.isCreative() || player.isSpectator()) {
            return false;
        }
        if (player instanceof ServerPlayer sp && sp.hasDisconnected()) {
            return false;
        }
        Entity vehicle = player.getVehicle();
        if (!(vehicle instanceof Mob cyclops) || !IafCompat.isCyclops(cyclops)) {
            return false;
        }
        if (!cyclops.isAlive() || cyclops.isRemoved()) {
            return false;
        }
        return !IafCompat.cyclops(cyclops).di$grabState().isAllowingRelease();
    }

    @SubscribeEvent
    public static void onEntityMount(EntityMountEvent event) {
        if (event.getLevel().isClientSide) {
            return;
        }
        if (!(event.getEntityBeingMounted() instanceof Mob cyclops) || !IafCompat.isCyclops(cyclops)) {
            return;
        }
        State state = IafCompat.cyclops(cyclops).di$grabState();
        if (event.isMounting()) {
            if (state.isOnCooldown()) {
                event.setCanceled(true);
                return;
            }
            state.onGrabStarted(event.getEntityMounting().getId());
        } else if (event.isDismounting()) {
            if (event.getEntityMounting() instanceof Player player && isGrabLocked(player)) {
                event.setCanceled(true);
                return;
            }
            state.onGrabEnded();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDamage(LivingDamageEvent event) {
        if (event.getEntity().level().isClientSide) {
            return;
        }
        if (!(event.getEntity() instanceof Mob cyclops) || !IafCompat.isCyclops(cyclops)) {
            return;
        }
        float damage = event.getAmount();
        if (damage <= 0.0F || !cyclops.isVehicle()) {
            return;
        }
        IafCyclops iaf = IafCompat.cyclops(cyclops);
        State state = iaf.di$grabState();
        Entity passenger = cyclops.getFirstPassenger();
        if (passenger != null && passenger.getId() != state.grabbedId) {
            state.onGrabStarted(passenger.getId());
        }
        state.accumulatedDamage += damage;
        if (state.accumulatedDamage > DraconicImpulseConfig.getCyclopsGrabEscapeDamage()) {
            forceRelease(cyclops, iaf, state);
        }
    }

    private static void forceRelease(Mob cyclops, IafCyclops iaf, State state) {
        List<Entity> passengers = new ArrayList<>(cyclops.getPassengers());
        state.allowingRelease = true;
        try {
            for (Entity passenger : passengers) {
                passenger.stopRiding();
                pushAwaySafely(cyclops, passenger);
            }
        } finally {
            state.allowingRelease = false;
        }
        state.onGrabEnded();
        if (iaf.iaf$getAnimationKind() == IafCyclops.ANIM_EATPLAYER) {
            iaf.iaf$clearAnimation();
        }
    }

    private static void pushAwaySafely(Mob cyclops, Entity passenger) {
        double dx = passenger.getX() - cyclops.getX();
        double dz = passenger.getZ() - cyclops.getZ();
        double len = Math.hypot(dx, dz);
        if (len < 1.0E-4D) {
            float rad = cyclops.yBodyRot * Mth.DEG_TO_RAD;
            dx = -Mth.sin(rad);
            dz = Mth.cos(rad);
        } else {
            dx /= len;
            dz /= len;
        }
        passenger.fallDistance = 0.0F;
        passenger.setDeltaMovement(dx * 0.55D, 0.25D, dz * 0.55D);
        passenger.hurtMarked = true;
    }

    private static boolean isValidTarget(Mob cyclops, LivingEntity target) {
        if (target == null || !target.isAlive() || target.isRemoved()) {
            return false;
        }
        if (target instanceof Player player && (player.isCreative() || player.isSpectator())) {
            return false;
        }
        return !cyclops.isAlliedTo(target);
    }

    public static final class State {
        private int cooldownTicks;
        private int grabbedId = -1;
        private double accumulatedDamage;
        private boolean allowingRelease;

        public boolean isOnCooldown() {
            return cooldownTicks > 0;
        }

        public boolean isAllowingRelease() {
            return allowingRelease;
        }

        public void setAllowingRelease(boolean value) {
            allowingRelease = value;
        }

        public void onGrabStarted(int passengerId) {
            grabbedId = passengerId;
            accumulatedDamage = 0.0D;
        }

        public void onGrabEnded() {
            grabbedId = -1;
            accumulatedDamage = 0.0D;
            int ticks = (int) Math.round(DraconicImpulseConfig.getCyclopsGrabCooldownSeconds() * 20.0D);
            if (ticks > cooldownTicks) {
                cooldownTicks = ticks;
            }
        }

        public void tick(Mob cyclops, IafCyclops iaf) {
            Entity passenger = cyclops.getFirstPassenger();
            if (passenger != null) {
                if (passenger.getId() != grabbedId) {
                    onGrabStarted(passenger.getId());
                }
            } else if (grabbedId != -1) {
                onGrabEnded();
            }

            if (cooldownTicks <= 0) {
                return;
            }
            cooldownTicks--;

            if (cyclops.isVehicle() || !cyclops.isAlive() || iaf.iaf$isBlinded()) {
                return;
            }
            LivingEntity target = cyclops.getTarget();
            if (!isValidTarget(cyclops, target)) {
                return;
            }
            int anim = iaf.iaf$getAnimationKind();
            if (anim == IafCyclops.ANIM_NONE && cyclops.distanceToSqr(target) < STOMP_RANGE_SQ) {
                iaf.iaf$startStompAnimation();
                anim = IafCyclops.ANIM_STOMP;
            }
            if (anim == IafCyclops.ANIM_STOMP) {
                cyclops.getLookControl().setLookAt(target, 30.0F, 30.0F);
            }
        }
    }
}
