package io.github.storagehint.client.config;

import io.github.storagehint.client.preview.CompactPreview;
import io.github.storagehint.client.preview.GridPreview;
import io.github.storagehint.client.preview.Preview;
import io.github.storagehint.client.preview.RowScroll;
import io.github.storagehint.client.storage.PageSnapshot;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Vector2i;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Shows an example storage tooltip that follows the settings being edited.
 */
final class SamplePreview extends AbstractWidget {
    private static final Component Title = Component.translatable("storagehint.config.sample.title").withStyle(ChatFormatting.GREEN);
    /**
     * Takes the place of an example that cannot be shown yet.
     */
    static final Component Unavailable = Component.translatable("storagehint.config.sample.unavailable").withStyle(ChatFormatting.GRAY);
    private static final int Padding = 5;
    private static final int TitleHeight = 12;
    private static final int TextColor = 0xFFFFFFFF;
    private static final int SampleRows = 3;
    private static final int FullStack = 64;

    private final Font font;
    private final Supplier<StorageHintConfig> config;
    private final @Nullable PageSnapshot sample = createSample();
    private final RowScroll scroll = new RowScroll();

    private int maxHeight;

    /**
     * Creates the sample.
     * @param font the font to use
     * @param config supplies the settings being edited
     */
    SamplePreview(Font font, Supplier<StorageHintConfig> config) {
        super(0, 0, 0, 0, Title);
        this.font = font;
        this.config = config;
    }

    /**
     * Makes the widget as large as the tooltip it shows.
     * @param maxHeight the height that the tooltip may take
     */
    void fit(int maxHeight) {
        this.maxHeight = maxHeight;
        Preview preview = preview();
        if (preview == null) {
            setSize(font.width(Unavailable), font.lineHeight);
            return;
        }
        int width = Math.max(font.width(Title), preview.getWidth(font));
        setSize(width + Padding * 2, preview.getHeight(font) + TitleHeight + Padding * 2);
    }

    /**
     * Gives the widget a size that does not depend on the tooltip it shows.
     * @param width the width of the widget
     * @param height the height of the widget, which the tooltip may fill
     */
    void fill(int width, int height) {
        maxHeight = height;
        setSize(width, height);
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        Preview preview = preview();
        if (preview == null) {
            graphics.text(font, Unavailable, getX(), getY(), TextColor);
            return;
        }
        List<ClientTooltipComponent> lines = List.of(ClientTooltipComponent.create(Title.getVisualOrderText()), preview);
        graphics.tooltip(font, lines, getX() + Padding, getY() + Padding, (_, _, x, y, _, _) -> new Vector2i(x, y), null, false);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (!(preview() instanceof CompactPreview compact) || !compact.isScrollable()) return false;
        scroll.firstRow = compact.firstRow;
        scroll.scroll(vertical);
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return false;
    }

    @Override
    public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event) {
        return null;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {}

    private @Nullable Preview preview() {
        if (sample == null) return null;
        StorageHintConfig edited = config.get();
        if (edited.previewStyle() == PreviewStyle.Grid) return new GridPreview(sample);
        return new CompactPreview(sample, font, edited, maxHeight - TitleHeight - Padding * 2, scroll.firstRow);
    }

    /**
     * Creates the page to show, or {@code null} if the game has not joined a world or server yet, because items cannot be
     * created before.
     */
    static @Nullable PageSnapshot createSample() {
        if (!BuiltInRegistries.ITEM.wrapAsHolder(Items.DIAMOND).areComponentsBound()) return null;
        List<ItemStack> items = new ArrayList<>();
        items.add(new ItemStack(Items.BOW));
        addStacks(items, Items.DIAMOND, 64);
        addStacks(items, Items.EMERALD, 36);
        addStacks(items, Items.GOLD_INGOT, 48);
        addStacks(items, Items.IRON_INGOT, 64);
        addStacks(items, Items.REDSTONE, 52);
        addStacks(items, Items.LAPIS_LAZULI, 40);
        addStacks(items, Items.COAL, 64);
        addStacks(items, Items.AMETHYST_SHARD, 37);
        addStacks(items, Items.BLAZE_ROD, 56);
        addStacks(items, Items.STRING, 44);
        while (items.size() < SampleRows * PageSnapshot.Columns) items.add(ItemStack.EMPTY);
        return new PageSnapshot(items);
    }

    private static void addStacks(List<ItemStack> items, Item item, int secondStack) {
        items.add(new ItemStack(item, FullStack));
        items.add(new ItemStack(item, secondStack));
    }
}
