package io.github.storagehint.client.highlight;

import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Chooses colours that are easy to tell apart. Colours are RGB values.
 */
public final class HighlightColors {
    /**
     * The colours that are used first, in this order.
     */
    public static final List<Integer> Starting = List.of(0xFF5555, 0x55FF55, 0x5599FF, 0xFFFF55, 0xFF55FF, 0x55FFFF);

    private static final int Hues = 36;
    private static final float[][] SaturationAndBrightness = {{1, 1}, {0.5F, 1}, {1, 0.75F}};
    /**
     * Darker colours hardly show over an item.
     */
    private static final double MinLightness = 0.55;

    private static final List<Candidate> Candidates = candidates();

    private record Candidate(int colour, Lab lab) {
        /**
         * Returns the distance to the most similar of some colours.
         */
        private double distance(List<Lab> others) {
            return others.stream().mapToDouble(lab::distance).min().orElse(Double.MAX_VALUE);
        }
    }

    /**
     * A colour in OKLab, where equal distances look about equally different.
     */
    private record Lab(double lightness, double a, double b) {
        private static Lab of(int colour) {
            double red = linear(colour >> 16 & 0xFF);
            double green = linear(colour >> 8 & 0xFF);
            double blue = linear(colour & 0xFF);
            double l = Math.cbrt(0.4122214708 * red + 0.5363325363 * green + 0.0514459929 * blue);
            double m = Math.cbrt(0.2119034982 * red + 0.6806995451 * green + 0.1073969566 * blue);
            double s = Math.cbrt(0.0883024619 * red + 0.2817188376 * green + 0.6299787005 * blue);
            return new Lab(
                    0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
                    1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
                    0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
            );
        }

        private double distance(Lab other) {
            return Math.hypot(lightness - other.lightness, Math.hypot(a - other.a, b - other.b));
        }

        private static double linear(int channel) {
            double value = channel / 255.0;
            return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
        }
    }

    private HighlightColors() {}

    /**
     * Chooses the next colour: a starting colour if one is free, otherwise the one that differs most from those in use.
     * It is never one of those in use, as long as there are at most {@value HighlightList#MaxEntries}.
     * @param used the colours in use
     * @return the colour
     */
    public static int next(Collection<Integer> used) {
        for (int colour : Starting) {
            if (!used.contains(colour)) return colour;
        }

        List<Lab> taken = used.stream().map(Lab::of).toList();
        Candidate best = Candidates.getFirst();
        double bestDistance = -1;
        for (Candidate candidate : Candidates) {
            double distance = candidate.distance(taken);
            if (distance <= bestDistance) continue;
            best = candidate;
            bestDistance = distance;
        }
        return best.colour;
    }

    private static List<Candidate> candidates() {
        List<Candidate> candidates = new ArrayList<>();
        for (int hue = 0; hue < Hues; hue++) {
            for (float[] variant : SaturationAndBrightness) {
                int colour = Mth.hsvToRgb((float) hue / Hues, variant[0], variant[1]) & 0xFFFFFF;
                Lab lab = Lab.of(colour);
                if (lab.lightness >= MinLightness) candidates.add(new Candidate(colour, lab));
            }
        }
        return List.copyOf(candidates);
    }
}
