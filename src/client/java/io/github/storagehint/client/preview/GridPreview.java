package io.github.storagehint.client.preview;

import io.github.storagehint.client.storage.PageSnapshot;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * Draws every slot of a page, laid out as in the real page.
 * @param snapshot the page contents
 * @param colors tells which items are highlighted
 */
public record GridPreview(PageSnapshot snapshot, PreviewColors colors) implements Preview {
    private static final int ItemSize = 16;
    private static final Identifier SlotSprite = Identifier.withDefaultNamespace("container/slot");

    @Override
    public int getHeight(Font font) {
        return snapshot.rows() * SlotSize + Margin * 2;
    }

    @Override
    public int getWidth(Font font) {
        return PageSnapshot.Columns * SlotSize;
    }

    @Override
    public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor graphics) {
        for (int slot = 0; slot < snapshot.items.size(); slot++) {
            int slotX = x + slot % PageSnapshot.Columns * SlotSize;
            int slotY = y + Margin + slot / PageSnapshot.Columns * SlotSize;
            ItemStack stack = snapshot.items.get(slot);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SlotSprite, slotX, slotY, SlotSize, SlotSize);
            graphics.item(stack, slotX + 1, slotY + 1);
            graphics.itemDecorations(font, stack, slotX + 1, slotY + 1);
            if (!stack.isEmpty()) graphics.fill(slotX + 1, slotY + 1, slotX + 1 + ItemSize, slotY + 1 + ItemSize, colors.of(stack));
        }
    }
}
