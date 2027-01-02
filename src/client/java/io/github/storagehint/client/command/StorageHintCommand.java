package io.github.storagehint.client.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.storagehint.client.StorageHintClient;
import io.github.storagehint.client.config.ConfigScreen;
import io.github.storagehint.client.config.PreviewStyle;
import io.github.storagehint.client.config.StorageHintConfig;
import io.github.storagehint.client.highlight.HighlightStyle;
import io.github.storagehint.client.highlight.HypixelRequests;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.net.URI;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

/**
 * The {@code /storagehint} command, which shows and changes the player's settings. It runs on the client only.
 * @implNote Every word of the command must do something when it comes last. The game sends an incomplete client command to the server.
 */
public final class StorageHintCommand {
    private static final String Name = "storagehint";
    private static final String CompactView = "compact-view";
    private static final String Previews = "previews";
    private static final String AnimateCompact = "animate-compact";
    private static final String AutoReload = "auto-reload";

    private final Supplier<StorageHintConfig> config;
    private final Consumer<StorageHintConfig> change;
    private final Runnable updateItems;
    private final Runnable reloadItems;
    private final boolean canHighlight;

    /**
     * Creates the command.
     * @param config gives the settings in use
     * @param change applies and saves changed settings
     * @param updateItems requests new SkyBlock items from Hypixel
     * @param reloadItems shows changed SkyBlock items in the item viewers
     * @param canHighlight whether a mod is installed from which items can be highlighted
     */
    public StorageHintCommand(Supplier<StorageHintConfig> config, Consumer<StorageHintConfig> change, Runnable updateItems, Runnable reloadItems, boolean canHighlight) {
        this.config = config;
        this.change = change;
        this.updateItems = updateItems;
        this.reloadItems = reloadItems;
        this.canHighlight = canHighlight;
    }

