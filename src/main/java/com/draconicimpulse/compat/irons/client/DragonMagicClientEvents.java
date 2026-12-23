package com.draconicimpulse.compat.irons.client;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.compat.irons.DragonMagic;
import com.draconicimpulse.compat.irons.IronsCompat;
import com.draconicimpulse.network.CancelDragonCastPacket;
import com.draconicimpulse.network.ModNetworking;

import com.mojang.blaze3d.platform.InputConstants;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.config.ClientConfigs;
import io.redspace.ironsspellbooks.gui.overlays.ManaBarOverlay;
import io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay;
import io.redspace.ironsspellbooks.player.ClientMagicData;

import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

public final class DragonMagicClientEvents {
    private static final String IRONS_KEY_PREFIX = "key.irons_spellbooks.";
    private static final ResourceLocation SPELL_WHEEL_OVERLAY_ID =
            ResourceLocation.fromNamespaceAndPath(IronsCompat.IRONS_MODID, "spell_wheel");
    private static final ResourceLocation SPELL_BAR_OVERLAY_ID =
            ResourceLocation.fromNamespaceAndPath(IronsCompat.IRONS_MODID, "spell_bar");
    private static final ResourceLocation MANA_OVERLAY_ID =
            ResourceLocation.fromNamespaceAndPath(IronsCompat.IRONS_MODID, "mana_overlay");

    private static int lastPilotedDragonId = -1;
    private static int lastPilotedDragonStage = -1;
    private static boolean lastDragonSpellsEnabled = true;
    private static boolean lastUltimateEnabled = true;
    private static boolean wasWheelActive = false;
    private static int breathHoldTicks = 0;
    private static long nonBreathSuppressUntil = 0L;
    private static long breathKeySuppressUntil = 0L;
    private static boolean suppressUntilCastKeyRelease = false;
    private static KeyMapping[] cachedKeyMappings;
    private static List<KeyMapping> activeCastKeys = List.of();
    private static List<KeyMapping> quickCastKeys = List.of();

    private DragonMagicClientEvents() {
    }

