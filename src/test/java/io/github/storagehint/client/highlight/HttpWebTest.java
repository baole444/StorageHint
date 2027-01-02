package io.github.storagehint.client.highlight;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Uses a server on this computer only.
 */
class HttpWebTest {
    private static final int Limit = 1000;

    private final HttpWeb web = new HttpWeb("Test/1", Duration.ofMillis(500));
    private final CountDownLatch end = new CountDownLatch(1);
    private final List<String> headers = new ArrayList<>();
    private HttpServer server;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        answer("/plain", 200, new byte[Limit], false);
        answer("/large", 200, new byte[Limit + 1], false);
        answer("/packed", 200, packed(Limit), true);
        answer("/bomb", 200, packed(Limit + 1), true);
        answer("/damaged", 200, new byte[]{1, 2, 3}, true);
        answer("/error", 503, new byte[0], false);
        server.createContext("/slow", exchange -> {
            exchange.sendResponseHeaders(200, 2);
            exchange.getResponseBody().write(1);
            exchange.getResponseBody().flush();
            try {
                end.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
        });
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();
    }

    @AfterEach
    void stop() {
        end.countDown();
        server.stop(0);
    }

    @Test
    @DisplayName("File arrives whole, packed or not")
    void files() throws RequestException {
        assertArrayEquals(new byte[Limit], web.get(address("/plain"), Limit).file());
        assertArrayEquals(new byte[Limit], web.get(address("/packed"), Limit).file());
        assertEquals(List.of("Test/1", "Test/1"), headers);
    }

    @Test
    @DisplayName("File beyond the size limit is refused")
    void sizeLimit() {
        assertThrows(RequestException.class, () -> web.get(address("/large"), Limit));
        assertEquals("Size", assertThrows(RequestException.class, () -> web.get(address("/bomb"), Limit)).getMessage());
    }

    @Test
    @DisplayName("Failed requests name their reason")
    void failures() throws RequestException {
        assertEquals("Content", assertThrows(RequestException.class, () -> web.get(address("/damaged"), Limit)).getMessage());
        assertEquals("Timeout", assertThrows(RequestException.class, () -> web.get(address("/slow"), Limit)).getMessage());
        Web.Answer error = web.get(address("/error"), Limit);
        assertEquals(503, assertThrows(RequestException.class, error::file).status);

        server.stop(0);
        assertEquals("Connection", assertThrows(RequestException.class, () -> web.get(address("/plain"), Limit)).getMessage());
    }

    private URI address(String path) {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + path);
    }

    private void answer(String path, int status, byte[] content, boolean packed) {
        server.createContext(path, exchange -> {
            headers.add(exchange.getRequestHeaders().getFirst("User-Agent"));
            if (packed) exchange.getResponseHeaders().add("Content-Encoding", "gzip");
            exchange.sendResponseHeaders(status, content.length == 0 ? -1 : content.length);
            try (OutputStream body = exchange.getResponseBody()) {
                if (content.length > 0) body.write(content);
            }
        });
    }

    private static byte[] packed(int size) throws IOException {
        ByteArrayOutputStream result = new ByteArrayOutputStream();
        try (GZIPOutputStream packed = new GZIPOutputStream(result)) {
            packed.write(new byte[size]);
        }
        return result.toByteArray();
    }
}
