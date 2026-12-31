package io.github.storagehint.client.config;

import io.github.storagehint.client.StorageHintClient;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Lets the player change the settings. Nothing is applied until they press Done.
 */
@SuppressWarnings("NotNullFieldNotInitialized") // The widgets are created in init(), before the screen is used.
public final class ConfigScreen extends Screen {
    private static final int LabelWidth = 120;
    private static final int FieldWidth = 170;
    private static final int WidgetHeight = 20;
    private static final int ResetWidth = 20;
    /**
     * Half the size of the image, so that its pixels stay even at GUI scales 2 and 4.
     */
    private static final int ResetIconSize = 14;
    private static final float DisabledAlpha = 0.5F;
    private static final Identifier ResetIcon = Identifier.fromNamespaceAndPath(StorageHintClient.ModId, "icon/reset");
    private static final int FooterButtonWidth = 96;
    private static final int Spacing = 4;
    private static final int SectionGap = 8;
    private static final int ScrollbarSpace = 4;
    private static final int SampleGap = 8;
    private static final int SampleWidth = 184;
    /**
     * The width from which the sample fits beside the settings.
     */
    private static final int WideScreen = 520;
    private static final int MaxTextLength = 128;
    private static final int ErrorColour = 0xFFFF5555;

    private final @Nullable Screen parent;
    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this);
    private final List<FieldReset> resets = new ArrayList<>();

    private StorageHintConfig draft = StorageHintClient.config();

    private CycleButton<PreviewStyle> style;
    private CycleButton<Boolean> viewAll;
    private CycleButton<Boolean> itemNames;
    private EditBox storageTitle;
    private EditBox skyBlockMenuTitle;
    private EditBox enderChestTitle;
    private EditBox backpackTitle;
    private EditBox riftStorageTitle;
    private EditBox profileIdPrefix;
    private EditBox sidebarTitle;
    private Button done;
    private ScrollableLayout contents;
    private SamplePreview sample;
    private boolean wide;

    /**
     * A button that puts the default back into a text field.
     */
    private record FieldReset(Button button, EditBox field, String original) {
        private void update() {
            button.active = !field.getValue().strip().equals(original);
            button.setAlpha(button.active ? 1 : DisabledAlpha);
        }
    }

    /**
     * Creates the screen.
     * @param parent the screen to return to, or {@code null} to return to the game
     */
    public ConfigScreen(@Nullable Screen parent) {
        super(Component.translatable("storagehint.config.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        layout.removeChildren();
        resets.clear();
        layout.addTitleHeader(title, font);

        style = CycleButton.builder(ConfigScreen::styleName, draft.previewStyle())
                .withValues(PreviewStyle.values())
                .displayOnlyValue()
                .create(0, 0, FieldWidth, WidgetHeight, text("style"), (_, _) -> optionChanged());
        itemNames = toggle("item_names", draft.itemNames());
        viewAll = toggle("view_all", draft.viewAll());
        sample = new SamplePreview(font, this::edited);
        wide = isWide();
        enableCompactOptions();
        storageTitle = textField("storage_title", "storage_title.tooltip", draft.storageTitle());
        skyBlockMenuTitle = textField("skyblock_menu_title", "skyblock_menu_title.tooltip", draft.skyBlockMenuTitle());
        enderChestTitle = textField("ender_chest_title", "page_title.tooltip", draft.enderChestTitle());
        backpackTitle = textField("backpack_title", "page_title.tooltip", draft.backpackTitle());
        riftStorageTitle = textField("rift_storage_title", "rift_storage_title.tooltip", draft.riftStorageTitle());
        profileIdPrefix = textField("profile_id_prefix", "profile_id_prefix.tooltip", draft.profileIdPrefix());
        sidebarTitle = textField("sidebar_title", "sidebar_title.tooltip", draft.sidebarTitle());

        LinearLayout rows = LinearLayout.vertical().spacing(Spacing);
        addSection(rows, "section.preview");
        addRow(rows, "style", style);
        addSection(rows, "section.compact");
        addRow(rows, "item_names", itemNames);
        addRow(rows, "view_all", viewAll);
        if (!wide) rows.addChild(sample, rows.newCellSettings().paddingTop(SampleGap));
        addSection(rows, "section.detection");
        addTextRow(rows, "storage_title", storageTitle, StorageHintConfig.Default.storageTitle());
        addTextRow(rows, "skyblock_menu_title", skyBlockMenuTitle, StorageHintConfig.Default.skyBlockMenuTitle());
        addTextRow(rows, "ender_chest_title", enderChestTitle, StorageHintConfig.Default.enderChestTitle());
        addTextRow(rows, "backpack_title", backpackTitle, StorageHintConfig.Default.backpackTitle());
        addTextRow(rows, "rift_storage_title", riftStorageTitle, StorageHintConfig.Default.riftStorageTitle());
        addTextRow(rows, "profile_id_prefix", profileIdPrefix, StorageHintConfig.Default.profileIdPrefix());
        addTextRow(rows, "sidebar_title", sidebarTitle, StorageHintConfig.Default.sidebarTitle());

        contents = new ScrollableLayout(minecraft, rows, layout.getContentHeight());
        contents.setScrollbarSpacing(ScrollbarSpace);

        LinearLayout columns = layout.addToContents(LinearLayout.horizontal().spacing(SampleGap));
        columns.addChild(contents);
        if (wide) columns.addChild(sample);

        LinearLayout buttons = layout.addToFooter(LinearLayout.horizontal().spacing(Spacing));
        done = buttons.addChild(Button.builder(CommonComponents.GUI_DONE, _ -> apply()).width(FooterButtonWidth).build());
        buttons.addChild(Button.builder(text("reset"), _ -> reset()).width(FooterButtonWidth).build());
        buttons.addChild(Button.builder(CommonComponents.GUI_CANCEL, _ -> onClose()).width(FooterButtonWidth).build());

        layout.visitWidgets(this::addRenderableWidget);
        validate();
        arrange();
    }

    @Override
    protected void repositionElements() {
        if (wide == isWide()) {
            arrange();
            return;
        }
        draft = edited();
        rebuildWidgets();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (sample.isMouseOver(mouseX, mouseY) && sample.mouseScrolled(mouseX, mouseY, horizontal, vertical)) return true;

        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    /**
     * Arrange items.
     * @apiNote The content must be arranged first for the height
     */
    private void arrange() {
        if (!wide) sample.fit(layout.getContentHeight());
        contents.arrangeElements();
        contents.setMaxHeight(layout.getContentHeight());
        if (wide) sample.fill(SampleWidth, contents.getHeight());
        layout.arrangeElements();
    }

    private boolean isWide() {
        return width >= WideScreen;
    }

    private void apply() {
        StorageHintClient.config(edited());
        onClose();
    }

    private void reset() {
        draft = StorageHintConfig.Default;
        rebuildWidgets();
    }

    private StorageHintConfig edited() {
        return new StorageHintConfig(
                style.getValue(),
                viewAll.getValue(),
                itemNames.getValue(),
                storageTitle.getValue().strip(),
                skyBlockMenuTitle.getValue().strip(),
                enderChestTitle.getValue().strip(),
                backpackTitle.getValue().strip(),
                riftStorageTitle.getValue().strip(),
                profileIdPrefix.getValue().strip(),
                sidebarTitle.getValue().strip()
        );
    }

    private void validate() {
        boolean valid = check(storageTitle, TitleTemplate::isPlainTemplate);
        valid &= check(skyBlockMenuTitle, TitleTemplate::isPlainTemplate);
        valid &= check(enderChestTitle, TitleTemplate::isPageTemplate);
        valid &= check(backpackTitle, TitleTemplate::isPageTemplate);
        valid &= check(riftStorageTitle, TitleTemplate::isPlainTemplate);
        valid &= check(profileIdPrefix, prefix -> !prefix.isBlank());
        valid &= check(sidebarTitle, TitleTemplate::isPlainTemplate);
        done.active = valid;
        resets.forEach(FieldReset::update);
    }

    private static boolean check(EditBox field, Predicate<String> valid) {
        boolean passed = valid.test(field.getValue());
        field.setTextColor(passed ? EditBox.DEFAULT_TEXT_COLOR : ErrorColour);
        return passed;
    }

    private void optionChanged() {
        enableCompactOptions();
        arrange();
    }

    private void enableCompactOptions() {
        boolean compact = style.getValue() == PreviewStyle.Compact;
        itemNames.active = compact;
        viewAll.active = compact;
    }

    private CycleButton<Boolean> toggle(String name, boolean value) {
        CycleButton<Boolean> button = CycleButton.onOffBuilder(value)
                .displayOnlyValue()
                .create(0, 0, FieldWidth, WidgetHeight, text(name), (_, _) -> optionChanged());
        button.setTooltip(Tooltip.create(text(name + ".tooltip")));
        return button;
    }

    private EditBox textField(String name, String tooltip, String value) {
        EditBox field = new EditBox(font, FieldWidth - Spacing - ResetWidth, WidgetHeight, text(name));
        field.setMaxLength(MaxTextLength);
        field.setValue(value);
        field.setTooltip(Tooltip.create(text(tooltip)));
        field.setResponder(_ -> validate());
        return field;
    }

    private void addSection(LinearLayout rows, String name) {
        Component heading = text(name).copy().withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD);
        rows.addChild(new StringWidget(heading, font), rows.newCellSettings().paddingTop(SectionGap));
    }

    private void addTextRow(LinearLayout rows, String name, EditBox field, String original) {
        Button reset = SpriteIconButton.builder(text("reset_field"), _ -> field.setValue(original), true)
                .size(ResetWidth, WidgetHeight)
                .sprite(ResetIcon, ResetIconSize, ResetIconSize)
                .withTootip()
                .build();
        resets.add(new FieldReset(reset, field, original));
        addRow(rows, name, field).addChild(reset);
    }

    private LinearLayout addRow(LinearLayout rows, String name, AbstractWidget field) {
        LinearLayout row = rows.addChild(LinearLayout.horizontal().spacing(Spacing));
        row.addChild(new StringWidget(LabelWidth, WidgetHeight, text(name), font));
        row.addChild(field);
        return row;
    }

    private static Component styleName(PreviewStyle style) {
        return text("style." + style.id);
    }

    private static Component text(String key) {
        return Component.translatable("storagehint.config." + key);
    }
}
