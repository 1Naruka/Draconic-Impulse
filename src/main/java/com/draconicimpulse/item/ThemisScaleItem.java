package com.draconicimpulse.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

public class ThemisScaleItem extends Item {
    private final String tooltipKey;

    public ThemisScaleItem(Rarity rarity, boolean fireResistant, String tooltipKey) {
        super(makeProps(rarity, fireResistant));
        this.tooltipKey = tooltipKey;
    }

    private static Properties makeProps(Rarity rarity, boolean fireResistant) {
        Properties props = new Properties().stacksTo(1).rarity(rarity);
        return fireResistant ? props.fireResistant() : props;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(this.tooltipKey).withStyle(ChatFormatting.GRAY));
    }
}
