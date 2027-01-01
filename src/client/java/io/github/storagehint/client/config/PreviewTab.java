package io.github.storagehint.client.config;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.jspecify.annotations.Nullable;

/**
 * The settings of the previews, with an example that follows them.
 */
final class PreviewTab extends SettingsTab {
    private static final int SampleWidth = 184;

    private final CycleButton<PreviewStyle> style = CycleButton.builder(style -> text("style." + style.id), PreviewStyle.Grid)
            .withValues(PreviewStyle.values())
            .displayOnlyValue()
            .create(0, 0, FieldWidth, WidgetHeight, text("style"), (_, _) -> optionChanged());
    private final CycleButton<Boolean> itemNames = toggle("item_names", this::optionChanged);
    private final CycleButton<Boolean> viewAll = toggle("view_all", this::optionChanged);
    private final SamplePreview sample;
    private final boolean wide;

    private @Nullable ScreenRectangle area;

    /**
     * Creates the tab.
     * @param font the font to use
     * @param config the settings to show
     * @param wide whether the example fits beside the settings
     */
    PreviewTab(Font font, StorageHintConfig config, boolean wide) {
        super(font, "preview");
        this.wide = wide;
        sample = new SamplePreview(font, () -> edit(StorageHintConfig.Default));

        addSection("preview");
        addRow("style", style);
        addSection("compact");
        addRow("item_names", itemNames);
        addRow("view_all", viewAll);
        addSample(sample, wide);
        show(config);
    }

    @Override
    void show(StorageHintConfig config) {
        style.setValue(config.previewStyle());
        itemNames.setValue(config.itemNames());
        viewAll.setValue(config.viewAll());
        optionChanged();
    }

    @Override
    StorageHintConfig edit(StorageHintConfig config) {
        return config.withPreviewStyle(style.getValue()).withItemNames(itemNames.getValue()).withViewAll(viewAll.getValue());
    }

    @Override
    boolean scroll(double mouseX, double mouseY, double horizontal, double vertical) {
        return sample.isMouseOver(mouseX, mouseY) && sample.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public void doLayout(ScreenRectangle area) {
        this.area = area;
        int room = area.height() - SampleGap * 2;
        if (wide) sample.fill(SampleWidth, room);
        else sample.fit(room);
        super.doLayout(area);
    }

    private void optionChanged() {
        boolean compact = style.getValue() == PreviewStyle.Compact;
        itemNames.active = compact;
        viewAll.active = compact;
        if (area != null) doLayout(area);
    }
}
