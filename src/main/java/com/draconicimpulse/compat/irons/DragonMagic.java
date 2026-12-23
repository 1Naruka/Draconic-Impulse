package com.draconicimpulse.compat.irons;

import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.irons.client.DragonMagicClientEvents;
import com.draconicimpulse.compat.irons.spell.DraconicBreathSpell;
import com.draconicimpulse.entity.DragonSacrificeAccess;
import com.draconicimpulse.entity.DragonSeats;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.gui.overlays.SpellSelection;
import io.redspace.ironsspellbooks.item.CastingItem;
import io.redspace.ironsspellbooks.item.SpellBook;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.loading.FMLEnvironment;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;

public final class DragonMagic {
    public static final String DRAGON_SPELL_SLOT = "draconicimpulse_dragon";
    public static final long CAST_SUPPRESS_TICKS = 12L;

    private static final Map<UUID, Long> SERVER_BREATH_SUPPRESS_UNTIL = new HashMap<>();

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

    public static boolean isBreathSpell(@Nullable AbstractSpell spell) {
        return spell instanceof DraconicBreathSpell;
    }

    public static boolean isBreathSpellId(@Nullable String spellId) {
        return DraconicBreathSpell.SPELL_ID.toString().equals(spellId);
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

    public static void suppressServerNativeBreath(@Nullable ServerPlayer player) {
        if (player == null) {
            return;
        }
        SERVER_BREATH_SUPPRESS_UNTIL.put(player.getUUID(), player.level().getGameTime() + CAST_SUPPRESS_TICKS);
    }

    public static void clearServerNativeBreathSuppression(@Nullable Player player) {
        if (player != null) {
            SERVER_BREATH_SUPPRESS_UNTIL.remove(player.getUUID());
        }
    }

    private static boolean isServerNativeBreathSuppressed(ServerPlayer player) {
        Long until = SERVER_BREATH_SUPPRESS_UNTIL.get(player.getUUID());
        if (until == null) {
            return false;
        }
        if (player.level().getGameTime() <= until) {
            return true;
        }
        SERVER_BREATH_SUPPRESS_UNTIL.remove(player.getUUID());
        return false;
    }

    @Nullable
    private static AbstractSpell getServerSelectedSpell(ServerPlayer player) {
        MagicData magicData = MagicData.getPlayerMagicData(player);
        if (magicData != null) {
            SpellSelection selection = magicData.getSyncedData().getSpellSelection();
            if (selection != null && !selection.isEmpty() && DRAGON_SPELL_SLOT.equals(selection.equipmentSlot)) {
                TamableAnimal dragon = getPilotedDragon(player);
                if (dragon != null) {
                    List<SpellData> dragonSpells = DragonSpellCatalog.getActiveSpellDataForDragon(dragon);
                    if (selection.index >= 0 && selection.index < dragonSpells.size()) {
                        SpellData data = dragonSpells.get(selection.index);
                        return data != null && data != SpellData.EMPTY ? data.getSpell() : null;
                    }
                }
            }
        }
        SpellSelectionManager manager = new SpellSelectionManager(player);
        SpellSelectionManager.SelectionOption option = manager.getSelection();
        if (option == null || option.spellData == null || option.spellData == SpellData.EMPTY) {
            return null;
        }
        return option.spellData.getSpell();
    }

    private static boolean hasServerNonBreathSpellSelected(ServerPlayer player) {
        AbstractSpell selected = getServerSelectedSpell(player);
        return selected != null && !isBreathSpell(selected);
    }

    public static boolean shouldSuppressVanillaDragonBreath(@Nullable Player player) {
        if (player == null) {
            return false;
        }
        if (isHoldingCastingFocus(player)) {
            return true;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            if (isServerNativeBreathSuppressed(serverPlayer)) {
                return true;
            }
            MagicData magicData = MagicData.getPlayerMagicData(serverPlayer);
            if (magicData != null && magicData.isCasting()) {
                return true;
            }
            return hasServerNonBreathSpellSelected(serverPlayer);
        }
        if (player.level().isClientSide && FMLEnvironment.dist.isClient()) {
            return DragonMagicClientEvents.shouldSuppressVanillaDragonBreath(player);
        }
        return false;
    }

    public static boolean shouldBlockNonBreathDragonFire(@Nullable Player player) {
        if (player == null) {
            return false;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            MagicData magicData = MagicData.getPlayerMagicData(serverPlayer);
            if (magicData != null && magicData.isCasting()) {
                return !isBreathSpellId(magicData.getCastingSpellId());
            }
            if (isServerNativeBreathSuppressed(serverPlayer)) {
                return true;
            }
            return hasServerNonBreathSpellSelected(serverPlayer);
        }
        if (player.level().isClientSide && FMLEnvironment.dist.isClient()) {
            return DragonMagicClientEvents.shouldBlockNonBreathDragonFire(player);
        }
        return false;
    }

    public static boolean isHoldingCastingFocus(@Nullable Player player) {
        if (player == null) {
            return false;
        }
        return isCastingFocus(player.getMainHandItem()) || isCastingFocus(player.getOffhandItem());
    }

    private static boolean isCastingFocus(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.getItem() instanceof CastingItem || stack.getItem() instanceof SpellBook;
    }
}
