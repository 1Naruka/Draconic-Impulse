package com.draconicimpulse.compat.irons.client;

import com.draconicimpulse.compat.irons.DragonElement;
import com.draconicimpulse.compat.irons.DragonMagic;
import com.draconicimpulse.compat.irons.DragonMagicTier;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import io.redspace.ironsspellbooks.util.TooltipsUtils;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import javax.annotation.Nullable;

public final class DragonDualWheelOverlay {
    private static final Vector4f PLAYER_LINE_COLOR = new Vector4f(1.0F, 0.85F, 0.70F, 1.0F);
    private static final Vector4f PLAYER_BG_COLOR = new Vector4f(0.04F, 0.03F, 0.01F, 0.62F);
    private static final Vector4f PLAYER_HIGHLIGHT_COLOR = new Vector4f(0.82F, 0.70F, 0.52F, 0.76F);

    private static int pendingGlobalSelection = -1;

    private DragonDualWheelOverlay() {
    }

    public static void clearPendingSelection() {
        pendingGlobalSelection = -1;
    }

    public static int consumePendingSelection() {
        int value = pendingGlobalSelection;
        pendingGlobalSelection = -1;
        return value;
    }

    public static void render(GuiGraphics guiGraphics, TamableAnimal dragon, int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.screen != null || mc.mouseHandler.isMouseGrabbed()) {
            clearPendingSelection();
            SpellWheelOverlay.instance.close();
            return;
        }

        SpellSelectionManager swsm = ClientMagicData.getSpellSelectionManager();
        if (swsm == null || swsm.getSpellCount() <= 0) {
            clearPendingSelection();
            SpellWheelOverlay.instance.close();
            return;
        }

        List<SpellSelectionManager.SelectionOption> playerSpells = DragonMagic.getPlayerOwnSpells(swsm);
        List<SpellSelectionManager.SelectionOption> dragonSpells = DragonMagic.getDragonSpells(swsm);
        if (dragonSpells.isEmpty()) {
            clearPendingSelection();
            return;
        }

        DragonElement element = DragonElement.fromDragon(dragon);
        DragonMagicTier tier = DragonMagicTier.fromDragon(dragon);
        Font font = mc.font;

        double guiScale = Math.max(1.0D, mc.getWindow().getGuiScale());
        double mouseX = mc.mouseHandler.xpos() / guiScale;
        double mouseY = mc.mouseHandler.ypos() / guiScale;

        boolean dualMode = !playerSpells.isEmpty();
        PoseStack poseStack = guiGraphics.pose();
        poseStack.pushPose();

        SpellSelectionManager.SelectionOption hoveredOption;
        boolean hoveredIsDragon;

