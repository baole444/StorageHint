package io.github.storagehint.client.preview;

import io.github.storagehint.client.preview.CompactLayout.Row;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CompactLayoutTest {
    @Test
    @DisplayName("Rows wrap when the next entry does not fit")
    void wrapping() {
        CompactLayout layout = CompactLayout.of(List.of(10, 10, 10, 25, 5), 2, 34);

        assertEquals(List.of(new Row(0, 3), new Row(3, 5)), layout.rows());
        assertEquals(34, layout.width());
    }

    @Test
    @DisplayName("Oversized entry gets its own row")
    void oversizedEntry() {
        CompactLayout layout = CompactLayout.of(List.of(50, 10), 2, 34);

        assertEquals(List.of(new Row(0, 1), new Row(1, 2)), layout.rows());
        assertEquals(50, layout.width());
    }

    @Test
    @DisplayName("No entries give no rows")
    void noEntries() {
        assertEquals(new CompactLayout(List.of(), 0), CompactLayout.of(List.of(), 2, 34));
    }
}
