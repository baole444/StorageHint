package io.github.storagehint.client.highlight;

import java.net.URI;

/**
 * Loads files from the internet.
 */
@FunctionalInterface
interface Web {
    /**
     * Loads a file and waits for it.
     * @param address the address of the file
     * @param maxSize the largest size to accept in bytes
     * @return the server's answer, which can be an error of the server
     * @throws RequestException if there is no complete answer
     */
    Answer get(URI address, int maxSize) throws RequestException;

    /**
     * The answer of a server.
     * @param status the HTTP status
     * @param content the unpacked content
     */
    record Answer(int status, byte[] content) {
        private static final int Ok = 200;

        /**
         * Returns the requested file.
         * @return the content
         * @throws RequestException if the server answered with an error
         */
        byte[] file() throws RequestException {
            if (status != Ok) throw new RequestException(status);
            return content;
        }
    }
}
