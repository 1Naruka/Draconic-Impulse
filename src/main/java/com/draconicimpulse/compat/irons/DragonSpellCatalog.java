package com.draconicimpulse.compat.irons;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.entity.DragonSacrificeAccess;

import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.TamableAnimal;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import javax.annotation.Nullable;

public final class DragonSpellCatalog {
    public static final int SPELLS_PER_ELEMENT = 10;

    public record Entry(
            ResourceLocation id,
            DragonElement element,
            int requiredTier,
            SpellRarity minRarity,
            int catalogIndex,
            @Nullable Supplier<? extends AbstractSpell> spellSupplier
    ) {
        public boolean isImplemented() {
            return spellSupplier != null;
        }

        @Nullable
        public AbstractSpell resolveSpell() {
            return spellSupplier != null ? spellSupplier.get() : null;
        }
    }

    private static final Map<DragonElement, List<Entry>> CATALOG = new EnumMap<>(DragonElement.class);

    static {
        CATALOG.put(DragonElement.FIRE, List.of(
                entry("flame_cyclone",       DragonElement.FIRE, 1, SpellRarity.COMMON,    1, PrimitiveSpellRegistry.FLAME_CYCLONE),
                entry("magma_lob",           DragonElement.FIRE, 1, SpellRarity.COMMON,    2, PrimitiveSpellRegistry.MAGMA_LOB),
                entry("thermal_updraft",     DragonElement.FIRE, 2, SpellRarity.UNCOMMON,  3, PrimitiveSpellRegistry.THERMAL_UPDRAFT),
                entry("scorching_barrage",   DragonElement.FIRE, 2, SpellRarity.UNCOMMON,  4, PrimitiveSpellRegistry.SCORCHING_BARRAGE),
                entry("searing_lance",       DragonElement.FIRE, 3, SpellRarity.RARE,      5, PrimitiveSpellRegistry.SEARING_LANCE),
                entry("flame_vortex",        DragonElement.FIRE, 3, SpellRarity.RARE,      6, PrimitiveSpellRegistry.FLAME_VORTEX),
                entry("ember_brand",         DragonElement.FIRE, 4, SpellRarity.EPIC,      7, PrimitiveSpellRegistry.EMBER_BRAND),
                entry("volcanic_rain",       DragonElement.FIRE, 4, SpellRarity.EPIC,      8, PrimitiveSpellRegistry.VOLCANIC_RAIN),
                entry("thermal_implosion",   DragonElement.FIRE, 5, SpellRarity.LEGENDARY, 9, PrimitiveSpellRegistry.THERMAL_IMPLOSION),
                entry("cataclysmic_pillar",  DragonElement.FIRE, 5, SpellRarity.LEGENDARY, 10, PrimitiveSpellRegistry.CATACLYSMIC_PILLAR)
        ));

        CATALOG.put(DragonElement.ICE, List.of(
                entry("frost_shard_volley",   DragonElement.ICE, 1, SpellRarity.COMMON,    1, PrimitiveSpellRegistry.FROST_SHARD_VOLLEY),
                entry("frost_prison",         DragonElement.ICE, 1, SpellRarity.COMMON,    2, PrimitiveSpellRegistry.FROST_PRISON),
                entry("glacial_spike",        DragonElement.ICE, 2, SpellRarity.UNCOMMON,  3, PrimitiveSpellRegistry.GLACIAL_SPIKE),
                entry("permafrost_armor",     DragonElement.ICE, 2, SpellRarity.UNCOMMON,  4, PrimitiveSpellRegistry.PERMAFROST_ARMOR),
                entry("cryo_lance",           DragonElement.ICE, 3, SpellRarity.RARE,      5, PrimitiveSpellRegistry.CRYO_LANCE),
                entry("hailstorm_curtain",    DragonElement.ICE, 3, SpellRarity.RARE,      6, PrimitiveSpellRegistry.HAILSTORM_CURTAIN),
                entry("blizzard_wing",        DragonElement.ICE, 4, SpellRarity.EPIC,      7, PrimitiveSpellRegistry.BLIZZARD_WING),
                entry("glacier_crush",        DragonElement.ICE, 4, SpellRarity.EPIC,      8, PrimitiveSpellRegistry.GLACIER_CRUSH),
                entry("absolute_zero",        DragonElement.ICE, 5, SpellRarity.LEGENDARY, 9, PrimitiveSpellRegistry.ABSOLUTE_ZERO),
                entry("primordial_avalanche", DragonElement.ICE, 5, SpellRarity.LEGENDARY, 10, PrimitiveSpellRegistry.PRIMORDIAL_AVALANCHE)
        ));

        CATALOG.put(DragonElement.LIGHTNING, List.of(
                entry("arc_snap",          DragonElement.LIGHTNING, 1, SpellRarity.COMMON,    1, PrimitiveSpellRegistry.ARC_SNAP),
                entry("static_gale",       DragonElement.LIGHTNING, 1, SpellRarity.COMMON,    2, PrimitiveSpellRegistry.STATIC_GALE),
                entry("thunder_spear",     DragonElement.LIGHTNING, 2, SpellRarity.UNCOMMON,  3, PrimitiveSpellRegistry.THUNDER_SPEAR),
                entry("storm_dash",        DragonElement.LIGHTNING, 2, SpellRarity.UNCOMMON,  4, PrimitiveSpellRegistry.STORM_DASH),
                entry("skyfall_bolts",     DragonElement.LIGHTNING, 3, SpellRarity.RARE,      5, PrimitiveSpellRegistry.SKYFALL_BOLTS),
                entry("fulminating_orb",   DragonElement.LIGHTNING, 3, SpellRarity.RARE,      6, PrimitiveSpellRegistry.FULMINATING_ORB),
                entry("tempest_cage",      DragonElement.LIGHTNING, 4, SpellRarity.EPIC,      7, PrimitiveSpellRegistry.TEMPEST_CAGE),
                entry("overcharge_surge",  DragonElement.LIGHTNING, 4, SpellRarity.EPIC,      8, PrimitiveSpellRegistry.OVERCHARGE_SURGE),
                entry("judgment_storm",    DragonElement.LIGHTNING, 5, SpellRarity.LEGENDARY, 9, PrimitiveSpellRegistry.JUDGMENT_STORM),
                entry("dragons_maelstrom", DragonElement.LIGHTNING, 5, SpellRarity.LEGENDARY, 10, PrimitiveSpellRegistry.DRAGONS_MAELSTROM)
        ));
    }

