package com.draconicimpulse.mixin.compat.irons.client;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.compat.irons.spell.AbstractPrimitiveDragonSpell;

import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.render.ScrollModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

@Mixin(value = ScrollModel.class, remap = false)
public abstract class ScrollModelMixin {
    @Unique
    private static final ResourceLocation MODEL_FIRE =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "item/scroll_primitive_fire");
    @Unique
    private static final ResourceLocation MODEL_ICE =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "item/scroll_primitive_ice");
    @Unique
    private static final ResourceLocation MODEL_LIGHTNING =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "item/scroll_primitive_lightning");

    @Inject(method = "getModelFromTag", at = @At("HEAD"), cancellable = true)
    private void draconicimpulse$overridePrimitiveScrollModel(
            ItemStack itemStack,
            CompoundTag tag,
            CallbackInfoReturnable<Optional<ResourceLocation>> cir
    ) {
        if (!ISpellContainer.isSpellContainer(itemStack)) {
            return;
        }
        AbstractSpell spell = ISpellContainer.get(itemStack).getSpellAtIndex(0).getSpell();
        if (!(spell instanceof AbstractPrimitiveDragonSpell primitiveSpell)) {
            return;
        }
        DragonElement element = primitiveSpell.getRequiredElement();
        if (element == null) {
            return;
        }
        ResourceLocation model = switch (element) {
            case FIRE -> MODEL_FIRE;
            case ICE -> MODEL_ICE;
            case LIGHTNING -> MODEL_LIGHTNING;
        };
        cir.setReturnValue(Optional.of(model));
    }
}
