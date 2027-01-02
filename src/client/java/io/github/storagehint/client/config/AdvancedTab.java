package io.github.storagehint.client.config;

import io.github.storagehint.client.StorageHintClient;
import io.github.storagehint.client.highlight.HypixelRequests;
import io.github.storagehint.client.highlight.ItemData;
import io.github.storagehint.client.highlight.ItemRepository;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * The known SkyBlock items with the tools to update them, and the texts by which the mod recognises SkyBlock and its menus.
 */
final class AdvancedTab extends SettingsTab {
    private static final int ResetWidth = 20;
    /**
     * Half the size of the image, so that its pixels stay even at GUI scales 2 and 4.
     */
    private static final int ResetIconSize = 14;
    private static final float DisabledAlpha = 0.5F;
    private static final Identifier ResetIcon = Identifier.fromNamespaceAndPath(StorageHintClient.ModId, "icon/reset");
    private static final int MaxTextLength = 128;
    private static final int ErrorColor = 0xFFFF5555;

    private final List<TextSetting> texts = new ArrayList<>();
    private final TextSetting storageTitle;
    private final TextSetting skyBlockMenuTitle;
    private final TextSetting enderChestTitle;
    private final TextSetting backpackTitle;
    private final TextSetting riftStorageTitle;
    private final TextSetting profileIdPrefix;
    private final TextSetting sidebarTitle;
    private final TextSetting patchNotesTitle;
    private final TextSetting versionPrefix;
    private final TextSetting itemRepository;
    private final Checkbox allowHttp;

    private final ItemData items = StorageHintClient.itemData();
    private final boolean canHighlight = StorageHintClient.highlightKey() != null;
    private final CycleButton<HypixelRequests> hypixelRequests = CycleButton.builder(choice -> text("hypixel_requests." + choice.id), HypixelRequests.Ask)
            .withValues(HypixelRequests.values())
            .displayOnlyValue()
            .create(0, 0, FieldWidth, WidgetHeight, text("hypixel_requests"), (_, _) -> {});
    private final CycleButton<Boolean> autoReload = toggle("auto_reload", () -> {});
    private final MultiLineTextWidget status;
    private final MultiLineTextWidget report;
    private final Button updateRepository = tool("update_repository", this::updateFromRepository);
    private final Button updateHypixel = tool("update_hypixel", items::updateFromHypixel);
    private final Button testHypixel = tool("test_hypixel", items::testHypixel);
    private final Button saveFailed = tool("save_failed", items::saveFailed);
    private final Button deleteItems;
    private final Button reloadItems = tool("reload_items", items::reloadViewers);
    private ItemData.@Nullable Status shownStatus;

    /**
     * A text field with a button that puts the default back.
     */
    private record TextSetting(EditBox field, Button reset, Function<StorageHintConfig, String> setting, Predicate<String> valid) {
        private String value() {
            return field.getValue().strip();
        }

        private boolean isValid() {
            return valid.test(field.getValue());
        }

        private void show(StorageHintConfig config) {
            field.setValue(setting.apply(config));
            field.moveCursorToStart(false);
            update();
        }

        private void update() {
            field.setTextColor(isValid() ? EditBox.DEFAULT_TEXT_COLOR : ErrorColor);
            reset.active = !value().equals(setting.apply(StorageHintConfig.Default));
            reset.setAlpha(reset.active ? 1 : DisabledAlpha);
        }
    }

    /**
     * Creates the tab.
     * @param font the font to use
     * @param config the settings to show
     * @param changed runs after a text has changed
     * @param confirmDelete asks the player whether to delete the downloaded items
     */
    AdvancedTab(Font font, StorageHintConfig config, Runnable changed, Runnable confirmDelete) {
        super(font, "advanced");
        status = new MultiLineTextWidget(CommonComponents.EMPTY, font).setMaxWidth(RowWidth);
        report = new MultiLineTextWidget(CommonComponents.EMPTY, font).setMaxWidth(RowWidth);
        deleteItems = tool("delete_items", confirmDelete);
        hypixelRequests.setTooltip(Tooltip.create(text("hypixel_requests.tooltip")));
        addSection("items");
        rows.addChild(status);
        addRow("hypixel_requests", hypixelRequests);
        addRow("auto_reload", autoReload);
        allowHttp = Checkbox.builder(text("allow_http"), font)
                .selected(config.allowHttp())
                .maxWidth(FieldWidth)
                .tooltip(Tooltip.create(text("allow_http.tooltip")))
                .onValueChange((_, _) -> allowHttpChanged(changed))
                .build();
        itemRepository = addText("item_repository", "item_repository", StorageHintConfig::itemRepository, address -> ItemRepository.isAddress(address, allowHttp()));
        addBelowField(allowHttp);
        addSection("tools");
        addTools(updateRepository, updateHypixel);
        addTools(testHypixel, saveFailed);
        addTools(deleteItems, reloadItems);
        rows.addChild(report);
        addSection("detection");
        storageTitle = addText("storage_title", "storage_title", StorageHintConfig::storageTitle, TitleTemplate::isPlainTemplate);
        skyBlockMenuTitle = addText("skyblock_menu_title", "skyblock_menu_title", StorageHintConfig::skyBlockMenuTitle, TitleTemplate::isPlainTemplate);
        enderChestTitle = addText("ender_chest_title", "page_title", StorageHintConfig::enderChestTitle, TitleTemplate::isPageTemplate);
        backpackTitle = addText("backpack_title", "page_title", StorageHintConfig::backpackTitle, TitleTemplate::isPageTemplate);
        riftStorageTitle = addText("rift_storage_title", "rift_storage_title", StorageHintConfig::riftStorageTitle, TitleTemplate::isPlainTemplate);
        profileIdPrefix = addText("profile_id_prefix", "profile_id_prefix", StorageHintConfig::profileIdPrefix, prefix -> !prefix.isBlank());
        sidebarTitle = addText("sidebar_title", "sidebar_title", StorageHintConfig::sidebarTitle, TitleTemplate::isPlainTemplate);
        patchNotesTitle = addText("patch_notes_title", "patch_notes_title", StorageHintConfig::patchNotesTitle, TitleTemplate::isPlainTemplate);
        versionPrefix = addText("version_prefix", "version_prefix", StorageHintConfig::versionPrefix, prefix -> !prefix.isBlank());
        show(config);
        texts.forEach(text -> text.field.setResponder(_ -> {
            text.update();
            changed.run();
        }));
        if (!canHighlight) disableItems();
        tick();
    }

