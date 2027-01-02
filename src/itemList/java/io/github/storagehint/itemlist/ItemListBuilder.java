package io.github.storagehint.itemlist;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import io.github.storagehint.client.highlight.ItemListConverter;
import io.github.storagehint.client.highlight.ItemRepository;
import io.github.storagehint.client.highlight.SkyBlockItem;
import io.github.storagehint.client.highlight.SkyBlockItems;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Makes the list of SkyBlock items that comes with the mod. The first argument is the commit of the item repository to
 * use, the second is the file to write.
 */
public final class ItemListBuilder {
    private static final String Repository = "SkyblockAPI/Repo";
    private static final String Folder = "1_21_5";
    private static final String File = "https://raw.githubusercontent.com/" + Repository + "/%s/cloudflare/" + Folder + "/%s.min.json";
    private static final String Checksums = "https://raw.githubusercontent.com/" + Repository + "/%s/cloudflare/shas.json";
    private static final String Commit = "https://api.github.com/repos/" + Repository + "/commits/%s";

    private ItemListBuilder() {}

    static void main(String[] arguments) throws IOException {
        String commit = arguments[0];
        Path target = Path.of(arguments[1]);
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();

        List<SkyBlockItem> items = new ItemListConverter().convert(file -> download(String.format(File, commit, file)));
        List<String> unknown = items.stream().map(SkyBlockItem::item).distinct().filter(item -> !BuiltInRegistries.ITEM.containsKey(Identifier.parse(item))).toList();
        if (!unknown.isEmpty()) throw new IllegalStateException("This version of Minecraft does not have " + unknown);

        Instant updated = Instant.parse(download(String.format(Commit, commit)).getAsJsonObject().getAsJsonObject("commit").getAsJsonObject("committer").get("date").getAsString());
        Map<String, String> checksums = ItemRepository.read(download(String.format(Checksums, commit)).getAsJsonObject().getAsJsonObject(Folder));
        Files.writeString(target, new SkyBlockItems(items, updated, checksums).write(Repository + "@" + commit));
        Bootstrap.realStdoutPrintln("Wrote " + items.size() + " items to " + target);
    }

    private static JsonElement download(String address) {
        try (InputStream content = URI.create(address).toURL().openStream()) {
            return JsonParser.parseReader(new InputStreamReader(content, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not download " + address, e);
        }
    }
}
