package io.github.storagehint.client.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.CommandNode;
import io.github.storagehint.client.config.PreviewStyle;
import io.github.storagehint.client.config.StorageHintConfig;
import io.github.storagehint.client.highlight.HighlightStyle;
import io.github.storagehint.client.highlight.HypixelRequests;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;

class StorageHintCommandTest {
    private final CommandDispatcher<FabricClientCommandSource> dispatcher = new CommandDispatcher<>();
    private final List<Component> messages = new ArrayList<>();
    private final FabricClientCommandSource source = (FabricClientCommandSource) Proxy.newProxyInstance(
            getClass().getClassLoader(),
            new Class<?>[]{FabricClientCommandSource.class},
            (_, method, arguments) -> {
                if (!method.getName().equals("sendFeedback")) throw new UnsupportedOperationException(method.getName());
                messages.add((Component) arguments[0]);
                return null;
            }
    );
    private StorageHintConfig config = StorageHintConfig.Default;
    private int updates;
    private int reloads;

    @BeforeEach
    void register() {
        new StorageHintCommand(() -> config, changed -> config = changed, () -> updates++, () -> reloads++, true).register(dispatcher);
    }

    @Test
    @DisplayName("Every command word runs without another")
    void noIncompleteCommands() {
        assertRuns(dispatcher.getRoot().getChild("storagehint"), "/storagehint");
    }

    @Test
    @DisplayName("Style command changes only the style")
    void style() throws CommandSyntaxException {
        for (PreviewStyle style : PreviewStyle.values()) {
            dispatcher.execute("storagehint style " + style.id, source);
            assertEquals(StorageHintConfig.Default.withPreviewStyle(style), config);
        }
    }

    @Test
    @DisplayName("Compact view commands change only their option")
    void compactOptions() throws CommandSyntaxException {
        dispatcher.execute("storagehint compact-view name on", source);
        assertEquals(StorageHintConfig.Default.withItemNames(true), config);

        dispatcher.execute("storagehint compact-view name off", source);
        dispatcher.execute("storagehint compact-view view-all on", source);
        assertEquals(StorageHintConfig.Default.withViewAll(true), config);

        dispatcher.execute("storagehint compact-view view-all off", source);
        assertEquals(StorageHintConfig.Default, config);
    }

    @Test
    @DisplayName("Highlight command changes only its style")
    void highlight() throws CommandSyntaxException {
        for (HighlightStyle style : HighlightStyle.values()) {
            dispatcher.execute("storagehint highlight " + style.id, source);
            assertEquals(StorageHintConfig.Default.withHighlightStyle(style), config);
        }
    }

    @Test
    @DisplayName("Previews command changes only its setting")
    void highlightPreviews() throws CommandSyntaxException {
        dispatcher.execute("storagehint highlight previews off", source);
        assertEquals(StorageHintConfig.Default.withHighlightPreviews(false), config);

        dispatcher.execute("storagehint highlight previews on", source);
        assertEquals(StorageHintConfig.Default, config);
    }

    @Test
    @DisplayName("Animation command changes only its setting")
    void animateCompact() throws CommandSyntaxException {
        dispatcher.execute("storagehint highlight animate-compact on", source);
        assertEquals(StorageHintConfig.Default.withAnimateCompact(true), config);

        dispatcher.execute("storagehint highlight animate-compact off", source);
        assertEquals(StorageHintConfig.Default, config);
    }

    @Test
    @DisplayName("Items command changes only its setting")
    void items() throws CommandSyntaxException {
        dispatcher.execute("storagehint items off", source);
        assertEquals(StorageHintConfig.Default.withSkyBlockItems(false), config);

        dispatcher.execute("storagehint items on", source);
        assertEquals(StorageHintConfig.Default, config);
    }

