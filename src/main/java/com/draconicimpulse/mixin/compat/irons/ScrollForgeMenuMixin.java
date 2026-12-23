package com.draconicimpulse.mixin.compat.irons;

import com.draconicimpulse.compat.irons.PrimitiveSchoolRegistry;
import com.draconicimpulse.compat.irons.spell.AbstractPrimitiveDragonSpell;

import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.gui.scroll_forge.ScrollForgeMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

@Mixin(value = ScrollForgeMenu.class, remap = false)
public abstract class ScrollForgeMenuMixin {
    @Shadow
    @Final
    private Slot resultSlot;

    @Shadow
    private AbstractSpell spellRecipeSelection;

    @Inject(method = "setupResultSlot", at = @At("HEAD"), cancellable = true)
    private void draconicimpulse$blockPrimitiveScrollCrafting(AbstractSpell spell, CallbackInfo ci) {
        if (spell == null || spell == SpellRegistry.none()) {
            return;
        }
        boolean isPrimitive = spell instanceof AbstractPrimitiveDragonSpell
                || (spell.getSchoolType() != null && PrimitiveSchoolRegistry.PRIMITIVE_RESOURCE.equals(spell.getSchoolType().getId()));
        if (isPrimitive || !spell.allowCrafting()) {
            this.spellRecipeSelection = SpellRegistry.none();
            if (!this.resultSlot.getItem().isEmpty()) {
                this.resultSlot.set(ItemStack.EMPTY);
            }
            ci.cancel();
        }
    }
}
