package io.github.storagehint.client.highlight;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ColorPickerTest {
    @Test
    @DisplayName("Number field keeps digits up to 255")
    void channelText() {
        assertEquals("", ColorPicker.channelText(""));
        assertEquals("", ColorPicker.channelText("-e."));
        assertEquals("7", ColorPicker.channelText("7"));
        assertEquals("12", ColorPicker.channelText("1,2"));
        assertEquals("007", ColorPicker.channelText("007"));
        assertEquals("255", ColorPicker.channelText("255"));
        assertEquals("255", ColorPicker.channelText("256"));
        assertEquals("255", ColorPicker.channelText("999"));
    }
}