    @Override
    void show(StorageHintConfig config) {
        // The box can only be changed by pressing it. It decides which addresses are valid, so it goes first.
        if (allowHttp() != config.allowHttp()) allowHttp.onPress(new MouseButtonInfo(0, 0));
        texts.forEach(text -> text.show(config));
        hypixelRequests.setValue(config.hypixelRequests());
        autoReload.setValue(config.autoReload());
    }

    @Override
    StorageHintConfig edit(StorageHintConfig config) {
        return new StorageHintConfig(
                config.previewStyle(),
                config.viewAll(),
                config.itemNames(),
                config.highlightStyle(),
                config.highlightIntensity(),
                config.blinkInterval(),
                config.pulseInterval(),
                config.highlightPreviews(),
                config.animateCompact(),
                config.skyBlockItems(),
                hypixelRequests.getValue(),
                autoReload.getValue(),
                itemRepository.value(),
                allowHttp(),
                storageTitle.value(),
                skyBlockMenuTitle.value(),
                enderChestTitle.value(),
                backpackTitle.value(),
                riftStorageTitle.value(),
                profileIdPrefix.value(),
                sidebarTitle.value(),
                patchNotesTitle.value(),
                versionPrefix.value()
        );
    }

    /**
     * A request ends and its pause is over while the tab is open.
     */
    @Override
    void tick() {
        if (!canHighlight) return;
        updateRepository.active = !items.isBusy() && itemRepository.isValid();
        updateHypixel.active = items.canRequestHypixel();
        testHypixel.active = items.canRequestHypixel();
        saveFailed.active = items.hasFailed();
        deleteItems.active = !items.isBusy();
        reloadItems.active = items.isOutdated();
        ItemData.Status current = items.status();
        if (current.equals(shownStatus) && report.getMessage() == items.report()) return;
        shownStatus = current;
        status.setMessage(describe(current));
        report.setMessage(items.report());
        arrangeAgain();
    }

    @Override
    boolean isValid() {
        return texts.stream().allMatch(TextSetting::isValid);
    }

    private void updateFromRepository() {
        items.updateFromRepository(itemRepository.value(), allowHttp());
    }

    private boolean allowHttp() {
        return allowHttp.selected();
    }

    private void allowHttpChanged(Runnable changed) {
        itemRepository.update();
        changed.run();
    }

    private void disableItems() {
        status.setMessage(text("viewer_missing"));
        for (AbstractWidget widget : List.of(hypixelRequests, autoReload, itemRepository.field, itemRepository.reset, allowHttp, updateRepository, updateHypixel, testHypixel, saveFailed, deleteItems, reloadItems)) {
            widget.active = false;
            widget.setTooltip(Tooltip.create(text("viewer_missing")));
        }
        itemRepository.field.setEditable(false);
    }

    private static Component describe(ItemData.Status status) {
        String version = status.skyBlockVersion();
        Instant requested = status.hypixelUpdated();
        return Component.empty()
                .append(text(status.downloaded() ? "items.downloaded" : "items.bundled", status.items(), date(status.updated())))
                .append(CommonComponents.NEW_LINE)
                .append(requested == null ? text("items.no_hypixel") : text("items.hypixel", status.hypixelItems(), date(requested)))
                .append(CommonComponents.NEW_LINE)
                .append(version == null ? text("items.no_version") : text("items.version", version))
                .withStyle(ChatFormatting.GRAY);
    }

    private static String date(Instant time) {
        return LocalDate.ofInstant(time, ZoneId.systemDefault()).toString();
    }

    private void addTools(Button... tools) {
        LinearLayout row = rows.addChild(LinearLayout.horizontal().spacing(Spacing));
        for (Button tool : tools) row.addChild(tool);
    }

    private static Button tool(String name, Runnable action) {
        return Button.builder(text(name), _ -> action.run())
                .width((RowWidth - Spacing) / 2)
                .tooltip(Tooltip.create(text(name + ".tooltip")))
                .build();
    }

    private TextSetting addText(String name, String tooltip, Function<StorageHintConfig, String> setting, Predicate<String> valid) {
        EditBox field = new EditBox(font, FieldWidth - Spacing - ResetWidth, WidgetHeight, text(name));
        field.setMaxLength(MaxTextLength);
        field.setTooltip(Tooltip.create(text(tooltip + ".tooltip")));
        Button reset = SpriteIconButton.builder(text("reset_field"), _ -> field.setValue(setting.apply(StorageHintConfig.Default)), true)
                .size(ResetWidth, WidgetHeight)
                .sprite(ResetIcon, ResetIconSize, ResetIconSize)
                .withTootip()
                .build();
        addRow(name, field).addChild(reset);
        TextSetting text = new TextSetting(field, reset, setting, valid);
        texts.add(text);
        return text;
    }
}
