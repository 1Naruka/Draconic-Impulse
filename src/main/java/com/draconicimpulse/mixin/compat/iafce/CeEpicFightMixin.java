package com.draconicimpulse.mixin.compat.iafce;

import com.draconicimpulse.compat.iaf.IafCompat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import yesman.epicfight.api.forgeevent.BattleModeSustainableEvent;
import yesman.epicfight.compat.IceAndFireCompat;

import java.util.function.Consumer;

@Pseudo
@Mixin(value = IceAndFireCompat.class, remap = false)
public abstract class CeEpicFightMixin {
    // Epic Fight checks the original IaF dragon class even when CE owns the mod ID.
    @ModifyArg(
            method = "onForgeEventBus(Lnet/minecraftforge/eventbus/api/IEventBus;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraftforge/eventbus/api/IEventBus;addListener(Ljava/util/function/Consumer;)V"),
            index = 0,
            allow = 1
    )
    private Consumer<BattleModeSustainableEvent> draconicimpulse$checkCeDragon(Consumer<BattleModeSustainableEvent> listener) {
        return event -> {
            if (IafCompat.isDragon(event.getPlayerPatch().getOriginal().getVehicle())) {
                event.setCanceled(true);
            }
        };
    }
}
