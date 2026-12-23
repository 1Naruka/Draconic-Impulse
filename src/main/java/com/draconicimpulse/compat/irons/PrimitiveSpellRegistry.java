package com.draconicimpulse.compat.irons;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.compat.irons.spell.DraconicBreathSpell;
import com.draconicimpulse.compat.irons.spell.fire.CataclysmicPillarSpell;
import com.draconicimpulse.compat.irons.spell.fire.DraconicSupernovaSpell;
import com.draconicimpulse.compat.irons.spell.fire.EmberBrandSpell;
import com.draconicimpulse.compat.irons.spell.fire.FlameCycloneSpell;
import com.draconicimpulse.compat.irons.spell.fire.FlameVortexSpell;
import com.draconicimpulse.compat.irons.spell.fire.MagmaLobSpell;
import com.draconicimpulse.compat.irons.spell.fire.ScorchingBarrageSpell;
import com.draconicimpulse.compat.irons.spell.fire.SearingLanceSpell;
import com.draconicimpulse.compat.irons.spell.fire.ThermalImplosionSpell;
import com.draconicimpulse.compat.irons.spell.fire.ThermalUpdraftSpell;
import com.draconicimpulse.compat.irons.spell.fire.VolcanicRainSpell;
import com.draconicimpulse.compat.irons.spell.ice.AbsoluteZeroSpell;
import com.draconicimpulse.compat.irons.spell.ice.BlizzardWingSpell;
import com.draconicimpulse.compat.irons.spell.ice.CryoLanceSpell;
import com.draconicimpulse.compat.irons.spell.ice.EternalWinterSpell;
import com.draconicimpulse.compat.irons.spell.ice.FrostPrisonSpell;
import com.draconicimpulse.compat.irons.spell.ice.FrostShardVolleySpell;
import com.draconicimpulse.compat.irons.spell.ice.GlacialSpikeSpell;
import com.draconicimpulse.compat.irons.spell.ice.GlacierCrushSpell;
import com.draconicimpulse.compat.irons.spell.ice.HailstormCurtainSpell;
import com.draconicimpulse.compat.irons.spell.ice.PermafrostArmorSpell;
import com.draconicimpulse.compat.irons.spell.ice.PrimordialAvalancheSpell;
import com.draconicimpulse.compat.irons.spell.lightning.ArcSnapSpell;
import com.draconicimpulse.compat.irons.spell.lightning.DragonsMaelstromSpell;
import com.draconicimpulse.compat.irons.spell.lightning.FulminatingOrbSpell;
import com.draconicimpulse.compat.irons.spell.lightning.HeavensRuinSpell;
import com.draconicimpulse.compat.irons.spell.lightning.JudgmentStormSpell;
import com.draconicimpulse.compat.irons.spell.lightning.OverchargeSurgeSpell;
import com.draconicimpulse.compat.irons.spell.lightning.SkyfallBoltsSpell;
import com.draconicimpulse.compat.irons.spell.lightning.StaticGaleSpell;
import com.draconicimpulse.compat.irons.spell.lightning.StormDashSpell;
import com.draconicimpulse.compat.irons.spell.lightning.TempestCageSpell;
import com.draconicimpulse.compat.irons.spell.lightning.ThunderSpearSpell;

