package io.github.storagehint.client.config;

import io.github.storagehint.client.StorageHintClient;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * The texts by which the mod recognises SkyBlock and its menus.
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
     */
    AdvancedTab(Font font, StorageHintConfig config, Runnable changed) {
        super(font, "advanced");
        addSection("detection");
        storageTitle = addText("storage_title", "storage_title", StorageHintConfig::storageTitle, TitleTemplate::isPlainTemplate);
        skyBlockMenuTitle = addText("skyblock_menu_title", "skyblock_menu_title", StorageHintConfig::skyBlockMenuTitle, TitleTemplate::isPlainTemplate);
        enderChestTitle = addText("ender_chest_title", "page_title", StorageHintConfig::enderChestTitle, TitleTemplate::isPageTemplate);
        backpackTitle = addText("backpack_title", "page_title", StorageHintConfig::backpackTitle, TitleTemplate::isPageTemplate);
        riftStorageTitle = addText("rift_storage_title", "rift_storage_title", StorageHintConfig::riftStorageTitle, TitleTemplate::isPlainTemplate);
        profileIdPrefix = addText("profile_id_prefix", "profile_id_prefix", StorageHintConfig::profileIdPrefix, prefix -> !prefix.isBlank());
        sidebarTitle = addText("sidebar_title", "sidebar_title", StorageHintConfig::sidebarTitle, TitleTemplate::isPlainTemplate);
        show(config);
        texts.forEach(text -> text.field.setResponder(_ -> {
            text.update();
            changed.run();
        }));
    }

    @Override
    void show(StorageHintConfig config) {
        texts.forEach(text -> text.show(config));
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
                config.skyBlockItems(),
                storageTitle.value(),
                skyBlockMenuTitle.value(),
                enderChestTitle.value(),
                backpackTitle.value(),
                riftStorageTitle.value(),
                profileIdPrefix.value(),
                sidebarTitle.value()
        );
    }

    @Override
    boolean isValid() {
        return texts.stream().allMatch(TextSetting::isValid);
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
