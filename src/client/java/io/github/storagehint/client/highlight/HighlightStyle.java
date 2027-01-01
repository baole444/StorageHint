package io.github.storagehint.client.highlight;

import java.util.Locale;

/**
 * How highlights are shown over an item.
 */
public enum HighlightStyle {
    /**
     * Hidden, together with the list of highlighted items.
     */
    Off,
    /**
     * Always visible.
     */
    Steady,
    /**
     * Visible for half of the interval, then hidden for the other half.
     */
    Blink,
    /**
     * Fades in and out once in every interval.
     */
    Pulse;

    /**
     * The lower-case name, as used in commands and translation keys.
     */
    public final String id = name().toLowerCase(Locale.ROOT);

    /**
     * The lowest intensity percentage. Anything weaker is hard to see.
     */
    public static final int MinIntensity = 20;
    /**
     * The highest intensity percentage. Anything stronger hides the item.
     */
    public static final int MaxIntensity = 86;
    /**
     * The shortest interval in milliseconds. Faster flashing can be harmful to people with photosensitive epilepsy.
     */
    public static final int MinInterval = 500;
    /**
     * The longest interval in milliseconds. Anything slower hardly seems to change.
     */
    public static final int MaxInterval = 5000;

    private static final double PulseMin = 0.25;

    /**
     * Returns how strong highlights are at a given time. All highlights change together.
     * @param time the time in milliseconds
     * @param interval how long it takes to hide and show again, or to fade in and out, in milliseconds
     * @return the strength, from 0 for hidden to 1 for the full intensity
     */
    public double strength(long time, int interval) {
        double phase = (double) (time % interval) / interval;
        return switch (this) {
            case Off -> 0;
            case Steady -> 1;
            case Blink -> phase < 0.5 ? 1 : 0;
            case Pulse -> PulseMin + (1 - PulseMin) * (1 - Math.cos(phase * 2 * Math.PI)) / 2;
        };
    }
}