    private DragonSpellCatalog() {
    }

    private static Entry entry(
            String path,
            DragonElement element,
            int requiredTier,
            SpellRarity minRarity,
            int catalogIndex,
            @Nullable Supplier<? extends AbstractSpell> spellSupplier
    ) {
        return new Entry(
                ResourceLocation.fromNamespaceAndPath(DraconicImpulse.MODID, path),
                element,
                requiredTier,
                minRarity,
                catalogIndex,
                spellSupplier
        );
    }

    public static List<Entry> getCatalogForElement(DragonElement element) {
        return CATALOG.getOrDefault(element, Collections.emptyList());
    }

    public static List<Entry> getUnlockedCatalogEntries(TamableAnimal dragon) {
        DragonElement element = DragonElement.fromDragon(dragon);
        DragonMagicTier tier = DragonMagicTier.fromDragon(dragon);
        List<Entry> unlocked = new ArrayList<>();
        for (Entry e : getCatalogForElement(element)) {
            if (tier.unlocksTier(e.requiredTier())) {
                unlocked.add(e);
            }
        }
        return unlocked;
    }

    public static List<SpellData> getActiveSpellDataForDragon(TamableAnimal dragon) {
        if (!DraconicImpulseConfig.isDragonSpellsEnabled()) {
            return Collections.emptyList();
        }
        DragonMagicTier tier = DragonMagicTier.fromDragon(dragon);
        int spellLevel = tier.getSpellLevel();

        List<SpellData> active = new ArrayList<>();
        AbstractSpell breathSpell = PrimitiveSpellRegistry.DRACONIC_BREATH.get();
        if (breathSpell.isEnabled()) {
            active.add(new SpellData(breathSpell, spellLevel));
        }

        int abilityLimit = tier.getAbilitySlots();
        int addedAbilities = 0;
        for (Entry entry : getUnlockedCatalogEntries(dragon)) {
            if (addedAbilities >= abilityLimit) {
                break;
            }
            AbstractSpell spell = entry.resolveSpell();
            if (spell != null && spell.isEnabled()) {
                active.add(new SpellData(spell, spellLevel));
                addedAbilities++;
            }
        }

        if (tier == DragonMagicTier.TIER_5
                && dragon.isTame()
                && DraconicImpulseConfig.isUltimateSacrificeSpellsEnabled()
                && !(dragon instanceof DragonSacrificeAccess sac && sac.draconicimpulse$isSacrificing())) {
            AbstractSpell ultimate = resolveUltimateSpell(DragonElement.fromDragon(dragon));
            if (ultimate != null && ultimate.isEnabled()) {
                active.add(new SpellData(ultimate, 1));
            }
        }
        return active;
    }

    @Nullable
    public static AbstractSpell resolveUltimateSpell(DragonElement element) {
        return switch (element) {
            case FIRE -> PrimitiveSpellRegistry.DRACONIC_SUPERNOVA.get();
            case ICE -> PrimitiveSpellRegistry.ETERNAL_WINTER.get();
            case LIGHTNING -> PrimitiveSpellRegistry.HEAVENS_RUIN.get();
        };
    }
}
