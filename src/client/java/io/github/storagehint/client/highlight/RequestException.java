package io.github.storagehint.client.highlight;

import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.util.Locale;

/**
 * Tells why a file could not be loaded from the internet. Its message contains nothing of the answer.
 */
final class RequestException extends IOException {
    /**
     * The HTTP status, or 0 if the reason is another one.
     */
    final int status;

    private final Reason reason;

    /**
     * Why a request failed.
     */
    enum Reason {
        /**
         * There is no connection, or it broke.
         */
        Connection,
        /**
         * The answer took too long.
         */
        Timeout,
        /**
         * The server answered with an error.
         */
        Status,
        /**
         * The answer is larger than allowed.
         */
        Size,
        /**
         * The answer does not have the expected layout.
         */
        Content,
        /**
         * The file differs from its checksum.
         */
        Checksum
    }

    /**
     * Creates an error.
     * @param reason why the request failed
     * @param cause the original error, or {@code null} if there is none
     */
    RequestException(Reason reason, @Nullable Throwable cause) {
        super(reason.name(), cause);
        this.reason = reason;
        this.status = 0;
    }

    /**
     * Creates an error for a server that did not answer with the file.
     * @param status the HTTP status
     */
    RequestException(int status) {
        super("HTTP " + status);
        this.reason = Reason.Status;
        this.status = status;
    }

    /**
     * Explains the error to the player.
     * @return the reason as part of a sentence
     */
    Component text() {
        return Component.translatable("storagehint.items.error." + reason.name().toLowerCase(Locale.ROOT), status);
    }
}
