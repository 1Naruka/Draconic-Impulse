package com.draconicimpulse.entity;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.iaf.IafDragon;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = DraconicImpulse.MODID)
public final class DragonIntimidation {
    private static final String ROAR_COOLDOWN_TAG = "draconicimpulse_roar_cd";
    private static final long ROAR_COOLDOWN_TICKS = 600L;
    private static final int FEAR_DURATION_TICKS = 160;
    private static final double PLAYER_PROTECT_RADIUS_XZ = 14.0D;
    private static final double PLAYER_PROTECT_RADIUS_Y = 6.0D;
    private static final double MOB_SCAN_RADIUS_XZ = 16.0D;
    private static final double MOB_SCAN_RADIUS_Y = 5.0D;
    private static final float MAX_BASIC_MOB_HEALTH = 20.0F;
    private static final double FLEE_SPEED_MODIFIER = 1.35D;

    private static final Map<UUID, FleeState> FEARED_MOBS = new HashMap<>();

    private static final class FleeState {
        final ResourceKey<Level> dimension;
        long fearUntilGameTime;
        double threatX;
        double threatY;
        double threatZ;
        int repathCooldown;

        FleeState(ResourceKey<Level> dimension, long fearUntilGameTime, double threatX, double threatY, double threatZ) {
            this.dimension = dimension;
            this.fearUntilGameTime = fearUntilGameTime;
            this.threatX = threatX;
            this.threatY = threatY;
            this.threatZ = threatZ;
        }
    }

    private DragonIntimidation() {
    }

