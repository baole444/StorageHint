package io.github.storagehint.client.highlight;

import io.github.storagehint.client.highlight.RequestException.Reason;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.zip.GZIPInputStream;

/**
 * Loads files over HTTP. It names only the mod and its version, and nothing about the player.
 */
final class HttpWeb implements Web {
    private static final Duration ConnectTimeout = Duration.ofSeconds(10);
    private static final String Gzip = "gzip";

    private final String userAgent;
    private final Duration timeout;

    /**
     * Created when the first file is loaded, which most players never do.
     */
    private static final class Shared {
        private static final HttpClient Client = HttpClient.newBuilder()
                .connectTimeout(ConnectTimeout)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    /**
     * Creates a loader.
     * @param userAgent the name to give to servers
     * @param timeout how long a whole file may take
     */
    HttpWeb(String userAgent, Duration timeout) {
        this.userAgent = userAgent;
        this.timeout = timeout;
    }

    @Override
    public Answer get(URI address, int maxSize) throws RequestException {
        HttpRequest request = HttpRequest.newBuilder(address).header("User-Agent", userAgent).header("Accept-Encoding", Gzip).build();
        CompletableFuture<HttpResponse<byte[]>> answer = Shared.Client.sendAsync(request, HttpResponse.BodyHandlers.limiting(HttpResponse.BodyHandlers.ofByteArray(), maxSize));
        try {
            HttpResponse<byte[]> response = answer.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
            boolean packed = response.headers().firstValue("Content-Encoding").filter(Gzip::equalsIgnoreCase).isPresent();
            return new Answer(response.statusCode(), packed ? unpack(response.body(), maxSize) : response.body());
        } catch (TimeoutException e) {
            answer.cancel(true);
            throw new RequestException(Reason.Timeout, e);
        } catch (InterruptedException e) {
            answer.cancel(true);
            Thread.currentThread().interrupt();
            throw new RequestException(Reason.Connection, e);
        } catch (ExecutionException e) {
            throw new RequestException(e.getCause() instanceof HttpTimeoutException ? Reason.Timeout : Reason.Connection, e.getCause());
        }
    }

    private static byte[] unpack(byte[] content, int maxSize) throws RequestException {
        try (InputStream unpacked = new GZIPInputStream(new ByteArrayInputStream(content))) {
            byte[] result = unpacked.readNBytes(maxSize);
            if (unpacked.read() >= 0) throw new RequestException(Reason.Size, null);
            return result;
        } catch (RequestException e) {
            throw e;
        } catch (IOException e) {
            throw new RequestException(Reason.Content, e);
        }
    }
}
