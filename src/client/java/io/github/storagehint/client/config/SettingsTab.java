package io.github.storagehint.client.config;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.components.tabs.Tab;
import net.minecraft.client.gui.layouts.FrameLayout;
import net.minecraft.client.gui.layouts.Layout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * A page of settings that scrolls if it is too tall. It holds the edited values until they are applied.
 */
abstract class SettingsTab implements Tab {
    static final int FieldWidth = 170;
    static final int WidgetHeight = 20;
    static final int Spacing = 4;
    static final int SampleGap = 8;

    private static final int LabelWidth = 120;
    /**
     * The width of a label and its field together.
     */
    static final int RowWidth = LabelWidth + Spacing + FieldWidth;

    private static final int SectionGap = 8;
    private static final int ScrollbarSpace = 4;
    private static final int ColumnGap = 8;

    final Font font;
    final LinearLayout rows = LinearLayout.vertical().spacing(Spacing);
    final LinearLayout columns = LinearLayout.horizontal().spacing(ColumnGap);

    private final Component title;
    private final ScrollableLayout contents = new ScrollableLayout(Minecraft.getInstance(), rows, 0);
    private @Nullable ScreenRectangle area;

    /**
     * Creates a tab without settings.
     * @param font the font to use
     * @param name the name of the tab in translation keys
     */
    SettingsTab(Font font, String name) {
        this.font = font;
        this.title = text("tab." + name);
        contents.setScrollbarSpacing(ScrollbarSpace);
        columns.addChild(contents);
    }

    /**
     * Shows the values of some settings, in place of the edited ones.
     * @param config the settings to show
     */
    abstract void show(StorageHintConfig config);

    /**
     * Applies the edited values to some settings.
     * @param config the settings to change
     * @return a copy of the settings with this tab's values
     */
    abstract StorageHintConfig edit(StorageHintConfig config);

    /**
     * Returns whether every edited value can be used.
     */
    boolean isValid() {
        return true;
    }

    /**
     * Takes the mouse wheel before the tab scrolls.
     * @return whether the wheel was used
     */
    boolean scroll(double mouseX, double mouseY, double horizontal, double vertical) {
        return false;
    }

    /**
     * Updates what can change by itself. This runs once per tick while the tab is open.
     */
    void tick() {}

    @Override
    public Component getTabTitle() {
        return title;
    }

    @Override
    public Component getTabExtraNarration() {
        return CommonComponents.EMPTY;
    }

    @Override
    public void visitChildren(Consumer<AbstractWidget> visitor) {
        columns.visitWidgets(visitor);
    }

    /**
     * The rows must be arranged first, because the scrolling part takes its height from them.
     */
    @Override
    public void doLayout(ScreenRectangle area) {
        this.area = area;
        contents.arrangeElements();
        contents.setMaxHeight(area.height());
        columns.arrangeElements();
        FrameLayout.alignInRectangle(columns, area, 0.5F, 0);
    }

    /**
     * Arranges the tab again after a text has changed its height.
     */
    void arrangeAgain() {
        if (area != null) doLayout(area);
    }

    @Override
    public Layout getLayout() {
        return columns;
    }

    void addSection(String name) {
        Component heading = text("section." + name).copy().withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD);
        rows.addChild(new StringWidget(heading, font), rows.newCellSettings().paddingTop(SectionGap));
    }

    LinearLayout addRow(String name, AbstractWidget field) {
        LinearLayout row = rows.addChild(LinearLayout.horizontal().spacing(Spacing));
        row.addChild(new StringWidget(LabelWidth, WidgetHeight, text(name), font));
        row.addChild(field);
        return row;
    }

    /**
     * Adds a widget that belongs to the field above it.
     * @param widget the widget, which names itself
     */
    void addBelowField(AbstractWidget widget) {
        rows.addChild(widget, rows.newCellSettings().paddingLeft(LabelWidth + Spacing));
    }

    /**
     * Adds an example that follows the settings.
     * @param sample the example
     * @param wide whether it goes beside the settings instead of below them
     */
    void addSample(AbstractWidget sample, boolean wide) {
        if (wide) columns.addChild(sample, columns.newCellSettings().paddingTop(SampleGap));
        else rows.addChild(sample, rows.newCellSettings().paddingVertical(SampleGap));
    }

    static CycleButton<Boolean> toggle(String name, Runnable changed) {
        CycleButton<Boolean> button = CycleButton.onOffBuilder(false)
                .displayOnlyValue()
                .create(0, 0, FieldWidth, WidgetHeight, text(name), (_, _) -> changed.run());
        button.setTooltip(Tooltip.create(text(name + ".tooltip")));
        return button;
    }

    static Component text(String key, Object... arguments) {
        return Component.translatable("storagehint.config." + key, arguments);
    }
}
