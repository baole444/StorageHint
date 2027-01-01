package io.github.storagehint.client.highlight;

/**
 * How highlights are shown over an item.
 */
public enum HighlightStyle {
    /**
     * Always visible.
     */
    Steady,
    /**
     * Visible for half a second, then hidden for half a second.
     */
    Blink,
    /**
     * Fades in and out.
     */
    Pulse;

    private static final double Normal = 0.5;
    private static final long BlinkTime = 500;
    private static final long PulseTime = 1500;
    private static final double PulseMin = 0.15;
    private static final double PulseMax = 0.65;

    /**
     * Returns how opaque highlights are at a given time. All highlights change together.
     * @param time the time in milliseconds
     * @return the opacity, from 0 to 1
     */
    public double opacity(long time) {
        return switch (this) {
            case Steady -> Normal;
            case Blink -> time / BlinkTime % 2 == 0 ? Normal : 0;
            case Pulse -> {
                double phase = (double) (time % PulseTime) / PulseTime;
                yield PulseMin + (PulseMax - PulseMin) * (1 - Math.cos(phase * 2 * Math.PI)) / 2;
            }
        };
    }
}
