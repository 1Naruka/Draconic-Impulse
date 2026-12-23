package com.draconicimpulse.item;

import com.draconicimpulse.compat.iaf.DragonKind;
import com.draconicimpulse.compat.iaf.IafCompat;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;
import javax.annotation.Nullable;

public class DragonTrophyItem extends Item {
    public static final String TAG_DRAGON_NAME = "DragonName";
    public static final String TAG_DRAGON_SPECIES = "DragonSpecies";
    public static final String TAG_DRAGON_STAGE = "DragonStage";
    public static final String TAG_SACRIFICE_DAY = "SacrificeDay";

    private final DragonKind kind;
    private final String usageKey;
    private final ChatFormatting accentColor;

    public DragonTrophyItem(DragonKind kind, String usageKey, ChatFormatting accentColor) {
        super(new Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC));
        this.kind = kind;
        this.usageKey = usageKey;
        this.accentColor = accentColor;
    }

    public DragonKind getKind() {
        return this.kind;
    }

    public static ItemStack createForDragon(TamableAnimal dragon, ServerLevel level) {
        DragonKind kind = IafCompat.dragon(dragon).iaf$getDragonKind();
        Item item = switch (kind) {
            case ICE -> ModItems.CRYSTALLIZED_DRAGON_HEART.get();
            case LIGHTNING -> ModItems.ELECTRIFIED_DRAGON_HEART.get();
            case FIRE -> ModItems.ASHEN_DRAGON_HEART.get();
        };

        ItemStack stack = new ItemStack(item);
        CompoundTag tag = stack.getOrCreateTag();
        if (dragon.hasCustomName() && dragon.getCustomName() != null && !dragon.getCustomName().getString().isBlank()) {
            tag.putString(TAG_DRAGON_NAME, dragon.getCustomName().getString());
        } else {
            tag.putString(TAG_DRAGON_SPECIES, dragon.getType().getDescriptionId());
        }
        tag.putInt(TAG_DRAGON_STAGE, Math.max(1, IafCompat.dragon(dragon).iaf$getDragonStage()));
        tag.putLong(TAG_SACRIFICE_DAY, Math.max(0L, level.getDayTime() / 24000L));
        return stack;
    }

    @Override
    public boolean canBeHurtBy(DamageSource source) {
        if (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypeTags.IS_LIGHTNING)) {
            return false;
        }
        return super.canBeHurtBy(source);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag tag = stack.getTag();
        if (tag != null) {
            Component dragonName = resolveDragonName(tag);
            if (dragonName != null) {
                tooltip.add(Component.translatable("tooltip.draconicimpulse.trophy.from", dragonName)
                        .withStyle(this.accentColor));
            }
            if (tag.contains(TAG_DRAGON_STAGE, Tag.TAG_ANY_NUMERIC) && tag.contains(TAG_SACRIFICE_DAY, Tag.TAG_ANY_NUMERIC)) {
                int stage = tag.getInt(TAG_DRAGON_STAGE);
                long day = tag.getLong(TAG_SACRIFICE_DAY);
                if (stage > 0 && day >= 0L) {
                    tooltip.add(Component.translatable("tooltip.draconicimpulse.trophy.meta", stage, day)
                            .withStyle(ChatFormatting.DARK_GRAY));
                }
            }
        }
        tooltip.add(Component.translatable(this.usageKey).withStyle(ChatFormatting.GRAY));
    }

    @Nullable
    private static Component resolveDragonName(CompoundTag tag) {
        if (tag.contains(TAG_DRAGON_NAME, Tag.TAG_STRING)) {
            String custom = tag.getString(TAG_DRAGON_NAME);
            if (!custom.isBlank()) {
                return Component.literal(custom);
            }
        }
        if (tag.contains(TAG_DRAGON_SPECIES, Tag.TAG_STRING)) {
            String key = tag.getString(TAG_DRAGON_SPECIES);
            if (!key.isBlank()) {
                return Component.translatable(key);
            }
        }
        return null;
    }
}