import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class PrimitiveSpellRegistry {
    private static final DeferredRegister<AbstractSpell> SPELLS =
            DeferredRegister.create(SpellRegistry.SPELL_REGISTRY_KEY, DraconicImpulse.MODID);

    public static final RegistryObject<AbstractSpell> DRACONIC_BREATH =
            registerSpell(new DraconicBreathSpell());

    public static final RegistryObject<AbstractSpell> FLAME_CYCLONE =
            registerSpell(new FlameCycloneSpell());

    public static final RegistryObject<AbstractSpell> MAGMA_LOB =
            registerSpell(new MagmaLobSpell());

    public static final RegistryObject<AbstractSpell> THERMAL_UPDRAFT =
            registerSpell(new ThermalUpdraftSpell());

    public static final RegistryObject<AbstractSpell> SCORCHING_BARRAGE =
            registerSpell(new ScorchingBarrageSpell());

    public static final RegistryObject<AbstractSpell> SEARING_LANCE =
            registerSpell(new SearingLanceSpell());

    public static final RegistryObject<AbstractSpell> FLAME_VORTEX =
            registerSpell(new FlameVortexSpell());

    public static final RegistryObject<AbstractSpell> EMBER_BRAND =
            registerSpell(new EmberBrandSpell());

    public static final RegistryObject<AbstractSpell> VOLCANIC_RAIN =
            registerSpell(new VolcanicRainSpell());

    public static final RegistryObject<AbstractSpell> THERMAL_IMPLOSION =
            registerSpell(new ThermalImplosionSpell());

    public static final RegistryObject<AbstractSpell> CATACLYSMIC_PILLAR =
            registerSpell(new CataclysmicPillarSpell());

    public static final RegistryObject<AbstractSpell> FROST_SHARD_VOLLEY =
            registerSpell(new FrostShardVolleySpell());

    public static final RegistryObject<AbstractSpell> FROST_PRISON =
            registerSpell(new FrostPrisonSpell());

    public static final RegistryObject<AbstractSpell> GLACIAL_SPIKE =
            registerSpell(new GlacialSpikeSpell());

    public static final RegistryObject<AbstractSpell> PERMAFROST_ARMOR =
            registerSpell(new PermafrostArmorSpell());

    public static final RegistryObject<AbstractSpell> CRYO_LANCE =
            registerSpell(new CryoLanceSpell());

    public static final RegistryObject<AbstractSpell> HAILSTORM_CURTAIN =
            registerSpell(new HailstormCurtainSpell());

    public static final RegistryObject<AbstractSpell> BLIZZARD_WING =
            registerSpell(new BlizzardWingSpell());

    public static final RegistryObject<AbstractSpell> GLACIER_CRUSH =
            registerSpell(new GlacierCrushSpell());

    public static final RegistryObject<AbstractSpell> ABSOLUTE_ZERO =
            registerSpell(new AbsoluteZeroSpell());

    public static final RegistryObject<AbstractSpell> PRIMORDIAL_AVALANCHE =
            registerSpell(new PrimordialAvalancheSpell());

    public static final RegistryObject<AbstractSpell> ARC_SNAP =
            registerSpell(new ArcSnapSpell());

    public static final RegistryObject<AbstractSpell> STATIC_GALE =
            registerSpell(new StaticGaleSpell());

    public static final RegistryObject<AbstractSpell> THUNDER_SPEAR =
            registerSpell(new ThunderSpearSpell());

    public static final RegistryObject<AbstractSpell> STORM_DASH =
            registerSpell(new StormDashSpell());

    public static final RegistryObject<AbstractSpell> SKYFALL_BOLTS =
            registerSpell(new SkyfallBoltsSpell());

    public static final RegistryObject<AbstractSpell> FULMINATING_ORB =
            registerSpell(new FulminatingOrbSpell());

    public static final RegistryObject<AbstractSpell> TEMPEST_CAGE =
            registerSpell(new TempestCageSpell());

    public static final RegistryObject<AbstractSpell> OVERCHARGE_SURGE =
            registerSpell(new OverchargeSurgeSpell());

    public static final RegistryObject<AbstractSpell> JUDGMENT_STORM =
            registerSpell(new JudgmentStormSpell());

    public static final RegistryObject<AbstractSpell> DRAGONS_MAELSTROM =
            registerSpell(new DragonsMaelstromSpell());

    public static final RegistryObject<AbstractSpell> DRACONIC_SUPERNOVA =
            registerSpell(new DraconicSupernovaSpell());

    public static final RegistryObject<AbstractSpell> ETERNAL_WINTER =
            registerSpell(new EternalWinterSpell());

    public static final RegistryObject<AbstractSpell> HEAVENS_RUIN =
            registerSpell(new HeavensRuinSpell());

    private PrimitiveSpellRegistry() {
    }

    private static RegistryObject<AbstractSpell> registerSpell(AbstractSpell spell) {
        return SPELLS.register(spell.getSpellName(), () -> spell);
    }

    public static void register(IEventBus modEventBus) {
        SPELLS.register(modEventBus);
    }
}
