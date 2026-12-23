package com.draconicimpulse.entity;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafCompat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Explosion;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;
import javax.annotation.Nullable;

@Mod.EventBusSubscriber(modid = DraconicImpulse.MODID)
public final class DragonFriendlyFire {
    private DragonFriendlyFire() {
    }

    public static boolean isProtectedAlly(
            @Nullable TamableAnimal dragon,
            @Nullable LivingEntity owner,
            @Nullable UUID ownerUuid,
            @Nullable LivingEntity target
    ) {
        if (!DraconicImpulseConfig.isDragonFriendlyFireProtectionEnabled()) {
            return false;
        }
        return isAlly(dragon, owner, ownerUuid, target);
    }

    public static boolean isAlly(
            @Nullable TamableAnimal dragon,
            @Nullable LivingEntity owner,
            @Nullable UUID ownerUuid,
            @Nullable LivingEntity target
    ) {
        if (target == null) {
            return true;
        }

        UUID resolvedOwnerId = ownerUuid != null ? ownerUuid : (owner != null ? owner.getUUID() : null);
        LivingEntity resolvedOwner = owner;
        LivingEntity pilot = null;

        if (dragon != null) {
            if (resolvedOwnerId == null) {
                resolvedOwnerId = dragon.getOwnerUUID();
            }
            if (resolvedOwner == null) {
                resolvedOwner = dragon.getOwner();
            }
            pilot = dragon.getControllingPassenger();
        }

        if (resolvedOwner == null && resolvedOwnerId != null && target.level() instanceof ServerLevel serverLevel) {
            resolvedOwner = resolveLiving(serverLevel, resolvedOwnerId);
        }

        if (isDirectAlly(dragon, resolvedOwner, resolvedOwnerId, pilot, target)) {
            return true;
        }

        if (target instanceof OwnableEntity ownable) {
            UUID targetOwnerId = ownable.getOwnerUUID();
            if (targetOwnerId != null) {
                if (matchesOwnerId(resolvedOwnerId, pilot, targetOwnerId)) {
                    return true;
                }
                LivingEntity targetOwner = ownable.getOwner();
                if (targetOwner == null && target.level() instanceof ServerLevel serverLevel) {
                    targetOwner = resolveLiving(serverLevel, targetOwnerId);
                }
                if (targetOwner != null && isDirectAlly(dragon, resolvedOwner, resolvedOwnerId, pilot, targetOwner)) {
                    return true;
                }
            }
        } else if (target instanceof TamableAnimal pet && pet.isTame()) {
            UUID petOwnerId = pet.getOwnerUUID();
            if (petOwnerId != null && matchesOwnerId(resolvedOwnerId, pilot, petOwnerId)) {
                return true;
            }
        }

        if (target.isVehicle()) {
            for (Entity passenger : target.getPassengers()) {
                if (passenger instanceof LivingEntity riding && isDirectAlly(dragon, resolvedOwner, resolvedOwnerId, pilot, riding)) {
                    return true;
                }
            }
        }

        return false;
    }

    private static boolean isDirectAlly(
            @Nullable TamableAnimal dragon,
            @Nullable LivingEntity owner,
            @Nullable UUID ownerUuid,
            @Nullable LivingEntity pilot,
            LivingEntity entity
    ) {
        if (dragon != null) {
            if (entity == dragon || dragon.hasPassenger(entity) || entity.getRootVehicle() == dragon) {
                return true;
            }
            if (entity.isAlliedTo(dragon) || dragon.isAlliedTo(entity)) {
                return true;
            }
        }
        if (ownerUuid != null && ownerUuid.equals(entity.getUUID())) {
            return true;
        }
        if (owner != null && (entity == owner || entity.isAlliedTo(owner) || owner.isAlliedTo(entity))) {
            return true;
        }
        if (pilot != null && pilot != owner && (entity == pilot || entity.isAlliedTo(pilot) || pilot.isAlliedTo(entity))) {
            return true;
        }
        return false;
    }

    private static boolean matchesOwnerId(@Nullable UUID ownerUuid, @Nullable LivingEntity pilot, UUID targetOwnerId) {
        if (ownerUuid != null && ownerUuid.equals(targetOwnerId)) {
            return true;
        }
        return pilot != null && pilot.getUUID().equals(targetOwnerId);
    }

    @Nullable
    private static LivingEntity resolveLiving(ServerLevel level, UUID id) {
        LivingEntity player = level.getServer().getPlayerList().getPlayer(id);
        if (player != null) {
            return player;
        }
        Entity entity = level.getEntity(id);
        return entity instanceof LivingEntity living ? living : null;
    }

    @Nullable
    private static TamableAnimal resolveSourceDragon(@Nullable Entity source, @Nullable Entity direct) {
        if (IafCompat.asDragonObj(source) instanceof TamableAnimal dragon) {
            return dragon;
        }
        if (IafCompat.asDragonObj(direct) instanceof TamableAnimal dragon) {
            return dragon;
        }
        if (direct instanceof Projectile projectile && IafCompat.asDragonObj(projectile.getOwner()) instanceof TamableAnimal dragon) {
            return dragon;
        }
        return null;
    }

    @SubscribeEvent
    public static void onLivingAttack(LivingAttackEvent event) {
        if (!DraconicImpulseConfig.isDragonFriendlyFireProtectionEnabled()) {
            return;
        }
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide) {
            return;
        }
        DamageSource source = event.getSource();
        TamableAnimal dragon = resolveSourceDragon(source.getEntity(), source.getDirectEntity());
        if (dragon != null && isProtectedAlly(dragon, dragon.getOwner(), dragon.getOwnerUUID(), target)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
        if (!DraconicImpulseConfig.isDragonFriendlyFireProtectionEnabled() || event.getLevel().isClientSide) {
            return;
        }
        Explosion explosion = event.getExplosion();
        TamableAnimal dragon = resolveSourceDragon(explosion.getIndirectSourceEntity(), explosion.getDirectSourceEntity());
        if (dragon == null) {
            return;
        }
        LivingEntity owner = dragon.getOwner();
        UUID ownerUuid = dragon.getOwnerUUID();
        event.getAffectedEntities().removeIf(e -> e instanceof LivingEntity living && isProtectedAlly(dragon, owner, ownerUuid, living));
    }
}
