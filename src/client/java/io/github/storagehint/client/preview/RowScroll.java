package io.github.storagehint.client.preview;

import net.minecraft.client.ScrollWheelHandler;

/**
 * The scroll position of a compact preview.
 */
public final class RowScroll {
    /**
     * The first row to show. It can exceed the available rows until the preview limits it.
     */
    public int firstRow;
    /**
     * Whether the preview is on the screen. The wheel does nothing while it is not.
     */
    public boolean visible = true;

    private ScrollWheelHandler wheel = new ScrollWheelHandler();

    /**
     * Scrolls by one row for each full step of the wheel. Smaller movements add up.
     * @param amount the wheel movement; positive scrolls up
     */
    public void scroll(double amount) {
        if (visible) firstRow = Math.max(0, firstRow - wheel.onMouseScroll(0, amount).y);
    }

    /**
     * Returns to the first row.
     */
    public void reset() {
        firstRow = 0;
        wheel = new ScrollWheelHandler();
    }
}
