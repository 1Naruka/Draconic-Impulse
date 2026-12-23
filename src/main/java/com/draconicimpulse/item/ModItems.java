package com.draconicimpulse.item;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.iaf.DragonKind;

import net.minecraft.ChatFormatting;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, DraconicImpulse.MODID);

    public static final RegistryObject<Item> DRAGON_WHISTLE = ITEMS.register(
            "dragon_whistle",
            () -> new DragonWhistleItem(new Item.Properties().stacksTo(1))
    );

    public static final RegistryObject<Item> ASHEN_DRAGON_HEART = ITEMS.register(
            "ashen_dragon_heart",
            () -> new DragonTrophyItem(DragonKind.FIRE, "tooltip.draconicimpulse.trophy.fire", ChatFormatting.GOLD)
    );

    public static final RegistryObject<Item> CRYSTALLIZED_DRAGON_HEART = ITEMS.register(
            "crystallized_dragon_heart",
            () -> new DragonTrophyItem(DragonKind.ICE, "tooltip.draconicimpulse.trophy.ice", ChatFormatting.AQUA)
    );

    public static final RegistryObject<Item> ELECTRIFIED_DRAGON_HEART = ITEMS.register(
            "electrified_dragon_heart",
            () -> new DragonTrophyItem(DragonKind.LIGHTNING, "tooltip.draconicimpulse.trophy.lightning", ChatFormatting.LIGHT_PURPLE)
    );

    public static final RegistryObject<Item> THEMIS_SCALE = ITEMS.register(
            "themis_scale",
            () -> new ThemisScaleItem(Rarity.UNCOMMON, false, "tooltip.draconicimpulse.themis_scale")
    );

    public static final RegistryObject<Item> ASHEN_THEMIS_SCALE = ITEMS.register(
            "ashen_themis_scale",
            () -> new ThemisScaleItem(Rarity.EPIC, true, "tooltip.draconicimpulse.ashen_themis_scale")
    );

    public static final RegistryObject<Item> CRYSTALLIZED_THEMIS_SCALE = ITEMS.register(
            "crystallized_themis_scale",
            () -> new ThemisScaleItem(Rarity.EPIC, true, "tooltip.draconicimpulse.crystallized_themis_scale")
    );

    public static final RegistryObject<Item> ELECTRIFIED_THEMIS_SCALE = ITEMS.register(
            "electrified_themis_scale",
            () -> new ThemisScaleItem(Rarity.EPIC, true, "tooltip.draconicimpulse.electrified_themis_scale")
    );

    private ModItems() {
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
        modEventBus.addListener(ModItems::addCreative);
    }

    private static void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(DRAGON_WHISTLE);
            event.accept(THEMIS_SCALE);
            event.accept(ASHEN_THEMIS_SCALE);
            event.accept(CRYSTALLIZED_THEMIS_SCALE);
            event.accept(ELECTRIFIED_THEMIS_SCALE);
        } else if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(ASHEN_DRAGON_HEART);
            event.accept(CRYSTALLIZED_DRAGON_HEART);
            event.accept(ELECTRIFIED_DRAGON_HEART);
        }
    }
}
