package com.draconicimpulse.compat.irons;

import com.draconicimpulse.DraconicImpulse;

import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import io.redspace.ironsspellbooks.damage.ISSDamageTypes;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class PrimitiveSchoolRegistry {
    public static final ResourceLocation PRIMITIVE_RESOURCE =
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "primitive");

    public static final TagKey<Item> PRIMITIVE_FOCUS = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, "primitive_focus")
    );

    private static final DeferredRegister<SchoolType> SCHOOLS =
            DeferredRegister.create(SchoolRegistry.SCHOOL_REGISTRY_KEY, DraconicImpulse.MODID);

    public static final RegistryObject<SchoolType> PRIMITIVE = SCHOOLS.register(
            PRIMITIVE_RESOURCE.getPath(),
            () -> new SchoolType(
                    PRIMITIVE_RESOURCE,
                    PRIMITIVE_FOCUS,
                    Component.translatable("school.draconicimpulse.primitive")
                            .withStyle(Style.EMPTY.withColor(0xE8822A)),
                    LazyOptional.empty(),
                    LazyOptional.empty(),
                    LazyOptional.of(() -> SoundEvents.ENDER_DRAGON_GROWL),
                    ISSDamageTypes.DRAGON_BREATH_POOL
            )
    );

    private PrimitiveSchoolRegistry() {
    }

    public static void register(IEventBus modEventBus) {
        SCHOOLS.register(modEventBus);
    }
}
