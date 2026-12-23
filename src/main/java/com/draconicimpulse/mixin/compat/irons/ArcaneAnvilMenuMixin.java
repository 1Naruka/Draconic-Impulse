package com.draconicimpulse.mixin.compat.irons;

import com.draconicimpulse.compat.irons.PrimitiveSchoolRegistry;
import com.draconicimpulse.compat.irons.spell.AbstractPrimitiveDragonSpell;

import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.gui.arcane_anvil.ArcaneAnvilMenu;
import io.redspace.ironsspellbooks.item.Scroll;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

@Mixin(ArcaneAnvilMenu.class)
public abstract class ArcaneAnvilMenuMixin extends ItemCombinerMenu {
    protected ArcaneAnvilMenuMixin(MenuType<?> type, int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(type, containerId, inventory, access);
    }

    @Inject(method = "createResult", at = @At("RETURN"))
    private void draconicimpulse$blockPrimitiveScrollAnvil(CallbackInfo ci) {
        if (draconicimpulse$isPrimitiveScroll(this.inputSlots.getItem(0))
                || draconicimpulse$isPrimitiveScroll(this.inputSlots.getItem(1))
                || draconicimpulse$isPrimitiveScroll(this.resultSlots.getItem(0))) {
            this.resultSlots.setItem(0, ItemStack.EMPTY);
        }
    }

    @Unique
    private static boolean draconicimpulse$isPrimitiveScroll(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof Scroll) || !ISpellContainer.isSpellContainer(stack)) {
            return false;
        }
        SpellData data = ISpellContainer.get(stack).getSpellAtIndex(0);
        if (data == SpellData.EMPTY) {
            return false;
        }
        AbstractSpell spell = data.getSpell();
        return spell instanceof AbstractPrimitiveDragonSpell
                || (spell.getSchoolType() != null && PrimitiveSchoolRegistry.PRIMITIVE_RESOURCE.equals(spell.getSchoolType().getId()));
    }
}
