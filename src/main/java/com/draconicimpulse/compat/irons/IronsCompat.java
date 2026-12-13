package com.draconicimpulse.compat.irons;

import com.draconicimpulse.DraconicImpulse;
import com.draconicimpulse.DraconicImpulseConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;

public final class IronsCompat {
    public static final String IRONS_MODID = "irons_spellbooks";

    private static Boolean loaded;

    private IronsCompat() {
    }

    public static boolean isLoaded() {
        if (loaded == null) {
            loaded = ModList.get().isLoaded(IRONS_MODID);
        }
        return loaded;
    }

    public static void init(IEventBus modEventBus) {
        if (!isLoaded()) {
            return;
        }
        DraconicImpulse.LOGGER.info("Iron's Spells loaded; enabling dragon spells.");
        IronsCompatBootstrap.init(modEventBus);
    }

    public static boolean shouldDisableVanillaDragonBreathKey() {
        return isLoaded() && DraconicImpulseConfig.isDragonSpellsEnabled();
    }

    public static void cancelPlayerCast(ServerPlayer player) {
        if (!isLoaded() || player == null) {
            return;
        }
        DragonMagicEvents.cancelPlayerCast(player);
    }
}