    /**
     * Adds the command to the game.
     * @param dispatcher the client's commands
     */
    public void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(literal(Name)
                .executes(run(StorageHintCommand::showInfo))
                .then(literal("help").executes(run(StorageHintCommand::showHelp)))
                .then(literal("config").executes(run(StorageHintCommand::openConfig)))
                .then(literal("cfg").executes(run(StorageHintCommand::openConfig)))
                .then(style())
                .then(compactView())
                .then(highlight())
                .then(items()));
    }

    private LiteralArgumentBuilder<FabricClientCommandSource> style() {
        LiteralArgumentBuilder<FabricClientCommandSource> command = literal("style").executes(run(this::showStyle));
        for (PreviewStyle style : PreviewStyle.values()) {
            command.then(literal(style.id).executes(run(source -> useStyle(source, style))));
        }
        return command;
    }

    private LiteralArgumentBuilder<FabricClientCommandSource> compactView() {
        LiteralArgumentBuilder<FabricClientCommandSource> command = literal(CompactView).executes(run(this::showOptions));
        for (CompactOption option : CompactOption.values()) {
            command.then(literal(option.id)
                    .executes(run(source -> showOption(source, option)))
                    .then(literal("on").executes(run(source -> setOption(source, option, true))))
                    .then(literal("off").executes(run(source -> setOption(source, option, false)))));
        }
        return command;
    }

    private LiteralArgumentBuilder<FabricClientCommandSource> highlight() {
        LiteralArgumentBuilder<FabricClientCommandSource> command = literal("highlight").executes(run(this::showHighlight))
                .then(literal(Previews).executes(run(this::showPreviews))
                        .then(literal("on").executes(run(source -> setPreviews(source, true))))
                        .then(literal("off").executes(run(source -> setPreviews(source, false)))))
                .then(literal(AnimateCompact).executes(run(this::showAnimateCompact))
                        .then(literal("on").executes(run(source -> setAnimateCompact(source, true))))
                        .then(literal("off").executes(run(source -> setAnimateCompact(source, false)))));
        for (HighlightStyle style : HighlightStyle.values()) {
            command.then(literal(style.id).executes(run(source -> useHighlight(source, style))));
        }
        return command;
    }

    private LiteralArgumentBuilder<FabricClientCommandSource> items() {
        LiteralArgumentBuilder<FabricClientCommandSource> hypixel = literal("hypixel").executes(run(this::showHypixel));
        for (HypixelRequests choice : HypixelRequests.values()) {
            if (choice != HypixelRequests.Ask) hypixel.then(literal(choice.id).executes(run(source -> setHypixel(source, choice))));
        }
        return literal("items").executes(run(this::showItems))
                .then(literal("update").executes(run(this::updateItems)))
                .then(literal("reload").executes(run(this::reloadItems)))
                .then(literal(AutoReload).executes(run(this::showAutoReload))
                        .then(literal("on").executes(run(source -> setAutoReload(source, true))))
                        .then(literal("off").executes(run(source -> setAutoReload(source, false)))))
                .then(hypixel)
                .then(literal("on").executes(run(source -> setItems(source, true))))
                .then(literal("off").executes(run(source -> setItems(source, false))));
    }

    private static void showInfo(FabricClientCommandSource source) {
        ModMetadata mod = FabricLoader.getInstance().getModContainer(StorageHintClient.ModId).orElseThrow().getMetadata();
        source.sendFeedback(ChatMessages.message(
                "storagehint.command.info",
                ChatMessages.value(Component.literal(mod.getVersion().getFriendlyString()))
        ));
        mod.getContact().get("sources").ifPresent(address -> source.sendFeedback(ChatMessages.line(
                "storagehint.command.info.source",
                ChatMessages.link(Component.literal(address), new ClickEvent.OpenUrl(URI.create(address)), text("info.source.hint"))
        )));
        source.sendFeedback(ChatMessages.line("storagehint.command.info.help", runLink("help", text("info.help.hint"))));
    }

    private static void showHelp(FabricClientCommandSource source) {
        source.sendFeedback(ChatMessages.message("storagehint.command.help"));
        showUsage(source, "", "", "info");
        showUsage(source, " help", "", "help");
        showUsage(source, " config", "", "config");
        showUsage(source, " style", " [grid/compact]", "style");
        showUsage(source, " " + CompactView + " " + CompactOption.Name.id, " [on/off]", "name");
        showUsage(source, " " + CompactView + " " + CompactOption.ViewAll.id, " [on/off]", "view_all");
        showUsage(source, " highlight", " [off/steady/blink/pulse]", "highlight");
        showUsage(source, " highlight " + Previews, " [on/off]", "highlight_previews");
        showUsage(source, " highlight " + AnimateCompact, " [on/off]", "animate_compact");
        showUsage(source, " items", " [on/off]", "items");
        showUsage(source, " items hypixel", " [on/off]", "items_hypixel");
        showUsage(source, " items update", "", "items_update");
        showUsage(source, " items reload", "", "items_reload");
        showUsage(source, " items " + AutoReload, " [on/off]", "items_auto_reload");
    }

    private static void showUsage(FabricClientCommandSource source, String words, String choices, String description) {
        String command = "/" + Name + words;
        String typed = choices.isEmpty() ? command : command + " ";
        source.sendFeedback(ChatMessages.line(
                "storagehint.command.help.entry",
                ChatMessages.clickable(Component.literal(command + choices), new ClickEvent.SuggestCommand(typed), text("help.hint")),
                text("help." + description)
        ));
    }

    /**
     * The chat screen closes itself after the command, so the config screen has to wait for that.
     */
    private static void openConfig(FabricClientCommandSource source) {
        Minecraft client = source.getClient();
        client.schedule(() -> client.gui.setScreen(new ConfigScreen(null)));
    }

    private void showStyle(FabricClientCommandSource source) {
        source.sendFeedback(ChatMessages.message("storagehint.command.style", styleName(config.get().previewStyle())));
    }

    private void useStyle(FabricClientCommandSource source, PreviewStyle style) {
        change.accept(config.get().withPreviewStyle(style));
        source.sendFeedback(ChatMessages.message("storagehint.command.style.changed", styleName(style)));
    }

    private void showOptions(FabricClientCommandSource source) {
        source.sendFeedback(optionState(CompactOption.Name));
        source.sendFeedback(withStyleNote(optionState(CompactOption.ViewAll)));
    }

    private void showOption(FabricClientCommandSource source, CompactOption option) {
        source.sendFeedback(withStyleNote(optionState(option)));
    }

    private MutableComponent optionState(CompactOption option) {
        return ChatMessages.message("storagehint.command.option", option.label(), ChatMessages.state(option.value.test(config.get())));
    }

    private void setOption(FabricClientCommandSource source, CompactOption option, boolean on) {
        change.accept(option.change.apply(config.get(), on));
        source.sendFeedback(withStyleNote(ChatMessages.message("storagehint.command.option.changed", option.label(), ChatMessages.state(on))));
    }

    private void showHighlight(FabricClientCommandSource source) {
        source.sendFeedback(withViewerNote(ChatMessages.message("storagehint.command.option", ChatMessages.setting("storagehint.config.highlight_style"), highlightName(config.get().highlightStyle()))));
    }

    private void useHighlight(FabricClientCommandSource source, HighlightStyle style) {
        change.accept(config.get().withHighlightStyle(style));
        source.sendFeedback(withViewerNote(ChatMessages.message("storagehint.command.option.changed", ChatMessages.setting("storagehint.config.highlight_style"), highlightName(style))));
    }

    private void showPreviews(FabricClientCommandSource source) {
        source.sendFeedback(withViewerNote(ChatMessages.message("storagehint.command.option", ChatMessages.setting("storagehint.config.highlight_previews"), ChatMessages.state(config.get().highlightPreviews()))));
    }

    private void setPreviews(FabricClientCommandSource source, boolean on) {
        change.accept(config.get().withHighlightPreviews(on));
        source.sendFeedback(withViewerNote(ChatMessages.message("storagehint.command.option.changed", ChatMessages.setting("storagehint.config.highlight_previews"), ChatMessages.state(on))));
    }

    private void showAnimateCompact(FabricClientCommandSource source) {
        source.sendFeedback(withViewerNote(ChatMessages.message("storagehint.command.option", ChatMessages.setting("storagehint.config.animate_compact"), ChatMessages.state(config.get().animateCompact()))));
    }

    private void setAnimateCompact(FabricClientCommandSource source, boolean on) {
        change.accept(config.get().withAnimateCompact(on));
        source.sendFeedback(withViewerNote(ChatMessages.message("storagehint.command.option.changed", ChatMessages.setting("storagehint.config.animate_compact"), ChatMessages.state(on))));
    }

    private void showItems(FabricClientCommandSource source) {
        source.sendFeedback(withViewerNote(ChatMessages.message("storagehint.command.option", ChatMessages.setting("storagehint.config.skyblock_items"), ChatMessages.state(config.get().skyBlockItems()))));
    }

    private void setItems(FabricClientCommandSource source, boolean on) {
        change.accept(config.get().withSkyBlockItems(on));
        if (config.get().autoReload()) {
            source.sendFeedback(withViewerNote(ChatMessages.message("storagehint.command.option.changed", ChatMessages.setting("storagehint.config.skyblock_items"), ChatMessages.state(on))));
            return;
        }
        source.sendFeedback(withViewerNote(ChatMessages.message("storagehint.command.items.changed", ChatMessages.setting("storagehint.config.skyblock_items"), ChatMessages.state(on), runLink("items reload", Component.translatable("storagehint.items.reload.tooltip")))));
    }

    private void showAutoReload(FabricClientCommandSource source) {
        source.sendFeedback(withViewerNote(ChatMessages.message("storagehint.command.option", ChatMessages.setting("storagehint.config.auto_reload"), ChatMessages.state(config.get().autoReload()))));
    }

    private void setAutoReload(FabricClientCommandSource source, boolean on) {
        change.accept(config.get().withAutoReload(on));
        source.sendFeedback(withViewerNote(ChatMessages.message("storagehint.command.option.changed", ChatMessages.setting("storagehint.config.auto_reload"), ChatMessages.state(on))));
    }

    private void showHypixel(FabricClientCommandSource source) {
        source.sendFeedback(withViewerNote(ChatMessages.message("storagehint.command.option", ChatMessages.setting("storagehint.config.hypixel_requests"), requestsName(config.get().hypixelRequests()))));
    }

    private void setHypixel(FabricClientCommandSource source, HypixelRequests choice) {
        change.accept(config.get().withHypixelRequests(choice));
        source.sendFeedback(withViewerNote(ChatMessages.message("storagehint.command.option.changed", ChatMessages.setting("storagehint.config.hypixel_requests"), requestsName(choice))));
    }

    private void updateItems(FabricClientCommandSource source) {
        if (canHighlight) updateItems.run();
        else showHypixel(source);
    }

    private void reloadItems(FabricClientCommandSource source) {
        if (canHighlight) reloadItems.run();
        else showItems(source);
    }

    /**
     * Tells the player if a setting has no effect because the mods it is for are missing.
     */
    private Component withViewerNote(MutableComponent message) {
        return canHighlight ? message : message.append(CommonComponents.SPACE).append(text("viewer_missing"));
    }

    /**
     * Tells the player if an option of the compact style has no effect yet, and offers to switch to that style.
     */
    private Component withStyleNote(MutableComponent message) {
        if (config.get().previewStyle() == PreviewStyle.Compact) return message;
        return message.append(CommonComponents.SPACE).append(ChatMessages.link(
                text("compact_unused"),
                new ClickEvent.RunCommand("/" + Name + " style " + PreviewStyle.Compact.id),
                text("compact_unused.hint")
        ));
    }

    private static Component runLink(String words, Component hint) {
        String command = "/" + Name + " " + words;
        return ChatMessages.link(Component.literal(command), new ClickEvent.RunCommand(command), hint);
    }

    private static Component styleName(PreviewStyle style) {
        return ChatMessages.value(text("style." + style.id));
    }

    private static Component highlightName(HighlightStyle style) {
        return ChatMessages.value(Component.translatable("storagehint.config.highlight_style." + style.id));
    }

    private static Component requestsName(HypixelRequests choice) {
        return choice == HypixelRequests.Ask ? ChatMessages.value(Component.translatable("storagehint.config.hypixel_requests.ask")) : ChatMessages.state(choice == HypixelRequests.On);
    }

    private static Component text(String key) {
        return Component.translatable("storagehint.command." + key);
    }

    private static Command<FabricClientCommandSource> run(Consumer<FabricClientCommandSource> action) {
        return context -> {
            action.accept(context.getSource());
            return Command.SINGLE_SUCCESS;
        };
    }

    /**
     * A setting that only affects the compact style.
     */
    private enum CompactOption {
        Name("name", "item_names", StorageHintConfig::itemNames, StorageHintConfig::withItemNames),
        ViewAll("view-all", "view_all", StorageHintConfig::viewAll, StorageHintConfig::withViewAll);

        private final String id;
        private final String label;
        private final Predicate<StorageHintConfig> value;
        private final BiFunction<StorageHintConfig, Boolean, StorageHintConfig> change;

        CompactOption(String id, String label, Predicate<StorageHintConfig> value, BiFunction<StorageHintConfig, Boolean, StorageHintConfig> change) {
            this.id = id;
            this.label = label;
            this.value = value;
            this.change = change;
        }

        private Component label() {
            return ChatMessages.setting("storagehint.config." + label);
        }
    }
}
