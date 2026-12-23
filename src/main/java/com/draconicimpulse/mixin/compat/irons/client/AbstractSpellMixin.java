package com.draconicimpulse.mixin.compat.irons.client;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.compat.irons.DragonMagic;
import com.draconicimpulse.compat.irons.spell.DraconicBreathSpell;

import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;

@Mixin(value = AbstractSpell.class, remap = false)
public abstract class AbstractSpellMixin {
    // AbstractSpell#getSpellIconResource is final in Iron's Spellbooks, so swap the icon here on client UI.
    @Inject(method = "getSpellIconResource()Lnet/minecraft/resources/ResourceLocation;", at = @At("HEAD"), cancellable = true)
    private void draconicimpulse$resolveDynamicBreathIcon(CallbackInfoReturnable<ResourceLocation> cir) {
        if (!((Object) this instanceof DraconicBreathSpell)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Player player = mc != null ? mc.player : null;
        TamableAnimal dragon = DragonMagic.getPilotedDragon(player);
        if (dragon == null && player != null) {
            dragon = IafCompat.asDragon(player.getVehicle());
        }
        DragonElement element = dragon != null ? DragonElement.fromDragon(dragon) : null;
        cir.setReturnValue(DraconicBreathSpell.getIconForElement(element));
    }
}