    @Test
    @DisplayName("Hypixel command changes only its setting")
    void hypixelRequests() throws CommandSyntaxException {
        dispatcher.execute("storagehint items hypixel on", source);
        assertEquals(StorageHintConfig.Default.withHypixelRequests(HypixelRequests.On), config);

        dispatcher.execute("storagehint items hypixel off", source);
        assertEquals(StorageHintConfig.Default.withHypixelRequests(HypixelRequests.Off), config);
        assertEquals(0, updates);
    }

    @Test
    @DisplayName("Reload command reloads the item list once")
    void reloadItems() throws CommandSyntaxException {
        dispatcher.execute("storagehint items reload", source);
        assertEquals(1, reloads);
        assertEquals(0, updates);
        assertEquals(StorageHintConfig.Default, config);
    }

    @Test
    @DisplayName("Automatic reload command changes only its setting")
    void autoReload() throws CommandSyntaxException {
        dispatcher.execute("storagehint items auto-reload on", source);
        assertEquals(StorageHintConfig.Default.withAutoReload(true), config);

        dispatcher.execute("storagehint items auto-reload off", source);
        assertEquals(StorageHintConfig.Default, config);
        assertEquals(0, reloads);
    }

    @Test
    @DisplayName("Update command requests new items once")
    void updateItems() throws CommandSyntaxException {
        dispatcher.execute("storagehint items update", source);
        assertEquals(1, updates);
        assertEquals(StorageHintConfig.Default, config);
    }

    @Test
    @DisplayName("Highlight commands tell if JEI and REI are missing")
    void missingViewer() throws CommandSyntaxException {
        CommandDispatcher<FabricClientCommandSource> withoutViewer = new CommandDispatcher<>();
        new StorageHintCommand(() -> config, changed -> config = changed, () -> updates++, () -> reloads++, false).register(withoutViewer);
        for (String command : List.of("highlight", "highlight pulse", "highlight previews", "highlight previews on", "highlight animate-compact", "highlight animate-compact on", "items", "items off", "items hypixel", "items hypixel on", "items auto-reload", "items auto-reload on", "items on")) {
            dispatcher.execute("storagehint " + command, source);
            int parts = messages.getLast().getSiblings().size();
            withoutViewer.execute("storagehint " + command, source);
            assertTrue(messages.getLast().getSiblings().size() > parts, command);
        }
        withoutViewer.execute("storagehint items update", source);
        withoutViewer.execute("storagehint items reload", source);
        assertEquals(0, reloads);
        assertEquals(0, updates);
    }

    @Test
    @DisplayName("Commands without a value change nothing")
    void showOnly() throws CommandSyntaxException {
        for (String command : List.of("style", "compact-view", "compact-view name", "compact-view view-all", "highlight", "highlight previews", "highlight animate-compact", "items", "items hypixel", "help")) {
            messages.clear();
            dispatcher.execute("storagehint " + command, source);
            assertEquals(StorageHintConfig.Default, config, command);
            assertFalse(messages.isEmpty(), command);
        }
    }

    @Test
    @DisplayName("Unused compact option offers the compact style")
    void unusedStyle() throws CommandSyntaxException {
        dispatcher.execute("storagehint compact-view name on", source);
        List<String> offered = clickCommands(messages.getLast());
        assertEquals(1, offered.size());

        dispatcher.execute(offered.getFirst().substring(1), source);
        assertEquals(PreviewStyle.Compact, config.previewStyle());

        dispatcher.execute("storagehint compact-view name on", source);
        assertEquals(List.of(), clickCommands(messages.getLast()));
    }

    private static void assertRuns(CommandNode<FabricClientCommandSource> node, String path) {
        assertNotNull(node.getCommand(), path);
        node.getChildren().forEach(child -> assertRuns(child, path + " " + child.getName()));
    }

    private static List<String> clickCommands(Component message) {
        return message.getSiblings().stream()
                .map(part -> part.getStyle().getClickEvent())
                .filter(Objects::nonNull)
                .map(event -> ((ClickEvent.RunCommand) event).command())
                .toList();
    }
}
