package io.github.storagehint.itemlist;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import io.github.storagehint.client.highlight.ItemListConverter;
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
import java.util.List;
import java.util.Map;

/**
 * Makes the list of SkyBlock items that comes with the mod. The first argument is the commit of the item repository to
 * use, the second is the file to write.
 */
public final class ItemListBuilder {
    private static final String Repository = "SkyblockAPI/Repo";
    private static final String Address = "https://raw.githubusercontent.com/" + Repository + "/%s/cloudflare/1_21_5/%s.min.json";
    private static final String Translations = "/assets/minecraft/lang/en_us.json";

    private ItemListBuilder() {}

    static void main(String[] arguments) throws IOException {
        String commit = arguments[0];
        Path target = Path.of(arguments[1]);
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();

        SkyBlockItems list = new ItemListConverter(translations()).convert(file -> download(commit, file));
        List<String> unknown = list.items.stream().map(SkyBlockItem::item).distinct().filter(item -> !BuiltInRegistries.ITEM.containsKey(Identifier.parse(item))).toList();
        if (!unknown.isEmpty()) throw new IllegalStateException("This version of Minecraft does not have " + unknown);

        Files.writeString(target, list.write(Repository + "@" + commit));
        Bootstrap.realStdoutPrintln("Wrote " + list.items.size() + " items to " + target);
    }

    private static JsonElement download(String commit, String file) {
        URI address = URI.create(String.format(Address, commit, file));
        try (InputStream content = address.toURL().openStream()) {
            return JsonParser.parseReader(new InputStreamReader(content, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not download " + address, e);
        }
    }

    private static Map<String, String> translations() throws IOException {
        try (InputStream file = Bootstrap.class.getResourceAsStream(Translations)) {
            if (file == null) throw new IOException("Missing " + Translations);
            return new Gson().fromJson(new InputStreamReader(file, StandardCharsets.UTF_8), new TypeToken<>() {});
        }
    }
}