    @Nullable
    private static AbstractSpell getLocalSelectedSpell(Player player) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != player) {
            return null;
        }
        SpellSelectionManager ssm = ClientMagicData.getSpellSelectionManager();
        if (ssm == null) {
            return null;
        }
        SpellSelectionManager.SelectionOption option = ssm.getSelection();
        if (option == null || option.spellData == null || option.spellData == SpellData.EMPTY) {
            return null;
        }
        return option.spellData.getSpell();
    }

    private static void ensureCastKeysLoaded(Minecraft mc) {
        if (mc.options == null) {
            return;
        }
        KeyMapping[] allKeys = mc.options.keyMappings;
        if (allKeys == null || allKeys == cachedKeyMappings) {
            return;
        }
        List<KeyMapping> active = new ArrayList<>(1);
        List<KeyMapping> quick = new ArrayList<>(15);
        for (KeyMapping mapping : allKeys) {
            if (mapping == null) {
                continue;
            }
            String name = mapping.getName();
            if (!name.startsWith(IRONS_KEY_PREFIX)) {
                continue;
            }
            if (name.contains("quick_cast")) {
                quick.add(mapping);
            } else if (name.contains("cast")) {
                active.add(mapping);
            }
        }
        activeCastKeys = active;
        quickCastKeys = quick;
        cachedKeyMappings = allKeys;
    }

    private static boolean matchesAny(List<KeyMapping> mappings, InputConstants.Key key) {
        for (KeyMapping mapping : mappings) {
            if (mapping.isActiveAndMatches(key)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isActiveCastKeyDown(Minecraft mc) {
        ensureCastKeysLoaded(mc);
        for (KeyMapping mapping : activeCastKeys) {
            if (mapping.isDown()) {
                return true;
            }
        }
        return false;
    }

    private static boolean isIronsSpellCastKeyDown(Minecraft mc) {
        return isActiveCastKeyDown(mc) || mc.options.keyUse.isDown();
    }

    public static boolean shouldSuppressVanillaDragonBreath(Player player) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != player) {
            return false;
        }
        if (ClientMagicData.isCasting() || suppressUntilCastKeyRelease) {
            return true;
        }
        long now = player.level().getGameTime();
        if (now <= nonBreathSuppressUntil || now <= breathKeySuppressUntil) {
            return true;
        }
        AbstractSpell selected = getLocalSelectedSpell(player);
        if (selected == null) {
            return false;
        }
        if (!DragonMagic.isBreathSpell(selected)) {
            return true;
        }
        return isActiveCastKeyDown(mc);
    }

    public static boolean shouldBlockNonBreathDragonFire(Player player) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != player) {
            return false;
        }
        if (ClientMagicData.isCasting()) {
            return !DragonMagic.isBreathSpellId(ClientMagicData.getCastingSpellId());
        }
        if (player.level().getGameTime() <= nonBreathSuppressUntil) {
            return true;
        }
        AbstractSpell selected = getLocalSelectedSpell(player);
        return selected != null && !DragonMagic.isBreathSpell(selected);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onKeyInput(InputEvent.Key event) {
        handleCastInput(InputConstants.getKey(event.getKey(), event.getScanCode()), event.getAction());
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onMouseInput(InputEvent.MouseButton.Pre event) {
        handleCastInput(InputConstants.Type.MOUSE.getOrCreate(event.getButton()), event.getAction());
    }

    private static void handleCastInput(InputConstants.Key key, int action) {
        if (!DraconicImpulseConfig.isDragonSpellsEnabled()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) {
            return;
        }
        ensureCastKeysLoaded(mc);
        if (action == InputConstants.RELEASE) {
            if (matchesAny(activeCastKeys, key)) {
                suppressUntilCastKeyRelease = false;
            }
            return;
        }
        if (action != InputConstants.PRESS || mc.screen != null) {
            return;
        }
        TamableAnimal dragon = DragonMagic.getPilotedDragon(player);
        if (dragon == null) {
            return;
        }

        long now = player.level().getGameTime();
        if (matchesAny(activeCastKeys, key)) {
            AbstractSpell selected = getLocalSelectedSpell(player);
            if (selected != null) {
                suppressUntilCastKeyRelease = true;
                if (DragonMagic.isBreathSpell(selected)) {
                    breathKeySuppressUntil = now + DragonMagic.CAST_SUPPRESS_TICKS;
                } else {
                    nonBreathSuppressUntil = now + DragonMagic.CAST_SUPPRESS_TICKS;
                    IafCompat.dragon(dragon).iaf$strike(false);
                }
            }
            return;
        }

        if (matchesAny(quickCastKeys, key)) {
            nonBreathSuppressUntil = now + DragonMagic.CAST_SUPPRESS_TICKS;
            IafCompat.dragon(dragon).iaf$strike(false);
        }
    }

    private static void resetSuppressionState() {
        nonBreathSuppressUntil = 0L;
        breathKeySuppressUntil = 0L;
        suppressUntilCastKeyRelease = false;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) {
            lastPilotedDragonId = -1;
            lastPilotedDragonStage = -1;
            wasWheelActive = false;
            breathHoldTicks = 0;
            resetSuppressionState();
            DragonDualWheelOverlay.clearPendingSelection();
            return;
        }

        boolean currentDragonSpellsEnabled = DraconicImpulseConfig.isDragonSpellsEnabled();
        TamableAnimal dragon = currentDragonSpellsEnabled ? DragonMagic.getPilotedDragon(player) : null;
        int currentDragonId = dragon != null ? dragon.getId() : -1;
        int currentDragonStage = dragon != null ? IafCompat.dragon(dragon).iaf$getDragonStage() : -1;
        boolean currentUltimateEnabled = DraconicImpulseConfig.isUltimateSacrificeSpellsEnabled();
        if (currentDragonId != lastPilotedDragonId
                || currentDragonStage != lastPilotedDragonStage
                || currentDragonSpellsEnabled != lastDragonSpellsEnabled
                || currentUltimateEnabled != lastUltimateEnabled) {
            lastPilotedDragonId = currentDragonId;
            lastPilotedDragonStage = currentDragonStage;
            lastDragonSpellsEnabled = currentDragonSpellsEnabled;
            lastUltimateEnabled = currentUltimateEnabled;
            ClientMagicData.updateSpellSelectionManager();
        }

        if (!currentDragonSpellsEnabled || dragon == null) {
            wasWheelActive = false;
            breathHoldTicks = 0;
            resetSuppressionState();
            DragonDualWheelOverlay.clearPendingSelection();
            return;
        }

        if (suppressUntilCastKeyRelease && !isActiveCastKeyDown(mc)) {
            suppressUntilCastKeyRelease = false;
        }

        boolean wheelActiveNow = SpellWheelOverlay.instance.active;
        if (wasWheelActive && !wheelActiveNow) {
            int chosenGlobalIndex = DragonDualWheelOverlay.consumePendingSelection();
            if (chosenGlobalIndex >= 0) {
                SpellSelectionManager ssm = ClientMagicData.getSpellSelectionManager();
                if (ssm != null) {
                    ssm.makeSelection(chosenGlobalIndex);
                }
            }
        }
        wasWheelActive = wheelActiveNow;

        if (ClientMagicData.isCasting()
                && DragonMagic.isBreathSpellId(ClientMagicData.getCastingSpellId())) {
            if (isIronsSpellCastKeyDown(mc)) {
                breathHoldTicks++;
            } else if (breathHoldTicks >= 6) {
                breathHoldTicks = 0;
                ModNetworking.CHANNEL.sendToServer(new CancelDragonCastPacket());
            }
        } else {
            breathHoldTicks = 0;
        }
    }

    @SubscribeEvent
    public static void onRenderGuiOverlayPre(RenderGuiOverlayEvent.Pre event) {
        if (!DraconicImpulseConfig.isDragonSpellsEnabled()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) {
            return;
        }

        TamableAnimal dragon = DragonMagic.getPilotedDragon(player);
        if (dragon == null) {
            return;
        }

        ResourceLocation overlayId = event.getOverlay().id();
        int screenWidth = event.getWindow().getGuiScaledWidth();
        int screenHeight = event.getWindow().getGuiScaledHeight();

        if (SPELL_WHEEL_OVERLAY_ID.equals(overlayId)) {
            if (SpellWheelOverlay.instance.active) {
                event.setCanceled(true);
                DragonDualWheelOverlay.render(event.getGuiGraphics(), dragon, screenWidth, screenHeight);
            }
        } else if (SPELL_BAR_OVERLAY_ID.equals(overlayId)) {
            event.setCanceled(true);
            DragonDualSpellBarOverlay.render(event.getGuiGraphics(), dragon, screenWidth, screenHeight);
        }
    }

    @SubscribeEvent
    public static void onRenderGuiOverlayPost(RenderGuiOverlayEvent.Post event) {
        if (!DraconicImpulseConfig.isDragonSpellsEnabled()) {
            return;
        }
        if (!MANA_OVERLAY_ID.equals(event.getOverlay().id())) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || player.isSpectator()) {
            return;
        }
        if (!DragonMagic.isOwnerPilotingDragon(player)) {
            return;
        }
        if (ClientConfigs.MANA_BAR_DISPLAY.get() == ManaBarOverlay.Display.Contextual
                && !ManaBarOverlay.shouldShowManaBar(player)) {
            renderFallbackMountedManaBar(
                    event.getGuiGraphics(),
                    mc,
                    player,
                    event.getWindow().getGuiScaledWidth(),
                    event.getWindow().getGuiScaledHeight()
            );
        }
    }

    private static void renderFallbackMountedManaBar(
            GuiGraphics guiGraphics,
            Minecraft mc,
            Player player,
            int screenWidth,
            int screenHeight
    ) {
        int maxMana = Math.max(1, (int) player.getAttributeValue(AttributeRegistry.MAX_MANA.get()));
        int mana = ClientMagicData.getPlayerMana();
        int imageWidth = 98;
        int imageHeight = 21;
        int barX = screenWidth / 2 - imageWidth / 2 + ClientConfigs.MANA_BAR_X_OFFSET.get();
        int barY = screenHeight - 54 - ClientConfigs.MANA_BAR_Y_OFFSET.get();

        guiGraphics.blit(ManaBarOverlay.TEXTURE, barX, barY, 0, 0, imageWidth, imageHeight, 256, 256);
        int fillWidth = (int) (imageWidth * Math.min(mana / (double) maxMana, 1.0D));
        guiGraphics.blit(ManaBarOverlay.TEXTURE, barX, barY, 0, imageHeight, fillWidth, imageHeight, 256, 256);

        if (ClientConfigs.MANA_BAR_TEXT_VISIBLE.get()) {
            String manaText = mana + "/" + maxMana;
            int textX = barX + imageWidth / 2 - mc.font.width(manaText) / 2;
            int textY = barY + 11;
            int color = ChatFormatting.AQUA.getColor() != null ? ChatFormatting.AQUA.getColor() : 0x55FFFF;
            guiGraphics.drawString(mc.font, manaText, textX, textY, color, true);
        }
    }
}
