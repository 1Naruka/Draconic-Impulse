package com.draconicimpulse.compat.irons.client;

import com.draconicimpulse.DraconicImpulseConfig;
import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.compat.irons.DragonMagic;
import com.draconicimpulse.compat.irons.DragonMagicTier;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.compat.Curios;
import io.redspace.ironsspellbooks.config.ClientConfigs;
import io.redspace.ironsspellbooks.gui.overlays.ManaBarOverlay;
import io.redspace.ironsspellbooks.gui.overlays.SpellBarOverlay;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import io.redspace.ironsspellbooks.player.ClientRenderCache;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.TamableAnimal;

import java.util.List;

public final class DragonDualSpellBarOverlay {
    private static final int BOX_SIZE = 20;
    private static final int SPRITE_SIZE = 22;
    private static final int HOTBAR_HALF_WIDTH = 91;
    private static final float SCREEN_MARGIN = 8.0F;

    private DragonDualSpellBarOverlay() {
    }

    public static void render(GuiGraphics guiGraphics, TamableAnimal dragon, int screenWidth, int screenHeight) {
        if (ClientConfigs.SPELL_BAR_DISPLAY.get() == ManaBarOverlay.Display.Never) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        SpellSelectionManager ssm = ClientMagicData.getSpellSelectionManager();
        if (ssm == null || ssm.getSpellCount() <= 0) {
            return;
        }

        List<SpellSelectionManager.SelectionOption> playerSpells = DragonMagic.getPlayerOwnSpells(ssm);
        List<SpellSelectionManager.SelectionOption> dragonSpells = DragonMagic.getDragonSpells(ssm);
        if (dragonSpells.isEmpty()) {
            return;
        }

        int selectedGlobalIndex = ssm.getGlobalSelectionIndex();
        DragonElement element = DragonElement.fromDragon(dragon);
        DragonMagicTier tier = DragonMagicTier.fromDragon(dragon);
        Font font = mc.font;

        int baseY = screenHeight - Math.max(50, screenHeight / 8);
        int configOffsetY = ClientConfigs.SPELL_BAR_Y_OFFSET.get();
        int gridCenterY = baseY + configOffsetY;

        int playerCenterX = 0;
        float playerLeftEdge = 0.0F;
        float playerTopEdge = 0.0F;
        if (!playerSpells.isEmpty()) {
            Component playerHeader = Component.translatable("ui.draconicimpulse.bar.player_header")
                    .withStyle(ChatFormatting.GOLD);
            int playerWidth = computeGridWidth(playerSpells.size());
            float playerHalfW = Math.max(playerWidth * 0.5F, font.width(playerHeader) * 0.5F + 3.0F);
            int playerRows = countActiveRows(playerSpells.size());
            float playerTopExtent = (playerRows * BOX_SIZE) * 0.5F + font.lineHeight + 5.0F;

            playerCenterX = Math.max(playerWidth / 2 + 8, screenWidth / 2 - HOTBAR_HALF_WIDTH - 16 - playerWidth / 2);
            playerLeftEdge = playerCenterX - playerHalfW;
            playerTopEdge = gridCenterY - playerTopExtent;

            drawSpellGrid(guiGraphics, font, playerSpells, selectedGlobalIndex, playerCenterX, gridCenterY, 1.0F, false, element, playerHeader);
        }

        Component dragonHeader = Component.translatable("ui.draconicimpulse.bar.dragon_header", tier.getTier())
                .withStyle(Style.EMPTY.withColor(element.getRgbColor()));
        int dragonWidth = computeGridWidth(dragonSpells.size());
        float halfW = Math.max(dragonWidth * 0.5F, font.width(dragonHeader) * 0.5F + 3.0F);
        int dragonRows = countActiveRows(dragonSpells.size());
        float topExtent = (dragonRows * BOX_SIZE) * 0.5F + font.lineHeight + 5.0F;
        float bottomExtent = (dragonRows * BOX_SIZE) * 0.5F + 1.0F;

        float scale = Mth.clamp(DraconicImpulseConfig.getSkillHudScale(), 0.4F, 2.0F);
        float maxScaleX = (screenWidth - SCREEN_MARGIN * 2.0F) / Math.max(1.0F, halfW * 2.0F);
        float maxScaleY = (screenHeight - SCREEN_MARGIN * 2.0F) / Math.max(1.0F, topExtent + bottomExtent);
        float maxFitScale = Math.min(maxScaleX, maxScaleY);
        if (maxFitScale > 0.0F && scale > maxFitScale) {
            scale = Math.max(0.4F, maxFitScale);
        }

        float scaledHalfW = halfW * scale;
        float scaledTop = topExtent * scale;
        float scaledBottom = bottomExtent * scale;

        DraconicImpulseConfig.SkillHudAnchor anchor = DraconicImpulseConfig.getSkillHudAnchor();
        float anchorX;
        float anchorY;
        switch (anchor) {
            case BOTTOM_LEFT -> {
                if (playerSpells.isEmpty()) {
                    anchorX = Math.max(SCREEN_MARGIN + scaledHalfW, screenWidth * 0.5F - HOTBAR_HALF_WIDTH - 16.0F - scaledHalfW);
                    anchorY = gridCenterY;
                    if (anchorX + scaledHalfW > screenWidth * 0.5F - HOTBAR_HALF_WIDTH - 4.0F) {
                        anchorY = Math.min(anchorY, screenHeight - 26.0F - scaledBottom);
                    }
                } else {
                    anchorX = SCREEN_MARGIN + scaledHalfW;
                    anchorY = gridCenterY;
                    if (anchorX + scaledHalfW + 6.0F > playerLeftEdge) {
                        anchorX = playerCenterX;
                        anchorY = playerTopEdge - 8.0F - scaledBottom;
                    }
                }
            }
            case TOP_RIGHT -> {
                anchorX = screenWidth - SCREEN_MARGIN - scaledHalfW;
                anchorY = SCREEN_MARGIN + scaledTop;
            }
            case TOP_LEFT -> {
                anchorX = SCREEN_MARGIN + scaledHalfW;
                anchorY = SCREEN_MARGIN + scaledTop;
            }
            case CENTER_RIGHT -> {
                anchorX = screenWidth - SCREEN_MARGIN - scaledHalfW;
                anchorY = screenHeight * 0.5F + (scaledTop - scaledBottom) * 0.5F;
            }
            case CENTER_LEFT -> {
                anchorX = SCREEN_MARGIN + scaledHalfW;
                anchorY = screenHeight * 0.5F + (scaledTop - scaledBottom) * 0.5F;
            }
            case BOTTOM_RIGHT -> {
                anchorX = Math.min(screenWidth - scaledHalfW - SCREEN_MARGIN, screenWidth * 0.5F + HOTBAR_HALF_WIDTH + 16.0F + scaledHalfW);
                anchorY = gridCenterY;
                if (anchorX - scaledHalfW < screenWidth * 0.5F + HOTBAR_HALF_WIDTH + 4.0F) {
                    anchorY = Math.min(anchorY, screenHeight - 26.0F - scaledBottom);
                }
            }
            default -> {
                anchorX = Math.min(screenWidth - scaledHalfW - SCREEN_MARGIN, screenWidth * 0.5F + HOTBAR_HALF_WIDTH + 16.0F + scaledHalfW);
                anchorY = gridCenterY;
            }
        }

        float targetX = anchorX + DraconicImpulseConfig.getSkillHudOffsetX();
        float targetY = anchorY + DraconicImpulseConfig.getSkillHudOffsetY();

        float minX = SCREEN_MARGIN + scaledHalfW;
        float maxX = screenWidth - SCREEN_MARGIN - scaledHalfW;
        float finalX = minX <= maxX ? Mth.clamp(targetX, minX, maxX) : screenWidth * 0.5F;

        float minY = SCREEN_MARGIN + scaledTop;
        float maxY = screenHeight - SCREEN_MARGIN - scaledBottom;
        float finalY = minY <= maxY ? Mth.clamp(targetY, minY, maxY) : screenHeight * 0.5F;

        drawSpellGrid(guiGraphics, font, dragonSpells, selectedGlobalIndex, Math.round(finalX), Math.round(finalY), scale, true, element, dragonHeader);
    }

