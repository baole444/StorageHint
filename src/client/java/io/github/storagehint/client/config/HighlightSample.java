package io.github.storagehint.client.config;

import io.github.storagehint.client.highlight.HighlightColors;
import io.github.storagehint.client.storage.PageSnapshot;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

/**
 * Shows the top of an example chest, in which some items are highlighted as in the settings being edited.
 */
final class HighlightSample extends AbstractWidget {
    private static final Component Title = Component.translatable("storagehint.config.highlight_sample.title");
    private static final Identifier Background = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final int TextureSize = 256;
    private static final int ChestWidth = 176;
    private static final int HeaderHeight = 17;
    private static final int EdgeHeight = 7;
    /**
     * Where the bottom edge starts in the image.
     */
    private static final int EdgeTop = 215;
    private static final int SlotSize = 18;
    private static final int ItemSize = 16;
    private static final int FirstItemX = 8;
    private static final int FirstItemY = 18;
    private static final int TitleX = 8;
    private static final int TitleY = 6;
    private static final int TitleColor = 0xFF404040;
    private static final int TextColor = 0xFFFFFFFF;
    /**
     * The items to highlight, each in the starting colour at the same place.
     */
    private static final List<Item> Highlighted = List.of(Items.DIAMOND, Items.GOLD_INGOT, Items.IRON_INGOT);

    private final Font font;
    private final Supplier<StorageHintConfig> config;
    private final int rows;
    private final @Nullable PageSnapshot sample = SamplePreview.createSample();

    /**
     * Creates the sample.
     * @param font the font to use
     * @param config supplies the settings being edited
     * @param rows how many rows of the chest to show
     */
    HighlightSample(Font font, Supplier<StorageHintConfig> config, int rows) {
        super(0, 0, ChestWidth, HeaderHeight + rows * SlotSize + EdgeHeight, Title);
        this.font = font;
        this.config = config;
        this.rows = rows;
        active = false;
        if (sample == null) setSize(font.width(SamplePreview.Unavailable), font.lineHeight);
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (sample == null) {
            graphics.text(font, SamplePreview.Unavailable, getX(), getY(), TextColor);
            return;
        }
        int edge = HeaderHeight + rows * SlotSize;
        graphics.blit(RenderPipelines.GUI_TEXTURED, Background, getX(), getY(), 0, 0, ChestWidth, edge, TextureSize, TextureSize);
        graphics.blit(RenderPipelines.GUI_TEXTURED, Background, getX(), getY() + edge, 0, EdgeTop, ChestWidth, EdgeHeight, TextureSize, TextureSize);
        graphics.text(font, Title, getX() + TitleX, getY() + TitleY, TitleColor, false);

        float opacity = (float) config.get().highlightOpacity(Util.getMillis());
        for (int slot = 0; slot < rows * PageSnapshot.Columns; slot++) {
            ItemStack stack = sample.items.get(slot);
            int x = getX() + FirstItemX + slot % PageSnapshot.Columns * SlotSize;
            int y = getY() + FirstItemY + slot / PageSnapshot.Columns * SlotSize;
            graphics.item(stack, x, y);
            graphics.itemDecorations(font, stack, x, y);
            int color = Highlighted.indexOf(stack.getItem());
            if (color >= 0) graphics.fill(x, y, x + ItemSize, y + ItemSize, ARGB.color(opacity, HighlightColors.Starting.get(color)));
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {}
}