        if (!dualMode) {
            int centerX = screenWidth / 2;
            int centerY = screenHeight / 2;
            double innerRadius = 20.0D;
            double outerRadius = 78.0D;

            int localHover = computeWheelHoverIndex(mouseX, mouseY, centerX, centerY, innerRadius, dragonSpells, swsm.getGlobalSelectionIndex());
            hoveredOption = dragonSpells.get(localHover);
            hoveredIsDragon = true;
            pendingGlobalSelection = hoveredOption.globalIndex;

            drawSingleWheel(
                    guiGraphics,
                    font,
                    swsm,
                    dragonSpells,
                    centerX,
                    centerY,
                    innerRadius,
                    outerRadius,
                    localHover,
                    true,
                    element.getWheelLineColor(),
                    element.getWheelBackgroundColor(),
                    element.getWheelHighlightColor(),
                    Component.translatable("ui.draconicimpulse.wheel.dragon_header", element.getDisplayName(), tier.getTier())
                            .withStyle(Style.EMPTY.withColor(element.getRgbColor()))
            );

            drawSpellInfoHeader(guiGraphics, font, player, hoveredOption, true, element, tier, screenWidth / 2, (int) (centerY - outerRadius - 8));
        } else {
            double outerRadius = Mth.clamp(screenWidth * 0.135D, 48.0D, 72.0D);
            double innerRadius = outerRadius * 0.28D;
            double separation = Mth.clamp(screenWidth * 0.21D, outerRadius + 22.0D, 128.0D);

            int leftCenterX = (int) Math.round(screenWidth * 0.5D - separation);
            int rightCenterX = (int) Math.round(screenWidth * 0.5D + separation);
            int centerY = (int) Math.round(screenHeight * 0.54D);

            double distSqLeft = distSq(mouseX, mouseY, leftCenterX, centerY);
            double distSqRight = distSq(mouseX, mouseY, rightCenterX, centerY);
            boolean hoveringRight = distSqRight <= distSqLeft;

            int leftHover = -1;
            int rightHover = -1;
            if (hoveringRight) {
                rightHover = computeWheelHoverIndex(mouseX, mouseY, rightCenterX, centerY, innerRadius, dragonSpells, swsm.getGlobalSelectionIndex());
                hoveredOption = dragonSpells.get(rightHover);
                hoveredIsDragon = true;
            } else {
                leftHover = computeWheelHoverIndex(mouseX, mouseY, leftCenterX, centerY, innerRadius, playerSpells, swsm.getGlobalSelectionIndex());
                hoveredOption = playerSpells.get(leftHover);
                hoveredIsDragon = false;
            }
            pendingGlobalSelection = hoveredOption.globalIndex;

            drawSingleWheel(
                    guiGraphics,
                    font,
                    swsm,
                    playerSpells,
                    leftCenterX,
                    centerY,
                    innerRadius,
                    outerRadius,
                    leftHover,
                    !hoveringRight,
                    PLAYER_LINE_COLOR,
                    PLAYER_BG_COLOR,
                    PLAYER_HIGHLIGHT_COLOR,
                    Component.translatable("ui.draconicimpulse.wheel.player_header")
                            .withStyle(ChatFormatting.GOLD)
            );

            drawSingleWheel(
                    guiGraphics,
                    font,
                    swsm,
                    dragonSpells,
                    rightCenterX,
                    centerY,
                    innerRadius,
                    outerRadius,
                    rightHover,
                    hoveringRight,
                    element.getWheelLineColor(),
                    element.getWheelBackgroundColor(),
                    element.getWheelHighlightColor(),
                    Component.translatable("ui.draconicimpulse.wheel.dragon_header", element.getDisplayName(), tier.getTier())
                            .withStyle(Style.EMPTY.withColor(element.getRgbColor()))
            );

            int dividerTop = (int) (centerY - outerRadius * 0.65D);
            int dividerBottom = (int) (centerY + outerRadius * 0.65D);
            guiGraphics.fill(screenWidth / 2, dividerTop, screenWidth / 2 + 1, dividerBottom, 0x55FFFFFF);

            int infoBottomY = Math.max(46, (int) (centerY - outerRadius - 12));
            drawSpellInfoHeader(guiGraphics, font, player, hoveredOption, hoveredIsDragon, element, tier, screenWidth / 2, infoBottomY);
        }

