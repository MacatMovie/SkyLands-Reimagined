package net.deepcanion.skylands.client;

import java.util.Locale;
import net.deepcanion.skylands.config.CloudConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class XaeroMapsScreen extends Screen {
    private final Screen parent;
    private boolean enabled, overlayEnabled, dark;
    private int opacity;
    private XaeroLayerMode mode;

    public XaeroMapsScreen(Screen parent) {
        super(Component.translatable("skylands.configuration.xaeroMaps"));
        this.parent = parent;
        enabled = CloudConfig.XAERO_MAP_ENABLED.getRaw();
        mode = CloudConfig.XAERO_MAP_MODE.getRaw();
        overlayEnabled = CloudConfig.XAERO_OVERLAY_ENABLED.getRaw();
        opacity = CloudConfig.XAERO_OVERLAY_OPACITY.getRaw();
        dark = CloudConfig.XAERO_OVERLAY_DARK.getRaw();
    }

    private static Component toggle(String key, boolean value) {
        return Component.translatable(key).append(": ").append(Component.translatable(value ? "options.on" : "options.off"));
    }
    private Component modeLabel() {
        return Component.translatable("skylands.configuration.xaeroMapMode").append(": ")
                .append(Component.translatable("skylands.configuration.xaeroLayer." + mode.name().toLowerCase(Locale.ROOT)));
    }
    @Override protected void init() {
        int w = Math.min(310, width - 24), x = (width - w) / 2;
        int y = Math.max(24, (height - 150) / 2);
        Button integration = addRenderableWidget(Button.builder(toggle("skylands.configuration.xaeroMapEnabled", enabled), b -> {
            enabled = !enabled;
            b.setMessage(toggle("skylands.configuration.xaeroMapEnabled", enabled));
        }).bounds(x, y, w, 20).build());
        integration.setTooltip(Tooltip.create(Component.translatable("skylands.configuration.xaeroMapEnabledHelp")));
        Button layer = addRenderableWidget(Button.builder(modeLabel(), b -> {
            mode = mode.next(); b.setMessage(modeLabel());
        }).bounds(x, y + 22, w, 20).build());
        layer.setTooltip(Tooltip.create(Component.translatable("skylands.configuration.xaeroMapModeHelp")));
        Button overlay = addRenderableWidget(Button.builder(toggle("skylands.configuration.xaeroOverlayEnabled", overlayEnabled), b -> {
            overlayEnabled = !overlayEnabled;
            b.setMessage(toggle("skylands.configuration.xaeroOverlayEnabled", overlayEnabled));
        }).bounds(x, y + 44, w, 20).build());
        overlay.setTooltip(Tooltip.create(Component.translatable("skylands.configuration.xaeroOverlayEnabledHelp")));
        addRenderableWidget(new OpacitySlider(x, y + 66, w));
        Button darkMode = addRenderableWidget(Button.builder(toggle("skylands.configuration.xaeroOverlayDark", dark), b -> {
            dark = !dark; b.setMessage(toggle("skylands.configuration.xaeroOverlayDark", dark));
        }).bounds(x, y + 88, w, 20).build());
        darkMode.setTooltip(Tooltip.create(Component.translatable("skylands.configuration.xaeroOverlayDarkHelp")));
        int bw = Math.min(150, (w - 4) / 2), bx = (width - bw * 2 - 4) / 2;
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(bx, height - 27, bw, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> {
            if (CloudConfig.XAERO_MAP_ENABLED.getRaw() != enabled) CloudConfig.XAERO_MAP_ENABLED.set(enabled);
            if (CloudConfig.XAERO_MAP_MODE.getRaw() != mode) CloudConfig.XAERO_MAP_MODE.set(mode);
            if (CloudConfig.XAERO_OVERLAY_ENABLED.getRaw() != overlayEnabled) CloudConfig.XAERO_OVERLAY_ENABLED.set(overlayEnabled);
            if (CloudConfig.XAERO_OVERLAY_OPACITY.getRaw() != opacity) CloudConfig.XAERO_OVERLAY_OPACITY.set(opacity);
            if (CloudConfig.XAERO_OVERLAY_DARK.getRaw() != dark) CloudConfig.XAERO_OVERLAY_DARK.set(dark);
            CloudConfig.SPEC.save(); onClose();
        }).bounds(bx + bw + 4, height - 27, bw, 20).build());
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 10, 0xFFFFFF);
        for (var widget : renderables) widget.render(graphics, mouseX, mouseY, partialTick);
    }
    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xF0101010);
    }
    @Override public void onClose() { minecraft.setScreen(parent); }

    private final class OpacitySlider extends AbstractSliderButton {
        OpacitySlider(int x, int y, int width) {
            super(x, y, width, 20, Component.empty(), (opacity - 1) / 99.0);
            setTooltip(Tooltip.create(Component.translatable("skylands.configuration.xaeroOverlayOpacityHelp")));
            updateMessage();
        }
        @Override protected void updateMessage() {
            setMessage(Component.translatable("skylands.configuration.xaeroOverlayOpacity").append(": " + opacity + "%"));
        }
        @Override protected void applyValue() { opacity = 1 + (int)Math.round(value * 99); updateMessage(); }
    }
}
