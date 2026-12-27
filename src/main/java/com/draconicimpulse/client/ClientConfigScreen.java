package com.draconicimpulse.client;

import com.draconicimpulse.DraconicImpulseConfig.SkillHudAnchor;
import com.draconicimpulse.DraconicImpulseConfig;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.gui.widget.ForgeSlider;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

import java.util.List;
import java.util.Locale;

public final class ClientConfigScreen extends Screen {
    private static final int CONTROL_WIDTH = 136;
    private static final int CONTROL_HEIGHT = 20;

    private final Screen parent;
    private OptionList optionList;

    public ClientConfigScreen(Screen parent) {
        super(Component.translatable("config.draconicimpulse.title"));
        this.parent = parent;
    }

    public static void register(FMLJavaModLoadingContext context) {
        context.registerExtensionPoint(
                ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new ClientConfigScreen(parent))
        );
    }

    @Override
    protected void init() {
        double scroll = this.optionList != null ? this.optionList.getScrollAmount() : 0.0D;
        this.optionList = new OptionList(this.minecraft, this.width, this.height, 32, this.height - 36, 26);

        DraconicImpulseConfig.Client c = DraconicImpulseConfig.CLIENT;

        this.optionList.addSection("flight_and_camera");
        this.optionList.addToggle("enableFree360Flight", c.enableFree360Flight);
        this.optionList.addToggle("enableFirstPersonHeadFollow", c.enableFirstPersonHeadFollow);
        this.optionList.addDoubleSlider("cameraRollIntensity", c.cameraRollIntensity, 0.0D, 1.5D, 0.05D);
        this.optionList.addToggle("enableScreenshake", c.enableScreenshake);
        this.optionList.addDoubleSlider("dragonShakeIntensity", c.dragonShakeIntensity, 0.0D, 2.0D, 0.05D);
        this.optionList.addDoubleSlider("dragonCameraDistance", c.dragonCameraDistance, 0.0D, 12.0D, 0.25D);

        this.optionList.addSection("visual_effects");
        this.optionList.addToggle("enableSpeedLines", c.enableSpeedLines);
        this.optionList.addToggle("enableWindTrails", c.enableWindTrails);
        this.optionList.addToggle("enableDragonDownwash", c.enableDragonDownwash);
        this.optionList.addToggle("enableHeavyLandingShockwave", c.enableHeavyLandingShockwave);
        this.optionList.addToggle("enableSleepingParticles", c.enableSleepingParticles);
        this.optionList.addToggle("showDragonMouthMagicCircle", c.showDragonMouthMagicCircle);
        this.optionList.addDoubleSlider("dragonMagicCircleScale", c.dragonMagicCircleScale, 0.25D, 1.5D, 0.05D);
        this.optionList.addDoubleSlider("dragonMagicCircleOpacity", c.dragonMagicCircleOpacity, 0.0D, 1.0D, 0.05D);
        this.optionList.addToggle("showDragonSpeedHalo", c.showDragonSpeedHalo);

        this.optionList.addSection("animations");
        this.optionList.addDoubleSlider("wingFlapSpeedMultiplier", c.wingFlapSpeedMultiplier, 0.3D, 2.0D, 0.05D);
        this.optionList.addToggle("enableDragonWalkAnimationOverhaul", c.enableDragonWalkAnimationOverhaul);
        this.optionList.addDoubleSlider("walkAnimationSpeedMultiplier", c.walkAnimationSpeedMultiplier, 0.3D, 2.0D, 0.05D);

        this.optionList.addSection("creatures");
        this.optionList.addToggle("enableCyclopsAnimationOverhaul", c.enableCyclopsAnimationOverhaul);
        this.optionList.addToggle("enableHippocampusAnimationOverhaul", c.enableHippocampusAnimationOverhaul);
        this.optionList.addToggle("enablePixieAnimationOverhaul", c.enablePixieAnimationOverhaul);
        this.optionList.addToggle("enablePixieCustomTrail", c.enablePixieCustomTrail);
        this.optionList.addToggle("enableAmphithereAnimationOverhaul", c.enableAmphithereAnimationOverhaul);
        this.optionList.addToggle("enableHippogryphAnimationOverhaul", c.enableHippogryphAnimationOverhaul);
        this.optionList.addToggle("enableLightMountFlightEffects", c.enableLightMountFlightEffects);

        this.optionList.addSection("dragon_skill_hud");
        this.optionList.addAnchorCycle("skillHudAnchor", c.skillHudAnchor);
        this.optionList.addIntSlider("skillHudOffsetX", c.skillHudOffsetX, -1000, 1000, 5);
        this.optionList.addIntSlider("skillHudOffsetY", c.skillHudOffsetY, -1000, 1000, 5);
        this.optionList.addDoubleSlider("skillHudScale", c.skillHudScale, 0.4D, 2.0D, 0.05D);

        this.optionList.setScrollAmount(scroll);
        this.addWidget(this.optionList);

        int btnY = this.height - 28;
        this.addRenderableWidget(Button.builder(
                Component.translatable("config.draconicimpulse.reset"),
                btn -> resetDefaults()
        ).bounds(this.width / 2 - 155, btnY, 150, 20).build());

        this.addRenderableWidget(Button.builder(
                CommonComponents.GUI_DONE,
                btn -> saveAndClose()
        ).bounds(this.width / 2 + 5, btnY, 150, 20).build());
    }

    private void resetDefaults() {
        if (!DraconicImpulseConfig.CLIENT_SPEC.isLoaded()) {
            return;
        }
        DraconicImpulseConfig.Client c = DraconicImpulseConfig.CLIENT;
        c.enableFree360Flight.set(c.enableFree360Flight.getDefault());
        c.enableFirstPersonHeadFollow.set(c.enableFirstPersonHeadFollow.getDefault());
        c.cameraRollIntensity.set(c.cameraRollIntensity.getDefault());
        c.enableScreenshake.set(c.enableScreenshake.getDefault());
        c.dragonShakeIntensity.set(c.dragonShakeIntensity.getDefault());
        c.dragonCameraDistance.set(c.dragonCameraDistance.getDefault());
        c.enableSpeedLines.set(c.enableSpeedLines.getDefault());
        c.enableWindTrails.set(c.enableWindTrails.getDefault());
        c.enableDragonDownwash.set(c.enableDragonDownwash.getDefault());
        c.enableHeavyLandingShockwave.set(c.enableHeavyLandingShockwave.getDefault());
        c.enableSleepingParticles.set(c.enableSleepingParticles.getDefault());
        c.showDragonMouthMagicCircle.set(c.showDragonMouthMagicCircle.getDefault());
        c.dragonMagicCircleScale.set(c.dragonMagicCircleScale.getDefault());
        c.dragonMagicCircleOpacity.set(c.dragonMagicCircleOpacity.getDefault());
        c.showDragonSpeedHalo.set(c.showDragonSpeedHalo.getDefault());
        c.wingFlapSpeedMultiplier.set(c.wingFlapSpeedMultiplier.getDefault());
        c.enableDragonWalkAnimationOverhaul.set(c.enableDragonWalkAnimationOverhaul.getDefault());
        c.walkAnimationSpeedMultiplier.set(c.walkAnimationSpeedMultiplier.getDefault());
        c.enableCyclopsAnimationOverhaul.set(c.enableCyclopsAnimationOverhaul.getDefault());
        c.enableHippocampusAnimationOverhaul.set(c.enableHippocampusAnimationOverhaul.getDefault());
        c.enablePixieAnimationOverhaul.set(c.enablePixieAnimationOverhaul.getDefault());
        c.enablePixieCustomTrail.set(c.enablePixieCustomTrail.getDefault());
        c.enableAmphithereAnimationOverhaul.set(c.enableAmphithereAnimationOverhaul.getDefault());
        c.enableHippogryphAnimationOverhaul.set(c.enableHippogryphAnimationOverhaul.getDefault());
        c.enableLightMountFlightEffects.set(c.enableLightMountFlightEffects.getDefault());
        c.skillHudAnchor.set(c.skillHudAnchor.getDefault());
        c.skillHudOffsetX.set(c.skillHudOffsetX.getDefault());
        c.skillHudOffsetY.set(c.skillHudOffsetY.getDefault());
        c.skillHudScale.set(c.skillHudScale.getDefault());
        DraconicImpulseConfig.CLIENT_SPEC.save();
        this.rebuildWidgets();
    }

    private void saveAndClose() {
        if (DraconicImpulseConfig.CLIENT_SPEC.isLoaded()) {
            DraconicImpulseConfig.CLIENT_SPEC.save();
        }
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    @Override
    public void onClose() {
        saveAndClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        this.optionList.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 12, 0xFFFFFF);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private static <T> T readValue(ForgeConfigSpec.ConfigValue<T> value) {
        return DraconicImpulseConfig.CLIENT_SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    private static Component anchorLabel(SkillHudAnchor anchor) {
        return Component.translatable("config.draconicimpulse.anchor." + anchor.name().toLowerCase(Locale.ROOT));
    }

    private final class OptionList extends ContainerObjectSelectionList<OptionRow> {
        OptionList(Minecraft mc, int width, int height, int y0, int y1, int itemHeight) {
            super(mc, width, height, y0, y1, itemHeight);
        }

        void addSection(String key) {
            this.addEntry(new SectionRow(Component.translatable("config.draconicimpulse.section." + key)
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
        }

        void addToggle(String key, ForgeConfigSpec.BooleanValue value) {
            Component label = Component.translatable("config.draconicimpulse." + key);
            Tooltip tip = Tooltip.create(Component.translatable("config.draconicimpulse." + key + ".tooltip"));
            CycleButton<Boolean> button = CycleButton.onOffBuilder(readValue(value))
                    .displayOnlyValue()
                    .withTooltip(v -> tip)
                    .create(0, 0, CONTROL_WIDTH, CONTROL_HEIGHT, label, (btn, next) -> {
                        if (DraconicImpulseConfig.CLIENT_SPEC.isLoaded()) {
                            value.set(next);
                        }
                    });
            this.addEntry(new ControlRow(label, button));
        }

        void addDoubleSlider(String key, ForgeConfigSpec.DoubleValue configValue, double min, double max, double step) {
            Component label = Component.translatable("config.draconicimpulse." + key);
            ForgeSlider slider = new ForgeSlider(
                    0, 0, CONTROL_WIDTH, CONTROL_HEIGHT,
                    Component.empty(), Component.empty(),
                    min, max, readValue(configValue), step, 2, true
            ) {
                @Override
                public void setValue(double value) {
                    super.setValue(value);
                    this.applyValue();
                }

                @Override
                protected void applyValue() {
                    if (DraconicImpulseConfig.CLIENT_SPEC.isLoaded()) {
                        configValue.set(Math.round(this.getValue() * 100.0D) / 100.0D);
                    }
                }
            };
            slider.setTooltip(Tooltip.create(Component.translatable("config.draconicimpulse." + key + ".tooltip")));
            this.addEntry(new ControlRow(label, slider));
        }

        void addIntSlider(String key, ForgeConfigSpec.IntValue configValue, int min, int max, int step) {
            Component label = Component.translatable("config.draconicimpulse." + key);
            ForgeSlider slider = new ForgeSlider(
                    0, 0, CONTROL_WIDTH, CONTROL_HEIGHT,
                    Component.empty(), Component.literal("px"),
                    min, max, readValue(configValue), step, 0, true
            ) {
                @Override
                public void setValue(double value) {
                    super.setValue(value);
                    this.applyValue();
                }

                @Override
                protected void applyValue() {
                    if (DraconicImpulseConfig.CLIENT_SPEC.isLoaded()) {
                        configValue.set(this.getValueInt());
                    }
                }
            };
            slider.setTooltip(Tooltip.create(Component.translatable("config.draconicimpulse." + key + ".tooltip")));
            this.addEntry(new ControlRow(label, slider));
        }

        void addAnchorCycle(String key, ForgeConfigSpec.EnumValue<SkillHudAnchor> value) {
            Component label = Component.translatable("config.draconicimpulse." + key);
            Tooltip tip = Tooltip.create(Component.translatable("config.draconicimpulse." + key + ".tooltip"));
            CycleButton<SkillHudAnchor> button = CycleButton.builder(ClientConfigScreen::anchorLabel)
                    .withValues(SkillHudAnchor.values())
                    .withInitialValue(readValue(value))
                    .displayOnlyValue()
                    .withTooltip(v -> tip)
                    .create(0, 0, CONTROL_WIDTH, CONTROL_HEIGHT, label, (btn, next) -> {
                        if (DraconicImpulseConfig.CLIENT_SPEC.isLoaded()) {
                            value.set(next);
                        }
                    });
            this.addEntry(new ControlRow(label, button));
        }

        @Override
        public int getRowWidth() {
            return Math.min(340, this.width - 36);
        }

        @Override
        protected int getScrollbarPosition() {
            return this.width / 2 + this.getRowWidth() / 2 + 6;
        }
    }

    private abstract static class OptionRow extends ContainerObjectSelectionList.Entry<OptionRow> {
    }

    private final class SectionRow extends OptionRow {
        private final Component header;

        SectionRow(Component header) {
            this.header = header;
        }

        @Override
        public void render(GuiGraphics graphics, int index, int top, int left, int width, int height,
                           int mouseX, int mouseY, boolean hovered, float partialTick) {
            int y = top + height - 11;
            graphics.drawString(ClientConfigScreen.this.font, this.header, left + 2, y, 0xFFCC44, false);
            graphics.fill(left, top + height - 2, left + width, top + height - 1, 0x44FFFFFF);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of();
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of();
        }
    }

    private final class ControlRow extends OptionRow {
        private final Component label;
        private final AbstractWidget widget;

        ControlRow(Component label, AbstractWidget widget) {
            this.label = label;
            this.widget = widget;
        }

        @Override
        public void render(GuiGraphics graphics, int index, int top, int left, int width, int height,
                           int mouseX, int mouseY, boolean hovered, float partialTick) {
            int labelY = top + (height - 8) / 2;
            int maxLabelWidth = Math.max(40, width - CONTROL_WIDTH - 10);
            String text = ClientConfigScreen.this.font.plainSubstrByWidth(this.label.getString(), maxLabelWidth);
            graphics.drawString(ClientConfigScreen.this.font, text, left + 4, labelY, 0xE6E6E6, false);

            this.widget.setX(left + width - CONTROL_WIDTH);
            this.widget.setY(top + (height - CONTROL_HEIGHT) / 2);
            this.widget.render(graphics, mouseX, mouseY, partialTick);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of(this.widget);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of(this.widget);
        }
    }
}