        poseStack.popPose();
    }

    private static int computeWheelHoverIndex(
            double mouseX,
            double mouseY,
            int centerX,
            int centerY,
            double innerRadius,
            List<SpellSelectionManager.SelectionOption> options,
            int currentGlobalIndex
    ) {
        int count = options.size();
        if (count <= 1) {
            return 0;
        }
        double dx = mouseX - centerX;
        double dy = mouseY - centerY;
        if (dx * dx + dy * dy < innerRadius * innerRadius) {
            for (int i = 0; i < count; i++) {
                if (options.get(i).globalIndex == currentGlobalIndex) {
                    return i;
                }
            }
            return 0;
        }
        double radiansPerSpell = (2.0D * Math.PI) / count;
        double angle = Math.atan2(dy, dx) + (Math.PI * 0.5D) + (radiansPerSpell * 0.5D);
        double twoPi = 2.0D * Math.PI;
        angle = ((angle % twoPi) + twoPi) % twoPi;
        return Mth.clamp((int) (angle / radiansPerSpell), 0, count - 1);
    }

    private static void drawSingleWheel(
            GuiGraphics guiGraphics,
            Font font,
            SpellSelectionManager swsm,
            List<SpellSelectionManager.SelectionOption> options,
            int centerX,
            int centerY,
            double innerRadius,
            double outerRadius,
            int hoveredLocalIndex,
            boolean wheelFocused,
            Vector4f lineColor,
            Vector4f bgColor,
            Vector4f highlightColor,
            Component headerLabel
    ) {
        int count = options.size();
        if (count <= 0) {
            return;
        }

        float alphaScale = wheelFocused ? 1.0F : 0.55F;
        Vector4f effLine = new Vector4f(lineColor.x(), lineColor.y(), lineColor.z(), lineColor.w() * alphaScale);
        Vector4f effBg = new Vector4f(bgColor.x(), bgColor.y(), bgColor.z(), bgColor.w() * alphaScale);
        Vector4f effHighlight = new Vector4f(highlightColor.x(), highlightColor.y(), highlightColor.z(), highlightColor.w());

        guiGraphics.flush();
        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder buffer = tesselator.getBuilder();
        if (!buffer.building()) {
            Matrix4f poseMatrix = guiGraphics.pose().last().pose();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            try {
                buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                drawRadialBackgrounds(buffer, poseMatrix, centerX, centerY, innerRadius, outerRadius, count, hoveredLocalIndex, effBg, effHighlight, effLine);
                drawDividingLines(buffer, poseMatrix, centerX, centerY, innerRadius, outerRadius, count, effLine);
                BufferBuilder.RenderedBuffer rendered = buffer.endOrDiscardIfEmpty();
                if (rendered != null) {
                    BufferUploader.drawWithShader(rendered);
                }
            } finally {
                if (buffer.building()) {
                    buffer.endOrDiscardIfEmpty();
                }
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                RenderSystem.defaultBlendFunc();
                RenderSystem.disableBlend();
            }
        }

        double radiansPerSpell = (2.0D * Math.PI) / count;
        float iconScale = Mth.lerp(Mth.clamp(count / 12.0F, 0.0F, 1.0F), 1.25F, 0.85F) * (float) (outerRadius / 78.0D);
        iconScale = Mth.clamp(iconScale, 0.72F, 1.35F);
        double iconOrbit = ((innerRadius + outerRadius) * 0.50D) / iconScale;
        int currentGlobalSelection = swsm.getGlobalSelectionIndex();

        PoseStack poseStack = guiGraphics.pose();
        for (int i = 0; i < count; i++) {
            SpellSelectionManager.SelectionOption opt = options.get(i);
            SpellData spellData = opt.spellData;
            if (spellData == null) {
                continue;
            }
            double angle = radiansPerSpell * i;
            float rx = (float) (Math.sin(angle) * iconOrbit);
            float ry = (float) (-Math.cos(angle) * iconOrbit);
            ResourceLocation iconTexture = spellData.getSpell().getSpellIconResource();

            poseStack.pushPose();
            poseStack.translate(centerX, centerY, 0);
            poseStack.scale(iconScale, iconScale, iconScale);

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, wheelFocused ? 1.0F : 0.78F);

            guiGraphics.blit(iconTexture, (int) rx - 8, (int) ry - 8, 0, 0, 16, 16, 16, 16);

            boolean isSelectedOrHovered = (opt.globalIndex == currentGlobalSelection) || (i == hoveredLocalIndex);
            guiGraphics.blit(SpellWheelOverlay.TEXTURE, (int) rx - 16, (int) ry - 16, isSelectedOrHovered ? 32 : 0, 106, 32, 32);

            float cd = ClientMagicData.getCooldownPercent(spellData.getSpell());
            if (cd > 0.0F) {
                int pixels = (int) (16 * cd + 1.0F);
                guiGraphics.blit(SpellWheelOverlay.TEXTURE, (int) rx - 8, (int) ry + 8 - pixels, 47, 87, 16, pixels);
            }

            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            poseStack.popPose();
        }

        int labelWidth = font.width(headerLabel);
        int labelX = centerX - labelWidth / 2;
        int labelY = (int) (centerY + outerRadius + 8);
        guiGraphics.fill(labelX - 5, labelY - 2, labelX + labelWidth + 5, labelY + font.lineHeight + 2, wheelFocused ? 0xAA101014 : 0x77101014);
        guiGraphics.drawString(font, headerLabel, labelX, labelY, 0xFFFFFF, true);
    }

    private static void drawSpellInfoHeader(
            GuiGraphics guiGraphics,
            Font font,
            Player player,
            @Nullable SpellSelectionManager.SelectionOption hoveredOption,
            boolean isDragonSpell,
            DragonElement element,
            DragonMagicTier tier,
            int centerX,
            int bottomY
    ) {
        if (hoveredOption == null || hoveredOption.spellData == null) {
            return;
        }
        SpellData spellData = hoveredOption.spellData;
        int spellLevel = spellData.getSpell().getLevelFor(spellData.getLevel(), player);
        List<MutableComponent> info = spellData.getSpell().getUniqueInfo(spellLevel, player);

        MutableComponent sourceBadge = isDragonSpell
                ? Component.translatable("ui.draconicimpulse.wheel.badge_dragon", element.getDisplayName(), tier.getTier())
                        .withStyle(Style.EMPTY.withColor(element.getRgbColor()))
                : Component.translatable("ui.draconicimpulse.wheel.badge_player")
                        .withStyle(ChatFormatting.GOLD);

        Component title = spellData.getSpell().getDisplayName(player).withStyle(Style.EMPTY.withUnderlined(true));
        Component levelText = Component.translatable(
                "ui.irons_spellbooks.level",
                TooltipsUtils.getLevelComponenet(spellData, player)
                        .withStyle(spellData.getSpell().getRarity(spellLevel).getDisplayName().getStyle())
        );
        Component manaText = Component.translatable(
                "ui.irons_spellbooks.mana_cost",
                spellData.getSpell().getManaCost(spellLevel)
        ).withStyle(ChatFormatting.AQUA);

        int rows = Math.max(2, info.size());
        int lineH = font.lineHeight + 1;
        int totalHeight = (rows + 2) * lineH + 8;
        int topY = Math.max(6, bottomY - totalHeight);

        int leftColW = Math.max(font.width(levelText), font.width(manaText));
        int rightColW = 0;
        for (MutableComponent line : info) {
            rightColW = Math.max(rightColW, font.width(line));
        }
        int halfWidth = Math.max(
                Math.max(font.width(title), font.width(sourceBadge)) / 2 + 10,
                Math.max(leftColW, rightColW) + 12
        );

        guiGraphics.fill(centerX - halfWidth, topY - 3, centerX + halfWidth, topY + totalHeight, 0xA80B0B10);
        int borderColor = isDragonSpell ? element.getArgbColor(0xCC) : 0xCCFFD9A0;
        guiGraphics.fill(centerX - halfWidth, topY - 3, centerX + halfWidth, topY - 2, borderColor);

        int y = topY;
        guiGraphics.drawString(font, sourceBadge, centerX - font.width(sourceBadge) / 2, y, 0xFFFFFF, true);
        y += lineH;
        guiGraphics.drawString(font, title, centerX - font.width(title) / 2, y, 0xFFFFFF, true);
        y += lineH + 2;

        guiGraphics.drawString(font, levelText, centerX - font.width(levelText) - 6, y, 0xFFFFFF, true);
        guiGraphics.drawString(font, manaText, centerX - font.width(manaText) - 6, y + lineH, 0xFFFFFF, true);

        for (int i = 0; i < info.size(); i++) {
            guiGraphics.drawString(font, info.get(i), centerX + 6, y + i * lineH, 0x3BE33B, true);
        }
    }

    private static void drawRadialBackgrounds(
            BufferBuilder buffer,
            Matrix4f matrix,
            double centerX,
            double centerY,
            double innerRadius,
            double outerRadius,
            int totalSpells,
            int selectedLocalIndex,
            Vector4f bgColor,
            Vector4f highlightColor,
            Vector4f lineColor
    ) {
        double quarterCircle = Math.PI / 2.0D;
        int segments = totalSpells < 6 ? (totalSpells % 2 == 1 ? 15 : 12) : totalSpells * 2;
        double radiansPerSegment = (2.0D * Math.PI) / segments;
        double radiansPerSpell = (2.0D * Math.PI) / totalSpells;

        for (int i = 0; i < segments; i++) {
            double beginRad = i * radiansPerSegment - (quarterCircle + radiansPerSpell * 0.5D);
            double endRad = (i + 1) * radiansPerSegment - (quarterCircle + radiansPerSpell * 0.5D);

            double x1i = Math.cos(beginRad) * innerRadius;
            double x2i = Math.cos(endRad) * innerRadius;
            double y1i = Math.sin(beginRad) * innerRadius;
            double y2i = Math.sin(endRad) * innerRadius;

            double x1o = Math.cos(beginRad) * outerRadius;
            double x2o = Math.cos(endRad) * outerRadius;
            double y1o = Math.sin(beginRad) * outerRadius;
            double y2o = Math.sin(endRad) * outerRadius;

            boolean isHighlighted = selectedLocalIndex >= 0 && ((i * totalSpells) / segments == selectedLocalIndex);
            Vector4f col = isHighlighted ? highlightColor : bgColor;

            buffer.vertex(matrix, (float) (centerX + x1i), (float) (centerY + y1i), 0.0F).color(col.x(), col.y(), col.z(), col.w()).endVertex();
            buffer.vertex(matrix, (float) (centerX + x2i), (float) (centerY + y2i), 0.0F).color(col.x(), col.y(), col.z(), col.w()).endVertex();
            buffer.vertex(matrix, (float) (centerX + x2o), (float) (centerY + y2o), 0.0F).color(col.x(), col.y(), col.z(), 0.0F).endVertex();
            buffer.vertex(matrix, (float) (centerX + x1o), (float) (centerY + y1o), 0.0F).color(col.x(), col.y(), col.z(), 0.0F).endVertex();

            double ringOuter = innerRadius + 2.0D;
            double x1r = Math.cos(beginRad) * ringOuter;
            double x2r = Math.cos(endRad) * ringOuter;
            double y1r = Math.sin(beginRad) * ringOuter;
            double y2r = Math.sin(endRad) * ringOuter;

            buffer.vertex(matrix, (float) (centerX + x1i), (float) (centerY + y1i), 0.0F).color(lineColor.x(), lineColor.y(), lineColor.z(), lineColor.w()).endVertex();
            buffer.vertex(matrix, (float) (centerX + x2i), (float) (centerY + y2i), 0.0F).color(lineColor.x(), lineColor.y(), lineColor.z(), lineColor.w()).endVertex();
            buffer.vertex(matrix, (float) (centerX + x2r), (float) (centerY + y2r), 0.0F).color(lineColor.x(), lineColor.y(), lineColor.z(), lineColor.w()).endVertex();
            buffer.vertex(matrix, (float) (centerX + x1r), (float) (centerY + y1r), 0.0F).color(lineColor.x(), lineColor.y(), lineColor.z(), lineColor.w()).endVertex();
        }
    }

    private static void drawDividingLines(
            BufferBuilder buffer,
            Matrix4f matrix,
            double centerX,
            double centerY,
            double innerRadius,
            double outerRadius,
            int totalSpells,
            Vector4f lineColor
    ) {
        if (totalSpells <= 1) {
            return;
        }
        double quarterCircle = Math.PI / 2.0D;
        double radiansPerSpell = (2.0D * Math.PI) / totalSpells;

        for (int i = 0; i < totalSpells; i++) {
            double closeWidth = 7.0D * Mth.DEG_TO_RAD;
            double farWidth = closeWidth * 0.25D;
            double beginClose = i * radiansPerSpell - (quarterCircle + radiansPerSpell * 0.5D) - closeWidth * 0.25D;
            double endClose = beginClose + closeWidth;
            double beginFar = i * radiansPerSpell - (quarterCircle + radiansPerSpell * 0.5D) - farWidth * 0.25D;
            double endFar = beginFar + farWidth;

            double x1i = Math.cos(beginClose) * innerRadius;
            double x2i = Math.cos(endClose) * innerRadius;
            double y1i = Math.sin(beginClose) * innerRadius;
            double y2i = Math.sin(endClose) * innerRadius;

            double x1o = Math.cos(beginFar) * outerRadius * 1.25D;
            double x2o = Math.cos(endFar) * outerRadius * 1.25D;
            double y1o = Math.sin(beginFar) * outerRadius * 1.25D;
            double y2o = Math.sin(endFar) * outerRadius * 1.25D;

            buffer.vertex(matrix, (float) (centerX + x1i), (float) (centerY + y1i), 0.0F).color(lineColor.x(), lineColor.y(), lineColor.z(), lineColor.w()).endVertex();
            buffer.vertex(matrix, (float) (centerX + x2i), (float) (centerY + y2i), 0.0F).color(lineColor.x(), lineColor.y(), lineColor.z(), lineColor.w()).endVertex();
            buffer.vertex(matrix, (float) (centerX + x2o), (float) (centerY + y2o), 0.0F).color(lineColor.x(), lineColor.y(), lineColor.z(), 0.0F).endVertex();
            buffer.vertex(matrix, (float) (centerX + x1o), (float) (centerY + y1o), 0.0F).color(lineColor.x(), lineColor.y(), lineColor.z(), 0.0F).endVertex();
        }
    }

    private static double distSq(double x1, double y1, double x2, double y2) {
        double dx = x1 - x2;
        double dy = y1 - y2;
        return dx * dx + dy * dy;
    }
}
