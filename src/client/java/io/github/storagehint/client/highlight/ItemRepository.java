package io.github.storagehint.client.highlight;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.storagehint.client.highlight.RequestException.Reason;
import org.jspecify.annotations.Nullable;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/**
 * Downloads a list of SkyBlock items from a repository with the layout of SkyblockAPI/Repo.
 */
public final class ItemRepository {
    private static final String SecureScheme = "https";
    private static final String PlainScheme = "http";
    private static final String Extension = ".min.json";
    private static final String ChecksumFile = "../shas.json";
    private static final int NotFound = 404;
    private static final int MaxFileSize = 32 << 20;
    private static final int MaxChecksumSize = 1 << 16;

    private ItemRepository() {}

    /**
     * Returns whether a text can be the address of a repository.
     * @param address the text
     * @param allowHttp whether {@code http} is accepted besides {@code https}
     * @return whether it is the complete address of a folder
     */
    public static boolean isAddress(String address, boolean allowHttp) {
        try {
            URI folder = new URI(address.strip());
            boolean allowed = SecureScheme.equalsIgnoreCase(folder.getScheme()) || allowHttp && PlainScheme.equalsIgnoreCase(folder.getScheme());
            return allowed && folder.getHost() != null && folder.getUserInfo() == null && folder.getQuery() == null && folder.getFragment() == null;
        } catch (URISyntaxException e) {
            return false;
        }
    }

    /**
     * Downloads the list, unless it is the same as a known one.
     * @param address the folder that holds the files
     * @param allowHttp whether the address may use {@code http}
     * @param known the checksums of the known list, by the name of the file
     * @param web loads the files
     * @param converter reads the files
     * @return the list, or {@code null} if it has not changed
     * @throws RequestException if a file cannot be loaded or read
     */
    static @Nullable SkyBlockItems download(String address, boolean allowHttp, Map<String, String> known, Web web, ItemListConverter converter) throws RequestException {
        if (!isAddress(address, allowHttp)) throw new IllegalArgumentException("Not an allowed address");
        URI folder = URI.create(address.strip().replaceFirst("/*$", "/"));
        Map<String, String> checksums = checksums(folder, web);
        if (!checksums.isEmpty() && checksums.equals(known)) return null;
        Map<String, JsonElement> files = new HashMap<>();
        for (String name : ItemListConverter.Files) {
            byte[] file = web.get(folder.resolve(name + Extension), MaxFileSize).file();
            String expected = checksums.get(name);
            if (expected != null && !expected.equalsIgnoreCase(checksum(file))) throw new RequestException(Reason.Checksum, null);
            files.put(name, parse(file));
        }
        try {
            List<SkyBlockItem> items = converter.convert(files::get);
            if (items.isEmpty()) throw new RequestException(Reason.Content, null);
            return new SkyBlockItems(items, Instant.now(), checksums);
        } catch (IllegalArgumentException e) {
            throw new RequestException(Reason.Content, e);
        }
    }

    /**
     * Reads the checksums of the needed files. A copy of the repository may not have them.
     */
    private static Map<String, String> checksums(URI folder, Web web) throws RequestException {
        String path = folder.getPath();
        if (path.length() <= 1) return Map.of();
        Web.Answer answer = web.get(folder.resolve(ChecksumFile), MaxChecksumSize);
        if (answer.status() == NotFound) return Map.of();
        String name = path.substring(path.lastIndexOf('/', path.length() - 2) + 1, path.length() - 1);
        try {
            return read(parse(answer.file()).getAsJsonObject().getAsJsonObject(name));
        } catch (IllegalStateException | ClassCastException | UnsupportedOperationException e) {
            throw new RequestException(Reason.Content, e);
        }
    }

    /**
     * Reads the checksums of a folder.
     * @param folder the checksums by file name, or {@code null} if there are none
     * @return the checksums of the needed files
     */
    public static Map<String, String> read(@Nullable JsonObject folder) {
        Map<String, String> checksums = new HashMap<>();
        if (folder == null) return checksums;
        for (String name : ItemListConverter.Files) {
            if (folder.has(name)) checksums.put(name, folder.get(name).getAsString());
        }
        return checksums;
    }

    private static JsonElement parse(byte[] file) throws RequestException {
        try {
            return JsonParser.parseString(new String(file, StandardCharsets.UTF_8));
        } catch (JsonParseException e) {
            throw new RequestException(Reason.Content, e);
        }
    }

    private static String checksum(byte[] file) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(file));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Java always has SHA-1", e);
        }
    }
}
