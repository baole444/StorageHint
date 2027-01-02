package io.github.storagehint.client.highlight;

import org.jspecify.annotations.NullMarked;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Answers requests with made-up files.
 */
@NullMarked
final class FakeWeb implements Web {
    final Map<String, String> files = new HashMap<>();
    final List<String> requested = new ArrayList<>();
    boolean offline;

    @Override
    public Answer get(URI address, int maxSize) throws RequestException {
        requested.add(address.toString());
        if (offline) throw new RequestException(RequestException.Reason.Connection, null);
        String file = files.get(address.toString());
        return file == null ? new Answer(404, new byte[0]) : new Answer(200, file.getBytes(StandardCharsets.UTF_8));
    }
}
