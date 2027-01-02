package io.github.storagehint.client.config;

import io.github.storagehint.client.StorageHintClient;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.tabs.MenuTabBar;
import net.minecraft.client.gui.components.tabs.Tab;
import net.minecraft.client.gui.components.tabs.TabManager;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.CommonComponents;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Lets the player change the settings, which are spread over tabs. Nothing is applied until they press Done.
 */
@SuppressWarnings("NotNullFieldNotInitialized") // The widgets are created in init(), before the screen is used.
public final class ConfigScreen extends Screen {
    private static final int FooterButtonWidth = 96;
    private static final int Spacing = 4;
    /**
     * The width from which the sample fits beside the settings.
     */
    private static final int WideScreen = 520;
    private static final int HeaderTileSize = 16;
    private static final int SeparatorWidth = 32;
    private static final int SeparatorHeight = 2;
    /**
     * Comes after the tabs and their settings when moving through the screen with the keyboard.
     */
    private static final int FooterTabOrder = 1;
    private static final int PreviewTabIndex = 0;
    private static final int HighlightTabIndex = 1;

    private final @Nullable Screen parent;
    private final int firstTab;
    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this);
    private final TabManager tabManager = new TabManager(this::addRenderableWidget, this::removeWidget);

    private StorageHintConfig draft = StorageHintClient.config();
    private List<SettingsTab> tabs = List.of();
    private MenuTabBar tabBar;
    private Button done;
    private boolean wide;

    /**
     * Creates the screen.
     * @param parent the screen to return to, or {@code null} to return to the game
     */
    public ConfigScreen(@Nullable Screen parent) {
        this(parent, PreviewTabIndex);
    }

    private ConfigScreen(@Nullable Screen parent, int firstTab) {
        super(SettingsTab.text("title"));
        this.parent = parent;
        this.firstTab = firstTab;
    }

    /**
     * Creates the screen with the settings of highlighted items open.
     * @param parent the screen to return to. A container stays open meanwhile, because the server is not told
     * @return the screen
     */
    public static ConfigScreen highlight(Screen parent) {
        return new ConfigScreen(parent, HighlightTabIndex);
    }

    @Override
    protected void init() {
        int open = tabs.isEmpty() ? firstTab : openTab();
        wide = isWide();
        tabs = List.of(
                new PreviewTab(font, draft, wide),
                new HighlightTab(font, draft, wide, () -> minecraft.gui.setScreen(new KeyBindsScreen(this, minecraft.options))),
                new AdvancedTab(font, draft, this::validate, this::confirmDelete)
        );
        tabBar = addRenderableWidget(MenuTabBar.builder(tabManager, width).addTabs(tabs.toArray(Tab[]::new)).build());
        layout.removeChildren();
        LinearLayout buttons = layout.addToFooter(LinearLayout.horizontal().spacing(Spacing));
        done = buttons.addChild(Button.builder(CommonComponents.GUI_DONE, _ -> apply()).width(FooterButtonWidth).build());
        buttons.addChild(Button.builder(SettingsTab.text("reset"), _ -> tabs.get(openTab()).show(StorageHintConfig.Default))
                .width(FooterButtonWidth)
                .tooltip(Tooltip.create(SettingsTab.text("reset.tooltip")))
                .build());
        buttons.addChild(Button.builder(CommonComponents.GUI_CANCEL, _ -> onClose()).width(FooterButtonWidth).build());
        layout.visitWidgets(widget -> {
            widget.setTabOrderGroup(FooterTabOrder);
            addRenderableWidget(widget);
        });
        tabBar.selectTab(open, false);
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
    public void tick() {
        tabs.get(openTab()).tick();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return tabBar.keyPressed(event) || super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        return tabs.get(openTab()).scroll(mouseX, mouseY, horizontal, vertical) || super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        int y = height - layout.getFooterHeight() - SeparatorHeight;
        graphics.blit(RenderPipelines.GUI_TEXTURED, FOOTER_SEPARATOR, 0, y, 0, 0, width, SeparatorHeight, SeparatorWidth, SeparatorHeight);
    }

    @Override
    protected void extractMenuBackground(GuiGraphicsExtractor graphics) {
        int top = layout.getHeaderHeight();
        graphics.blit(RenderPipelines.GUI_TEXTURED, CreateWorldScreen.TAB_HEADER_BACKGROUND, 0, 0, 0, 0, width, top, HeaderTileSize, HeaderTileSize);
        extractMenuBackground(graphics, 0, top, width, height);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
        StorageHintClient.itemData().remindReload();
    }

    private void confirmDelete() {
        minecraft.gui.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) StorageHintClient.itemData().deleteDownloads();
            minecraft.gui.setScreen(this);
        }, SettingsTab.text("delete_items.title"), SettingsTab.text("delete_items.message")));
    }

    private void arrange() {
        tabBar.arrangeElements(width);
        int top = tabBar.getRectangle().bottom();
        layout.setHeaderHeight(top);
        tabManager.setTabArea(new ScreenRectangle(0, top, width, height - layout.getFooterHeight() - SeparatorHeight - top));
        layout.arrangeElements();
    }

    private boolean isWide() {
        return width >= WideScreen;
    }

    private int openTab() {
        return tabs.indexOf(tabManager.getCurrentTab());
    }

    private void apply() {
        StorageHintClient.config(edited());
        onClose();
    }

    private StorageHintConfig edited() {
        StorageHintConfig config = draft;
        for (SettingsTab tab : tabs) config = tab.edit(config);
        return config;
    }

    /**
     * The player may not see the tab with the mistake, so the button names it.
     */
    private void validate() {
        SettingsTab invalid = tabs.stream().filter(tab -> !tab.isValid()).findFirst().orElse(null);
        done.active = invalid == null;
        done.setTooltip(invalid == null ? null : Tooltip.create(SettingsTab.text("invalid", invalid.getTabTitle())));
    }
}
