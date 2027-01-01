package io.github.storagehint.client.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Writes and backs up text files without the risk of losing their content.
 */
public final class SafeFile {
    private SafeFile() {}

    /**
     * Writes a file, creating its folder if needed. If this fails, an earlier file is kept.
     * @param file the file to write
     * @param content the new content
     * @throws IOException if the file cannot be written
     */
    public static void write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(temporary, content);
        Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    /**
     * Copies an unreadable file to one of the same name ending in {@code .bak}, so that the next save does not destroy it.
     * @param file the file to copy
     * @param cause why the file cannot be read
     * @return the error to report, which tells whether the copy was made
     */
    public static IOException backUp(Path file, Exception cause) {
        Path copy = file.resolveSibling(file.getFileName() + ".bak");
        try {
            Files.copy(file, copy, StandardCopyOption.REPLACE_EXISTING);
            return new IOException(String.format("Invalid file %s , copied to %s", file, copy.getFileName()), cause);
        } catch (IOException e) {
            IOException failure = new IOException("Invalid file " + file + ", which could not be copied", cause);
            failure.addSuppressed(e);
            return failure;
        }
    }
}
