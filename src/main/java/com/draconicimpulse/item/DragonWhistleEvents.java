package com.draconicimpulse.item;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.DragonPlatform;
import com.draconicimpulse.entity.DragonPlatformAccess;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;

@Mod.EventBusSubscriber(modid = DraconicImpulse.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DragonWhistleEvents {
    private DragonWhistleEvents() {
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        if (player == null) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof DragonWhistleItem whistleItem)) {
            return;
        }

        TamableAnimal dragon = resolveDragon(event.getTarget());
        if (dragon == null) {
            return;
        }

        if (player.isShiftKeyDown()) {
            InteractionResult result = DragonWhistleItem.tryBindToDragon(stack, player, dragon);
            if (result.consumesAction()) {
                event.setCanceled(true);
                event.setCancellationResult(result);
            }
            return;
        }

        TamableAnimal activeDragon = DragonWhistleItem.findPlayerRidingOrStandingDragon(player);
        if (activeDragon == dragon
                && dragon.isTame()
                && dragon.isOwnedBy(player)
                && DragonWhistleItem.isBoundToDragon(stack, dragon)
                && ((dragon instanceof DragonPlatformAccess p && p.draconicimpulse$isOrbitMode())
                        || DragonPlatform.isAirborneAboveGround(dragon, 0.5D))) {
            if (!player.getCooldowns().isOnCooldown(whistleItem)) {
                if (!player.level().isClientSide && player.level() instanceof ServerLevel serverLevel) {
                    whistleItem.tryToggleOrbitMode(serverLevel, player, stack);
                }
                player.swing(event.getHand());
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(player.level().isClientSide));
        }
    }

    @Nullable
    private static TamableAnimal resolveDragon(Entity target) {
        TamableAnimal direct = IafCompat.asDragon(target);
        if (direct != null) {
            return direct;
        }
        if (IafCompat.isMultipart(target)) {
            TamableAnimal parent = IafCompat.asDragon(IafCompat.getMultipartParent(target));
            if (parent != null) {
                return parent;
            }
            // Client fallback: multipart getParent() only resolves on ServerLevel
            UUID parentId = IafCompat.getMultipartParentId(target);
            if (target.level() != null && parentId != null) {
                List<TamableAnimal> nearby = IafCompat.getDragons(
                        target.level(),
                        target.getBoundingBox().inflate(14.0D),
                        d -> parentId.equals(d.getUUID())
                );
                if (!nearby.isEmpty()) {
                    return nearby.get(0);
                }
            }
        }
        return null;
    }
}