    public static void tickTamedDragonIntimidation(TamableAnimal dragon) {
        if ((dragon.tickCount % 20) != 0) {
            return;
        }
        if (!(dragon.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!DraconicImpulseConfig.isIntimidatingRoarEnabled()) {
            return;
        }
        IafDragon iaf = IafCompat.dragon(dragon);
        if (!dragon.isTame()
                || !dragon.isAlive()
                || dragon.isRemoved()
                || dragon.isSilent()
                || dragon.isOrderedToSit()
                || iaf.iaf$getCommand() == 1
                || iaf.iaf$isModelDead()
                || iaf.iaf$isSleeping()
                || dragon.isBaby()
                || iaf.iaf$getDragonStage() < 3
                || iaf.iaf$isMajorBodyAnim()) {
            return;
        }

        long gameTime = serverLevel.getGameTime();
        long nextRoarTime = dragon.getPersistentData().getLong(ROAR_COOLDOWN_TAG);
        if (nextRoarTime > gameTime + ROAR_COOLDOWN_TICKS) {
            dragon.getPersistentData().putLong(ROAR_COOLDOWN_TAG, gameTime + ROAR_COOLDOWN_TICKS);
            return;
        }
        if (gameTime < nextRoarTime) {
            return;
        }

        AABB playerBox = dragon.getBoundingBox().inflate(PLAYER_PROTECT_RADIUS_XZ, PLAYER_PROTECT_RADIUS_Y, PLAYER_PROTECT_RADIUS_XZ);
        boolean anyPlayerNearby = false;
        for (ServerPlayer p : serverLevel.players()) {
            if (p.isAlive() && !p.isSpectator() && playerBox.intersects(p.getBoundingBox())) {
                anyPlayerNearby = true;
                break;
            }
        }
        if (!anyPlayerNearby) {
            return;
        }

        AABB mobBox = dragon.getBoundingBox().inflate(MOB_SCAN_RADIUS_XZ, MOB_SCAN_RADIUS_Y, MOB_SCAN_RADIUS_XZ);
        List<Mob> threats = serverLevel.getEntitiesOfClass(Mob.class, mobBox, mob -> {
            if (mob == dragon || !mob.isAlive() || mob.getMaxHealth() > MAX_BASIC_MOB_HEALTH) {
                return false;
            }
            if (FEARED_MOBS.containsKey(mob.getUUID())) {
                return false;
            }
            if (mob instanceof TamableAnimal pet && pet.isTame()) {
                return false;
            }
            if (Math.abs(mob.getY() - dragon.getY()) > MOB_SCAN_RADIUS_Y) {
                return false;
            }
            LivingEntity target = mob.getTarget();
            if (!(target instanceof Player p)
                    || !p.isAlive()
                    || p.isSpectator()
                    || !playerBox.intersects(p.getBoundingBox())) {
                return false;
            }
            return dragon.hasLineOfSight(mob);
        });

        if (threats.isEmpty()) {
            return;
        }

        iaf.iaf$triggerEpicRoar();

        float scale = Mth.clamp(iaf.iaf$getRenderSize() / 3.0F, 0.55F, 2.6F);
        float pitch = Mth.clamp(0.92F - scale * 0.14F, 0.50F, 1.05F);
        float volume = Mth.clamp(1.15F + scale * 0.25F, 1.15F, 1.85F);
        double soundY = dragon.getY() + Mth.clamp(iaf.iaf$getRenderSize() * 0.16D, 0.50D, 2.80D);
        serverLevel.playSound(
                null,
                dragon.getX(),
                soundY,
                dragon.getZ(),
                SoundEvents.ENDER_DRAGON_GROWL,
                SoundSource.NEUTRAL,
                volume,
                pitch
        );

        dragon.getPersistentData().putLong(ROAR_COOLDOWN_TAG, gameTime + ROAR_COOLDOWN_TICKS);

        for (Mob mob : threats) {
            applyFear(serverLevel, mob, dragon, FEAR_DURATION_TICKS);
        }
    }

    private static void applyFear(ServerLevel level, Mob mob, TamableAnimal dragon, int durationTicks) {
        mob.setTarget(null);
        mob.setLastHurtByMob(null);

        long until = level.getGameTime() + durationTicks;
        FEARED_MOBS.put(mob.getUUID(), new FleeState(level.dimension(), until, dragon.getX(), dragon.getY(), dragon.getZ()));
        issueFleeNavigation(mob, dragon.position());
    }

    private static void issueFleeNavigation(Mob mob, Vec3 threatPos) {
        Vec3 dest = null;
        if (mob instanceof PathfinderMob pathfinderMob) {
            dest = DefaultRandomPos.getPosAway(pathfinderMob, 14, 7, threatPos);
        }
        if (dest == null) {
            Vec3 away = mob.position().subtract(threatPos);
            double horizSqr = away.x * away.x + away.z * away.z;
            if (horizSqr > 1.0E-4D) {
                dest = mob.position().add(new Vec3(away.x, 0.0D, away.z).normalize().scale(12.0D));
            } else {
                dest = mob.position().add(10.0D, 0.0D, 0.0D);
            }
        }
        mob.getNavigation().moveTo(dest.x, dest.y, dest.z, FLEE_SPEED_MODIFIER);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || FEARED_MOBS.isEmpty()) {
            return;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            FEARED_MOBS.clear();
            return;
        }

        Iterator<Map.Entry<UUID, FleeState>> it = FEARED_MOBS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, FleeState> entry = it.next();
            FleeState state = entry.getValue();
            ServerLevel level = server.getLevel(state.dimension);
            if (level == null || level.getGameTime() >= state.fearUntilGameTime) {
                it.remove();
                continue;
            }

            Entity entity = level.getEntity(entry.getKey());
            if (!(entity instanceof Mob mob) || !mob.isAlive() || mob.isRemoved()) {
                it.remove();
                continue;
            }

            if (mob.getTarget() != null) {
                mob.setTarget(null);
            }

            if (state.repathCooldown > 0) {
                state.repathCooldown--;
            }
            if (state.repathCooldown <= 0 || mob.getNavigation().isDone()) {
                issueFleeNavigation(mob, new Vec3(state.threatX, state.threatY, state.threatZ));
                state.repathCooldown = 10;
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        FEARED_MOBS.clear();
    }
}
