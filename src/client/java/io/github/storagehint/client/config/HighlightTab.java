package io.github.storagehint.client.config;

import io.github.storagehint.client.StorageHintClient;
import io.github.storagehint.client.highlight.HighlightStyle;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

/**
 * The settings of highlighted items, with an example that follows them. They cannot be changed if no mod is installed to pick items from.
 */
final class HighlightTab extends SettingsTab {
    private static final int SampleRows = 3;
    /**
     * Shows together with the settings it follows, even in the smallest window.
     */
    private static final int NarrowSampleRows = 1;
    private static final int IntensityStep = 1;
    private static final int IntervalStep = 100;
    private static final double Second = 1000;

    private final boolean canHighlight = StorageHintClient.highlightKey() != null;

    private final CycleButton<HighlightStyle> style = CycleButton.builder(style -> text("highlight_style." + style.id), HighlightStyle.Steady)
            .withValues(HighlightStyle.values())
            .displayOnlyValue()
            .create(0, 0, FieldWidth, WidgetHeight, text("highlight_style"), (_, _) -> enableOptions());
    private final StepSlider intensity = new StepSlider("highlight_intensity", HighlightStyle.MinIntensity, HighlightStyle.MaxIntensity, IntensityStep, percent -> text("percent", percent));
    private final StepSlider blinkInterval = interval("blink_interval");
    private final StepSlider pulseInterval = interval("pulse_interval");
    private final CycleButton<Boolean> previews = toggle("highlight_previews", this::enableOptions);
    private final CycleButton<Boolean> animateCompact = toggle("animate_compact", () -> {});
    private final CycleButton<Boolean> skyBlockItems = toggle("skyblock_items", () -> {});
    private final Button key;

    /**
     * Creates the tab.
     * @param font the font to use
     * @param config the settings to show
     * @param wide whether the example fits beside the settings
     * @param openControls opens the game's controls
     */
    HighlightTab(Font font, StorageHintConfig config, boolean wide, Runnable openControls) {
        super(font, "highlight");
        style.setTooltip(Tooltip.create(text("highlight_style.tooltip")));
        key = Button.builder(CommonComponents.EMPTY, _ -> openControls.run())
                .width(FieldWidth)
                .tooltip(Tooltip.create(text("highlight_key.tooltip")))
                .build();
        addSection("highlight");
        addRow("highlight_style", style);
        addRow("highlight_intensity", intensity);
        addRow("blink_interval", blinkInterval);
        addRow("pulse_interval", pulseInterval);
        if (canHighlight) addSample(new HighlightSample(font, () -> edit(StorageHintConfig.Default), wide ? SampleRows : NarrowSampleRows), wide);
        addRow("highlight_previews", previews);
        addRow("animate_compact", animateCompact);
        addRow("highlight_key", key);
        addSection("viewer");
        addRow("skyblock_items", skyBlockItems);
        show(config);
        if (!canHighlight) List.of(style, intensity, blinkInterval, pulseInterval, previews, animateCompact, key, skyBlockItems).forEach(HighlightTab::disable);
    }

    @Override
    void show(StorageHintConfig config) {
        style.setValue(config.highlightStyle());
        intensity.number(config.highlightIntensity());
        blinkInterval.number(config.blinkInterval());
        pulseInterval.number(config.pulseInterval());
        previews.setValue(config.highlightPreviews());
        animateCompact.setValue(config.animateCompact());
        skyBlockItems.setValue(config.skyBlockItems());
        enableOptions();
    }

    @Override
    StorageHintConfig edit(StorageHintConfig config) {
        return config.withHighlightStyle(style.getValue())
                .withHighlightIntensity(intensity.number())
                .withBlinkInterval(blinkInterval.number())
                .withPulseInterval(pulseInterval.number())
                .withHighlightPreviews(previews.getValue())
                .withAnimateCompact(animateCompact.getValue())
                .withSkyBlockItems(skyBlockItems.getValue());
    }

    /**
     * The player may have changed the key since the last time.
     */
    @Override
    public void doLayout(ScreenRectangle area) {
        Component name = StorageHintClient.highlightKey();
        key.setMessage(name == null ? CommonComponents.ELLIPSIS : name);
        super.doLayout(area);
    }

    private void enableOptions() {
        HighlightStyle chosen = style.getValue();
        intensity.active = canHighlight && chosen != HighlightStyle.Off;
        previews.active = canHighlight && chosen != HighlightStyle.Off;
        blinkInterval.active = canHighlight && chosen == HighlightStyle.Blink;
        pulseInterval.active = canHighlight && chosen == HighlightStyle.Pulse;
        animateCompact.active = previews.active && previews.getValue() && chosen != HighlightStyle.Steady;
    }

    private static StepSlider interval(String name) {
        return new StepSlider(name, HighlightStyle.MinInterval, HighlightStyle.MaxInterval, IntervalStep, time -> text("seconds", String.format(Locale.ROOT, "%.1f", time / Second)));
    }

    private static void disable(AbstractWidget widget) {
        widget.active = false;
        widget.setTooltip(Tooltip.create(text("viewer_missing")));
    }
}