    private static int computeGridWidth(int count) {
        if (count <= 0) {
            return BOX_SIZE;
        }
        int[] rowCounts = ClientRenderCache.getRowCounts(count);
        int maxCols = Math.max(rowCounts[0], Math.max(rowCounts[1], rowCounts[2]));
        return Math.max(1, maxCols) * BOX_SIZE + 6;
    }

    private static int countActiveRows(int count) {
        if (count <= 0) {
            return 0;
        }
        int[] rowCounts = ClientRenderCache.getRowCounts(count);
        return (rowCounts[0] > 0 ? 1 : 0) + (rowCounts[1] > 0 ? 1 : 0) + (rowCounts[2] > 0 ? 1 : 0);
    }

    private static void drawSpellGrid(
            GuiGraphics guiGraphics,
            Font font,
            List<SpellSelectionManager.SelectionOption> options,
            int selectedGlobalIndex,
            int centerX,
            int centerY,
            float scale,
            boolean isDragonGrid,
            DragonElement element,
            Component header
    ) {
        int count = options.size();
        if (count <= 0) {
            return;
        }

        int[] rowCounts = ClientRenderCache.getRowCounts(count);
        int activeRows = (rowCounts[0] > 0 ? 1 : 0) + (rowCounts[1] > 0 ? 1 : 0) + (rowCounts[2] > 0 ? 1 : 0);
        int totalHeight = activeRows * BOX_SIZE;
        int topY = -totalHeight / 2;

        PoseStack poseStack = guiGraphics.pose();
        poseStack.pushPose();
        poseStack.translate(centerX, centerY, 0.0F);
        if (scale != 1.0F) {
            poseStack.scale(scale, scale, 1.0F);
        }

        try {
            int headerW = font.width(header);
            int headerX = -headerW / 2;
            int headerY = topY - font.lineHeight - 4;
            guiGraphics.fill(headerX - 3, headerY - 1, headerX + headerW + 3, headerY + font.lineHeight + 1, 0x99101014);
            int accentBar = isDragonGrid ? element.getArgbColor(0xDD) : 0xDDFFD27D;
            guiGraphics.fill(headerX - 3, headerY + font.lineHeight + 1, headerX + headerW + 3, headerY + font.lineHeight + 2, accentBar);
            guiGraphics.drawString(font, header, headerX, headerY, 0xFFFFFF, true);

            int idx = 0;
            int currentRowY = topY;
            for (int r = 0; r < 3; r++) {
                int cols = rowCounts[r];
                if (cols <= 0) {
                    continue;
                }
                int rowStartX = -(cols * BOX_SIZE) / 2;
                for (int c = 0; c < cols && idx < count; c++, idx++) {
                    SpellSelectionManager.SelectionOption opt = options.get(idx);
                    SpellData spellData = opt.spellData;
                    int slotX = rowStartX + c * BOX_SIZE - 1;
                    int slotY = currentRowY - 1;

                    RenderSystem.enableBlend();
                    RenderSystem.defaultBlendFunc();
                    RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

                    guiGraphics.blit(SpellBarOverlay.TEXTURE, slotX, slotY, 66, 84, SPRITE_SIZE, SPRITE_SIZE);
                    guiGraphics.blit(spellData.getSpell().getSpellIconResource(), slotX + 3, slotY + 3, 0, 0, 16, 16, 16, 16);

                    if (opt.globalIndex != selectedGlobalIndex) {
                        int borderU = (!isDragonGrid && Curios.SPELLBOOK_SLOT.equals(opt.slot)) ? 22 : 132;
                        guiGraphics.blit(SpellBarOverlay.TEXTURE, slotX, slotY, borderU, 84, SPRITE_SIZE, SPRITE_SIZE);
                    }

                    float cd = ClientMagicData.getCooldownPercent(spellData.getSpell());
                    if (cd > 0.0F) {
                        int pixels = (int) (16 * cd + 1.0F);
                        guiGraphics.blit(SpellBarOverlay.TEXTURE, slotX + 3, slotY + 19 - pixels, 47, 87, 16, pixels);
                    }

                    if (opt.globalIndex == selectedGlobalIndex) {
                        guiGraphics.blit(SpellBarOverlay.TEXTURE, slotX, slotY, 0, 84, SPRITE_SIZE, SPRITE_SIZE);
                    }
                }
                currentRowY += BOX_SIZE;
            }
            guiGraphics.flush();
        } finally {
            poseStack.popPose();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
        }
    }
}
