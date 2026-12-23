package com.draconicimpulse.compat.irons;

import com.draconicimpulse.compat.irons.client.DragonMagicClientSetup;
import com.draconicimpulse.compat.irons.entity.IronsMagicEntities;
import com.draconicimpulse.compat.irons.spell.SpellEffects;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;

// Isolated so Iron's Spells classes are never loaded when the mod is absent.
final class IronsCompatBootstrap {
    private static boolean initialized = false;

    private IronsCompatBootstrap() {
    }

    static void init(IEventBus modEventBus) {
        if (initialized) {
            return;
        }
        initialized = true;

        PrimitiveSchoolRegistry.register(modEventBus);
        PrimitiveSpellRegistry.register(modEventBus);
        IronsMagicEntities.register(modEventBus);

        MinecraftForge.EVENT_BUS.register(DragonMagicEvents.class);
        MinecraftForge.EVENT_BUS.register(WildDragonSpellHandler.class);
        MinecraftForge.EVENT_BUS.register(SpellEffects.class);

        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DragonMagicClientSetup.init(modEventBus));
    }
}
