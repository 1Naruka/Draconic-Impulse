package com.draconicimpulse.compat.irons.client;

import com.draconicimpulse.compat.iaf.IafCompat;
import net.minecraft.world.entity.TamableAnimal;
import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.irons.DragonMagic;
import com.draconicimpulse.compat.irons.IronsCompat;
import com.draconicimpulse.compat.irons.spell.DraconicBreathSpell;
import com.draconicimpulse.network.CancelDragonCastPacket;
import com.draconicimpulse.network.ModNetworking;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.config.ClientConfigs;
import io.redspace.ironsspellbooks.gui.overlays.ManaBarOverlay;
import io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Locale;

public final class DragonMagicClientEvents {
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
    private static boolean castKeyResolved = false;
    private static KeyMapping cachedIronsCastKey = null;

    private DragonMagicClientEvents() {
    }

    private static boolean isIronsSpellCastKeyDown(Minecraft mc) {
        if (!castKeyResolved) {
            castKeyResolved = true;
            cachedIronsCastKey = resolveIronsCastKey(mc);
        }
        if (cachedIronsCastKey != null && cachedIronsCastKey.isDown()) {
            return true;
        }
        return mc.options.keyUse.isDown();
    }

    private static KeyMapping resolveIronsCastKey(Minecraft mc) {
        try {
            Class<?> kmClass = Class.forName("io.redspace.ironsspellbooks.player.KeyMappings");
            KeyMapping fallbackCast = null;
            for (Field field : kmClass.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers())
                        || !KeyMapping.class.isAssignableFrom(field.getType())) {
                    continue;
                }
                String upper = field.getName().toUpperCase(Locale.ROOT);
                if (!upper.contains("CAST") || upper.contains("QUICK")) {
                    continue;
                }
                field.setAccessible(true);
                Object value = field.get(null);
                if (value instanceof KeyMapping km) {
                    if (upper.contains("ACTIVE") || upper.contains("SPELL")) {
                        return km;
                    }
                    if (fallbackCast == null) {
                        fallbackCast = km;
                    }
                }
            }
            if (fallbackCast != null) {
                return fallbackCast;
            }
        } catch (Throwable ignored) {
        }

        try {
            if (mc != null && mc.options != null && mc.options.keyMappings != null) {
                KeyMapping fallback = null;
                for (KeyMapping km : mc.options.keyMappings) {
                    if (km == null) {
                        continue;
                    }
                    String name = km.getName().toLowerCase(Locale.ROOT);
                    if ((name.contains("irons_spellbooks") || name.contains("spellbook"))
                            && name.contains("cast")
                            && !name.contains("quick")) {
                        if (name.contains("active") || name.contains("spell")) {
                            return km;
                        }
                        if (fallback == null) {
                            fallback = km;
                        }
                    }
                }
                if (fallback != null) {
                    return fallback;
                }
            }
        } catch (Throwable ignored) {
        }

        return null;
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

        if (!currentDragonSpellsEnabled) {
            wasWheelActive = false;
            breathHoldTicks = 0;
            DragonDualWheelOverlay.clearPendingSelection();
            return;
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
                && DraconicBreathSpell.SPELL_ID.toString().equals(ClientMagicData.getCastingSpellId())) {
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
