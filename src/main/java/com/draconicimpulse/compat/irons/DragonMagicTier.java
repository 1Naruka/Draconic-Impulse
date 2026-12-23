package com.draconicimpulse.compat.irons;

import com.draconicimpulse.compat.iaf.IafCompat;

import io.redspace.ironsspellbooks.api.spells.SpellRarity;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.TamableAnimal;

import javax.annotation.Nullable;

public enum DragonMagicTier {
    TIER_1(1, 2, SpellRarity.COMMON, 1),
    TIER_2(2, 4, SpellRarity.UNCOMMON, 2),
    TIER_3(3, 6, SpellRarity.RARE, 3),
    TIER_4(4, 8, SpellRarity.EPIC, 4),
    TIER_5(5, 10, SpellRarity.LEGENDARY, 5);

    private final int tier;
    private final int abilitySlots;
    private final SpellRarity maxRarity;
    private final int spellLevel;

    DragonMagicTier(int tier, int abilitySlots, SpellRarity maxRarity, int spellLevel) {
        this.tier = tier;
        this.abilitySlots = abilitySlots;
        this.maxRarity = maxRarity;
        this.spellLevel = spellLevel;
    }

    public int getTier() {
        return tier;
    }

    public int getAbilitySlots() {
        return abilitySlots;
    }

    public int getTotalSlotsWithBreath() {
        return 1 + abilitySlots;
    }

    public SpellRarity getMaxRarity() {
        return maxRarity;
    }

    public int getSpellLevel() {
        return spellLevel;
    }

    public boolean unlocksTier(int requiredTier) {
        return this.tier >= requiredTier;
    }

    public static DragonMagicTier fromStage(int dragonStage) {
        int clamped = Mth.clamp(dragonStage, 1, 5);
        return values()[clamped - 1];
    }

    public static DragonMagicTier fromDragon(@Nullable TamableAnimal dragon) {
        if (dragon == null) {
            return TIER_1;
        }
        return fromStage(IafCompat.dragon(dragon).iaf$getDragonStage());
    }
}
