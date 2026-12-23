package com.draconicimpulse.entity;

import com.draconicimpulse.compat.iaf.IafCompat;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class DragonSacrificeEvents {
    private DragonSacrificeEvents() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingAttack(LivingAttackEvent event) {
        if (IafCompat.asDragonObj(event.getEntity()) instanceof TamableAnimal dragon
                && dragon instanceof DragonSacrificeAccess sac
                && sac.draconicimpulse$isSacrificing()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingHurt(LivingHurtEvent event) {
        if (IafCompat.asDragonObj(event.getEntity()) instanceof TamableAnimal dragon
                && dragon instanceof DragonSacrificeAccess sac
                && sac.draconicimpulse$isSacrificing()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityMount(EntityMountEvent event) {
        if (event.isMounting() && DragonSacrificeAccess.isSacrificing(event.getEntityBeingMounted())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (IafCompat.asDragonObj(event.getTarget()) instanceof TamableAnimal dragon
                && dragon instanceof DragonSacrificeAccess sac
                && sac.draconicimpulse$isSacrificing()
                && event.getEntity() instanceof ServerPlayer serverPlayer) {
            sac.draconicimpulse$syncSacrificeTo(serverPlayer);
        }
    }
}
