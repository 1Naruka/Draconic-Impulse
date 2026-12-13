package com.draconicimpulse.compat.irons;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafCompat;
import net.minecraft.world.entity.TamableAnimal;
import com.draconicimpulse.compat.irons.spell.AbstractPrimitiveDragonSpell;
import com.draconicimpulse.compat.irons.spell.AbstractUltimateDragonSpell;
import com.draconicimpulse.compat.irons.spell.DraconicBreathSpell;
import io.redspace.ironsspellbooks.api.events.InscribeSpellEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.List;

public final class DragonMagicEvents {
    private DragonMagicEvents() {
    }

    @SubscribeEvent
    public static void onSpellSelection(SpellSelectionManager.SpellSelectionEvent event) {
        if (!DraconicImpulseConfig.isDragonSpellsEnabled()) {
            return;
        }
        Player player = event.getEntity();
        TamableAnimal dragon = DragonMagic.getPilotedDragon(player);
        if (dragon == null) {
            return;
        }

        List<SpellData> dragonSpells = DragonSpellCatalog.getActiveSpellDataForDragon(dragon);
        for (int i = 0; i < dragonSpells.size(); i++) {
            event.addSelectionOption(dragonSpells.get(i), DragonMagic.DRAGON_SPELL_SLOT, i);
        }
    }

    @SubscribeEvent
    public static void onInscribeSpell(InscribeSpellEvent event) {
        SpellData data = event.getSpellData();
        if (data == null || data == SpellData.EMPTY) {
            return;
        }
        AbstractSpell spell = data.getSpell();
        boolean isPrimitive = spell instanceof AbstractPrimitiveDragonSpell
                || (spell.getSchoolType() != null
                && PrimitiveSchoolRegistry.PRIMITIVE_RESOURCE.equals(spell.getSchoolType().getId()));
        if (isPrimitive) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onEntityMount(EntityMountEvent event) {
        if (!event.isDismounting() || event.getEntity().level().isClientSide) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer serverPlayer
                && IafCompat.asDragonObj(event.getEntityBeingMounted()) instanceof TamableAnimal dragon) {
            MagicData magicData = MagicData.getPlayerMagicData(serverPlayer);
            if (magicData.isCasting()) {
                AbstractSpell castingSpell = magicData.getCastingSpell().getSpell();
                if (castingSpell instanceof AbstractPrimitiveDragonSpell && !(castingSpell instanceof AbstractUltimateDragonSpell)) {
                    IafCompat.dragon(dragon).iaf$setBreathingFire(false);
                    IafCompat.dragon(dragon).iaf$setFireStopTicks(0);
                    Utils.serverSideCancelCast(serverPlayer);
                }
            } else if (dragon.isOwnedBy(serverPlayer) && IafCompat.dragon(dragon).iaf$isBreathingFire()) {
                DraconicBreathSpell.stopDragonBreath(serverPlayer);
            }
        }
    }

    public static void cancelPlayerCast(ServerPlayer serverPlayer) {
        if (serverPlayer == null) {
            return;
        }
        MagicData magicData = MagicData.getPlayerMagicData(serverPlayer);
        if (magicData != null && magicData.isCasting()) {
            try {
                Utils.serverSideCancelCast(serverPlayer);
            } catch (Throwable ignored) {
                magicData.resetCastingState();
            }
            if (magicData.isCasting()) {
                magicData.resetCastingState();
            }
        }
        DraconicBreathSpell.stopDragonBreath(serverPlayer);
    }
}
