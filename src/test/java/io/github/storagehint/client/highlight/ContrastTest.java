package io.github.storagehint.client.highlight;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.ARGB;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContrastTest {
    private static final int Tooltip = 0xFF100010;

    @Test
    @DisplayName("Contrast ratio follows the WCAG definition")
    void ratio() {
        assertEquals(21, Contrast.ratio(0x000000, 0xFFFFFF), 1e-9);
        assertEquals(1, Contrast.ratio(0x123456, 0x123456), 1e-9);
        assertEquals(4.48, Contrast.ratio(0x777777, 0xFFFFFF), 0.005);
        assertEquals(4.54, Contrast.ratio(0xFF767676, 0xFFFFFFFF), 0.005);
    }

    @Test
    @DisplayName("Readable text keeps its color")
    void unchanged() {
        assertEquals(0xFFAA00, Contrast.readable(0xFFAA00, 0x100010));
        assertEquals(0xFFFFFF, Contrast.readable(0x555555, 0x100010));
        assertEquals(0x000000, Contrast.readable(0xFFFFFF, 0xFFFF55));
    }

    @Test
    @DisplayName("Text is readable on every highlight")
    void highlights() {
        for (int highlight : HighlightColors.Starting) {
            for (int percent = 0; percent <= 100; percent++) {
                int background = ARGB.alphaBlend(Tooltip, ARGB.color(percent / 100F, highlight));
                for (ChatFormatting code : ChatFormatting.values()) {
                    TextColor text = TextColor.fromLegacyFormat(code);
                    if (text == null) continue;
                    assertTrue(Contrast.ratio(Contrast.readable(text.getValue(), background), background) >= Contrast.MinRatio, code + " on " + Integer.toHexString(background));
                }
            }
        }
    }

    @Test
    @DisplayName("Only unreadable parts of a text change")
    void parts() {
        Component text = Component.literal("a").withStyle(ChatFormatting.DARK_BLUE).append(Component.literal("b").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        List<Style> styles = new ArrayList<>();
        Contrast.readable(text.getVisualOrderText(), 0xFFFFFF, 0xFFFF55).accept((_, style, _) -> styles.add(style));

        assertEquals(2, styles.size());
        assertEquals(TextColor.fromRgb(0x0000AA), styles.getFirst().getColor());
        assertEquals(TextColor.fromRgb(0x000000), styles.getLast().getColor());
        assertEquals(0, styles.getLast().getShadowColor());
        assertTrue(styles.getLast().isBold());
    }
}
