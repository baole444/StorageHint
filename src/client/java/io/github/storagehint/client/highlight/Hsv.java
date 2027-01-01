package io.github.storagehint.client.highlight;

import net.minecraft.util.Mth;

/**
 * A colour as hue, saturation and brightness, each from 0 to 1.
 * @param hue the place on the colour wheel, where 0 and 1 are both red
 * @param saturation how far the colour is from grey
 * @param brightness how far the colour is from black
 */
record Hsv(float hue, float saturation, float brightness) {
    /**
     * Converts a colour. Grey has no hue and black no saturation, so these are taken from another colour.
     * @param rgb the colour as RGB
     * @param fallback gives what the colour does not have
     */
    static Hsv of(int rgb, Hsv fallback) {
        int red = rgb >> 16 & 0xFF;
        int green = rgb >> 8 & 0xFF;
        int blue = rgb & 0xFF;
        int max = Math.max(red, Math.max(green, blue));
        float range = max - Math.min(red, Math.min(green, blue));
        if (max == 0) return new Hsv(fallback.hue, fallback.saturation, 0);
        if (range == 0) return new Hsv(fallback.hue, 0, max / 255F);

        float sector;
        if (max == red) sector = (green - blue) / range;
        else if (max == green) sector = 2 + (blue - red) / range;
        else sector = 4 + (red - green) / range;
        return new Hsv(Mth.positiveModulo(sector / 6, 1), range / max, max / 255F);
    }

    /**
     * Returns this colour as RGB.
     */
    int rgb() {
        // The game's conversion is wrong for a hue of 1.
        return Mth.hsvToRgb(Mth.positiveModulo(hue, 1), saturation, brightness) & 0xFFFFFF;
    }
}
