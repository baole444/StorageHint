package io.github.storagehint.client.highlight;

import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;

/**
 * Keeps text readable on a coloured background, as the Web Content Accessibility Guidelines (WCAG) 2 define it. Colours are RGB values, whose upper bits are ignored.
 */
public final class Contrast {
    /**
     * The lowest contrast ratio that WCAG accepts for text of normal size (level AA).
     */
    public static final double MinRatio = 4.5;

    private static final int White = 0xFFFFFF;
    private static final int Black = 0x000000;

    private Contrast() {}

    /**
     * Returns the contrast ratio of two colours.
     * @param a one colour
     * @param b the other colour
     * @return the ratio, from 1 for the same brightness to 21 for black and white
     */
    public static double ratio(int a, int b) {
        double first = luminance(a);
        double second = luminance(b);
        return (Math.max(first, second) + 0.05) / (Math.min(first, second) + 0.05);
    }

    /**
     * Chooses a readable text colour.
     * @param text the colour the text has
     * @param background the colour behind it
     * @return the same colour if it reaches {@link #MinRatio}, otherwise black or white, whichever stands out more
     */
    public static int readable(int text, int background) {
        if (ratio(text, background) >= MinRatio) return text & White;
        return ratio(White, background) >= ratio(Black, background) ? White : Black;
    }

    /**
     * Makes every part of a text readable.
     * @param text the text
     * @param color the colour of the parts that have none of their own
     * @param background the colour behind the text
     * @return the text, in which only the parts that are hard to read have another colour
     */
    public static FormattedCharSequence readable(FormattedCharSequence text, int color, int background) {
        return sink -> text.accept((index, style, character) -> sink.accept(index, readable(style, color, background), character));
    }

    /**
     * Adjust the text style to keep it readable against the highlighted background.
     * @param style the original style
     * @param color the text colour
     * @param background the background highlight colour
     * @return a readable style
     * @apiNote The shadow of black text is black too, which would only make it blurred.
     */
    private static Style readable(Style style, int color, int background) {
        TextColor own = style.getColor();
        int chosen = readable(own == null ? color : own.getValue(), background);
        Style changed = style.withColor(chosen);
        return chosen == Black ? changed.withShadowColor(0) : changed;
    }

    private static double luminance(int color) {
        return 0.2126 * linear(ARGB.red(color)) + 0.7152 * linear(ARGB.green(color)) + 0.0722 * linear(ARGB.blue(color));
    }

    /**
     * Returns the amount of light of a colour channel.
     * @param channel the value of the channel, from 0 to 255
     * @return the amount, from 0 to 1
     */
    static double linear(int channel) {
        double value = channel / 255.0;
        return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }
}
