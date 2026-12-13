package com.draconicimpulse.compat.irons;

import com.draconicimpulse.compat.iaf.IafCompat;
import net.minecraft.world.entity.TamableAnimal;
import com.draconicimpulse.entity.DragonSacrificeAccess;
import com.draconicimpulse.entity.DragonSeats;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

public final class DragonMagic {
    public static final String DRAGON_SPELL_SLOT = "draconicimpulse_dragon";

    private DragonMagic() {
    }

    @Nullable
    public static TamableAnimal getPilotedDragon(@Nullable Player player) {
        if (player == null || !player.isAlive() || player.isSpectator()) {
            return null;
        }
        if (!(IafCompat.asDragonObj(player.getVehicle()) instanceof TamableAnimal dragon)) {
            return null;
        }
        if (!dragon.isAlive() || dragon.isRemoved() || IafCompat.dragon(dragon).iaf$isModelDead() || IafCompat.dragon(dragon).iaf$isSleeping()) {
            return null;
        }
        if (dragon instanceof DragonSacrificeAccess sac && sac.draconicimpulse$isSacrificing()) {
            return null;
        }
        if (!DragonSeats.isControllingPilot(dragon, player) || DragonSeats.getSeatIndex(dragon, player) != 0) {
            return null;
        }
        return dragon;
    }

    public static boolean isOwnerPilotingDragon(@Nullable Player player) {
        return getPilotedDragon(player) != null;
    }

    public static boolean isDragonOption(@Nullable SpellSelectionManager.SelectionOption option) {
        return option != null && DRAGON_SPELL_SLOT.equals(option.slot);
    }

    public static List<SpellSelectionManager.SelectionOption> getPlayerOwnSpells(@Nullable SpellSelectionManager manager) {
        if (manager == null) {
            return List.of();
        }
        List<SpellSelectionManager.SelectionOption> result = new ArrayList<>();
        for (SpellSelectionManager.SelectionOption opt : manager.getAllSpells()) {
            if (!isDragonOption(opt)) {
                result.add(opt);
            }
        }
        return result;
    }

    public static List<SpellSelectionManager.SelectionOption> getDragonSpells(@Nullable SpellSelectionManager manager) {
        if (manager == null) {
            return List.of();
        }
        List<SpellSelectionManager.SelectionOption> result = new ArrayList<>();
        for (SpellSelectionManager.SelectionOption opt : manager.getAllSpells()) {
            if (isDragonOption(opt)) {
                result.add(opt);
            }
        }
        return result;
    }

    public static boolean hasPlayerOwnSpells(@Nullable SpellSelectionManager manager) {
        if (manager == null) {
            return false;
        }
        for (SpellSelectionManager.SelectionOption opt : manager.getAllSpells()) {
            if (!isDragonOption(opt)) {
                return true;
            }
        }
        return false;
    }
}
